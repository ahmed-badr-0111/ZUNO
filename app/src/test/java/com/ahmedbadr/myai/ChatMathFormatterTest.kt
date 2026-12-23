package com.ahmedbadr.myai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatMathFormatterTest {
    @Test fun formatsArithmeticOperatorsAndComplexity() {
        assertEquals("7 × 8", ChatMathFormatter.formatLatexToUnicode("7 \\times 8"))
        assertEquals("7 × 7 + 7 = 56", ChatMathFormatter.formatLatexToUnicode("7 \\times 7 + 7 = 56"))
        assertEquals("6 × 7", ChatMathFormatter.formatLatexToUnicode("6 \\times 7"))
        assertEquals("O(1)", ChatMathFormatter.formatLatexToUnicode("O(1)"))
    }
    @Test fun formatsFractionsAndRootsRecursively() {
        assertEquals("1/2", ChatMathFormatter.formatLatexToUnicode("\\frac{1}{2}"))
        assertEquals("(a + b)/(c + d)", ChatMathFormatter.formatLatexToUnicode("\\frac{a+b}{c+d}"))
        assertEquals("√2", ChatMathFormatter.formatLatexToUnicode("\\sqrt{2}"))
        assertEquals("√(a + b)", ChatMathFormatter.formatLatexToUnicode("\\sqrt{a+b}"))
    }
    @Test fun formatsGreekRelationsArrowsAndSets() {
        assertEquals("α + β = π", ChatMathFormatter.formatLatexToUnicode("\\alpha + \\beta = \\pi"))
        assertEquals("≤ ≥ ≠ ≈ ⇒", ChatMathFormatter.formatLatexToUnicode("\\le \\ge \\neq \\approx \\implies"))
        assertEquals("∀ x ∈ ℝ", ChatMathFormatter.formatLatexToUnicode("\\forall x \\in \\mathbb{R}"))
    }
    @Test fun formatsSuperscriptsSubscriptsAndDegrees() {
        assertEquals("x² + y² = r²", ChatMathFormatter.formatLatexToUnicode("x^2 + y^2 = r^2"))
        assertEquals("10⁻³", ChatMathFormatter.formatLatexToUnicode("10^{-3}"))
        assertEquals("aₙ₊₁", ChatMathFormatter.formatLatexToUnicode("a_{n+1}"))
        assertEquals("90°", ChatMathFormatter.formatLatexToUnicode("90^\\circ"))
    }
    @Test fun wrapsInlineMathInLtrIsolation() {
        val value = ChatMathFormatter.formatInlineMathForDisplay("7 \\times 8")
        assertEquals(ChatMathFormatter.LRI, value.first())
        assertEquals(ChatMathFormatter.PDI, value.last())
        assertEquals("7 × 8", value.substring(1, value.lastIndex))
    }
    @Test fun currencyAndEscapedDollarSignsAreNotMath() {
        listOf("\$50", "Costs \$5 to \$10", "\$5-\$10", "(\$5, \$10)", "\\\$7 \\times 8\\\$").forEach { value ->
            assertNull(ChatMathFormatter.findInlineMathEnd(value, value.indexOf('\$').coerceAtLeast(0)))
        }
    }
}