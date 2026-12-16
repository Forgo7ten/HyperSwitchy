package com.lee.hyperswitchy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class XiaoAiShortcutTest {
    private val followXiaoAi = DeviceState(
        FOLLOW, XIAOAI_PACKAGE, emptyList(), Popup.BuiltIn, true, null, null
    )

    @Test fun warnOnlyWhenDirectLaunchBypassesAnotherAssistant() {
        val direct = followXiaoAi.copy(power = XIAOAI)
        assertTrue(direct.copy(holder = "com.facebook.aura").bypassesDefault)
        assertFalse(direct.bypassesDefault)
        assertFalse(direct.copy(holder = "").bypassesDefault)
        assertFalse(followXiaoAi.copy(holder = "com.facebook.aura").bypassesDefault)
    }

    @Test fun offerDirectLaunchOnlyWhenFollowingXiaoAi() {
        assertTrue(followXiaoAi.needsXiaoAiShortcut)
        assertFalse(followXiaoAi.copy(power = XIAOAI).needsXiaoAiShortcut)
        assertFalse(followXiaoAi.copy(power = MENU).needsXiaoAiShortcut)
        assertFalse(followXiaoAi.copy(holder = "com.facebook.aura").needsXiaoAiShortcut)
        assertFalse(followXiaoAi.copy(hyperOS = false).needsXiaoAiShortcut)
    }
}
