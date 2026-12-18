@file:Suppress("MagicNumber")

package uk.gov.govuk.dwp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import uk.gov.govuk.design.ui.component.BodyRegularLabel
import uk.gov.govuk.design.ui.component.CardListItem
import uk.gov.govuk.design.ui.component.ConnectedButton
import uk.gov.govuk.design.ui.component.ConnectedButtonGroup
import uk.gov.govuk.design.ui.component.ListDivider
import uk.gov.govuk.design.ui.component.Title1BoldLabel
import uk.gov.govuk.design.ui.component.Title3BoldLabel
import uk.gov.govuk.design.ui.component.Title3RegularLabel
import uk.gov.govuk.design.ui.model.ButtonColours
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dwp.AwardDetailsUiState
import uk.gov.govuk.dwp.BenefitTypesUiState
import uk.gov.govuk.dwp.BenefitsViewModel
import uk.gov.govuk.dwp.PersonalDetailsUiState
import uk.gov.govuk.dwp.PersonalDetailsViewModel
import uk.gov.govuk.dwp.R
import uk.gov.govuk.dwp.data.remote.model.AwardBenefit
import uk.gov.govuk.dwp.data.remote.model.AwardData
import uk.gov.govuk.dwp.data.remote.model.AwardDetailsResponse
import uk.gov.govuk.dwp.data.remote.model.BenefitTypeResponse
import uk.gov.govuk.dwp.data.remote.model.Payment
import uk.gov.govuk.dwp.ui.component.UniversalCreditCard
import uk.gov.govuk.dwp.util.toDistanceInWordsFormat

@Composable
internal fun CurrentPaymentsRoute(
    onPaymentHistoryClick: (String) -> Unit,
    onPersonalDetailsClick: () -> Unit,
    launchBrowser: (url: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val personalDetailsViewModel: PersonalDetailsViewModel = hiltViewModel()
    val personalDetailsState by personalDetailsViewModel.uiState.collectAsStateWithLifecycle()
    val personalDetailsName = (personalDetailsState as? PersonalDetailsUiState.Success)?.details?.name

    val benefitsViewModel: BenefitsViewModel = hiltViewModel()
    val benefitTypesState by benefitsViewModel.benefitTypesState.collectAsStateWithLifecycle()
    val awardDetailsState by benefitsViewModel.awardDetailsState.collectAsStateWithLifecycle()

    val awardDetails = (awardDetailsState as? AwardDetailsUiState.Loaded)?.awardDetails
    val benefitTypes = (benefitTypesState as? BenefitTypesUiState.Loaded)?.benefitTypes

    if (awardDetails != null && benefitTypes != null) {
        val benefitType = benefitTypes.find { it.code.equals("UC", ignoreCase = true) }

        CurrentPaymentsScreen(
            awardDetails = awardDetails,
            benefitTypes = benefitTypes,
            onPaymentHistoryClick = onPaymentHistoryClick,
            personalDetailsName = personalDetailsName,
            onPersonalDetailsClick = onPersonalDetailsClick,
            onUrlClick = benefitType?.url?.let { url -> { launchBrowser(url) } },
            modifier = modifier
        )
    }
}

@Composable
internal fun CurrentPaymentsScreen(
    awardDetails: AwardDetailsResponse,
    benefitTypes: List<BenefitTypeResponse>,
    onPaymentHistoryClick: (String) -> Unit,
    personalDetailsName: String?,
    onPersonalDetailsClick: () -> Unit,
    onUrlClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier.fillMaxSize()
            .background(GovUkTheme.colourScheme.surfaces.chatBackground)
            .padding(top = GovUkTheme.spacing.medium)
    ) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = GovUkTheme.spacing.medium)
            ) {
                item {
                    var selectedTab by rememberSaveable { mutableStateOf(BenefitsTab.YOUR_BENEFITS) }
                    BenefitsToggleSwitch(
                        selectedTab = selectedTab,
                        onTabSelected = { selectedTab = it }
                    )
                }

                for (payment in awardDetails.data.upcoming.data) {
                    item {
                        val benefitCode = payment.amountsPerBenefitCode.first().benefitShortName
                        val benefitType = benefitTypes.find {
                            it.code.equals(benefitCode, ignoreCase = true)
                        }
                        val benefitName = benefitType?.name.orEmpty()
                        val benefitFrequency = benefitType?.frequency.orEmpty()

                        Row(modifier = Modifier.fillMaxWidth()) {
                            PaymentCard(
                                benefitName = benefitName,
                                benefitFrequency = benefitFrequency,
                                amount = payment.amount.toString(),
                                dueDate = LocalDate.parse(payment.dueDate), // Format: YYYY-MM-DD
                                benefitCode = benefitCode,
                                onPaymentHistoryClick = onPaymentHistoryClick
                            )
                        }
                    }
                    item {
                        Spacer(Modifier.height(24.dp))
                    }
                }

                if (onUrlClick != null) {
                    item {
                        UniversalCreditCard(onUrlClick = onUrlClick)
                        Spacer(Modifier.height(24.dp))
                    }
                }

                item {
                    PersonalDetailsCard(personalDetailsName, onPersonalDetailsClick)
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

internal enum class BenefitsTab {
    YOUR_BENEFITS,
    OTHER_BENEFITS
}

@Composable
internal fun BenefitsToggleSwitch(
    selectedTab: BenefitsTab,
    onTabSelected: (BenefitsTab) -> Unit,
    modifier: Modifier = Modifier
) {
    CardListItem(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = GovUkTheme.spacing.medium),
        drawDivider = false
    ) {
        ConnectedButtonGroup(
            firstText = stringResource(R.string.dwp_payments_your_benefits),
            secondText = stringResource(R.string.dwp_payments_other_benefits),
            activeButton = when (selectedTab) {
                BenefitsTab.YOUR_BENEFITS -> ConnectedButton.FIRST
                BenefitsTab.OTHER_BENEFITS -> ConnectedButton.SECOND
            },
            onActiveStateChange = { button ->
                onTabSelected(
                    when (button) {
                        ConnectedButton.FIRST -> BenefitsTab.YOUR_BENEFITS
                        ConnectedButton.SECOND -> BenefitsTab.OTHER_BENEFITS
                    }
                )
            },
            modifier = Modifier.padding(GovUkTheme.spacing.medium),
            colours = ButtonColours(
                containerActive = GovUkTheme.colourScheme.surfaces.connectedButtonGroupActive,
                containerInactive = GovUkTheme.colourScheme.surfaces.connectedButtonGroupInactive,
                containerFocused = GovUkTheme.colourScheme.surfaces.focused
            )
        )
    }
}

@Composable
internal fun PaymentCard(
    benefitName: String,
    benefitFrequency: String,
    amount: String,
    dueDate: LocalDate,
    benefitCode: String,
    onPaymentHistoryClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = GovUkTheme.colourScheme.surfaces.cardDefault
        )
    ) {
        PaymentHeader(text = benefitName)
        PaymentFrequency(text = benefitFrequency)
        PaymentAmount(amount = amount)
        PaymentDate(dueDate = dueDate)
        PaymentHistory(onClick = { onPaymentHistoryClick(benefitCode) })
    }
}

