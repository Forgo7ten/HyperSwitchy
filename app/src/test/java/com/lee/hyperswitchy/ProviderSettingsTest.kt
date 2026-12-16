package com.lee.hyperswitchy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ProviderSettingsTest {
    private val keepass = "com.kunzisoft.keepass.free/com.kunzisoft.keepass.PasskeyProvider"
    private val other = "keepass2android.keepass2android/example.Kp2aCredentialProviderService"
    private val google = "com.google.android.gms/com.google.android.gms.PasswordAndPasskeyService"
    private val xiaomi = "com.miui.contentcatcher/com.miui.credential.provider.XiaomiCredentialProviderService"
    private val original = ProviderSettings("$keepass:$xiaomi", keepass, "com.kunzisoft.keepass.free/.Fill")

    @Test fun switchPreservesOldPreferredAndUnlinkedAutofill() {
        val target = original.select(other, xiaomi, null)
        assertEquals("$other:$keepass:$xiaomi", target.enabled)
        assertEquals(other, target.primary)
        assertEquals(original.autofill, target.autofill)
    }

    @Test fun singlePreferredReplacesLegacyListAndSyncsAutofill() {
        val legacy = "$keepass:$google:$xiaomi"
        val selected = ProviderSettings(legacy, legacy, "null").select(keepass, xiaomi, "pkg/pkg.Service")
        assertEquals(keepass, selected.primary)
        assertEquals("$keepass:$xiaomi:$google", selected.enabled)
        assertEquals("pkg/pkg.Service", selected.autofill)
    }

    @Test fun togglingGoogleRoundTripsTheKnownWorkingPair() {
        val additional = original.toggle(google, true, xiaomi)
        assertEquals("$keepass:$xiaomi:$google", additional.enabled)
        assertEquals(original, additional.toggle(google, false, xiaomi))
    }

    @Test fun addMissingXiaomiButKeepItAndPrimaryPinned() {
        val missing = original.copy(enabled = keepass)
        assertEquals(original, missing.toggle(xiaomi, true, xiaomi))
        assertThrows(IllegalArgumentException::class.java) { original.toggle(xiaomi, false, xiaomi) }
        assertThrows(IllegalArgumentException::class.java) { original.toggle(keepass, false, xiaomi) }
    }

    @Test fun normalizedComponentsDoNotDuplicateOrChangeBackup() {
        val raw = "$keepass:com.google.android.gms/.PasswordAndPasskeyService"
        val legacy = ProviderSettings(raw, keepass, "null")
        assertEquals(listOf(keepass, google), legacy.toggle(google, true, null).active)
        assertEquals(raw, legacy.values().first())
    }

    @Test fun unknownPackageCanBeSelectedWithoutOtherServices() {
        val id = "com.x8bit.bitwarden/example.Provider"
        val selected = ProviderSettings("null", "null", "null").select(id, null, null)
        assertEquals(ProviderSettings(id, id, "null"), selected)
    }
}
