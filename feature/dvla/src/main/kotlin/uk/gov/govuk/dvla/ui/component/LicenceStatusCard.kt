package uk.gov.govuk.dvla.ui.component

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import uk.gov.govuk.design.ui.component.BodyRegularLabel
import uk.gov.govuk.design.ui.component.CardListItem
import uk.gov.govuk.design.ui.component.ExternalLinkListItem
import uk.gov.govuk.design.ui.component.Title1BoldLabel
import uk.gov.govuk.design.ui.model.AccessibleAnnotatedString
import uk.gov.govuk.design.ui.theme.GovUkTheme

@Composable
internal fun LicenceStatusCard(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    titleBackground: Color = GovUkTheme.colourScheme.surfaces.cardDefault,
    titleTextColor: Color = GovUkTheme.colourScheme.textAndIcons.primary,
    titleDrawDivider: Boolean = true,
    linkText: String? = null,
    onLinkClick: (text: String) -> Unit = {}
) = LicenceStatusCard(
    title = title,
    description = AccessibleAnnotatedString(description),
    modifier = modifier,
    titleBackground = titleBackground,
    titleTextColor = titleTextColor,
    titleDrawDivider = titleDrawDivider,
    linkText = linkText,
    onLinkClick = onLinkClick
)

@Composable
internal fun LicenceStatusCard(
    title: String,
    description: AccessibleAnnotatedString,
    modifier: Modifier = Modifier,
    titleBackground: Color = GovUkTheme.colourScheme.surfaces.cardDefault,
    titleTextColor: Color = GovUkTheme.colourScheme.textAndIcons.primary,
    titleDrawDivider: Boolean = true,
    linkText: String? = null,
    onLinkClick: (text: String) -> Unit = {}
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = GovUkTheme.colourScheme.surfaces.cardDefault
        )
    ) {
        CardListItem(
            isFirst = true,
            isLast = false,
            drawDivider = titleDrawDivider,
            background = titleBackground,
            modifier = modifier.fillMaxWidth()
        ) {
            Spacer(Modifier.height(64.dp))

            Title1BoldLabel(
                text = title,
                color = titleTextColor,
                modifier = Modifier
                    .padding(GovUkTheme.spacing.medium)
                    .semantics { heading() }
            )
        }

        CardListItem(isFirst = false, isLast = linkText == null) {
            BodyRegularLabel(
                text = description.displayText,
                modifier = Modifier
                    .padding(
                        horizontal = GovUkTheme.spacing.medium,
                        vertical = GovUkTheme.spacing.large
                    )
                    .semantics { description.altText?.let { contentDescription = it } }
            )
        }

        linkText?.let { text ->
            ExternalLinkListItem(
                title = text,
                onClick = { onLinkClick(text) },
                isFirst = false,
                isLast = true
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun LicenceStatusCardPreview() {
    GovUkTheme {
        LicenceStatusCard(
            title = "No licence",
            description = "You do not hold a driving licence issued in England, Scotland or Wales",
            linkText = "Visit GOV.UK"
        )
    }
}

@PreviewLightDark
@Composable
private fun LicenceStatusCardWithoutLinkPreview() {
    GovUkTheme {
        LicenceStatusCard(
            title = "No licence",
            description = "You do not hold a driving licence issued in England, Scotland or Wales"
        )
    }
}