@Composable
private fun PaymentHeader(
    text: String,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth()
            .padding(start = GovUkTheme.spacing.medium, end = GovUkTheme.spacing.medium, top = GovUkTheme.spacing.medium),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Title1BoldLabel(
            text = text,
            color = GovUkTheme.colourScheme.textAndIcons.primary,
            modifier = Modifier.weight(1f)
        )

        Box(
            modifier = Modifier
                .size(40.dp)
                .background(
                    color = GovUkTheme.colourScheme.surfaces.primary,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            IconButton(
                onClick = { expanded = true },
                enabled = true,
                colors = IconButtonColors(
                    containerColor = GovUkTheme.colourScheme.surfaces.primary,
                    contentColor = GovUkTheme.colourScheme.textAndIcons.primaryInverse,
                    disabledContainerColor = GovUkTheme.colourScheme.surfaces.primary,
                    disabledContentColor = GovUkTheme.colourScheme.textAndIcons.primaryInverse
                ),
                modifier = modifier
                    .clip(RoundedCornerShape(60.dp))
                    .height(36.dp)
                    .width(36.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.outline_more_vert_24),
                    contentDescription = "",
                    modifier = Modifier.padding(all = GovUkTheme.spacing.small)
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                offset = DpOffset(x = 0.dp, y = -0.dp),
                shape = RoundedCornerShape(34.dp),
                containerColor = Color(0xFFF5F5F5),
                modifier = modifier
                    .padding(GovUkTheme.spacing.medium)
                    .width(250.dp)
            ) {
                MenuItem(
                    onClick = {
                        expanded = false
                    },
                    buttonText = stringResource(R.string.dwp_payments_menu_info_not_avail),
                    modifier = Modifier
                )

                MenuItem(
                    onClick = {
                        expanded = false
                    },
                    buttonText = stringResource(R.string.dwp_payments_menu_benefit_not_shown),
                    modifier = Modifier
                )

                MenuItem(
                    onClick = {
                        expanded = false
                    },
                    buttonText = stringResource(R.string.dwp_payments_menu_chat),
                    modifier = Modifier
                )
            }
        }
    }
}

