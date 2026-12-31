package com.voicepad.app.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class AmoledThemeTest {

    @Test
    fun toAmoledDarkSetsPureBlackSurfacesAndPreservesAccents() {
        val amoled = VoicePadDarkColorScheme.toAmoledDark()

        assertEquals(Color.Black, amoled.background)
        assertEquals(Color.Black, amoled.surface)
        assertEquals(Color.Black, amoled.surfaceDim)
        assertEquals(Color.Black, amoled.surfaceContainerLowest)
        assertEquals(Color(0xFF0A0A0A), amoled.surfaceContainerLow)
        assertEquals(Color(0xFF121212), amoled.surfaceContainer)
        assertEquals(Color(0xFF1B1B1B), amoled.surfaceContainerHigh)
        assertEquals(Color(0xFF242424), amoled.surfaceContainerHighest)

        // Accent hues stay preserved across AMOLED mode.
        assertEquals(VoicePadDarkColorScheme.primary, amoled.primary)
        assertEquals(VoicePadDarkColorScheme.primaryContainer, amoled.primaryContainer)
        assertEquals(VoicePadDarkColorScheme.onPrimaryContainer, amoled.onPrimaryContainer)
    }
}
