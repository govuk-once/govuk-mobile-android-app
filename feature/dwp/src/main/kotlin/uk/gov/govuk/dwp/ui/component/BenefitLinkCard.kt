package uk.gov.govuk.dwp.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import uk.gov.govuk.design.ui.component.BodyRegularLabel
import uk.gov.govuk.design.ui.component.SmallVerticalSpacer
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dwp.R

@Composable
internal fun BenefitLinkCard(
    linkText: String,
    containerColor: Color,
    onUrlClick: () -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null
) {
    val colours = GovUkTheme.colourScheme.textAndIcons
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(GovUkTheme.numbers.cornerAndroidList),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.padding(GovUkTheme.spacing.medium).clickable(onClick = onUrlClick)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                BodyRegularLabel(
                    text = linkText,
                    modifier = Modifier.weight(1f),
                    color = colours.link
                )
                Icon(
                    painter = painterResource(uk.gov.govuk.design.R.drawable.ic_external_link),
                    contentDescription = stringResource(uk.gov.govuk.design.R.string.opens_in_web_browser),
                    tint = colours.link,
                    modifier = Modifier.padding(start = GovUkTheme.spacing.large)
                )
            }

            if (supportingText != null) {
                SmallVerticalSpacer()
                BodyRegularLabel(text = supportingText, color = colours.secondary)
            }
        }
    }
}

@Composable
internal fun UniversalCreditCard(
    onUrlClick: () -> Unit
) {
    BenefitLinkCard(
        linkText = stringResource(R.string.dwp_payments_universal_credit_sign_in),
        containerColor = GovUkTheme.colourScheme.surfaces.cardDefault,
        onUrlClick = onUrlClick,
        supportingText = stringResource(R.string.dwp_payments_universal_credit_info)
    )
}
