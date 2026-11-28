package com.khaledhassan.joseph.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The version convention Check Updates compares by (Release.kt). */
class VersionsTest {

    @Test fun codeFollowsGradlePropertiesConvention() {
        assertEquals(10801, Versions.codeOf("1.8.1"))
        assertEquals(10801, Versions.codeOf("v1.8.1"))
        assertEquals(11000, Versions.codeOf("1.10.0"))
        assertEquals(20000, Versions.codeOf("2"))
    }

    @Test fun aTenthMinorIsNewerThanANinth() {
        assertTrue(Versions.isNewer(Versions.codeOf("1.10.0")!!, Versions.codeOf("1.9.0")!!))
    }

    @Test fun theSameVersionIsNotNewer() {
        assertFalse(Versions.isNewer(10801, 10801))
        assertFalse(Versions.isNewer(10800, 10801))
    }

    @Test fun wordsAndOversizedPartsAreNotVersions() {
        assertNull(Versions.codeOf("latest"))
        assertNull(Versions.codeOf("1.100.0"))
        assertNull(Versions.codeOf(""))
    }

    @Test fun summaryTakesMarkdownOffAndCutsLongNotes() {
        val release = Release("1.9.0", 10900, "t", "# What's new\n- **Faster** search\n- `Fix` crash", 0L, "p", null, 0L)
        assertEquals("What's new Faster search Fix crash", release.summary())
        val long = release.copy(notes = "word ".repeat(100))
        assertTrue(long.summary(40).endsWith("…"))
    }
}
