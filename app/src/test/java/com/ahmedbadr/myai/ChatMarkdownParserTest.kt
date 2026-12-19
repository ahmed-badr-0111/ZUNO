package com.ahmedbadr.myai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatMarkdownParserTest {
    @Test
    fun parsesHeadingsAndParagraphs() {
        val blocks = ChatMarkdownParser.parse("# Title\n\nFirst line\nsecond line")
        assertEquals(MarkdownBlock.Heading(1, "Title"), blocks[0])
        assertEquals(MarkdownBlock.Paragraph("First line second line"), blocks[1])
    }

    @Test
    fun parsesFencedCodeAndKeepsItsContentsVerbatim() {
        val blocks = ChatMarkdownParser.parse("Before\n\n```kotlin\nfun main() {\n  println(\"Hi\")\n}\n```")
        val code = blocks.filterIsInstance<MarkdownBlock.Code>().single()
        assertEquals("kotlin", code.language)
        assertEquals("fun main() {\n  println(\"Hi\")\n}", code.text)
    }

    @Test
    fun parsesOrderedAndUnorderedLists() {
        val blocks = ChatMarkdownParser.parse("- first\n- second\n\n1. third\n2. fourth")
        val lists = blocks.filterIsInstance<MarkdownBlock.BulletList>()
        assertEquals(listOf("first", "second"), lists[0].items)
        assertTrue(!lists[0].ordered)
        assertEquals(listOf("third", "fourth"), lists[1].items)
        assertTrue(lists[1].ordered)
    }

    @Test
    fun parsesPipeTables() {
        val blocks = ChatMarkdownParser.parse("| Name | Value |\n| --- | :---: |\n| Alpha | 1 |\n| Beta | 2 |")
        val table = blocks.filterIsInstance<MarkdownBlock.Table>().single()
        assertEquals(listOf("Name", "Value"), table.headers)
        assertEquals(listOf(listOf("Alpha", "1"), listOf("Beta", "2")), table.rows)
    }

    @Test
    fun parsesQuotesAndHorizontalRules() {
        val blocks = ChatMarkdownParser.parse("> quoted\n> text\n\n---")
        assertEquals(MarkdownBlock.Quote("quoted\ntext"), blocks[0])
        assertEquals(MarkdownBlock.Divider, blocks[1])
    }

    @Test
    fun emptyInputProducesNoBlocks() {
        assertTrue(ChatMarkdownParser.parse("  \n").isEmpty())
    }
}
