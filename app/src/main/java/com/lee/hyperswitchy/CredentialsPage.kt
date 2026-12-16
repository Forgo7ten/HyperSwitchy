package com.lee.hyperswitchy

import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri

private enum class ProviderDialog { Primary, Autofill, Restore }

@Composable
fun CredentialsPage(state: ScreenState, model: AssistantViewModel, onAccess: () -> Unit) {
    if (state.access != Access.Ready) {
        if (state.access != Access.Checking && state.access != Access.Connecting) {
            AccessNotice(state.access, onAccess)
        }
        return
    }
    val providers = state.providers ?: return
    val settings = providers.settings
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<ProviderDialog?>(null) }
    val supportsCredentials = Build.VERSION.SDK_INT >= 34
    val enabled = !state.busy
    val original = providers.original

    if (supportsCredentials) {
        val current = providers.primary
        val detail = when {
            settings.preferred.size > 1 -> stringResource(R.string.multiple_primary)
            current != null -> current.label
            else -> settings.preferred.firstOrNull()?.substringBefore('/') ?: stringResource(R.string.no_assistant)
        }
        Group(R.string.provider) {
            Setting(stringResource(R.string.preferred), R.drawable.ic_key, detail,
                providerIcon = current?.icon, enabled = enabled && providers.credentials.isNotEmpty(),
                onClick = { dialog = ProviderDialog.Primary })
        }
        val others = providers.credentials.filter { it.id != current?.id }
        if (providers.credentials.isEmpty()) {
            ProviderNote(R.string.no_providers)
        } else if (others.isNotEmpty()) {
            Group(R.string.additional_providers) {
                others.forEach { app ->
                    val active = app.id in settings.active
                    val pinned = app.id == providers.xiaomi && active
                    val canChange = enabled && !pinned && settings.preferred.size <= 1 && app.id !in settings.preferred
                    Setting(app.label, R.drawable.ic_key, providerIcon = app.icon,
                        detail = if (pinned) stringResource(R.string.xiaomi_required) else null,
                        enabled = canChange,
                        onClick = { model.toggleProvider(app.id, !active) }) {
                        Switch(checked = active, enabled = canChange, onCheckedChange = null)
                    }
                }
            }
        }
        if (settings.active.any { it.substringBefore('/') == GOOGLE_PASSWORDS } &&
            settings.active.any { it.substringBefore('/') !in listOf(GOOGLE_PASSWORDS, XIAOMI_PASSWORDS) } &&
            providers.xiaomi != null) {
            ProviderNote(R.string.google_compatibility)
        }
    } else {
        ProviderNote(R.string.credential_version)
    }

    Group(R.string.autofill_section) {
        val linked = supportsCredentials && providers.sync
        if (supportsCredentials) {
            Setting(stringResource(R.string.sync_autofill), R.drawable.ic_restore,
                stringResource(R.string.sync_description), enabled = enabled,
                onClick = { model.syncAutofill(!linked) }) {
                Switch(checked = linked, enabled = enabled, onCheckedChange = null)
            }
        }
        val label = providers.currentFill?.label ?: settings.fillService?.substringBefore('/')
            ?: stringResource(R.string.no_assistant)
        Setting(stringResource(R.string.autofill_service), R.drawable.ic_key, label,
            providerIcon = providers.currentFill?.icon, enabled = enabled && providers.autofill.isNotEmpty(),
            onClick = if (linked) null else ({ dialog = ProviderDialog.Autofill }))
    }
    Group(R.string.other) {
        if (Build.VERSION.SDK_INT >= 35) {
            Setting(stringResource(R.string.provider_settings), R.drawable.ic_shield, onClick = {
                val intent = Intent(Settings.ACTION_CREDENTIAL_PROVIDER, "package:${context.packageName}".toUri())
                runCatching { context.startActivity(intent) }.onFailure {
                    Toast.makeText(context, R.string.no_activity, Toast.LENGTH_SHORT).show()
                }
            }) {
                Glyph(R.drawable.ic_external, Modifier.size(20.dp))
            }
        }
        val restore = original != null && original != settings
        Setting(stringResource(R.string.restore), R.drawable.ic_restore,
            if (restore) null else stringResource(R.string.no_saved), enabled = enabled,
            onClick = if (restore) ({ dialog = ProviderDialog.Restore }) else null)
    }
    when (dialog) {
        ProviderDialog.Primary -> ProviderChooser(
            R.string.preferred, providers.credentials, current = providers.primary?.id,
            onDismiss = { dialog = null },
            select = { model.chooseProvider(it) }
        )
        ProviderDialog.Autofill -> ProviderChooser(
            R.string.autofill_service, providers.autofill, current = settings.fillService,
            onDismiss = { dialog = null },
            select = { model.chooseAutofill(it) }
        )
        ProviderDialog.Restore -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.restore)) },
            text = { Text(stringResource(R.string.provider_restore)) },
            confirmButton = {
                Button(onClick = {
                    dialog = null
                    model.restoreProviders()
                }) { Text(stringResource(R.string.original)) }
            },
            dismissButton = {
                TextButton({ dialog = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
        null -> Unit
    }
}

@Composable
private fun ProviderNote(message: Int) {
    Text(stringResource(message), Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProviderChooser(
    title: Int,
    providers: List<ProviderApp>,
    current: String?,
    onDismiss: () -> Unit,
    select: (String) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 24.dp)) {
            Text(stringResource(title), Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                style = MaterialTheme.typography.headlineSmall)
            if (title == R.string.preferred) ProviderNote(R.string.previous_provider)
            providers.forEach { provider ->
                val selected = provider.id == current
                Row(
                    Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) {
                        onDismiss()
                        select(provider.id)
                    }.padding(horizontal = 10.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(provider.icon.asImageBitmap(), null, Modifier.size(40.dp))
                    Text(provider.label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    RadioButton(selected, onClick = null)
                }
            }
        }
    }
}
