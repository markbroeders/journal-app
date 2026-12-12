package nl.markbroeders.journal.data

/**
 * Where an entry's Markdown source has syntax, for an editor that styles the text as it's typed
 * (markers dimmed, bold in bold, headings larger) without changing a character of it.
 */
object MarkdownSyntax {

    enum class Kind {
        /** Syntax characters: `**`, `##`, `> `, `- [ ]`, `[[`, `]]`, `%%comments%%`. */
        MARKER,
        /** The first line, when it reads as the entry's title (as [TimelineEntry.hasTitle]). */
        TITLE,
        HEADING,
        STRONG,
        EMPHASIS,
        HIGHLIGHT,
        /** Struck through, or a done task's text. */
        DONE,
        QUOTE,
        /** A link's text, a wikilink or an embed's target. */
        LINK,
        TAG,
        CODE,
    }

    /** [start] inclusive, [end] exclusive; [level] is the heading level for [Kind.HEADING]. */
    data class Span(val start: Int, val end: Int, val kind: Kind, val level: Int = 0)

    private val FENCE = Regex("""^\s*(`{3,}|~{3,})""")
    private val HEADING = Regex("""^(#{1,6})(\s+)""")
    private val QUOTE = Regex("""^\s*(>\s?)+""")
    private val TASK = Regex("""^\s*[-*+]\s+\[([ xX])]\s+""")
    private val LIST = Regex("""^\s*([-*+]|\d+[.)])\s+""")

    private val COMMENT = Regex("""%%.*?%%""")
    private val CODE = Regex("""(`+)([^`]+?)\1""")
    private val WIKI = Regex("""(!?\[\[)([^\]]*)(]])""")
    private val MD_LINK = Regex("""(!?\[)([^\]]*)(]\([^)]*\))""")
    private val STRONG = Regex("""(\*\*|__)(?=\S)(.+?)(?<=\S)\1""")
    private val HIGHLIGHT = Regex("""(==)(?=\S)(.+?)(?<=\S)\1""")
    private val STRIKE = Regex("""(~~)(?=\S)(.+?)(?<=\S)\1""")
    private val EMPHASIS = Regex("""(?<![\w*])([*_])(?=\S)(.+?)(?<=\S)\1(?![\w*])""")
    private val TAG = Regex("""(?<![\w#&])#[\p{L}\p{N}_/-]*\p{L}[\p{L}\p{N}_/-]*""")

    fun spans(text: String): List<Span> {
        val spans = mutableListOf<Span>()
        var offset = 0
        var inFence = false
        var titleChecked = false
        for (line in text.split('\n')) {
            val start = offset
            offset += line.length + 1
            if (FENCE.containsMatchIn(line)) {
                spans += Span(start, start + line.length, Kind.MARKER)
                inFence = !inFence
                titleChecked = true
                continue
            }
            if (inFence) {
                if (line.isNotEmpty()) spans += Span(start, start + line.length, Kind.CODE)
                continue
            }
            if (line.isBlank()) continue
            var rest = 0
            HEADING.find(line)?.let { m ->
                spans += Span(start, start + m.range.last + 1, Kind.MARKER)
                spans += Span(start + m.range.last + 1, start + line.length, Kind.HEADING, level = m.groupValues[1].length)
                rest = m.range.last + 1
            } ?: QUOTE.find(line)?.let { m ->
                spans += Span(start, start + m.range.last + 1, Kind.MARKER)
                spans += Span(start + m.range.last + 1, start + line.length, Kind.QUOTE)
                rest = m.range.last + 1
            } ?: TASK.find(line)?.let { m ->
                spans += Span(start, start + m.range.last + 1, Kind.MARKER)
                if (m.groupValues[1] != " ") spans += Span(start + m.range.last + 1, start + line.length, Kind.DONE)
                rest = m.range.last + 1
            } ?: LIST.find(line)?.let { m ->
                spans += Span(start, start + m.range.last + 1, Kind.MARKER)
                rest = m.range.last + 1
            }
            if (!titleChecked) {
                titleChecked = true
                val plain = PlainText.from(line).trim()
                if (rest == 0 && plain.isNotEmpty() && plain.length <= Timeline.TITLE_MAX_CHARS && plain.last() !in Timeline.SENTENCE_END) {
                    spans += Span(start, start + line.length, Kind.TITLE)
                }
            }
            inline(line, start, rest, spans)
        }
        return spans.filter { it.end > it.start }.sortedBy { it.start }
    }

    /** Inline syntax in [line] from [from]; a match that overlaps an earlier one is skipped. */
    private fun inline(line: String, lineStart: Int, from: Int, spans: MutableList<Span>) {
        val taken = BooleanArray(line.length)
        fun free(range: IntRange) = range.none { taken[it] }
        fun take(range: IntRange) = range.forEach { taken[it] = true }
        for (i in 0 until from) taken[i] = true

        // Delimited syntax: groups 1 and 3 (or the repeated group 1) are markers, group 2 the content.
        fun delimited(regex: Regex, kind: Kind?) {
            for (m in regex.findAll(line)) {
                if (!free(m.range)) continue
                take(m.range)
                val open = m.groups[1]!!.range
                val content = m.groups[2]!!.range
                spans += Span(lineStart + open.first, lineStart + open.last + 1, Kind.MARKER)
                if (kind != null) spans += Span(lineStart + content.first, lineStart + content.last + 1, kind)
                spans += Span(lineStart + content.last + 1, lineStart + m.range.last + 1, Kind.MARKER)
            }
        }

        for (m in COMMENT.findAll(line)) {
            if (free(m.range)) {
                take(m.range)
                spans += Span(lineStart + m.range.first, lineStart + m.range.last + 1, Kind.MARKER)
            }
        }
        delimited(CODE, Kind.CODE)
        delimited(WIKI, Kind.LINK)
        delimited(MD_LINK, Kind.LINK)
        // Emphasis may sit inside strong or a highlight (and the other way round): those don't take.
        for ((regex, kind) in listOf(STRONG to Kind.STRONG, HIGHLIGHT to Kind.HIGHLIGHT, STRIKE to Kind.DONE, EMPHASIS to Kind.EMPHASIS)) {
            for (m in regex.findAll(line)) {
                if (!free(m.range)) continue
                val marker = m.groups[1]!!.range
                val content = m.groups[2]!!.range
                take(marker)
                take(m.range.last - marker.count() + 1..m.range.last)
                spans += Span(lineStart + marker.first, lineStart + marker.last + 1, Kind.MARKER)
                spans += Span(lineStart + content.first, lineStart + content.last + 1, kind)
                spans += Span(lineStart + content.last + 1, lineStart + m.range.last + 1, Kind.MARKER)
            }
        }
        for (m in TAG.findAll(line)) {
            if (free(m.range)) spans += Span(lineStart + m.range.first, lineStart + m.range.last + 1, Kind.TAG)
        }
    }
}
