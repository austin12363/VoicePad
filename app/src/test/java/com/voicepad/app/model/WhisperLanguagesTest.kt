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
        assertEquals(4, pinned.size)
        assertEquals(WhisperLanguages.AUTO_DETECT, pinned[0])
        assertEquals(WhisperLanguages.TAGLISH, pinned[1])
        assertEquals("tl", pinned[2].code)
        assertEquals("en", pinned[3].code)
    }

    @Test
    fun byCodeIsCaseInsensitiveAndHandlesAutoDetect() {
        assertEquals(WhisperLanguages.AUTO_DETECT, WhisperLanguages.byCode(""))
        assertEquals(WhisperLanguages.AUTO_DETECT, WhisperLanguages.byCode("   "))
        assertEquals(WhisperLanguages.TAGLISH, WhisperLanguages.byCode("TL, EN"))
        assertEquals("tl", WhisperLanguages.byCode("TL")?.code)
        assertEquals("Tagalog / Taglish", WhisperLanguages.byCode("tl")?.displayName)
        assertNotNull(WhisperLanguages.byCode("EN"))
        assertEquals("es,en", WhisperLanguages.byCode("es,en")?.code)
        assertNull(WhisperLanguages.byCode("xx-invalid"))
    }

    @Test
    fun parseLanguageSpecHandlesAutoFixedAndCodeSwitch() {
        assertEquals(WhisperLanguages.LanguageSpec.Auto, WhisperLanguages.parseLanguageSpec(""))
        assertEquals(WhisperLanguages.LanguageSpec.Auto, WhisperLanguages.parseLanguageSpec("   "))
        assertEquals(WhisperLanguages.LanguageSpec.Auto, WhisperLanguages.parseLanguageSpec("xx,yy"))
        assertEquals(WhisperLanguages.LanguageSpec.Fixed("tl"), WhisperLanguages.parseLanguageSpec("TL"))
        assertEquals(WhisperLanguages.LanguageSpec.Fixed("en"), WhisperLanguages.parseLanguageSpec("en,invalid,en"))
        assertEquals(
            WhisperLanguages.LanguageSpec.CodeSwitch(listOf("tl", "en")),
            WhisperLanguages.parseLanguageSpec("tl, en, TL"),
        )
        assertEquals(
            WhisperLanguages.LanguageSpec.CodeSwitch(listOf("es", "en")),
            WhisperLanguages.parseLanguageSpec("es,en"),
        )
    }

    @Test
    fun searchMatchesCodeDisplayNameAndNativeName() {
        assertEquals(WhisperLanguages.ALL_LANGUAGES, WhisperLanguages.search(""))
        assertEquals(WhisperLanguages.ALL_LANGUAGES, WhisperLanguages.search("   "))

        val byCode = WhisperLanguages.search("tl")
        assertTrue(byCode.any { it.code == "tl" })
        assertTrue(byCode.any { it.code == "tl,en" })

        val byDisplayName = WhisperLanguages.search("taglish")
        assertEquals(listOf("tl,en", "tl"), byDisplayName.map { it.code })

        val byNativeName = WhisperLanguages.search("日本語")
        assertEquals(listOf("ja"), byNativeName.map { it.code })

        val byCaseInsensitive = WhisperLanguages.search("SPANISH")
        assertEquals(listOf("es"), byCaseInsensitive.map { it.code })
    }

    @Test
    fun displayNameAndBadgeHelpersFormatCorrectly() {
        assertEquals("Auto-Detect", WhisperLanguages.displayNameFor(""))
        assertEquals("Taglish (TL + EN)", WhisperLanguages.displayNameFor("tl,en"))
        assertEquals("Tagalog / Taglish", WhisperLanguages.displayNameFor("tl"))
        assertEquals("English", WhisperLanguages.displayNameFor("EN"))
        assertEquals("Spanish + English", WhisperLanguages.displayNameFor("es,en"))
        assertEquals("ZZ", WhisperLanguages.displayNameFor("zz"))

        assertEquals("AUTO", WhisperLanguages.badgeFor(""))
        assertEquals("AUTO", WhisperLanguages.badgeFor("  "))
        assertEquals("TL/EN", WhisperLanguages.badgeFor("tl,en"))
        assertEquals("ES/EN", WhisperLanguages.badgeFor("es, en"))
        assertEquals("TL", WhisperLanguages.badgeFor("tl"))
        assertEquals("EN", WhisperLanguages.badgeFor("en"))
    }
}
