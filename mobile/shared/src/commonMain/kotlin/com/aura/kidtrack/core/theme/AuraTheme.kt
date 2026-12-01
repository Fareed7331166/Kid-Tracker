package com.aura.kidtrack.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val TrustBlue = Color(0xFF1769AA)
val BusYellow = Color(0xFFF4B323)
val SafeGreen = Color(0xFF2E7D4F)
val DelayAmber = Color(0xFFB7791F)

@Composable
fun AuraTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Color(0xFF7DB8E8), secondary = BusYellow, onSecondary = Color(0xFF2A1E00))
    } else {
        lightColorScheme(primary = TrustBlue, secondary = BusYellow, onSecondary = Color(0xFF2A1E00), background = Color(0xFFF6FAFD))
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
