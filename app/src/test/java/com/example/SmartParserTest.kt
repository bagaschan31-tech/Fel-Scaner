package com.example

import com.example.service.parser.CopyDelimiter
import com.example.service.parser.ParserDelimiter
import com.example.service.parser.SmartParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartParserTest {

    @Test
    fun `parses pipe separated prefix value fields while preserving order and leading zeros`() {
        val input = "C:008993137013789|O:000006711|B:LM04A|Q:048|E:2029-12-04"
        val parsed = SmartParser.parse(input)

        assertTrue(parsed.isStructured)
        assertEquals(ParserDelimiter.PIPE, parsed.activeDelimiter)
        assertEquals(5, parsed.fields.size)

        assertEquals("C", parsed.fields[0].label)
        assertEquals("008993137013789", parsed.fields[0].value)

        assertEquals("O", parsed.fields[1].label)
        assertEquals("000006711", parsed.fields[1].value)

        assertEquals("B", parsed.fields[2].label)
        assertEquals("LM04A", parsed.fields[2].value)

        assertEquals("Q", parsed.fields[3].label)
        assertEquals("048", parsed.fields[3].value)

        assertEquals("E", parsed.fields[4].label)
        assertEquals("2029-12-04", parsed.fields[4].value)

        assertEquals(
            "008993137013789\n000006711\nLM04A\n048\n2029-12-04",
            parsed.formatAllValues(CopyDelimiter.NEWLINE),
        )
        assertEquals(
            "C:008993137013789|O:000006711|B:LM04A|Q:048|E:2029-12-04",
            parsed.formatAllFields(withPrefix = true, outputDelimiter = CopyDelimiter.PIPE),
        )
    }

    @Test
    fun `parses comma, semicolon, tab, and newline delimiters`() {
        val commaParsed = SmartParser.parse("001,002,003")
        assertEquals(ParserDelimiter.COMMA, commaParsed.activeDelimiter)
        assertEquals(listOf("001", "002", "003"), commaParsed.fields.map { it.value })

        val semiParsed = SmartParser.parse("SKU:009;LOT:A1;QTY:10")
        assertEquals(ParserDelimiter.SEMICOLON, semiParsed.activeDelimiter)
        assertEquals(3, semiParsed.fields.size)
        assertEquals("009", semiParsed.fields[0].value)

        val tabParsed = SmartParser.parse("A:1\tB:2\tC:3")
        assertEquals(ParserDelimiter.TAB, tabParsed.activeDelimiter)
        assertEquals(listOf("1", "2", "3"), tabParsed.fields.map { it.value })

        val newlineParsed = SmartParser.parse("ROW1\nROW2\nROW3")
        assertEquals(ParserDelimiter.NEWLINE, newlineParsed.activeDelimiter)
        assertEquals(listOf("ROW1", "ROW2", "ROW3"), newlineParsed.fields.map { it.value })
    }

    @Test
    fun `splits on first colon only and handles URLs without breaking protocol`() {
        val input = "T:12:30:45|U:https://felscan.example/item?id=007"
        val parsed = SmartParser.parse(input)

        assertEquals(2, parsed.fields.size)
        assertEquals("T", parsed.fields[0].label)
        assertEquals("12:30:45", parsed.fields[0].value)
        assertEquals("U", parsed.fields[1].label)
        assertEquals("https://felscan.example/item?id=007", parsed.fields[1].value)

        val singleUrl = SmartParser.parse("https://felscan.example/item")
        assertFalse(singleUrl.isStructured)
        assertTrue(singleUrl.fields.isEmpty())
    }

    @Test
    fun `respects quoted commas and handles empty or no-delimiter data safely`() {
        val quoted = SmartParser.parse("\"Item, A\",00045,\"Batch; 1\"")
        assertTrue(quoted.isStructured)
        assertEquals(ParserDelimiter.COMMA, quoted.activeDelimiter)
        assertEquals(listOf("Item, A", "00045", "Batch; 1"), quoted.fields.map { it.value })

        val empty = SmartParser.parse("")
        assertFalse(empty.isStructured)
        assertTrue(empty.fields.isEmpty())

        val noDelimiter = SmartParser.parse("0089912345678")
        assertFalse(noDelimiter.isStructured)
        assertNull(noDelimiter.detectedDelimiter)

        val forcedNone = SmartParser.parse("A:1|B:2", ParserDelimiter.NONE)
        assertFalse(forcedNone.isStructured)
        assertEquals(ParserDelimiter.NONE, forcedNone.activeDelimiter)
    }

    @Test
    fun `handles long strings without truncation`() {
        val segments = (1..25).map { idx -> "F$idx:${idx.toString().padStart(5, '0')}" }
        val longPayload = segments.joinToString("|")
        val parsed = SmartParser.parse(longPayload)

        assertTrue(parsed.isStructured)
        assertEquals(25, parsed.fields.size)
        assertEquals("00001", parsed.fields.first().value)
        assertEquals("00025", parsed.fields.last().value)
    }
}
