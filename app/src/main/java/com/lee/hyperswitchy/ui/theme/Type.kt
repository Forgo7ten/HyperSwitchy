package com.lee.hyperswitchy.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Typography = Typography().run {
    copy(
        headlineLarge = headlineLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.6).sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.Medium),
        bodyMedium = bodyMedium.copy(letterSpacing = 0.sp)
    )
}
