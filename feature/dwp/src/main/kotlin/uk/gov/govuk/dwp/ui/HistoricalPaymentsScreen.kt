package uk.gov.govuk.dwp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import uk.gov.govuk.design.ui.component.BodyBoldLabel
import uk.gov.govuk.design.ui.component.BodyRegularLabel
import uk.gov.govuk.design.ui.component.FullScreenHeader
import uk.gov.govuk.design.ui.component.ListDivider
import uk.gov.govuk.design.ui.model.HeaderDismissStyle
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dwp.R
import uk.gov.govuk.dwp.util.convert
import uk.gov.govuk.dwp.util.getBenefitLink
import uk.gov.govuk.dwp.util.historicalPayments

private const val PAGE_SIZE = 6

@Composable
internal fun HistoricalPaymentsRoute(
    benefitCode: String,
    benefitName: String,
    frequency: String,
    launchBrowser: (url: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val benefitUrl = getBenefitLink(benefitCode)

    HistoricalPaymentsScreen(
        benefitCode = benefitCode,
        benefitName = benefitName,
        frequency = frequency,
        onUrlClick = { launchBrowser(benefitUrl) },
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
internal fun HistoricalPaymentsScreen(
    benefitCode: String,
    benefitName: String,
    frequency: String,
    onUrlClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val payments = remember(benefitCode) {
        historicalPayments().data
            .filter { it.benefitShortName == benefitCode }
            .sortedByDescending { it.dueDate }
    }

    var visibleCount by rememberSaveable(benefitCode) { mutableIntStateOf(PAGE_SIZE) }

    Column(
        modifier.fillMaxSize()
            .background(GovUkTheme.colourScheme.surfaces.background)
            .safeDrawingPadding()
    ) {
        FullScreenHeader(
            text = stringResource(R.string.dwp_payments_payment_history),
            dismissStyle = HeaderDismissStyle.Back(onBack),
            modifier = Modifier.padding(bottom = GovUkTheme.spacing.medium).semantics { heading() }
        )

        BodyRegularLabel(
            text = stringResource(R.string.dwp_history_payment_type, benefitName, benefitCode, frequency),
            modifier = Modifier.padding(
                bottom = 48.dp,
                start = GovUkTheme.spacing.medium,
                end = GovUkTheme.spacing.medium
            )
        )

        LazyColumn(
            modifier = modifier.weight(1f)
                .fillMaxSize()
                .padding(horizontal = GovUkTheme.spacing.medium)
        ) {
            if (payments.isEmpty()) {
                item { BodyRegularLabel(text = stringResource(R.string.dwp_history_empty)) }
            } else {
                // TODO: show PAGE_SIZE at a time - each time Show more is clicked

                item {
                    PaymentHistoryRow {
                        BodyBoldLabel(stringResource(R.string.dwp_history_date), modifier = Modifier.weight(1f))
                        BodyBoldLabel(stringResource(R.string.dwp_history_amount), textAlign = TextAlign.End)
                    }
                }
                items(payments.take(visibleCount)) { payment ->
                    PaymentHistoryRow {
                        BodyRegularLabel(payment.translatedDueDate, modifier = Modifier.weight(1f))
                        BodyRegularLabel("£${payment.awardAmount.toDouble().convert()}", textAlign = TextAlign.End)
                    }
                }
                item {
                    if (payments.size > visibleCount) {
                        ShowMoreLink()
                    } else {
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }

            item {
                BenefitGuidanceCard(
                    benefitCode = benefitCode,
                    benefitName = benefitName,
                    onUrlClick = onUrlClick
                )
            }

            item {
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun PaymentHistoryRow(
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = GovUkTheme.spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(GovUkTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
    ListDivider()
}

@Composable
private fun ShowMoreLink() {
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(vertical = GovUkTheme.spacing.medium)
    ) {
        BodyRegularLabel(
            text = stringResource(R.string.dwp_history_payment_more),
            modifier = Modifier.weight(1f),
            color = GovUkTheme.colourScheme.textAndIcons.link,
            textAlign = TextAlign.End
        )

        Icon(
            painter = painterResource(
                R.drawable.outline_keyboard_arrow_right_24
            ),
            contentDescription = stringResource(
                uk.gov.govuk.design.R.string.opens_in_web_browser
            ),
            tint = GovUkTheme.colourScheme.textAndIcons.link
        )
    }
}

@Composable
private fun BenefitGuidanceCard(
    benefitCode: String,
    benefitName: String,
    onUrlClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(GovUkTheme.numbers.cornerAndroidList),
        colors = CardDefaults.cardColors(
            containerColor = GovUkTheme.colourScheme.surfaces.chatBackground
        )
    ) {
        Column(
            modifier = Modifier.padding(GovUkTheme.spacing.medium)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.clickable(
                    onClick = onUrlClick
                )
            ) {
                BodyRegularLabel(
                    text = stringResource(R.string.dwp_history_payment_guidance, benefitName, benefitCode),
                    modifier = Modifier.weight(1f),
                    color = GovUkTheme.colourScheme.textAndIcons.link
                )

                Icon(
                    painter = painterResource(
                        uk.gov.govuk.design.R.drawable.ic_external_link
                    ),
                    contentDescription = stringResource(
                        uk.gov.govuk.design.R.string.opens_in_web_browser
                    ),
                    tint = GovUkTheme.colourScheme.textAndIcons.link,
                    modifier = Modifier.padding(start = GovUkTheme.spacing.large)
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
internal fun HistoricalPaymentsScreenPreview() {
    GovUkTheme {
        HistoricalPaymentsScreen(
            benefitCode = "PIP",
            benefitName = "Personal Independence Payment",
            frequency = "Usually every 4 weeks",
            onUrlClick = {},
            onBack = {}
        )
    }
}
