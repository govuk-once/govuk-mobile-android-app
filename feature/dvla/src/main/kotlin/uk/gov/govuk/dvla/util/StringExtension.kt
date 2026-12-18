package uk.gov.govuk.dvla.util

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

/**
 * Formats string to be announced char by char by Talkback, for example 'FH08PDH' to 'F H 0 8 P D H'
 */
fun String.toSpacedString(): String {
    if (this.isBlank()) return this
    return this.toList().joinToString(separator = " ")
}

/**
 * Prevents Talkback from announcing addresses like "1 St John" as "First John".
 */
fun String.toAccessibleStreetName(): String = this
    .replace("1 St ", "1, St ", ignoreCase = true)
    .replace("1 St. ", "1, St. ", ignoreCase = true)

internal fun String?.isDirectDebit() = this == "Direct Debit"

internal fun String.insertRegistration(
    registration: String
): String {
    val registrationNoWhitespace = registration.filterNot { it.isWhitespace() }
    return this.replace("[NUMBER PLATE]", registrationNoWhitespace)
}

/**
 * Returns the string with the first occurrence of [substring] in bold.
 */
internal fun String.boldifySubstring(
    substring: String
): AnnotatedString {
    val start = indexOf(substring)
    return buildAnnotatedString {
        append(this@boldifySubstring)
        if (substring.isNotEmpty() && start >= 0) {
            addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, start + substring.length)
        }
    }
}
