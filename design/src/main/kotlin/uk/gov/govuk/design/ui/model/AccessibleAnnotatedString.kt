package uk.gov.govuk.design.ui.model

import androidx.compose.ui.text.AnnotatedString

data class AccessibleAnnotatedString(
    val displayText: AnnotatedString,
    val altText: String? = null
) {
    constructor(text: String) : this(AnnotatedString(text))
}
