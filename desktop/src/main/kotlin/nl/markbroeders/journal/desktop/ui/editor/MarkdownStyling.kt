package nl.markbroeders.journal.desktop.ui.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import nl.markbroeders.journal.data.MarkdownSyntax
import nl.markbroeders.journal.data.MarkdownSyntax.Kind
import nl.markbroeders.journal.desktop.ui.theme.LocalJournalColors

/**
 * Styles the editor's Markdown as it's typed, like Obsidian's live editing without hiding
 * anything: markers dimmed, bold in bold, the title and headings larger. Only the look changes;
 * the text (and so the cursor) is exactly what's in the file.
 */
class MarkdownStyling(private val colors: Colors) : VisualTransformation {

    data class Colors(val marker: Color, val link: Color, val muted: Color, val highlight: Color, val code: Color)

    override fun filter(text: AnnotatedString): TransformedText {
        val source = text.text
        val styled = AnnotatedString.Builder(text)
        for (span in MarkdownSyntax.spans(source)) {
            style(span)?.let { styled.addStyle(it, span.start, span.end) }
        }
        return TransformedText(styled.toAnnotatedString(), OffsetMapping.Identity)
    }

    private fun style(span: MarkdownSyntax.Span): SpanStyle? = when (span.kind) {
        Kind.MARKER -> SpanStyle(color = colors.marker, fontWeight = FontWeight.Normal, fontStyle = FontStyle.Normal)
        // Sizes stay within the field's 27sp line height: a paragraph style per line would add
        // an empty line after it in a text field.
        Kind.TITLE -> SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Kind.HEADING -> SpanStyle(
            fontSize = when (span.level) {
                1 -> 22.sp
                2 -> 20.sp
                else -> 18.sp
            },
            fontWeight = FontWeight.SemiBold,
        )
        Kind.STRONG -> SpanStyle(fontWeight = FontWeight.Bold)
        Kind.EMPHASIS -> SpanStyle(fontStyle = FontStyle.Italic)
        Kind.HIGHLIGHT -> SpanStyle(background = colors.highlight)
        Kind.DONE -> SpanStyle(color = colors.muted, textDecoration = TextDecoration.LineThrough)
        Kind.QUOTE -> SpanStyle(color = colors.muted, fontStyle = FontStyle.Italic)
        Kind.LINK, Kind.TAG -> SpanStyle(color = colors.link)
        Kind.CODE -> SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp, background = colors.code)
    }
}

/** The styling in the current theme's colours. */
@Composable
fun rememberMarkdownStyling(): MarkdownStyling {
    val journal = LocalJournalColors.current
    val scheme = MaterialTheme.colorScheme
    val dark = journal.ground.luminanceBelow(0.1f)
    val colors = MarkdownStyling.Colors(
        marker = journal.faint,
        link = scheme.primary,
        muted = journal.body,
        highlight = if (dark) Color(0xFF4A3F14) else Color(0xFFFDF0B8),
        code = journal.chip,
    )
    return remember(colors) { MarkdownStyling(colors) }
}

private fun Color.luminanceBelow(limit: Float) = (0.2126f * red + 0.7152f * green + 0.0722f * blue) < limit
