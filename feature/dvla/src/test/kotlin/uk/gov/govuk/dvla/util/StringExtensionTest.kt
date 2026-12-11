package uk.gov.govuk.dvla.util

import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StringExtensionTest {

    @Test
    fun `toSpacedString formats strings for TalkBack correctly`() {
        assertEquals("F H 0 8 P D H", "FH08PDH".toSpacedString())
        assertEquals("1 2 3", "123".toSpacedString())

        assertEquals("", "".toSpacedString())
        assertEquals(" ", " ".toSpacedString())
    }

    @Test
    fun `Given isDirectDebit is called, when the string is Direct Debit, then return true`() {
        val result = "Direct Debit".isDirectDebit()
        assertTrue(result)
    }

    @Test
    fun `Given isDirectDebit is called, when the string is Not Direct Debit, then return false`() {
        val result = "Not Direct Debit".isDirectDebit()
        assertFalse(result)
    }

    @Test
    fun `Given insertRegistration is called, when the string contains NUMBER PLATE, then return formatted string`() {
        val result = "Test [NUMBER PLATE]".insertRegistration("ABC 123")
        assertEquals("Test ABC123", result)
    }

    @Test
    fun `Given boldifySubstring is called, when the string contains the substring, then only the substring is bold`() {
        val result = "Until 24 April 2026\n\nText".boldifySubstring("24 April 2026")

        assertEquals("Until 24 April 2026\n\nText", result.text)
        val bold = result.spanStyles.single()
        assertEquals(FontWeight.Bold, bold.item.fontWeight)
        assertEquals("24 April 2026", result.text.substring(bold.start, bold.end))
    }
}
