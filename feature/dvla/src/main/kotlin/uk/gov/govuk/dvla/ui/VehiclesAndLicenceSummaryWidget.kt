package uk.gov.govuk.dvla.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import uk.gov.govuk.design.ui.component.CentredCardWithIcon
import uk.gov.govuk.design.ui.component.ConnectedButton.FIRST as VehiclesButton
import uk.gov.govuk.design.ui.component.ConnectedButton.SECOND as LicenceButton
import uk.gov.govuk.design.ui.component.ConnectedButtonGroup
import uk.gov.govuk.design.ui.component.ExtraLargeVerticalSpacer
import uk.gov.govuk.design.ui.component.FootnoteRegularLabel
import uk.gov.govuk.design.ui.component.LargeVerticalSpacer
import uk.gov.govuk.design.ui.component.LoaderCard
import uk.gov.govuk.design.ui.component.MediumVerticalSpacer
import uk.gov.govuk.design.ui.component.SmallVerticalSpacer
import uk.gov.govuk.design.ui.model.AccessibleString
import uk.gov.govuk.design.ui.model.ButtonColours
import uk.gov.govuk.design.ui.model.StatusListItemIconStyle
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dvla.R
import uk.gov.govuk.dvla.VehiclesAndLicenceSummaryViewModel
import uk.gov.govuk.dvla.ui.component.AddVehicleListItem
import uk.gov.govuk.dvla.ui.component.CheckVehicleContent
import uk.gov.govuk.dvla.ui.component.DrivingCategoriesSection
import uk.gov.govuk.dvla.ui.component.DrivingRecordSection
import uk.gov.govuk.dvla.ui.component.LicenceDisqualifiedCard
import uk.gov.govuk.dvla.ui.component.LicenceNotAvailableCard
import uk.gov.govuk.dvla.ui.component.LicenceRevokedForMedicalReasonsCard
import uk.gov.govuk.dvla.ui.component.LicenceSummaryCard
import uk.gov.govuk.dvla.ui.component.NoLicenceCard
import uk.gov.govuk.dvla.ui.component.SummaryErrorCard
import uk.gov.govuk.dvla.ui.component.VehicleSummaryCard
import uk.gov.govuk.dvla.ui.model.DrivingView
import uk.gov.govuk.dvla.ui.model.LicenceSummaryUiModel
import uk.gov.govuk.dvla.ui.model.LicenceSummaryUiState
import uk.gov.govuk.dvla.ui.model.MenuAction
import uk.gov.govuk.dvla.ui.model.OverflowMenuItem
import uk.gov.govuk.dvla.ui.model.StatusRowUiModel
import uk.gov.govuk.dvla.ui.model.StatusUiModel
import uk.gov.govuk.dvla.ui.model.UiState
import uk.gov.govuk.dvla.ui.model.UrlModel
import uk.gov.govuk.dvla.ui.model.VehicleSummaryUiModel
import uk.gov.govuk.dvla.ui.model.VehiclesSummaryUiState

