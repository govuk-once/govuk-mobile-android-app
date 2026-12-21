package uk.gov.govuk.dwp.ui

import androidx.compose.foundation.background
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
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uk.gov.govuk.data.extension.toLocalDateOrNull
import uk.gov.govuk.design.ui.component.BodyBoldLabel
import uk.gov.govuk.design.ui.component.BodyRegularLabel
import uk.gov.govuk.design.ui.component.FullScreenHeader
import uk.gov.govuk.design.ui.component.ListDivider
import uk.gov.govuk.design.ui.model.HeaderDismissStyle
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dwp.BenefitTypesUiState
import uk.gov.govuk.dwp.BenefitsViewModel
import uk.gov.govuk.dwp.PaymentsQueryUiState
import uk.gov.govuk.dwp.R
import uk.gov.govuk.dwp.data.remote.model.PaymentsQueryResponse
import uk.gov.govuk.dwp.ui.component.BenefitLinkCard
import uk.gov.govuk.dwp.util.convert
import uk.gov.govuk.dwp.util.paginatePaymentHistory
import uk.gov.govuk.dwp.util.toSummaryDisplayFormat

@Composable
internal fun HistoricalPaymentsRoute(
    benefitCode: String,
    launchBrowser: (url: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: BenefitsViewModel = hiltViewModel()
    val benefitTypesState by viewModel.benefitTypesState.collectAsStateWithLifecycle()
    val paymentsQueryState by viewModel.paymentsQueryState.collectAsStateWithLifecycle()

    val paymentHistory = (paymentsQueryState as? PaymentsQueryUiState.Loaded)
        ?.paymentsQuery.orEmpty()
    val benefitTypes = (benefitTypesState as? BenefitTypesUiState.Loaded)?.benefitTypes

    if (benefitTypes != null) {
        val benefitType = benefitTypes.find { it.code.equals(benefitCode, ignoreCase = true) }

        HistoricalPaymentsScreen(
            benefitCode = benefitCode,
            benefitName = benefitType?.name.orEmpty(),
            benefitFrequency = benefitType?.frequency.orEmpty(),
            onUrlClick = benefitType?.url?.let { url -> { launchBrowser(url) } },
            onBack = onBack,
            paymentHistory = paymentHistory,
            modifier = modifier
        )
    }
}

@Composable
internal fun HistoricalPaymentsScreen(
    benefitCode: String,
    benefitName: String,
    benefitFrequency: String,
    onUrlClick: (() -> Unit)?,
    onBack: () -> Unit,
    paymentHistory: List<PaymentsQueryResponse>,
    modifier: Modifier = Modifier
) {
    val pages = remember(benefitCode, paymentHistory) {
        paginatePaymentHistory(benefitCode, paymentHistory)
    }

    var pageIndex by rememberSaveable(benefitCode) { mutableIntStateOf(0) }
    val pageCount = pages.size
    val currentPageIndex = pageIndex.coerceAtMost(pages.lastIndex.coerceAtLeast(0))
    val currentPayments = pages.getOrNull(currentPageIndex).orEmpty()
    val benefitLabel = if (benefitName.isBlank()) {
        benefitCode
    } else {
        stringResource(R.string.dwp_history_benefit_label, benefitName, benefitCode)
    }
    val listState = rememberLazyListState()

    LaunchedEffect(benefitCode, currentPageIndex) {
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

        Column(
            modifier = Modifier.padding(
                bottom = 48.dp,
                start = GovUkTheme.spacing.medium,
                end = GovUkTheme.spacing.medium
            )
        ) {
            BodyRegularLabel(text = stringResource(R.string.dwp_history_payment_type, benefitLabel))
            if (benefitFrequency.isNotBlank()) {
                BodyRegularLabel(text = benefitFrequency)
            }
        }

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
                        BodyRegularLabel(
                            payment.dueDate.toLocalDateOrNull()?.toSummaryDisplayFormat() ?: "",
                            modifier = Modifier.weight(1f)
                        )
                        BodyRegularLabel("£${payment.amount.toDouble().convert()}", textAlign = TextAlign.End)
                    }
                }
                if (pageCount > 1) {
                    item {
                        PaymentHistoryPagination(
                            pageCount = pageCount,
                            currentPage = currentPageIndex,
                            onPageSelected = { index ->
                                if (index == currentPageIndex) {
                                    listState.requestScrollToItem(0)
                                } else {
                                    pageIndex = index
                                }
                            }
                        )
                    }
                } else {
                    item { Spacer(Modifier.height(GovUkTheme.spacing.large)) }
                }
            }

            if (onUrlClick != null) {
                item {
                    BenefitLinkCard(
                        linkText = stringResource(R.string.dwp_history_payment_guidance, benefitLabel),
                        containerColor = GovUkTheme.colourScheme.surfaces.chatBackground,
                        onUrlClick = onUrlClick
                    )
                }
            }

            item {
                Spacer(Modifier.height(GovUkTheme.spacing.large))
            }
        }
    }
}

@Composable
internal fun PaymentHistoryPagination(
    pageCount: Int,
    currentPage: Int,
    onPageSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = GovUkTheme.spacing
    val linkColour = GovUkTheme.colourScheme.textAndIcons.link
    FlowRow(
        modifier = modifier.fillMaxWidth().padding(vertical = spacing.medium).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(spacing.small, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        PaymentHistoryPageButton(
            text = stringResource(R.string.dwp_history_previous),
            enabled = currentPage > 0,
            onClick = { onPageSelected(currentPage - 1) }
        )
        repeat(pageCount) { index ->
            val isCurrentPage = index == currentPage
            val pageNumber = index + 1
            val pageLabel = stringResource(R.string.dwp_history_page, pageNumber)
            Box(
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .selectable(
                        selected = isCurrentPage,
                        role = Role.Button,
                        onClick = { onPageSelected(index) }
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
            enabled = currentPage < pageCount - 1,
            onClick = { onPageSelected(currentPage + 1) }
        )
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

@PreviewLightDark
@Composable
internal fun HistoricalPaymentsScreenPreview() {
    GovUkTheme {
        HistoricalPaymentsScreen(
            benefitCode = "PIP",
            benefitName = "Personal Independence Payment",
            benefitFrequency = "Usually every 4 weeks",
            onUrlClick = {},
            onBack = {},
            paymentHistory = emptyList()
        )
    }
}
