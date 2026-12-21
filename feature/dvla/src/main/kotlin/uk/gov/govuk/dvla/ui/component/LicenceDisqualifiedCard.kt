package uk.gov.govuk.dvla.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import uk.gov.govuk.design.ui.model.AccessibleAnnotatedString
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dvla.R
import uk.gov.govuk.dvla.util.boldifySubstring

@Composable
internal fun LicenceDisqualifiedCard(
    description: AccessibleAnnotatedString,
    onClick: (text: String) -> Unit,
    modifier: Modifier = Modifier
) = DisqualifiedCard(
    description = description,
    footer = LicenceStatusCardFooter.Link(stringResource(R.string.licence_disqualified_link_text), onClick),
    modifier = modifier
)

@Composable
internal fun LicenceDisqualifiedCard(
    description: AccessibleAnnotatedString,
    footerText: String,
    modifier: Modifier = Modifier
) = DisqualifiedCard(
    description = description,
    footer = LicenceStatusCardFooter.Text(footerText),
    modifier = modifier
)

@Composable
private fun DisqualifiedCard(
    description: AccessibleAnnotatedString,
    footer: LicenceStatusCardFooter,
    modifier: Modifier
) {
    LicenceStatusCard(
        title = stringResource(R.string.licence_disqualified_title),
        description = description,
        titleBackground = GovUkTheme.colourScheme.textAndIcons.primary,
        titleTextColor = GovUkTheme.colourScheme.surfaces.cardDefault,
        titleDrawDivider = false,
        footer = footer,
        modifier = modifier
    )
}

@PreviewLightDark
@Composable
internal fun LicenceDisqualifiedCardPreview() {
    GovUkTheme {
        LicenceDisqualifiedCard(
            description = AccessibleAnnotatedString(
                stringResource(R.string.licence_disqualified_utp_description)
            ),
            onClick = {}
        )
    }
}

@PreviewLightDark
@Composable
internal fun LicenceDisqualifiedUntilTestCardWithDatePreview() {
    val date = "24 April 2026"
    GovUkTheme {
        LicenceDisqualifiedCard(
            description = AccessibleAnnotatedString(
                displayText = stringResource(
                    R.string.licence_disqualified_until_date_description,
                    date,
                    stringResource(R.string.licence_disqualified_utp_with_date_description)
                ).boldifySubstring(date)
            ),
            onClick = {}
        )
    }
}

@PreviewLightDark
@Composable
internal fun LicenceDisqualifiedUntilExtendedTestCardWithDatePreview() {
    val date = "24 April 2026"
    GovUkTheme {
        LicenceDisqualifiedCard(
            description = AccessibleAnnotatedString(
                displayText = stringResource(
                    R.string.licence_disqualified_until_date_description,
                    date,
                    stringResource(R.string.licence_disqualified_uetp_with_date_description)
                ).boldifySubstring(date)
            ),
            onClick = {}
        )
    }
}

@PreviewLightDark
@Composable
internal fun LicenceDisqualifiedNoQualifierCardPreview() {
    GovUkTheme {
        LicenceDisqualifiedCard(
            description = AccessibleAnnotatedString(
                stringResource(R.string.licence_disqualified_no_qualifier_description)
            ),
            onClick = {}
        )
    }
}

@PreviewLightDark
@Composable
internal fun LicenceDisqualifiedNoQualifierCardWithDatePreview() {
    val date = "24 April 2026"
    GovUkTheme {
        LicenceDisqualifiedCard(
            description = AccessibleAnnotatedString(
                displayText = stringResource(
                    R.string.licence_disqualified_until_date_description,
                    date,
                    stringResource(R.string.licence_disqualified_no_qualifier_description)
                ).boldifySubstring(date)
            ),
            onClick = {}
        )
    }
}

@PreviewLightDark
@Composable
internal fun LicenceDisqualifiedUntilExtendedTestCardPreview() {
    GovUkTheme {
        LicenceDisqualifiedCard(
            description = AccessibleAnnotatedString(
                stringResource(R.string.licence_disqualified_uetp_no_date_description)
            ),
            onClick = {}
        )
    }
}

@PreviewLightDark
@Composable
internal fun LicenceDisqualifiedForLifeCardPreview() {
    GovUkTheme {
        LicenceDisqualifiedCard(
            description = AccessibleAnnotatedString(
                stringResource(R.string.licence_disqualified_for_life_description)
            ),
            onClick = {}
        )
    }
}

@PreviewLightDark
@Composable
internal fun LicenceDisqualifiedPendingSentenceCardPreview() {
    GovUkTheme {
        LicenceDisqualifiedCard(
            description = AccessibleAnnotatedString(
                stringResource(R.string.licence_disqualified_pending_sentence_description)
            ),
            onClick = {}
        )
    }
}

@Suppress("MagicNumber")
@PreviewLightDark
@Composable
internal fun LicenceDisqualifiedShortTermCardPreview() {
    val date = "24 April 2026"
    val daysRemaining = 55
    GovUkTheme {
        LicenceDisqualifiedCard(
            description = AccessibleAnnotatedString(
                displayText = stringResource(
                    R.string.licence_disqualified_until_date_description,
                    date,
                    stringResource(R.string.licence_disqualified_short_term_description)
                ).boldifySubstring(date)
            ),
            footerText = pluralStringResource(
                R.plurals.licence_disqualified_short_term_days_remaining,
                daysRemaining,
                daysRemaining
            )
        )
    }
}
