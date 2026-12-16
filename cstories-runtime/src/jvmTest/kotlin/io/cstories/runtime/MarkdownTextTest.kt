package io.cstories.runtime

import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import kotlin.test.Test
import kotlin.test.assertEquals

class MarkdownTextTest {

    @Test
    fun `parses a plain paragraph`() {
        val blocks = parseMarkdownBlocks("A simple description.")

        assertEquals(listOf(MarkdownBlock.Paragraph("A simple description.")), blocks)
    }

    @Test
    fun `parses an ATX heading distinct from a bold heading`() {
        val blocks = parseMarkdownBlocks("## Example")

        assertEquals(listOf(MarkdownBlock.Heading("Example", level = 2)), blocks)
    }

    @Test
    fun `keeps the ATX heading level and defaults bold headings below h3`() {
        val blocks = parseMarkdownBlocks("# Title\n\n## Section\n\n**Parameters**")

        assertEquals(
            listOf(
                MarkdownBlock.Heading("Title", level = 1),
                MarkdownBlock.Heading("Section", level = 2),
                MarkdownBlock.Heading("Parameters", level = BOLD_HEADING_LEVEL),
            ),
            blocks,
        )
    }

    @Test
    fun `parses an anchored heading`() {
        val blocks = parseMarkdownBlocks("### {#TabItem} TabItem")

        assertEquals(listOf(MarkdownBlock.Heading("TabItem", anchor = "TabItem", level = 3)), blocks)
    }

    @Test
    fun `parses a fenced kotlin code block preserving line breaks`() {
        val markdown = """
            ## Example

            ```kotlin
            PrimaryButton(
                text = "Ok",
            )
            ```
        """.trimIndent()

        val blocks = parseMarkdownBlocks(markdown)

        assertEquals(
            listOf(
                MarkdownBlock.Heading("Example", level = 2),
                MarkdownBlock.CodeBlock(
                    language = "kotlin",
                    code = "PrimaryButton(\n    text = \"Ok\",\n)",
                ),
            ),
            blocks,
        )
    }

    @Test
    fun `an unterminated fence is still emitted as a code block`() {
        val markdown = """
            ```kotlin
            val x = 1
        """.trimIndent()

        val blocks = parseMarkdownBlocks(markdown)

        assertEquals(listOf(MarkdownBlock.CodeBlock("kotlin", "val x = 1")), blocks)
    }

    @Test
    fun `code fence content is not treated as a table or a list`() {
        val markdown = """
            ```kotlin
            | a | b |
            - not a list
            ```
        """.trimIndent()

        val blocks = parseMarkdownBlocks(markdown)

        assertEquals(
            listOf(MarkdownBlock.CodeBlock("kotlin", "| a | b |\n- not a list")),
            blocks,
        )
    }

    @Test
    fun `parameters table is still parsed as a table`() {
        val markdown = """
            **Parameters**

            | Name | Type |
            | --- | --- |
            | `label` | `String` |
        """.trimIndent()

        val blocks = parseMarkdownBlocks(markdown)

        assertEquals(
            listOf(
                MarkdownBlock.Heading("Parameters"),
                MarkdownBlock.Table(listOf("Name", "Type"), listOf(listOf("`label`", "`String`"))),
            ),
            blocks,
        )
    }

    @Test
    fun `groups the see also heading with its list items`() {
        val blocks = listOf(
            MarkdownBlock.Paragraph("Intro."),
            MarkdownBlock.Heading(SEE_ALSO_MARKER),
            MarkdownBlock.ListItem(0, "[Other](#Other)"),
            MarkdownBlock.ListItem(0, "`Unresolved`"),
            MarkdownBlock.Paragraph("Outro."),
        )

        assertEquals(
            listOf(
                MarkdownNode.Plain(MarkdownBlock.Paragraph("Intro.")),
                MarkdownNode.SeeAlso(
                    listOf(MarkdownBlock.ListItem(0, "[Other](#Other)"), MarkdownBlock.ListItem(0, "`Unresolved`")),
                ),
                MarkdownNode.Plain(MarkdownBlock.Paragraph("Outro.")),
            ),
            groupMarkdownBlocks(blocks),
        )
    }

