package com.lee.hyperswitchy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryModeTest {
    @Test fun exactPackageMatchesInCommaSeparatedList() {
        val list = "com.kunzisoft.keepass.free, com.facebook.aura, com.termux"
        assertEquals("unrestricted", parseBatteryMode(list, "com.facebook.aura"))
        assertEquals("unrestricted", parseBatteryMode("com.facebook.aura,com.termux", "com.facebook.aura"))
        assertEquals("unrestricted", parseBatteryMode("com.facebook.aura", "com.facebook.aura"))
    }

    @Test fun substringAndEmptyValuesStayRestricted() {
        assertEquals("restricted", parseBatteryMode("com.facebook.aura.beta, com.termux", "com.facebook.aura"))
        assertEquals("restricted", parseBatteryMode("null", "com.facebook.aura"))
        assertEquals("restricted", parseBatteryMode("", "com.facebook.aura"))
        assertEquals("restricted", parseBatteryMode("com.termux", "com.facebook.aura"))
    }

    @Test fun batteryWarningShowsOnlyForRestrictedFollowModeOnHyperOS() {
        val restricted = DeviceState(
            FOLLOW, "com.facebook.aura", emptyList(), Popup.Allowed, true, null, null, Battery.Restricted
        )
        assertTrue(restricted.needsBatteryUnrestricted)
        assertFalse(restricted.copy(battery = Battery.Unrestricted).needsBatteryUnrestricted)
        assertFalse(restricted.copy(battery = Battery.Unknown).needsBatteryUnrestricted)
        assertFalse(restricted.copy(battery = Battery.BuiltIn).needsBatteryUnrestricted)
        assertFalse(restricted.copy(power = XIAOAI).needsBatteryUnrestricted)
        assertFalse(restricted.copy(hyperOS = false).needsBatteryUnrestricted)
    }
}
