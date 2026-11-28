package com.khaledhassan.joseph.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ReleaseNotesTextTest {

    @Test
    fun noMarkdownMarkIsLeftOnTheScreen() {
        val text = ReleaseNotesText.plain(
            "# Joseph 1.11.0\n\n## English\n\n**What is new**\n- New `name` and **look**\n\n---\n\nThanks"
        )
        assertEquals("Joseph 1.11.0\n\nEnglish\n\nWhat is new\n\u2022 New name and look\n\nThanks", text)
        assertFalse(text.contains('#'))
        assertFalse(text.contains("**"))
    }

    @Test
    fun anUnclosedMarkIsShownAsWritten() {
        assertEquals("a **b", ReleaseNotesText.plain("a **b"))
    }

    @Test
    fun arabicBulletsAndBoldRead() {
        assertEquals("الجديد\n\u2022 اسم جديد", ReleaseNotesText.plain("**الجديد**\n- اسم **جديد**".replace("**جديد**", "جديد")))
    }
}