    @Test
    fun `splits related declarations into one card per anchored heading`() {
        val markdown = """
            Main.

            ## $RELATED_MARKER

            ### {#TabItem} TabItem

            Tab doc.

            **Parameters**

            ### {#TabRow} TabRow

            Row doc.
        """.trimIndent()

        assertEquals(
            listOf(
                MarkdownNode.Plain(MarkdownBlock.Paragraph("Main.")),
                MarkdownNode.RelatedTitle,
                MarkdownNode.RelatedCard(
                    title = "TabItem",
                    anchor = "TabItem",
                    children = listOf(
                        MarkdownNode.Plain(MarkdownBlock.Paragraph("Tab doc.")),
                        MarkdownNode.Plain(MarkdownBlock.Heading("Parameters")),
                    ),
                ),
                MarkdownNode.RelatedCard(
                    title = "TabRow",
                    anchor = "TabRow",
                    children = listOf(MarkdownNode.Plain(MarkdownBlock.Paragraph("Row doc."))),
                ),
            ),
            groupMarkdownBlocks(parseMarkdownBlocks(markdown)),
        )
    }

    @Test
    fun `parses star and plus bullets while keeping bold lines as headings`() {
        val blocks = parseMarkdownBlocks("* one\n+ two\n**Parameters**")

        assertEquals(
            listOf(
                MarkdownBlock.ListItem(0, "one"),
                MarkdownBlock.ListItem(0, "two"),
                MarkdownBlock.Heading("Parameters"),
            ),
            blocks,
        )
    }

    @Test
    fun `renumbers ordered lists from their first number`() {
        val markdown = "3. a\n7) b\n  1. nested\n  - bullet\n  1. restarted\n1. c\n\nText.\n\n5. new list"

        val blocks = parseMarkdownBlocks(markdown)

        assertEquals(
            listOf(
                MarkdownBlock.ListItem(0, "a", ordinal = 3),
                MarkdownBlock.ListItem(0, "b", ordinal = 4),
                MarkdownBlock.ListItem(1, "nested", ordinal = 1),
                MarkdownBlock.ListItem(1, "bullet"),
                MarkdownBlock.ListItem(1, "restarted", ordinal = 1),
                MarkdownBlock.ListItem(0, "c", ordinal = 5),
                MarkdownBlock.Paragraph("Text."),
                MarkdownBlock.ListItem(0, "new list", ordinal = 5),
            ),
            blocks,
        )
    }

    @Test
    fun `joins wrapped continuation lines into their list item`() {
        val markdown = "- first part\n  second part\n1. one\n   more\n  - nested\n    tail\n\nText."

        val blocks = parseMarkdownBlocks(markdown)

        assertEquals(
            listOf(
                MarkdownBlock.ListItem(0, "first part second part"),
                MarkdownBlock.ListItem(0, "one more", ordinal = 1),
                MarkdownBlock.ListItem(1, "nested tail"),
                MarkdownBlock.Paragraph("Text."),
            ),
            blocks,
        )
    }

    @Test
    fun `renders star and underscore emphasis`() {
        val rendered = renderInline("*a* _b_ __c__ **d**")

        assertEquals("a b c d", rendered.text)
        assertEquals(
            listOf(
                "a" to SpanStyleKind.Italic,
                "b" to SpanStyleKind.Italic,
                "c" to SpanStyleKind.Bold,
                "d" to SpanStyleKind.Bold,
            ),
            rendered.spanStyles.map { rendered.text.substring(it.start, it.end) to it.item.kind() },
        )
    }

    @Test
    fun `nests emphasis and code`() {
        val rendered = renderInline("*see `x` and **y** too*")

        assertEquals("see x and y too", rendered.text)
        assertEquals(listOf(SpanStyleKind.Italic, SpanStyleKind.Other, SpanStyleKind.Bold), rendered.spanStyles.map { it.item.kind() })
    }

    @Test
    fun `keeps intraword underscores and unmatched delimiters literal`() {
        val rendered = renderInline("snake_case_name, a * b, *open")

        assertEquals("snake_case_name, a * b, *open", rendered.text)
        assertEquals(emptyList(), rendered.spanStyles)
    }