@Composable
fun VehiclesAndLicenceSummaryWidget(
    launchBrowser: (String) -> Unit,
    onVehicleDetailsClick: (vehicleId: Int) -> Unit,
    onDrivingCategoriesClick: () -> Unit,
    modifier: Modifier = Modifier,
    vehiclesFooter: @Composable () -> Unit = {}
) {
    val viewModel: VehiclesAndLicenceSummaryViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsState()

    Column(modifier = modifier) {
        when (val currentState = state) {
            is UiState.Hidden -> {
                SmallVerticalSpacer()
                vehiclesFooter() // content to be shown even if not linked (eg check vehicle)
            }

            is UiState.Error -> {
                AccountError(
                    onClick = { text ->
                        launchBrowser(currentState.fallbackUrl.urlToOpen)
                        viewModel.onExternalButtonClicked(
                            text,
                            currentState.fallbackUrl.originalUrl
                        )
                    }
                )
                ExtraLargeVerticalSpacer()
                vehiclesFooter()
            }

            is UiState.Default -> {
                val activeButtonState = when (currentState.drivingView) {
                    DrivingView.VEHICLES -> VehiclesButton
                    DrivingView.LICENCE -> LicenceButton
                }

                SmallVerticalSpacer()

                ConnectedButtonGroup(
                    firstText = stringResource(R.string.vehicles),
                    secondText = stringResource(R.string.licence),
                    activeButton = activeButtonState,
                    onActiveStateChange = { button ->
                        when (button) {
                            VehiclesButton -> viewModel.onVehiclesSelected()
                            LicenceButton -> viewModel.onLicenceSelected()
                        }
                    },
                    colours = ButtonColours(
                        containerActive = GovUkTheme.colourScheme.surfaces.connectedButtonGroupActive,
                        containerInactive = GovUkTheme.colourScheme.surfaces.list,
                        containerFocused = GovUkTheme.colourScheme.surfaces.focused
                    )
                )

                MediumVerticalSpacer()

                val context = LocalContext.current
                val hapticFeedback = LocalHapticFeedback.current
                val licenceClipboardLabel =
                    stringResource(R.string.clipboard_data_label_licence_number)
                val handleMenuItemClick: (OverflowMenuItem) -> Unit = { item ->
                    when (val action = item.action) {
                        is MenuAction.WebLink -> {
                            viewModel.onMenuItemClicked(
                                text = item.text.displayText,
                                url = action.url
                            )
                            launchBrowser(action.url)
                        }

                        is MenuAction.ClipboardCopy -> {
                            viewModel.onCopyLicenceMenuOptionClicked()
                            action.textToCopy.copyToClipboard(
                                context,
                                licenceClipboardLabel,
                                hapticFeedback
                            )
                        }
                    }
                }

                when (currentState.drivingView) {
                    DrivingView.VEHICLES -> {
                        val addVehicleUrl = viewModel.dvlaUrls?.addVehicle

                        VehiclesViewContent(
                            launchBrowser = { text, url ->
                                launchBrowser(url.urlToOpen)
                                viewModel.onExternalButtonClicked(text, url.originalUrl)
                            },
                            onVehicleDetailsClick = { text, vehicleId ->
                                viewModel.onButtonClicked(text)
                                onVehicleDetailsClick(vehicleId)
                            },
                            vehiclesState = currentState.vehiclesState,
                            onMenuItemClick = handleMenuItemClick,
                            onAddVehiclesClick = addVehicleUrl?.let { url ->
                                { label ->
                                    viewModel.onAddVehiclesClicked(label, url)
                                    launchBrowser(url)
                                }
                            },
                            onAddAnotherVehicleClick = addVehicleUrl?.let { url ->
                                { label ->
                                    viewModel.onAddAnotherVehicleClicked(label, url)
                                    launchBrowser(url)
                                }
                            },
                            modifier = modifier
                        )

                        ExtraLargeVerticalSpacer()
                        vehiclesFooter()
                    }

                    DrivingView.LICENCE -> {
                        LicenceViewContent(
                            launchBrowser = { text, url ->
                                launchBrowser(url.urlToOpen)
                                viewModel.onExternalButtonClicked(text, url.originalUrl)
                            },
                            licenceState = currentState.licenceState,
                            onMenuItemClick = handleMenuItemClick,
                            onLicenceNumberLongClick = { licenceNumber ->
                                licenceNumber.copyToClipboard(
                                    context = context,
                                    label = licenceClipboardLabel,
                                    hapticFeedback = hapticFeedback
                                )
                                viewModel.onLicenceNumberLongPressed()
                            },
                            onCategoriesClick = { text ->
                                viewModel.onButtonClicked(text)
                                onDrivingCategoriesClick()
                            },
                            modifier = modifier
                        )
                    }
                }
            }
        }

        LargeVerticalSpacer()
    }
}

@Composable
private fun VehiclesViewContent(
    launchBrowser: (text: String, url: UrlModel) -> Unit,
    onVehicleDetailsClick: (text: String, vehicleId: Int) -> Unit,
    vehiclesState: VehiclesSummaryUiState,
    onMenuItemClick: (OverflowMenuItem) -> Unit,
    onAddVehiclesClick: ((String) -> Unit)?,
    onAddAnotherVehicleClick: ((String) -> Unit)?,
    modifier: Modifier = Modifier
) {
    when (vehiclesState) {
        is VehiclesSummaryUiState.Loading -> VehiclesAndLicenceSummaryLoading(modifier)
        is VehiclesSummaryUiState.Error -> VehicleSummaryError(onClick = { text ->
            launchBrowser(text, vehiclesState.fallbackUrl)
        })

        is VehiclesSummaryUiState.Success -> {
            if (vehiclesState.vehicles.isEmpty()) {
                if (onAddVehiclesClick != null) {
                    VehiclesSummaryEmpty(
                        onAddVehiclesClick = onAddVehiclesClick,
                        modifier = modifier
                    )
                }
            } else {
                VehiclesSummarySuccess(
                    launchBrowser = launchBrowser,
                    vehicles = vehiclesState.vehicles,
                    onAddVehicleClick = onAddAnotherVehicleClick,
                    onVehicleDetailsClick = onVehicleDetailsClick,
                    onMenuItemClick = onMenuItemClick,
                    modifier = modifier
                )
            }
        }
    }
}