@Composable
private fun MenuItem(
    onClick: () -> Unit,
    buttonText: String,
    modifier: Modifier = Modifier
) {
    DropdownMenuItem(
        text = {
            Text(
                text = buttonText,
                style = GovUkTheme.typography.bodyRegular
            )
        },
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun PaymentFrequency(
    text: String,
    modifier: Modifier = Modifier
) {
    Title3RegularLabel(
        text = text,
        color = GovUkTheme.colourScheme.textAndIcons.secondary,
        modifier = modifier.padding(
            horizontal = GovUkTheme.spacing.medium
        )
    )
}

@Composable
private fun PaymentAmount(
    amount: String,
    modifier: Modifier = Modifier
) {
    Title3BoldLabel(
        text = "£$amount",
        color = GovUkTheme.colourScheme.textAndIcons.primary,
        modifier = modifier.padding(start = GovUkTheme.spacing.medium, end = GovUkTheme.spacing.medium, top = GovUkTheme.spacing.large)
    )
}

@Composable
private fun PaymentDate(
    dueDate: LocalDate,
    modifier: Modifier = Modifier
) {
    BodyRegularLabel(
        text = LocalDate.now().toDistanceInWordsFormat(dueDate),
        color = GovUkTheme.colourScheme.textAndIcons.primary,
        modifier = modifier.padding(start = GovUkTheme.spacing.medium, end = GovUkTheme.spacing.medium, bottom = 12.dp)
    )
}

@Composable
private fun PaymentHistory(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ListDivider(
        modifier = modifier.fillMaxWidth().padding(horizontal = GovUkTheme.spacing.medium)
    )

    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(
                start = GovUkTheme.spacing.medium,
                end = GovUkTheme.spacing.medium,
                top = 12.dp,
                bottom = 12.dp
            )
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BodyRegularLabel(
            text = stringResource(R.string.dwp_payments_payment_history),
            color = GovUkTheme.colourScheme.textAndIcons.secondary,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.outline_keyboard_arrow_right_24),
                contentDescription = "",
                tint = GovUkTheme.colourScheme.surfaces.primary
            )
        }
    }
}

private fun awardDetailsResponse(): AwardDetailsResponse = AwardDetailsResponse(
    status = "",
    statusCode = "",
    data = AwardData(
        lastIssued = Payment(
            status = "",
            statusCode = "",
            data = emptyList()
        ),
        upcoming = Payment(
            status = "",
            statusCode = "",
            data = emptyList()
        ),
        awardDetail = AwardBenefit(
            status = "",
            statusCode = "",
            data = emptyList()
        )
    )
)

@PreviewLightDark
@Composable
internal fun CurrentPaymentsScreenPreview() {
    GovUkTheme {
        CurrentPaymentsScreen(
            awardDetails = awardDetailsResponse(),
            benefitTypes = emptyList(),
            onPaymentHistoryClick = {},
            personalDetailsName = null,
            onPersonalDetailsClick = {},
            onUrlClick = { },
            modifier = Modifier.background(GovUkTheme.colourScheme.surfaces.background)
        )
    }
}

@Composable
internal fun PersonalDetailsCard(
    name: String?,
    onClick: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Title3BoldLabel(text = stringResource(R.string.dwp_personal_details))
        Spacer(Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick),
            colors = CardDefaults.cardColors(containerColor = GovUkTheme.colourScheme.surfaces.cardDefault)
        ) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                BodyRegularLabel(text = name ?: "", modifier = Modifier.padding(vertical = 16.dp))
                ListDivider()
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    BodyRegularLabel(
                        text = stringResource(R.string.dwp_view_personal_details),
                        modifier = Modifier.weight(1f),
                        color = GovUkTheme.colourScheme.textAndIcons.link
                    )
                    Icon(
                        painterResource(R.drawable.outline_keyboard_arrow_right_24),
                        contentDescription = null,
                        tint = GovUkTheme.colourScheme.textAndIcons.link
                    )
                }
            }
        }
    }
}
