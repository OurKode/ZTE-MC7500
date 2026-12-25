package com.example.odumonitor.data.update

/**
 * Lightweight Markdown-to-structured-segments parser for GitHub Release bodies,
 * so the in-app OTA card renders clean headings, bullets, bold emphasis, and
 * inline code instead of raw `###`, `**`, or backticks.
 */
object ReleaseNotesFormatter {

    data class Segment(
        val text: String,
        val bold: Boolean = false,
        val code: Boolean = false
    )

    data class ReleaseNotesBlock(
        val isHeading: Boolean,
        val segments: List<Segment>
    )

    private val HEADING_REGEX = Regex("""^#{1,6}\s+(.+)$""")
    private val BULLET_REGEX = Regex("""^[-*+]\s+(.+)$""")
    private val LINK_REGEX = Regex("""\[([^\]]+)]\(([^)]+)\)""")
    private val INLINE_TOKEN_REGEX = Regex("""\*\*(.+?)\*\*|__(.+?)__|`([^`]+)`""")

    fun parse(markdown: String): List<ReleaseNotesBlock> {
        val normalized = markdown
            .replace("\r\n", "\n")
            .replace("\r", "\n")
        val blocks = mutableListOf<ReleaseNotesBlock>()
        var lastWasBlank = false

        for (rawLine in normalized.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                if (blocks.isNotEmpty() && !lastWasBlank) {
                    lastWasBlank = true
                }
                continue
            }
            lastWasBlank = false

            val headingMatch = HEADING_REGEX.matchEntire(line)
            if (headingMatch != null) {
                val title = stripLinks(headingMatch.groupValues[1].trim())
                blocks.add(
                    ReleaseNotesBlock(
                        isHeading = true,
                        segments = listOf(Segment(title, bold = true))
                    )
                )
                continue
            }

            val bulletMatch = BULLET_REGEX.matchEntire(line)
            if (bulletMatch != null) {
                val body = stripLinks(bulletMatch.groupValues[1].trim())
                val segs = mutableListOf(Segment("\u2022 "))
                segs.addAll(parseInline(body))
                blocks.add(ReleaseNotesBlock(isHeading = false, segments = segs))
                continue
            }

            val body = stripLinks(line)
            blocks.add(ReleaseNotesBlock(isHeading = false, segments = parseInline(body)))
        }

        return blocks
    }

    fun toPlainText(markdown: String): String =
        parse(markdown).joinToString("\n") { block ->
            block.segments.joinToString("") { it.text }
        }

    private fun stripLinks(text: String): String =
        LINK_REGEX.replace(text) { it.groupValues[1] }

    private fun parseInline(text: String): List<Segment> {
        val result = mutableListOf<Segment>()
        var cursor = 0

        for (match in INLINE_TOKEN_REGEX.findAll(text)) {
            if (match.range.first > cursor) {
                result.add(Segment(text.substring(cursor, match.range.first)))
            }
            when {
                match.groupValues[1].isNotEmpty() ->
                    result.add(Segment(match.groupValues[1], bold = true))
                match.groupValues[2].isNotEmpty() ->
                    result.add(Segment(match.groupValues[2], bold = true))
                match.groupValues[3].isNotEmpty() ->
                    result.add(Segment(match.groupValues[3], code = true))
            }
            cursor = match.range.last + 1
        }

        if (cursor < text.length) {
            result.add(Segment(text.substring(cursor)))
        }
        return if (result.isEmpty()) listOf(Segment(text)) else result
    }
}
