package uk.gov.govuk.dwp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
import uk.gov.govuk.dwp.data.remote.model.PaymentsQueryData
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
    modifier: Modifier = Modifier,
    paymentHistory: List<PaymentsQueryData> = remember { historicalPayments().data }
) {
    val pages = remember(benefitCode, paymentHistory) {
        paymentHistory
            .filter { it.benefitShortName == benefitCode }
            .sortedByDescending { it.dueDate }
            .chunked(PAGE_SIZE)
    }

    var pageIndex by rememberSaveable(benefitCode) { mutableIntStateOf(0) }
    val pageCount = pages.size
    val currentPageIndex = pageIndex.coerceAtMost(pages.lastIndex.coerceAtLeast(0))
    val currentPayments = pages.getOrNull(currentPageIndex).orEmpty()
    val listState = rememberLazyListState()

    LaunchedEffect(benefitCode, currentPageIndex) {
        pageIndex = currentPageIndex
        listState.scrollToItem(0)
    }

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
            state = listState,
            modifier = Modifier.weight(1f)
                .fillMaxSize()
                .padding(horizontal = GovUkTheme.spacing.medium)
        ) {
            if (currentPayments.isEmpty()) {
                item { BodyRegularLabel(text = stringResource(R.string.dwp_history_empty)) }
            } else {
                item {
                    PaymentHistoryRow {
                        BodyBoldLabel(stringResource(R.string.dwp_history_date), modifier = Modifier.weight(1f))
                        BodyBoldLabel(stringResource(R.string.dwp_history_amount), textAlign = TextAlign.End)
                    }
                }
                items(currentPayments) { payment ->
                    PaymentHistoryRow {
                        BodyRegularLabel(payment.translatedDueDate, modifier = Modifier.weight(1f))
                        BodyRegularLabel("£${payment.awardAmount.toDouble().convert()}", textAlign = TextAlign.End)
                    }
                }
                item {
                    if (pageCount > 1) {
                        val spacing = GovUkTheme.spacing
                        val linkColour = GovUkTheme.colourScheme.textAndIcons.link
                        FlowRow(
                            modifier = Modifier.fillMaxWidth().padding(vertical = spacing.medium).selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.small, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(spacing.small),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            PaymentHistoryPageButton(
                                text = stringResource(R.string.dwp_history_previous),
                                enabled = currentPageIndex > 0,
                                onClick = { pageIndex = currentPageIndex - 1 }
                            )
                            repeat(pageCount) { index ->
                                val isCurrentPage = index == currentPageIndex
                                val pageNumber = index + 1
                                val pageLabel = stringResource(R.string.dwp_history_page, pageNumber)
                                Box(
                                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .selectable(
                                            selected = isCurrentPage,
                                            role = Role.Button,
                                            onClick = {
                                                if (isCurrentPage) listState.requestScrollToItem(0) else pageIndex = index
                                            }
                                        )
                                        .semantics { contentDescription = pageLabel },
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    if (isCurrentPage) {
                                        BodyBoldLabel(text = pageNumber.toString(), color = linkColour)
                                    } else {
                                        BodyRegularLabel(text = pageNumber.toString(), color = linkColour)
                                    }
                                }
                            }
                            PaymentHistoryPageButton(
                                text = stringResource(R.string.dwp_history_next),
                                enabled = currentPageIndex < pages.lastIndex,
                                onClick = { pageIndex = currentPageIndex + 1 }
                            )
                        }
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
private fun PaymentHistoryPageButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colours = GovUkTheme.colourScheme.textAndIcons
    TextButton(
        onClick = onClick,
        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(
            contentColor = colours.link,
            disabledContentColor = colours.buttonSecondaryDisabled
        ),
        contentPadding = PaddingValues(0.dp)
    ) {
        BodyRegularLabel(
            text = text,
            modifier = Modifier.sizeIn(minWidth = ButtonDefaults.MinWidth),
            color = LocalContentColor.current,
            textAlign = TextAlign.End
        )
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
