package com.lee.hyperswitchy

import android.annotation.SuppressLint
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.service.autofill.AutofillService
import androidx.core.content.edit
import androidx.core.graphics.drawable.toBitmap

data class ProviderApp(
    val id: String,
    val label: String,
    val icon: Bitmap
) {
    val packageName = id.substringBefore('/')
}

data class ProviderState(
    val settings: ProviderSettings,
    val credentials: List<ProviderApp>,
    val autofill: List<ProviderApp>,
    val xiaomi: String?,
    val sync: Boolean,
    val original: ProviderSettings?
) {
    val primary = credentials.find { it.id == settings.preferred.singleOrNull() }
    val currentFill = autofill.find { it.id == settings.fillService }

    fun matchingFill(credential: String): String? {
        val packageName = credential.substringBefore('/')
        return autofill.singleOrNull { it.packageName == packageName }?.id
    }
}

class ProviderRepository(private val app: Application) {
    private val prefs = app.getSharedPreferences("original_settings", 0)
    private val manager = app.packageManager

    private fun discover(action: String, permission: String): List<ProviderApp> {
        return manager.queryIntentServices(Intent(action), 0)
            .map { it.serviceInfo }
            .filter { it.exported && it.permission == permission }
            .map { service ->
                val name = when (service.packageName) {
                    GOOGLE_PASSWORDS -> app.getString(R.string.google_passwords)
                    XIAOMI_PASSWORDS -> app.getString(R.string.xiaomi_passwords)
                    else -> service.applicationInfo.loadLabel(manager).toString()
                }
                ProviderApp(
                    ComponentName(service.packageName, service.name).flattenToString(),
                    name, service.applicationInfo.loadIcon(manager).toBitmap(112, 112)
                )
            }.distinctBy { it.id }.sortedWith(
                compareBy<ProviderApp> { it.packageName == GOOGLE_PASSWORDS }.thenBy { it.label.lowercase() }
            )
    }

    private fun original(): ProviderSettings? {
        val enabled = prefs.getString("original_enabled", null) ?: return null
        return ProviderSettings(
            enabled, prefs.getString("original_primary", null) ?: return null,
            prefs.getString("original_fill", null) ?: return null
        )
    }

    fun read(control: IAssistantControl, hyperOS: Boolean): ProviderState {
        val (enabled, primary, fill) = control.readProviders()
        val providers = if (Build.VERSION.SDK_INT >= 34) {
            discover("android.service.credentials.CredentialProviderService",
                "android.permission.BIND_CREDENTIAL_PROVIDER_SERVICE")
        } else emptyList()
        val autofill = discover(AutofillService.SERVICE_INTERFACE, "android.permission.BIND_AUTOFILL_SERVICE")
        val xiaomi = if (hyperOS) providers.find { it.packageName == XIAOMI_PASSWORDS }?.id else null
        return ProviderState(
            ProviderSettings(enabled, primary, fill), providers, autofill, xiaomi,
            prefs.getBoolean("sync_autofill", true), original()
        )
    }

    @SuppressLint("UseKtx")
    fun save(
        control: IAssistantControl,
        before: ProviderState,
        target: ProviderSettings,
        sync: Boolean
    ) {
        if (before.settings != target) {
            if (before.original == null) {
                val saved = prefs.edit()
                    .putString("original_enabled", before.settings.enabled)
                    .putString("original_primary", before.settings.primary)
                    .putString("original_fill", before.settings.autofill)
                    .commit()
                check(saved) { app.getString(R.string.save_failed) }
            }
            control.writeProviders(before.settings.values(), target.values())
        }
        if (before.sync != sync) prefs.edit { putBoolean("sync_autofill", sync) }
    }
}
