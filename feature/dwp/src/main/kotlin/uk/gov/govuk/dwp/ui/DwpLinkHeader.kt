package uk.gov.govuk.dwp.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import uk.gov.govuk.data.identity.model.ServiceLinkStatus
import uk.gov.govuk.design.ui.component.SmallVerticalSpacer
import uk.gov.govuk.dwp.DwpLinkWidgetViewModel
import uk.gov.govuk.dwp.PersonalDetailsUiState
import uk.gov.govuk.dwp.PersonalDetailsViewModel
import uk.gov.govuk.dwp.ui.component.DwpLinkCard
import uk.gov.govuk.dwp.ui.component.UniversalCreditCard
import uk.gov.govuk.dwp.util.benefitFrequencyContentItem
import uk.gov.govuk.dwp.util.getBenefitLink
import uk.gov.govuk.dwp.util.latestUpcomingPayments

@Composable
fun DwpLinkHeader(
    onActionClick: () -> Unit,
    onShowTopicContent: (Boolean) -> Unit = {},
    onPaymentHistoryClick: (String) -> Unit,
    onPersonalDetailsClick: () -> Unit = {},
    launchBrowser: (url: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: DwpLinkWidgetViewModel = hiltViewModel()
    val state by viewModel.dwpState.collectAsState(initial = ServiceLinkStatus.CHECKING)
    DwpLinkHeaderContent(
        state = state,
        onActionClick = {
            onActionClick()
        },
        onShowTopicContent = onShowTopicContent,
        onPaymentHistoryClick = onPaymentHistoryClick,
        onPersonalDetailsClick = onPersonalDetailsClick,
        launchBrowser = launchBrowser,
        modifier = modifier
    )
}

@Composable
internal fun DwpLinkHeaderContent(
    state: ServiceLinkStatus,
    onActionClick: (String) -> Unit,
    onShowTopicContent: (Boolean) -> Unit = {},
    onPaymentHistoryClick: (String) -> Unit,
    onPersonalDetailsClick: () -> Unit = {},
    launchBrowser: (url: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isLinked = state == ServiceLinkStatus.LINKED
    var selectedTab by rememberSaveable { mutableStateOf(BenefitsTab.YOUR_BENEFITS) }

    LaunchedEffect(isLinked, selectedTab) {
        onShowTopicContent(!isLinked || selectedTab == BenefitsTab.OTHER_BENEFITS)
    }

    Column(modifier = modifier) {
        when (state) {
            ServiceLinkStatus.LINKED -> {
                BenefitsToggleSwitch(
                    selectedTab = selectedTab,
                    onTabSelected = { selectedTab = it }
                )

                if (selectedTab == BenefitsTab.YOUR_BENEFITS) {
                    BenefitsPaymentsContent(
                        onPaymentHistoryClick = onPaymentHistoryClick,
                        onPersonalDetailsClick = onPersonalDetailsClick,
                        launchBrowser = launchBrowser
                    )
                }
            }

            else -> {
                DwpLinkCard(state = state, onActionClick = onActionClick)
                SmallVerticalSpacer()
            }
        }
    }
}

@Composable
private fun BenefitsPaymentsContent(
    onPaymentHistoryClick: (String) -> Unit,
    onPersonalDetailsClick: () -> Unit,
    launchBrowser: (url: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val personalDetailsViewModel: PersonalDetailsViewModel = hiltViewModel()
    val personalDetailsState by personalDetailsViewModel.uiState.collectAsStateWithLifecycle()
    val personalName = (personalDetailsState as? PersonalDetailsUiState.Success)?.details?.name
    val latestUpcomingPayments = latestUpcomingPayments().data.upcoming
    val benefitFrequency = benefitFrequencyContentItem()
    val benefitUrl = getBenefitLink("UC")

    Column(modifier = modifier) {
        for (payment in latestUpcomingPayments.data) {
            Row(modifier = Modifier.fillMaxWidth()) {
                val benefitName = payment.amountsPerBenefitCode.first().benefitName
                val frequency = benefitFrequency[benefitName] ?: ""
                val benefitCode = payment.amountsPerBenefitCode.first().benefitShortName

                PaymentCard(
                    benefitName = benefitName,
                    frequency = frequency,
                    amount = payment.amount,
                    dueDate = LocalDate.parse(payment.dueDate),
                    benefitCode = benefitCode,
                    onPaymentHistoryClick = onPaymentHistoryClick
                )
            }
            Spacer(Modifier.height(24.dp))
        }

        if (benefitUrl != null) {
            UniversalCreditCard(onUrlClick = { launchBrowser(benefitUrl) })
            Spacer(Modifier.height(24.dp))
        }

        PersonalDetailsCard(name = personalName, onClick = onPersonalDetailsClick)
        Spacer(Modifier.height(24.dp))
    }
}
