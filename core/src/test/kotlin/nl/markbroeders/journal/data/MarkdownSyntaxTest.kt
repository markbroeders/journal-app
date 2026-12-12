package nl.markbroeders.journal.data

import nl.markbroeders.journal.data.MarkdownSyntax.Kind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MarkdownSyntaxTest {

    /** Each span as `KIND:text`, in order. */
    private fun show(text: String) = MarkdownSyntax.spans(text).map { "${it.kind}:${text.substring(it.start, it.end)}" }

    @Test
    fun `a short first line is the title, a sentence is not`() {
        assertEquals(listOf("TITLE:Ridge walk"), show("Ridge walk\nFinally."))
        assertEquals(emptyList(), show("Long day. Fixed the bug.\nMore."))
        // Only the first non-blank line can be the title.
        assertEquals(listOf("TITLE:Ridge walk"), show("\nRidge walk\nAnother short line"))
    }

    @Test
    fun `bold, emphasis, highlight and strike show their markers`() {
        assertEquals(
            listOf("MARKER:**", "STRONG:ridge walk", "MARKER:**", "MARKER:*", "EMPHASIS:so", "MARKER:*", "MARKER:==", "HIGHLIGHT:never", "MARKER:==", "MARKER:~~", "DONE:old", "MARKER:~~"),
            show("Did the **ridge walk**, *so* ==never== ~~old~~."),
        )
    }

    @Test
    fun `block syntax marks the line`() {
        assertEquals(listOf("MARKER:## ", "HEADING:Packing"), show("Text.\n## Packing"))
        assertEquals(2, MarkdownSyntax.spans("Text.\n## Packing").single { it.kind == Kind.HEADING }.level)
        assertEquals(listOf("MARKER:> ", "QUOTE:The best views."), show("Text.\n> The best views."))
        assertEquals(listOf("MARKER:- [x] ", "DONE:Thermos", "MARKER:- [ ] "), show("Text.\n- [x] Thermos\n- [ ] Gloves"))
        assertEquals(listOf("MARKER:1. "), show("Text.\n1. Middlemarch"))
    }

    @Test
    fun `links, embeds and tags`() {
        assertEquals(
            listOf("MARKER:![[", "LINK:ridge.jpg", "MARKER:]]", "MARKER:[[", "LINK:2026-12-03", "MARKER:]]", "TAG:#hiking"),
            show("Text.\n![[ridge.jpg]] see [[2026-12-03]] #hiking"),
        )
        assertEquals(listOf("MARKER:[", "LINK:site", "MARKER:](https://a.b/c)"), show("Text.\nA [site](https://a.b/c)."))
        // Not tags: a number, a heading, an anchor inside a link.
        assertEquals(emptyList(), show("Text.\nRoom #12 and a#b"))
    }

    @Test
    fun `code and comments are left alone`() {
        assertEquals(listOf("MARKER:`", "CODE:**not bold**", "MARKER:`", "MARKER:%%hidden **x**%%"), show("Text.\n`**not bold**` %%hidden **x**%%"))
        assertEquals(listOf("MARKER:```", "CODE:# not a heading", "MARKER:```"), show("Text.\n```\n# not a heading\n```"))
    }

    @Test
    fun `spans stay inside the text and never change it`() {
        val text = "Ridge walk\n**open bold and *nested* ==mark==\n- [x] done ~~x~~\n"
        for (span in MarkdownSyntax.spans(text)) {
            assertTrue(span.start in 0..text.length && span.end in span.start..text.length, span.toString())
        }
    }
}
