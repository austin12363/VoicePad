package com.voicepad.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SemverComparatorTest {

    @Test
    fun parsesStableAndPreReleaseTags() {
        assertEquals(SemverComparator.ParsedVersion(1, 3, 0, null), SemverComparator.parse("v1.3.0"))
        assertEquals(SemverComparator.ParsedVersion(1, 3, 0, null), SemverComparator.parse("1.3.0"))
        assertEquals(
            SemverComparator.ParsedVersion(2, 0, 1, "beta.2"),
            SemverComparator.parse("V2.0.1-beta.2+build9"),
        )
        assertNull(SemverComparator.parse(""))
        assertNull(SemverComparator.parse("not-a-version"))
    }

    @Test
    fun comparesVersionOrderingCorrectly() {
        assertTrue(SemverComparator.isNewerVersion("v1.3.0", "1.2.0"))
        assertTrue(SemverComparator.isNewerVersion("2.0.0", "1.9.9"))
        assertTrue(SemverComparator.isNewerVersion("1.3.0", "1.3.0-beta.1"))
        assertTrue(SemverComparator.isNewerVersion("1.3.0-beta.2", "1.3.0-beta.1"))

        assertFalse(SemverComparator.isNewerVersion("v1.2.0", "1.2.0"))
        assertFalse(SemverComparator.isNewerVersion("1.1.9", "1.2.0"))
        assertFalse(SemverComparator.isNewerVersion("1.3.0-rc.1", "1.3.0"))
        assertFalse(SemverComparator.isNewerVersion("invalid", "1.2.0"))
    }
}
