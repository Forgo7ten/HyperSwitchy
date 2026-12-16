package com.lee.hyperswitchy

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun AssistantPage(
    state: ScreenState,
    onAccess: () -> Unit,
    onSheet: (Sheet) -> Unit,
    onGrant: () -> Unit,
    onBattery: (String) -> Unit,
    onDirectXiaoAi: () -> Unit,
    onGestures: () -> Unit
) {
    val device = state.device
    val waiting = state.access == Access.Checking || state.access == Access.Connecting
    val enabled = device != null && !state.busy
    val placeholder = stringResource(if (state.busy || waiting) R.string.checking else R.string.read_only)

    if (state.access != Access.Ready && !waiting) AccessNotice(state.access, onAccess)
    if (device?.hyperOS == false) {
        Text(stringResource(R.string.unavailable), Modifier.padding(16.dp))
    } else {
        Surface(
            onClick = { onSheet(Sheet.Power) },
            enabled = enabled,
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        ) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primary) {
                        Glyph(R.drawable.ic_power, Modifier.padding(12.dp).size(26.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Glyph(R.drawable.ic_chevron)
                }
                Column {
                    Text(stringResource(R.string.power), style = MaterialTheme.typography.labelLarge)
                    Text(device?.let { powerLabel(it.power) } ?: placeholder,
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
    Group(R.string.digital) {
        Setting(stringResource(R.string.role), R.drawable.ic_assistant,
            device?.labelFor(device.holder) ?: placeholder, app = device?.current,
            enabled = enabled, onClick = { onSheet(Sheet.Assistants) })
        if (device != null && device.hyperOS && device.holder.isNotEmpty()) {
            Setting(stringResource(R.string.popup), R.drawable.ic_popup, stringResource(device.popup.label),
                enabled = enabled, onClick = if (device.popup.canGrant) onGrant else null)
            val openBattery = device.holder != XIAOAI_PACKAGE
            Setting(
                stringResource(R.string.battery), R.drawable.ic_battery, stringResource(device.battery.label),
                enabled = enabled, onClick = if (openBattery) ({ onBattery(device.holder) }) else null,
                trailing = if (openBattery) ({ Glyph(R.drawable.ic_external, Modifier.size(20.dp)) }) else null
            )
        }
    }
    if (device?.needsXiaoAiShortcut == true && !state.busy) {
        Notice(stringResource(R.string.xiaoai_warning), stringResource(R.string.xiaoai_explanation),
            stringResource(R.string.xiaoai_fix), onDirectXiaoAi)
    } else if (device != null && device.power == FOLLOW && !state.busy) {
        if (device.popup.canGrant) {
            Notice(stringResource(R.string.problem, device.labelFor(device.holder)),
                stringResource(R.string.problem_text), stringResource(R.string.repair), onGrant)
        }
        if (device.needsBatteryUnrestricted) {
            Notice(stringResource(R.string.battery_warning, device.labelFor(device.holder)),
                stringResource(R.string.battery_explanation),
                stringResource(R.string.battery_fix)) { onBattery(device.holder) }
        }
    }
    Group(R.string.other) {
        Setting(stringResource(R.string.gestures), R.drawable.ic_gestures, onClick = onGestures) {
            Glyph(R.drawable.ic_external, Modifier.size(20.dp))
        }
        val canRestore = device != null && (
            device.savedPower != null && device.savedPower != device.power ||
                device.savedHolder != null && device.savedHolder != device.holder)
        Setting(stringResource(R.string.restore), R.drawable.ic_restore,
            if (canRestore) null else stringResource(R.string.no_saved),
            onClick = if (canRestore) ({ onSheet(Sheet.Restore) }) else null, enabled = enabled)
    }
}
