package com.khaledhassan.joseph.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

/**
 * A release's notes are markdown, and the sheet shows them formatted: the
 * # headings, **bold**, `code`, - bullets and --- rules a GitHub release body
 * uses, with no markdown mark left on the screen. Anything else is shown as
 * written. Not a full markdown reader, only what the notes use.
 */
internal object ReleaseNotesText {

    /** The notes as plain text, every mark taken out. What a test reads. */
    fun plain(notes: String): String = render(notes).text

    fun render(notes: String): AnnotatedString = buildAnnotatedString {
        var blank = true
        for (raw in notes.replace("\r\n", "\n").lines()) {
            val line = raw.trimEnd()
            if (line.isBlank()) {
                if (!blank) append('\n')
                blank = true
                continue
            }
            if (line.trim().matches(RULE)) continue
            blank = false
            val heading = HEADING.matchEntire(line.trim())
            if (heading != null) {
                val size = when (heading.groupValues[1].length) { 1 -> 20.sp; 2 -> 17.sp; else -> 15.sp }
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = size)) {
                    inline(heading.groupValues[2])
                }
                append('\n')
                continue
            }
            val bullet = BULLET.matchEntire(line)
            if (bullet != null) {
                append("\u2022 ")
                inline(bullet.groupValues[1])
            } else {
                inline(line.trim())
            }
            append('\n')
        }
    }.let { text ->
        // No trailing newlines.
        var end = text.length
        while (end > 0 && text.text[end - 1] == '\n') end--
        text.subSequence(0, end)
    }

    private fun AnnotatedString.Builder.inline(s: String) {
        var i = 0
        while (i < s.length) {
            if (s.startsWith("**", i)) {
                val close = s.indexOf("**", i + 2)
                if (close > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { inline(s.substring(i + 2, close)) }
                    i = close + 2
                    continue
                }
            }
            if (s[i] == '`') {
                val close = s.indexOf('`', i + 1)
                if (close > i + 1) {
                    withStyle(SpanStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)) {
                        append(s.substring(i + 1, close))
                    }
                    i = close + 1
                    continue
                }
            }
            append(s[i])
            i++
        }
    }

    private val HEADING = Regex("""(#{1,6})\s+(.*?)\s*#*""")
    private val BULLET = Regex("""\s*[-*+]\s+(.*)""")
    private val RULE = Regex("""([-*_]\s*){3,}""")
}
