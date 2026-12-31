package uk.gov.govuk.dvla.ui.model

import uk.gov.govuk.design.ui.model.AccessibleString

internal data class MessageAndLinkUiModel(
    val message: AccessibleString,
    val linkText: AccessibleString,
    val url: UrlModel
)