@Composable
internal fun LicenceViewContent(
    launchBrowser: (text: String, url: UrlModel) -> Unit,
    licenceState: LicenceSummaryUiState,
    onMenuItemClick: (OverflowMenuItem) -> Unit,
    onLicenceNumberLongClick: (String) -> Unit,
    onCategoriesClick: (text: String) -> Unit,
    modifier: Modifier = Modifier
) {
    when (licenceState) {
        is LicenceSummaryUiState.Loading -> VehiclesAndLicenceSummaryLoading(modifier)

        is LicenceSummaryUiState.Error -> LicenceSummaryError(onClick = { text ->
            launchBrowser(text, licenceState.fallbackUrl)
        })

        is LicenceSummaryUiState.Success -> {
            LicenceSummarySuccess(
                launchBrowser = launchBrowser,
                licenceSummary = licenceState.licence,
                onMenuItemClick = onMenuItemClick,
                onLicenceNumberLongClick = { onLicenceNumberLongClick(licenceState.licence.licenceNumber) },
                onCategoriesClick = onCategoriesClick,
                modifier = modifier
            )
        }

        is LicenceSummaryUiState.NotAvailable -> LicenceNotAvailableCard(
            onClick = { text -> launchBrowser(text, licenceState.url) },
            modifier = modifier
        )

        is LicenceSummaryUiState.LicenceRevokedForMedicalReasons -> LicenceRevokedForMedicalReasonsCard(
            onClick = { text -> launchBrowser(text, licenceState.url) },
            modifier = modifier
        )

        is LicenceSummaryUiState.Disqualified -> LicenceDisqualifiedCard(
            description = licenceState.description,
            onClick = { text -> launchBrowser(text, licenceState.url) },
            modifier = modifier
        )

        is LicenceSummaryUiState.ShortTermDisqualified -> LicenceDisqualifiedCard(
            description = licenceState.description,
            footerText = licenceState.daysRemaining,
            modifier = modifier
        )

        LicenceSummaryUiState.NoLicence -> NoLicenceCard(modifier = modifier)
    }
}

private fun String.copyToClipboard(
    context: Context,
    label: String,
    hapticFeedback: HapticFeedback
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText(label, this)
    clipboard.setPrimaryClip(clip)

    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
}

@Composable
private fun VehiclesAndLicenceSummaryLoading(
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        LoaderCard(modifier = Modifier.fillMaxWidth())
        SmallVerticalSpacer()
    }
}

