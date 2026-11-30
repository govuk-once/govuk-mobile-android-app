package uk.gov.govuk.dwp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import uk.gov.govuk.design.ui.component.BodyBoldLabel
import uk.gov.govuk.design.ui.component.BodyRegularLabel
import uk.gov.govuk.design.ui.component.ListDivider
import uk.gov.govuk.design.ui.component.Title1BoldLabel
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dwp.R
import uk.gov.govuk.dwp.util.convert
import uk.gov.govuk.dwp.util.historicalPayments

private const val PAGE_SIZE = 5

@Composable
internal fun HistoricalPaymentsScreen(
    benefitCode: String,
    benefitName: String,
    frequency: String,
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
        LazyColumn(Modifier.weight(1f).padding(horizontal = GovUkTheme.spacing.medium)) {
            item {
                Title1BoldLabel(
                    text = stringResource(R.string.dwp_payments_payment_history),
                    modifier = Modifier.padding(bottom = GovUkTheme.spacing.medium).semantics { heading() }
                )
                BodyRegularLabel(
                    text = stringResource(R.string.dwp_history_payment_type, benefitName, benefitCode, frequency),
                    modifier = Modifier.padding(bottom = 48.dp)
                )
            }
            if (payments.isEmpty()) {
                item { BodyRegularLabel(text = stringResource(R.string.dwp_history_empty)) }
            } else {
                item {
                    PaymentHistoryRow {
                        BodyBoldLabel(stringResource(R.string.dwp_history_date), modifier = Modifier.weight(1f))
                        BodyBoldLabel(stringResource(R.string.dwp_history_amount), textAlign = TextAlign.End)
                    }
                }
                items(payments.take(visibleCount)) { payment ->
                    PaymentHistoryRow {
                        BodyRegularLabel(payment.translatedDueDate, modifier = Modifier.weight(1f))
                        BodyRegularLabel("£${payment.amount.toDouble().convert()}", textAlign = TextAlign.End)
                    }
                }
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

@PreviewLightDark
@Composable
internal fun HistoricalPaymentsScreenPreview() {
    GovUkTheme {
        HistoricalPaymentsScreen(
            benefitCode = "PIP",
            benefitName = "Personal Independence Payment",
            frequency = "Usually every 4 weeks"
        )
    }
}
