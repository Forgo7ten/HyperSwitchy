package com.lee.hyperswitchy

import org.junit.Assert.assertEquals
import org.junit.Test

class PopupModeTest {
    @Test fun previousDenialDoesNotOverrideCurrentGrant() {
        assertEquals("allow", parsePopupMode("MIUIOP(10021): allow; rejectTime=+36m52s921ms ago"))
    }

    @Test fun blockedAndDefaultModesAreDistinct() {
        assertEquals("ignore", parsePopupMode("MIUIOP(10021): ignore; rejectTime=+40m55s484ms ago"))
        assertEquals("default", parsePopupMode("No operations."))
    }

    @Test fun unsupportedOperationDoesNotSuggestAGrant() {
        assertEquals("", parsePopupMode("Unknown operation: 10021"))
    }
}
