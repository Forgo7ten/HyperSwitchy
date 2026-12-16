package com.lee.hyperswitchy

import android.annotation.SuppressLint
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.service.voice.VoiceInteractionService
import androidx.core.graphics.drawable.toBitmap

enum class Access(val label: Int) {
    Checking(R.string.checking), Missing(R.string.missing), Stopped(R.string.stopped),
    Pending(R.string.pending), Denied(R.string.denied), Connecting(R.string.connecting),
    Ready(R.string.ready), Failed(R.string.connection_failed)
}

enum class Popup(val label: Int) {
    Allowed(R.string.allowed), Blocked(R.string.blocked), Default(R.string.system_default),
    Unknown(R.string.unknown), BuiltIn(R.string.built_in);

    val canGrant get() = this == Blocked || this == Default
}

enum class Battery(val label: Int) {
    Unrestricted(R.string.unrestricted), Restricted(R.string.restricted),
    Unknown(R.string.unknown), BuiltIn(R.string.built_in);

    val needsAction get() = this == Restricted
}

data class Assistant(val id: String, val name: String, val icon: Bitmap?, val voice: Boolean)

data class DeviceState(
    val power: String,
    val holder: String,
    val candidates: List<Assistant>,
    val popup: Popup,
    val hyperOS: Boolean,
    val savedPower: String?,
    val savedHolder: String?,
    val battery: Battery = Battery.Unknown
) {
    val bypassesDefault get() = power == XIAOAI && holder.isNotBlank() && holder != XIAOAI_PACKAGE
    val needsXiaoAiShortcut get() = hyperOS && power == FOLLOW && holder == XIAOAI_PACKAGE
    val needsBatteryUnrestricted get() = hyperOS && power == FOLLOW && battery.needsAction
    val current get() = candidates.find { it.id == holder }
}

data class ScreenState(
    val access: Access = Access.Checking,
    val device: DeviceState? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val askFor: String? = null,
    val providers: ProviderState? = null,
    val providerError: String? = null,
    val dhizukuInstalled: Boolean = false
)

private fun PackageManager.assistants(): List<Assistant> {
    val services = queryIntentServices(Intent(VoiceInteractionService.SERVICE_INTERFACE), 0)
        .map { it.serviceInfo }.filter { it.exported && it.permission == "android.permission.BIND_VOICE_INTERACTION" }
        .map { it.packageName }.toSet()
    val activities = queryIntentActivities(Intent(Intent.ACTION_ASSIST), 0)
        .filter { it.activityInfo.exported }.map { it.activityInfo.packageName }
    return (services + activities).mapNotNull { id ->
        try {
            val info = getApplicationInfo(id, 0)
            Assistant(id, getApplicationLabel(info).toString(),
                getApplicationIcon(info).toBitmap(128, 128), id in services)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }.sortedBy { it.name.lowercase() }
}

class AssistantRepository(private val app: Application) {
    private val prefs = app.getSharedPreferences("original_settings", 0)
    private val roleKey = "assistant"

    fun read(control: IAssistantControl): DeviceState {
        val hyperOS = control.isHyperOS()
        val holder = control.readAssistant()
        val mode = when {
            holder.isEmpty() || !hyperOS -> Popup.Unknown
            holder == XIAOAI_PACKAGE -> Popup.BuiltIn
            else -> when (runCatching { control.popupMode(holder) }.getOrNull()) {
                "allow" -> Popup.Allowed
                "ignore", "deny", "errored", "foreground" -> Popup.Blocked
                "default" -> Popup.Default
                else -> Popup.Unknown
            }
        }
        val battery = when {
            holder.isEmpty() || !hyperOS -> Battery.Unknown
            holder == XIAOAI_PACKAGE -> Battery.BuiltIn
            else -> when (runCatching { control.batteryMode(holder) }.getOrNull()) {
                "unrestricted" -> Battery.Unrestricted
                "restricted" -> Battery.Restricted
                else -> Battery.Unknown
            }
        }
        return DeviceState(
            if (hyperOS) control.readPower() else "", holder,
            app.packageManager.assistants(), mode, hyperOS,
            prefs.getString(POWER_KEY, null), prefs.getString(roleKey, null),
            battery
        )
    }

    // A failed disk write must stop the system change. KTX edit() discards commit's result.
    @SuppressLint("UseKtx")
    private fun remember(key: String, original: String) {
        if (!prefs.contains(key)) {
            check(prefs.edit().putString(key, original).commit()) { app.getString(R.string.save_failed) }
        }
    }

    fun power(control: IAssistantControl, value: String) {
        val before = control.readPower()
        if (before == value) return
        remember(POWER_KEY, before)
        control.setPower(value)
        check(control.readPower() == value) { app.getString(R.string.verify_failed) }
    }

    fun assistant(control: IAssistantControl, value: String) {
        val before = control.readAssistant()
        if (before == value) return
        remember(roleKey, before)
        control.setAssistant(value)
        check(control.readAssistant() == value) { app.getString(R.string.role_failed) }
    }

    fun grant(control: IAssistantControl, holder: String) {
        control.allowPopup(holder)
        check(control.popupMode(holder) == "allow") { app.getString(R.string.verify_failed) }
    }
}
