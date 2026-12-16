package com.lee.hyperswitchy

import android.app.Application
import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.widget.Toast
import kotlinx.coroutines.async
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

const val SHIZUKU = "moe.shizuku.privileged.api"
private const val DHIZUKU = "com.rosan.dhizuku"

class AssistantViewModel(private val app: Application) : AndroidViewModel(app) {
    private val repository = AssistantRepository(app)
    private val providers = ProviderRepository(app)
    private val mutable = MutableStateFlow(ScreenState())
    val state = mutable.asStateFlow()
    private var control: IAssistantControl? = null
    private var timeout: Job? = null
    private var bound = false
    private val serviceArgs = Shizuku.UserServiceArgs(ComponentName(app, AssistantControl::class.java))
        .daemon(false).processNameSuffix("assistant").tag("assistant").version(3)
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            viewModelScope.launch {
                timeout?.cancel()
                control = IAssistantControl.Stub.asInterface(binder)
                mutable.value = mutable.value.copy(access = Access.Ready)
                update()
            }
        }

        override fun onServiceDisconnected(name: ComponentName) {
            viewModelScope.launch { reset(Access.Failed) }
        }
    }

    private val received = Shizuku.OnBinderReceivedListener { viewModelScope.launch { refresh() } }
    private val died = Shizuku.OnBinderDeadListener { viewModelScope.launch { reset(Access.Stopped) } }
    private val permission = Shizuku.OnRequestPermissionResultListener { _, result ->
        viewModelScope.launch {
            if (result == PackageManager.PERMISSION_GRANTED) refresh() else reset(Access.Denied)
        }
    }

    init {
        Shizuku.addBinderReceivedListenerSticky(received)
        Shizuku.addBinderDeadListener(died)
        Shizuku.addRequestPermissionResultListener(permission)
    }

    private fun installed(id: String) = try {
        app.packageManager.getApplicationInfo(id, 0).enabled
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private fun release() {
        timeout?.cancel()
        control = null
        if (bound) {
            bound = false
            runCatching { Shizuku.unbindUserService(serviceArgs, connection, true) }
        }
    }

    private fun reset(access: Access, message: String? = null) {
        release()
        mutable.value = ScreenState(access, error = message, dhizukuInstalled = installed(DHIZUKU))
    }

    fun refresh() {
        mutable.value = mutable.value.copy(dhizukuInstalled = installed(DHIZUKU))
        try {
            when {
                !Shizuku.pingBinder() -> reset(if (installed(SHIZUKU)) Access.Stopped else Access.Missing)
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED ->
                    reset(if (Shizuku.shouldShowRequestPermissionRationale()) Access.Denied else Access.Pending)
                control?.asBinder()?.isBinderAlive == true -> update()
                mutable.value.access != Access.Connecting -> {
                    release()
                    mutable.value = mutable.value.copy(access = Access.Connecting, error = null)
                    bound = true
                    timeout = viewModelScope.launch {
                        delay(12000)
                        if (control == null) reset(Access.Failed)
                    }
                    Shizuku.bindUserService(serviceArgs, connection)
                }
            }
        } catch (e: Exception) {
            reset(Access.Failed, e.message)
        }
    }

    fun requestPermission() {
        try {
            Shizuku.requestPermission(1)
        } catch (e: Exception) {
            reset(Access.Failed, e.message)
        }
    }

    // Serialize writes and their readback. A resumed Activity must not race a picker action.
    private fun update(
        prompt: Boolean = false,
        message: Int? = null,
        change: (IAssistantControl) -> Unit = {}
    ) {
        val service = control ?: return
        if (mutable.value.busy) return
        val previous = mutable.value.device
        mutable.value = mutable.value.copy(busy = true, error = null)
        viewModelScope.launch {
            val write = withContext(Dispatchers.IO) { runCatching { change(service) } }
            val readAssistants = async(Dispatchers.IO) { runCatching { repository.read(service) } }
            val readProviders = async(Dispatchers.IO) {
                runCatching { providers.read(service, service.isHyperOS()) }
            }
            val assistants = readAssistants.await()
            val credentials = readProviders.await()
            if (service !== control) return@launch
            val device = assistants.getOrNull()
            val failure = write.exceptionOrNull() ?: assistants.exceptionOrNull()
            val ask = when {
                device == null || !device.popup.canGrant || failure != null -> null
                prompt || mutable.value.askFor == device.holder -> device.holder
                else -> null
            }
            mutable.value = mutable.value.copy(
                busy = false, device = device, askFor = ask,
                providers = credentials.getOrNull(),
                providerError = credentials.exceptionOrNull()?.let { describe(it) },
                error = failure?.let { describe(it) }
            )
            if (write.isSuccess) {
                if (device?.bypassesDefault == true &&
                    (previous?.power != device.power || previous.holder != device.holder)) {
                    Toast.makeText(app, R.string.xiaoai_ignores_default, Toast.LENGTH_LONG).show()
                }
                if (message != null) Toast.makeText(app, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun describe(error: Throwable) = when (error.message) {
        "PROVIDERS_CHANGED" -> app.getString(R.string.providers_changed)
        "PROVIDERS_REJECTED" -> app.getString(R.string.verify_failed)
        else -> error.message?.take(220) ?: app.getString(R.string.verify_failed)
    }

    fun choosePower(value: String) = update(prompt = value == FOLLOW) {
        repository.power(it, value)
    }

    fun chooseAssistant(id: String) = update(prompt = true) {
        repository.assistant(it, id)
    }

    fun chooseProvider(id: String) {
        val current = state.value.providers ?: return
        val fill = if (current.sync) current.matchingFill(id) else null
        val target = current.settings.select(id, current.xiaomi, fill)
        saveProviders(current, target, noMatch = current.sync && fill == null)
    }

    fun toggleProvider(id: String, enabled: Boolean) {
        val current = state.value.providers ?: return
        saveProviders(current, current.settings.toggle(id, enabled, current.xiaomi))
    }

    fun syncAutofill(enabled: Boolean) {
        val current = state.value.providers ?: return
        val id = current.settings.preferred.singleOrNull()
        val matching = if (enabled && id != null) current.matchingFill(id) else null
        val target = current.settings.copy(autofill = matching ?: current.settings.autofill)
        saveProviders(current, target, sync = enabled, noMatch = enabled && id != null && matching == null)
    }

    fun chooseAutofill(id: String) {
        val current = state.value.providers ?: return
        saveProviders(current, current.settings.copy(autofill = id), sync = false)
    }

    fun restoreProviders() {
        val current = state.value.providers ?: return
        saveProviders(current, current.original ?: return)
    }

    private fun saveProviders(
        current: ProviderState, target: ProviderSettings,
        sync: Boolean = current.sync, noMatch: Boolean = false
    ) {
        val notice = when {
            noMatch -> R.string.no_matching_fill
            current.settings == target -> null
            current.settings.primary != target.primary || current.settings.enabled != target.enabled ->
                R.string.credentials_saved
            else -> R.string.autofill_saved
        }
        update(message = notice) { providers.save(it, current, target, sync) }
    }

    fun promptGrant() {
        mutable.value = mutable.value.copy(askFor = mutable.value.device?.holder)
    }

    fun dismissGrant() {
        mutable.value = mutable.value.copy(askFor = null)
    }

    fun grant(id: String) {
        dismissGrant()
        update { repository.grant(it, id) }
    }

    override fun onCleared() {
        Shizuku.removeBinderReceivedListener(received)
        Shizuku.removeBinderDeadListener(died)
        Shizuku.removeRequestPermissionResultListener(permission)
        release()
    }
}
