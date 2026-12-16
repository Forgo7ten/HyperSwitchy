package com.lee.hyperswitchy

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
private fun Choice(
    text: String, selected: Boolean, app: Assistant? = null, choose: () -> Unit
) {
    Row(Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = choose)
        .padding(horizontal = 10.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (app != null) AppIcon(app)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        RadioButton(selected, onClick = null)
    }
}

@Composable
private fun Hint(id: Int) {
    Text(stringResource(id), Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionSheet(
    sheet: Sheet, state: ScreenState, model: AssistantViewModel, theme: Int,
    onTheme: (Int) -> Unit, onLink: (String) -> Unit, dismiss: () -> Unit
) {
    val device = state.device
    val isDeviceSheet = sheet in listOf(Sheet.Assistants, Sheet.Power, Sheet.Restore)
    if (isDeviceSheet && state.access != Access.Ready) {
        LaunchedEffect(Unit) { dismiss() }
        return
    }
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)
            .padding(bottom = 24.dp)) {
            Text(stringResource(sheet.title), Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                style = MaterialTheme.typography.headlineSmall)
            if (isDeviceSheet && (device == null || state.busy)) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                return@Column
            }
            when (sheet) {
                Sheet.Power -> if (device != null) {
                    if (device.holder == XIAOAI_PACKAGE) Hint(R.string.xiaoai_hint)
                    listOf(MENU, XIAOAI, FOLLOW).forEach { action ->
                        Choice(powerLabel(action), device.power == action) {
                            dismiss()
                            if (device.power != action) model.choosePower(action)
                        }
                    }
                }
                Sheet.Assistants -> if (device != null) {
                    Hint(R.string.follow_hint)
                    if (device.hyperOS && device.power != FOLLOW) Hint(R.string.power_note)
                    var more by rememberSaveable { mutableStateOf(device.current?.voice == false) }
                    if (device.candidates.isEmpty()) Hint(R.string.empty)
                    val (voice, additional) = device.candidates.partition { it.voice }
                    val select: (Assistant) -> Unit = { app ->
                        dismiss()
                        if (device.holder != app.id) model.chooseAssistant(app.id)
                    }
                    voice.forEach { app ->
                        Choice(app.name, device.holder == app.id, app) { select(app) }
                    }
                    if (additional.isNotEmpty()) {
                        TextButton({ more = !more }) {
                            Text(stringResource(if (more) R.string.fewer_apps else R.string.more_apps))
                        }
                        if (more) {
                            Hint(R.string.more_note)
                            additional.forEach { app ->
                                Choice(app.name, device.holder == app.id, app) { select(app) }
                            }
                        }
                    }
                }
                Sheet.Restore -> if (device != null) {
                    Hint(R.string.restore_hint)
                    device.savedPower?.takeIf { it != device.power }?.let { action ->
                        RestoreOption(R.string.power, powerLabel(action), R.drawable.ic_power) {
                            dismiss()
                            model.choosePower(action)
                        }
                    }
                    device.savedHolder?.takeIf { it != device.holder }?.let { id ->
                        RestoreOption(R.string.role, device.labelFor(id), R.drawable.ic_assistant) {
                            dismiss()
                            model.chooseAssistant(id)
                        }
                    }
                }
                Sheet.Theme -> themes.forEachIndexed { index, name ->
                    Choice(stringResource(name), theme == index) {
                        onTheme(index)
                        dismiss()
                    }
                }
                Sheet.Licenses -> {
                    Setting("AndroidX · Kotlin", R.drawable.ic_code, "Apache License 2.0",
                        onClick = { onLink("https://www.apache.org/licenses/LICENSE-2.0") })
                    Setting("Shizuku API", R.drawable.ic_code, "RikkaApps · MIT License",
                        onClick = { onLink("https://github.com/RikkaApps/Shizuku-API") })
                }
            }
        }
    }
}

@Composable
private fun RestoreOption(label: Int, original: String, icon: Int, onConfirm: () -> Unit) {
    var confirming by remember { mutableStateOf(false) }
    Setting(stringResource(label), icon, original, onClick = { confirming = true })
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.restore)) },
            text = { Text(stringResource(R.string.restore_confirm, stringResource(label), original)) },
            confirmButton = { Button(onConfirm) { Text(stringResource(R.string.original)) } },
            dismissButton = { TextButton({ confirming = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}