@Composable
private fun AccountError(
    onClick: (text: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val linkText = stringResource(R.string.account_error_link_text)
    SummaryErrorCard(
        text = AccessibleString(stringResource(R.string.account_error_text)),
        subIntroText = stringResource(R.string.account_error_sub_text),
        subOutroText = "",
        subLinkText = linkText,
        onClick = {
            onClick(linkText)
        },
        modifier = modifier
    )
}

@Composable
private fun VehiclesSummarySuccess(
    launchBrowser: (text: String, url: UrlModel) -> Unit,
    vehicles: List<VehicleSummaryUiModel>,
    onAddVehicleClick: ((String) -> Unit)?,
    onVehicleDetailsClick: (text: String, vehicleId: Int) -> Unit,
    onMenuItemClick: (OverflowMenuItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(GovUkTheme.spacing.medium)
    ) {
        vehicles.forEach { vehicle ->
            VehicleSummaryCard(
                launchBrowser = launchBrowser,
                vehicleSummary = vehicle,
                onVehicleDetailsClick = onVehicleDetailsClick,
                onMenuItemClick = onMenuItemClick,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (onAddVehicleClick != null) {
            val title = stringResource(R.string.add_vehicle)

            AddVehicleListItem(
                title = title,
                icon = uk.gov.govuk.design.R.drawable.ic_add,
                onClick = { onAddVehicleClick(title) },
                modifier = Modifier
                    .fillMaxWidth()
            )
        }
    }
}

@Composable
private fun VehiclesSummaryEmpty(
    onAddVehiclesClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val description = stringResource(R.string.add_your_vehicles)

    Column(modifier = modifier) {
        CentredCardWithIcon(
            onClick = { onAddVehiclesClick(description) },
            icon = uk.gov.govuk.design.R.drawable.ic_add,
            description = description,
            drawBottomStroke = false,
            paddingValues = PaddingValues(
                vertical = 52.dp,
                horizontal = GovUkTheme.spacing.extraLarge
            ),
            modifier = Modifier.fillMaxWidth()
        )
        SmallVerticalSpacer()
    }
}

@Composable
private fun VehicleSummaryError(
    onClick: (text: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val vehicles = stringResource(R.string.vehicles)
    val linkText = stringResource(R.string.vehicles_summary_loading_error_link_text)
    SummaryErrorCard(
        text = AccessibleString(stringResource(R.string.vehicles_summary_loading_error_text)),
        subIntroText = stringResource(R.string.vehicles_summary_loading_error_sub_text),
        subOutroText = "",
        subLinkText = linkText,
        onClick = {
            onClick("$vehicles $linkText")
        },
        modifier = modifier
    )
}

@Composable
private fun LicenceSummarySuccess(
    launchBrowser: (text: String, url: UrlModel) -> Unit,
    licenceSummary: LicenceSummaryUiModel,
    onMenuItemClick: (OverflowMenuItem) -> Unit,
    onLicenceNumberLongClick: () -> Unit,
    onCategoriesClick: (text: String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        LicenceSummaryCard(
            launchBrowser = launchBrowser,
            licenceSummary = licenceSummary,
            onMenuItemClick = onMenuItemClick,
            onLicenceNumberLongClick = { onLicenceNumberLongClick() },
            modifier = Modifier.fillMaxWidth()
        )

        licenceSummary.notValidIdNote?.let { note ->
            Spacer(modifier = Modifier.height(12.dp))

            FootnoteRegularLabel(
                text = note,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        licenceSummary.offencesAndPoints?.let { offencesAndPointsUrl ->
            LargeVerticalSpacer()

            DrivingRecordSection(
                onLinkClick = launchBrowser,
                url = offencesAndPointsUrl,
                modifier = Modifier.fillMaxWidth()
            )
        }

        LargeVerticalSpacer()

        DrivingCategoriesSection(
            onClick = onCategoriesClick,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LicenceSummaryError(
    onClick: (text: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val licence = stringResource(R.string.licence)
    val linkText = stringResource(R.string.licence_summary_loading_error_link_text)
    SummaryErrorCard(
        text = AccessibleString(stringResource(R.string.licence_summary_loading_error_text)),
        subIntroText = stringResource(R.string.licence_summary_loading_error_sub_text),
        subOutroText = "",
        subLinkText = linkText,
        onClick = {
            onClick("$licence $linkText")
        },
        modifier = modifier
    )
}

@PreviewLightDark
@Composable
internal fun VehiclesViewContentPreview() {
    GovUkTheme {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(GovUkTheme.colourScheme.surfaces.screenBackground)
                .padding(horizontal = GovUkTheme.spacing.medium)
        ) {
            VehiclesViewContent(
                launchBrowser = { _, _ -> },
                onVehicleDetailsClick = { _, _ -> },
                vehiclesState = VehiclesSummaryUiState.Success(
                    vehicles = listOf(
                        VehicleSummaryUiModel(
                            vehicleId = 156487251,
                            registration = "FH08 PDH",
                            make = "Volkswagen",
                            model = "ID4",
                            taxStatus = StatusUiModel.StatusRow(
                                statusRowUi = StatusRowUiModel(
                                    title = AccessibleString("Tax"),
                                    description = AccessibleString(
                                        "Valid until 1 February 2027"
                                    ),
                                    iconStyle = StatusListItemIconStyle.Success
                                )
                            ),
                            motStatus = StatusUiModel.StatusRow(
                                statusRowUi = StatusRowUiModel(
                                    title = AccessibleString("MOT"),
                                    description = AccessibleString(
                                        "Valid until 1 February 2027"
                                    ),
                                    iconStyle = StatusListItemIconStyle.Success
                                )
                            )
                        )
                    )
                ),
                onMenuItemClick = {},
                onAddVehiclesClick = {},
                onAddAnotherVehicleClick = {}
            )

            ExtraLargeVerticalSpacer()

            CheckVehicleContent(
                onSearchClick = {}
            )
        }
    }
}

@PreviewLightDark
@Composable
internal fun LicenceViewContentPreview() {
    GovUkTheme {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(GovUkTheme.colourScheme.surfaces.screenBackground)
                .padding(horizontal = GovUkTheme.spacing.medium)
        ) {
            LicenceViewContent(
                launchBrowser = { _, _ -> },
                licenceState = LicenceSummaryUiState.Success(
                    licence = LicenceSummaryUiModel(
                        licenceType = "Full licence",
                        licenceNumber = "ARENO803236AA170",
                        name = "Ms Anna Ornella Arenö",
                        addressLines = listOf(
                            "29 Orchard Drive",
                            "Milton Keynes",
                            "PA98 J83"
                        ),
                        statusUi = StatusUiModel.StatusRow(
                            statusRowUi = StatusRowUiModel(
                                description = AccessibleString(
                                    "Valid until 1 February 2027"
                                ),
                                iconStyle = StatusListItemIconStyle.Success
                            )
                        ),
                        notValidIdNote = "This is not a valid form of identification",
                        offencesAndPoints = "https://www.example.com/offences-and-points"

                    )
                ),
                onMenuItemClick = {},
                onLicenceNumberLongClick = {},
                onCategoriesClick = {}
            )
        }
    }
}
