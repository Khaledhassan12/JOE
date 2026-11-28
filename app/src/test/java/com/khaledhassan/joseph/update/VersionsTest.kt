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

    @Test fun noticeTextIsTheNewPartInTheAppsLanguage() {
        val notes = "# Joseph 1.2\n\n## English\n\n**What is new**\n- \uD83C\uDF99 New look\n- Check Updates\n\n**Good to know**\n- Needs Android 12\n\n## \u0627\u0644\u0639\u0631\u0628\u064a\u0629\n\n**\u0627\u0644\u062c\u062f\u064a\u062f**\n- \u0634\u0643\u0644 \u062c\u062f\u064a\u062f\n\n**\u0645\u0647\u0645**\n- \u0623\u0646\u062f\u0631\u0648\u064a\u062f 12\n\n---\n\nThanks"
        val release = Release("1.2.0", 10200, "t", notes, 0L, "p", null, 0L)
        assertEquals("\uD83C\uDF99 New look Check Updates", release.noticeText(arabic = false))
        assertEquals("\u0634\u0643\u0644 \u062c\u062f\u064a\u062f", release.noticeText(arabic = true))
    }
}