    @Test
    fun `parses a GitHub alert with a paragraph and a list`() {
        val markdown = """
            > [!WARNING]
            > The following APIs are deprecated.
            >
            > - File picker: use `rememberLumenFilePickerLauncher`.
            > - Drag and drop: use `Modifier.lumenFileDropTarget`.
        """.trimIndent()

        val blocks = parseMarkdownBlocks(markdown)

        assertEquals(
            listOf(
                MarkdownBlock.Quote(
                    AlertKind.Warning,
                    listOf(
                        MarkdownBlock.Paragraph("The following APIs are deprecated."),
                        MarkdownBlock.ListItem(0, "File picker: use `rememberLumenFilePickerLauncher`."),
                        MarkdownBlock.ListItem(0, "Drag and drop: use `Modifier.lumenFileDropTarget`."),
                    ),
                ),
            ),
            blocks,
        )
    }

    @Test
    fun `recognizes every alert type case insensitively`() {
        val kinds = listOf("NOTE", "tip", "Important", "WARNING", "caution").map { type ->
            (parseMarkdownBlocks("> [!$type]\n> Text").single() as MarkdownBlock.Quote).alert
        }

        assertEquals(AlertKind.entries, kinds)
    }

    @Test
    fun `a blockquote without alert marker is a plain quote`() {
        assertEquals(
            listOf(MarkdownBlock.Quote(null, listOf(MarkdownBlock.Paragraph("Quoted text")))),
            parseMarkdownBlocks("> Quoted text"),
        )
        assertEquals(
            listOf(MarkdownBlock.Quote(null, listOf(MarkdownBlock.Paragraph("[!UNKNOWN] Text")))),
            parseMarkdownBlocks("> [!UNKNOWN]\n> Text"),
        )
    }

    @Test
    fun `a blockquote ends at the first line without marker`() {
        val blocks = parseMarkdownBlocks("> [!NOTE]\n> Inside\nOutside")

        assertEquals(
            listOf(
                MarkdownBlock.Quote(AlertKind.Note, listOf(MarkdownBlock.Paragraph("Inside"))),
                MarkdownBlock.Paragraph("Outside"),
            ),
            blocks,
        )
    }

    @Test
    fun `quote markers inside a code block stay code`() {
        val blocks = parseMarkdownBlocks("```\n> not a quote\n```")

        assertEquals(listOf(MarkdownBlock.CodeBlock(null, "> not a quote")), blocks)
    }

    @Test
    fun `renders external links as url annotations`() {
        val rendered = renderInline("See [the docs](https://example.com/docs), <https://kotl.in> or [mail](mailto:a@b.c).")

        assertEquals("See the docs, https://kotl.in or mail.", rendered.text)
        assertEquals(
            listOf(
                "the docs" to "https://example.com/docs",
                "https://kotl.in" to "https://kotl.in",
                "mail" to "mailto:a@b.c",
            ),
            rendered.getLinkAnnotations(0, rendered.length).map {
                rendered.text.substring(it.start, it.end) to (it.item as LinkAnnotation.Url).url
            },
        )
    }

    @Test
    fun `anchor links stay clickable anchors`() {
        val rendered = renderInline("[Tab](#TabItem)", onLink = {})

        val link = rendered.getLinkAnnotations(0, rendered.length).single().item
        assertEquals("TabItem", (link as LinkAnnotation.Clickable).tag)
    }

    @Test
    fun `unsupported link targets render their label only`() {
        val rendered = renderInline("[guide](./guide.md) and <String>")

        assertEquals("guide and <String>", rendered.text)
        assertEquals(emptyList(), rendered.getLinkAnnotations(0, rendered.length))
    }

    private enum class SpanStyleKind { Bold, Italic, Other }

    private fun androidx.compose.ui.text.SpanStyle.kind() = when {
        fontWeight == FontWeight.Bold -> SpanStyleKind.Bold
        fontStyle == FontStyle.Italic -> SpanStyleKind.Italic
        else -> SpanStyleKind.Other
    }
}
