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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import uk.gov.govuk.data.identity.model.ServiceLinkStatus
import uk.gov.govuk.design.ui.component.SmallVerticalSpacer
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dwp.AwardDetailsUiState
import uk.gov.govuk.dwp.BenefitTypesUiState
import uk.gov.govuk.dwp.BenefitsViewModel
import uk.gov.govuk.dwp.DwpLinkWidgetViewModel
import uk.gov.govuk.dwp.PersonalDetailsUiState
import uk.gov.govuk.dwp.PersonalDetailsViewModel
import uk.gov.govuk.dwp.data.remote.model.AwardDetailsResponse
import uk.gov.govuk.dwp.data.remote.model.BenefitTypeResponse
import uk.gov.govuk.dwp.ui.component.DwpLinkCard
import uk.gov.govuk.dwp.ui.component.UniversalCreditCard

@Composable
fun DwpLinkHeader(
    onActionClick: () -> Unit,
    onShowTopicContent: (Boolean) -> Unit = {},
    onPaymentHistoryClick: (String) -> Unit,
    onPersonalDetailsClick: () -> Unit = {},
    launchBrowser: (url: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val benefitsViewModel: BenefitsViewModel = hiltViewModel()
    val benefitTypesState by benefitsViewModel.benefitTypesState.collectAsStateWithLifecycle()
    val awardDetailsState by benefitsViewModel.awardDetailsState.collectAsStateWithLifecycle()

    val viewModel: DwpLinkWidgetViewModel = hiltViewModel()
    val state by viewModel.dwpState.collectAsState(initial = ServiceLinkStatus.CHECKING)

    val awardDetails = (awardDetailsState as? AwardDetailsUiState.Loaded)?.awardDetails
    val benefitTypes = (benefitTypesState as? BenefitTypesUiState.Loaded)?.benefitTypes

    if (awardDetails != null && benefitTypes != null) {
        DwpLinkHeaderContent(
            awardDetails = awardDetails,
            benefitTypes = benefitTypes,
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
}

@Composable
internal fun DwpLinkHeaderContent(
    awardDetails: AwardDetailsResponse,
    benefitTypes: List<BenefitTypeResponse>,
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
                        awardDetails = awardDetails,
                        benefitTypes = benefitTypes,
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
    awardDetails: AwardDetailsResponse,
    benefitTypes: List<BenefitTypeResponse>,
    onPaymentHistoryClick: (String) -> Unit,
    onPersonalDetailsClick: () -> Unit,
    launchBrowser: (url: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val personalDetailsViewModel: PersonalDetailsViewModel = hiltViewModel()
    val personalDetailsState by personalDetailsViewModel.uiState.collectAsStateWithLifecycle()
    val personalName = (personalDetailsState as? PersonalDetailsUiState.Success)?.details?.name
    val benefitType = benefitTypes
        .find { it.code.equals("UC", ignoreCase = true) }
    val benefitUrl = benefitType?.url

    Column(modifier = modifier) {
        for (payment in awardDetails.upcoming?.data.orEmpty()) {
            val benefitCode = payment.amountsPerBenefitCode.firstOrNull()?.benefitShortName ?: continue
            val benefitType = benefitTypes.find {
                it.code.equals(benefitCode, ignoreCase = true)
            }
            val benefitName = benefitType?.name.orEmpty()
            val benefitFrequency = benefitType?.frequency.orEmpty()

            Row(modifier = Modifier.fillMaxWidth()) {
                val benefitName = benefitName
                val benefitFrequency = benefitFrequency
                val benefitCode = benefitCode

                PaymentCard(
                    benefitName = benefitName,
                    benefitFrequency = benefitFrequency,
                    amount = payment.amount.toString(),
                    dueDate = LocalDate.parse(payment.dueDate),
                    benefitCode = benefitCode,
                    onPaymentHistoryClick = onPaymentHistoryClick
                )
            }
            Spacer(Modifier.height(GovUkTheme.spacing.large))
        }

        if (!benefitUrl.isNullOrEmpty()) {
            UniversalCreditCard(onUrlClick = { launchBrowser(benefitUrl) })
            Spacer(Modifier.height(GovUkTheme.spacing.large))
        }

        PersonalDetailsCard(name = personalName, onClick = onPersonalDetailsClick)
        Spacer(Modifier.height(GovUkTheme.spacing.large))
    }
}
