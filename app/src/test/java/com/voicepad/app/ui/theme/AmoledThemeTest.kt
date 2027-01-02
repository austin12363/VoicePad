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
        assertEquals(Color(0xFF0C0C10), amoled.surfaceContainerLow)
        assertEquals(Color(0xFF141418), amoled.surfaceContainer)
        assertEquals(Color(0xFF1E1E24), amoled.surfaceContainerHigh)
        assertEquals(Color(0xFF292932), amoled.surfaceContainerHighest)

        // Accent hues stay preserved across AMOLED mode.
        assertEquals(VoicePadDarkColorScheme.primary, amoled.primary)
        assertEquals(VoicePadDarkColorScheme.primaryContainer, amoled.primaryContainer)
        assertEquals(VoicePadDarkColorScheme.onPrimaryContainer, amoled.onPrimaryContainer)
    }
}
