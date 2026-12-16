package com.lee.hyperswitchy

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lee.hyperswitchy.ui.theme.HyperSwitchyTheme

enum class Sheet(val title: Int) {
    Power(R.string.power), Assistants(R.string.role), Restore(R.string.restore),
    Theme(R.string.theme), Licenses(R.string.licenses)
}

private val tabs = listOf(R.string.assistant, R.string.credentials, R.string.settings)
val themes = listOf(R.string.auto, R.string.light, R.string.dark)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HyperSwitchy(
    model: AssistantViewModel,
    state: ScreenState,
    theme: Int,
    dynamic: Boolean,
    onTheme: (Int) -> Unit,
    onDynamic: (Boolean) -> Unit,
    onAccess: () -> Unit,
    onBattery: (String) -> Unit,
    onGestures: () -> Unit,
    onLink: (String) -> Unit
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }
    val open: (Sheet) -> Unit = { sheet = it }
    BackHandler(tab != 0 && sheet == null) { tab = 0 }
    val scroll = key(tab) { TopAppBarDefaults.exitUntilCollapsedScrollBehavior() }
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeTopAppBar(title = { Text(stringResource(tabs[tab])) }, scrollBehavior = scroll)
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, title ->
                    NavigationBarItem(selected = tab == index, onClick = { tab = index },
                        label = { Text(stringResource(title)) },
                        icon = {
                            when (index) {
                                0 -> Glyph(R.drawable.ic_assistant)
                                1 -> Glyph(R.drawable.ic_key)
                                else -> Icon(Icons.Outlined.Settings, null)
                            }
                        })
                }
            }
        }
    ) { insets ->
        key(tab) {
            Column(Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
                if (state.busy || state.access == Access.Connecting) LinearProgressIndicator(Modifier.fillMaxWidth())
                val error = if (tab == 1) state.providerError ?: state.error else state.error
                if (error != null) {
                    Notice(stringResource(R.string.failed), error, stringResource(R.string.retry), model::refresh)
                }
                when (tab) {
                    0 -> AssistantPage(state, onAccess, open, model::promptGrant, onBattery,
                        onDirectXiaoAi = { model.choosePower(XIAOAI) }, onGestures = onGestures)
                    1 -> CredentialsPage(state, model, onAccess)
                    2 -> SettingsPage(state, theme, dynamic, onDynamic, open, onAccess, onLink)
                }
            }
        }
    }
    sheet?.let { selection ->
        SelectionSheet(selection, state, model, theme, onTheme, onLink) { sheet = null }
    }
    val target = state.askFor
    val device = state.device
    if (target != null && device != null && target == device.holder) {
        AlertDialog(
            onDismissRequest = model::dismissGrant,
            icon = { Glyph(R.drawable.ic_popup) },
            title = { Text(stringResource(R.string.popup_title, device.labelFor(target))) },
            text = { Text(stringResource(R.string.popup_message)) },
            confirmButton = {
                Button({ model.grant(target) }, enabled = !state.busy) { Text(stringResource(R.string.grant)) }
            },
            dismissButton = {
                TextButton(model::dismissGrant) { Text(stringResource(R.string.later)) }
            }
        )
    }
}

@Composable
private fun SettingsPage(
    state: ScreenState, theme: Int, dynamic: Boolean, onDynamic: (Boolean) -> Unit,
    open: (Sheet) -> Unit, onAccess: () -> Unit, onLink: (String) -> Unit
) {
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    Group(R.string.access) {
        AuthorizationPicker(state.access, state.dhizukuInstalled, onAccess)
    }
    Group(R.string.appearance) {
        Setting(stringResource(R.string.theme), R.drawable.ic_theme, stringResource(themes[theme]),
            onClick = { open(Sheet.Theme) })
        if (Build.VERSION.SDK_INT >= 31) {
            Setting(stringResource(R.string.dynamic), R.drawable.ic_color,
                stringResource(R.string.dynamic_hint), onClick = { onDynamic(!dynamic) }) {
                Switch(checked = dynamic, onCheckedChange = null)
            }
        }
    }
    Group(R.string.about) {
        Setting("HyperSwitchy", R.drawable.ic_info, stringResource(R.string.version) + " " + version)
        Setting("GitHub", R.drawable.ic_code, onClick = { onLink("https://github.com/Forgo7ten/HyperSwitchy") }) {
            Glyph(R.drawable.ic_external)
        }
        Setting(stringResource(R.string.licenses), R.drawable.ic_info, onClick = { open(Sheet.Licenses) })
    }
}
