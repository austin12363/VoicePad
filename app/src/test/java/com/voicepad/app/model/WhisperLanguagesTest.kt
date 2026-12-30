package com.voicepad.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhisperLanguagesTest {

    @Test
    fun catalogHasExact99UniqueWhisperLanguageCodes() {
        val languages = WhisperLanguages.ALL_LANGUAGES
        assertEquals(99, languages.size)
        val codes = languages.map { it.code }
        assertTrue(codes.all { it.isNotBlank() })
        assertEquals(99, codes.toSet().size)
        assertTrue(codes.contains("tl"))
        assertTrue(codes.contains("en"))
        assertTrue(codes.contains("jw"))
        assertTrue(codes.contains("su"))
    }

    @Test
    fun pinnedLanguagesMatchExactOrder() {
        val pinned = WhisperLanguages.PINNED_LANGUAGES
        assertEquals(3, pinned.size)
        assertEquals(WhisperLanguages.AUTO_DETECT, pinned[0])
        assertEquals("tl", pinned[1].code)
        assertEquals("en", pinned[2].code)
    }

    @Test
    fun byCodeIsCaseInsensitiveAndHandlesAutoDetect() {
        assertEquals(WhisperLanguages.AUTO_DETECT, WhisperLanguages.byCode(""))
        assertEquals(WhisperLanguages.AUTO_DETECT, WhisperLanguages.byCode("   "))
        assertEquals("tl", WhisperLanguages.byCode("TL")?.code)
        assertEquals("Tagalog / Taglish", WhisperLanguages.byCode("tl")?.displayName)
        assertNotNull(WhisperLanguages.byCode("EN"))
        assertNull(WhisperLanguages.byCode("xx-invalid"))
    }

    @Test
    fun searchMatchesCodeDisplayNameAndNativeName() {
        assertEquals(WhisperLanguages.ALL_LANGUAGES, WhisperLanguages.search(""))
        assertEquals(WhisperLanguages.ALL_LANGUAGES, WhisperLanguages.search("   "))

        val byCode = WhisperLanguages.search("tl")
        assertTrue(byCode.any { it.code == "tl" })

        val byDisplayName = WhisperLanguages.search("taglish")
        assertEquals(listOf("tl"), byDisplayName.map { it.code })

        val byNativeName = WhisperLanguages.search("日本語")
        assertEquals(listOf("ja"), byNativeName.map { it.code })

        val byCaseInsensitive = WhisperLanguages.search("SPANISH")
        assertEquals(listOf("es"), byCaseInsensitive.map { it.code })
    }

    @Test
    fun displayNameAndBadgeHelpersFormatCorrectly() {
        assertEquals("Auto-Detect", WhisperLanguages.displayNameFor(""))
        assertEquals("Tagalog / Taglish", WhisperLanguages.displayNameFor("tl"))
        assertEquals("English", WhisperLanguages.displayNameFor("EN"))
        assertEquals("ZZ", WhisperLanguages.displayNameFor("zz"))

        assertEquals("AUTO", WhisperLanguages.badgeFor(""))
        assertEquals("AUTO", WhisperLanguages.badgeFor("  "))
        assertEquals("TL", WhisperLanguages.badgeFor("tl"))
        assertEquals("EN", WhisperLanguages.badgeFor("en"))
    }
}
