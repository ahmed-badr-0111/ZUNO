package com.ahmedbadr.myai

sealed interface MarkdownBlock {
    data class Paragraph(val text: String) : MarkdownBlock
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Code(val language: String, val text: String) : MarkdownBlock
    data class BulletList(val ordered: Boolean, val items: List<String>) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MarkdownBlock
    data object Divider : MarkdownBlock
}

/**
 * Small, dependency-free Markdown block parser for chat messages.
 * Supports fenced code, headings, paragraphs, lists, block quotes, dividers and pipe tables.
 */
internal object ChatMarkdownParser {
    fun parse(markdown: String): List<MarkdownBlock> {
        if (markdown.isBlank()) return emptyList()
        val lines = markdown.replace("\r\n", "\n").replace('\r', '\n').lines()
        val blocks = mutableListOf<MarkdownBlock>()
        var index = 0

        fun isTableSeparator(line: String): Boolean {
            val cells = splitTableRow(line)
            return cells.size >= 2 && cells.all { it.matches(Regex(":?-{3,}:?")) }
        }

        fun isListLine(line: String) = LIST_PATTERN.containsMatchIn(line)
        fun isBlockStart(line: String): Boolean =
            line.startsWith("```") ||
                HEADING_PATTERN.containsMatchIn(line) ||
                line.startsWith(">") ||
                isListLine(line) ||
                line.trim().matches(Regex("([-*_])\\1{2,}")) ||
                (line.contains('|') && index + 1 < lines.size && isTableSeparator(lines[index + 1]))

        while (index < lines.size) {
            val line = lines[index]
            if (line.isBlank()) {
                index++
                continue
            }

            if (line.startsWith("```")) {
                val language = line.removePrefix("```").trim().takeWhile { !it.isWhitespace() }
                index++
                val code = mutableListOf<String>()
                while (index < lines.size && !lines[index].trimStart().startsWith("```")) {
                    code += lines[index]
                    index++
                }
                if (index < lines.size) index++
                blocks += MarkdownBlock.Code(language, code.joinToString("\n"))
                continue
            }

            val heading = HEADING_PATTERN.matchEntire(line)
            if (heading != null) {
                blocks += MarkdownBlock.Heading(heading.groupValues[1].length, heading.groupValues[2].trim())
                index++
                continue
            }

            if (line.trim().matches(Regex("([-*_])\\1{2,}"))) {
                blocks += MarkdownBlock.Divider
                index++
                continue
            }

            if (line.contains('|') && index + 1 < lines.size && isTableSeparator(lines[index + 1])) {
                val headers = splitTableRow(line)
                index += 2
                val rows = mutableListOf<List<String>>()
                while (index < lines.size && lines[index].contains('|') && lines[index].isNotBlank()) {
                    rows += splitTableRow(lines[index])
                    index++
                }
                blocks += MarkdownBlock.Table(headers, rows)
                continue
            }

            if (line.startsWith(">")) {
                val quote = mutableListOf<String>()
                while (index < lines.size && lines[index].startsWith(">")) {
                    quote += lines[index].removePrefix(">").removePrefix(" ")
                    index++
                }
                blocks += MarkdownBlock.Quote(quote.joinToString("\n"))
                continue
            }

            if (isListLine(line)) {
                val ordered = ORDERED_LIST_PATTERN.containsMatchIn(line)
                val items = mutableListOf<String>()
                while (index < lines.size && isListLine(lines[index])) {
                    items += LIST_PATTERN.find(lines[index])!!.groupValues[1].trim()
                    index++
                }
                blocks += MarkdownBlock.BulletList(ordered, items)
                continue
            }

            val paragraph = mutableListOf<String>()
            while (index < lines.size && lines[index].isNotBlank() && !isBlockStart(lines[index])) {
                paragraph += lines[index].trim()
                index++
            }
            if (paragraph.isNotEmpty()) {
                blocks += MarkdownBlock.Paragraph(paragraph.joinToString(" "))
            } else {
                // Avoid stalling on an unrecognized special-looking line.
                blocks += MarkdownBlock.Paragraph(lines[index].trim())
                index++
            }
        }
        return blocks
    }

    private fun splitTableRow(line: String): List<String> =
        line.trim().removePrefix("|").removeSuffix("|").split('|').map { it.trim() }

    private val HEADING_PATTERN = Regex("^(#{1,6})\\s+(.+)$")
    private val ORDERED_LIST_PATTERN = Regex("^\\s*\\d+[.)]\\s+")
    private val LIST_PATTERN = Regex("^\\s*(?:[-*+]\\s+|\\d+[.)]\\s+)(.+)$")
}
