package uk.gov.govuk.dvla.mapper

import java.time.LocalDate
import javax.inject.Inject
import uk.gov.govuk.config.data.remote.model.DvlaUrls
import uk.gov.govuk.design.ui.model.AccessibleAnnotatedString
import uk.gov.govuk.design.ui.model.AccessibleString
import uk.gov.govuk.design.ui.model.StatusListItemIconStyle
import uk.gov.govuk.dvla.R
import uk.gov.govuk.dvla.domain.LicenceDetails
import uk.gov.govuk.dvla.domain.LicenceStatus
import uk.gov.govuk.dvla.domain.LicenceType
import uk.gov.govuk.dvla.domain.StatusQualifier
import uk.gov.govuk.dvla.ui.model.LicenceSummaryUiModel
import uk.gov.govuk.dvla.ui.model.LicenceSummaryUiState
import uk.gov.govuk.dvla.ui.model.MenuAction
import uk.gov.govuk.dvla.ui.model.MessageAndLinkUiModel
import uk.gov.govuk.dvla.ui.model.OverflowMenuItem
import uk.gov.govuk.dvla.ui.model.StatusCountdownUiModel
import uk.gov.govuk.dvla.ui.model.StatusRowUiModel
import uk.gov.govuk.dvla.ui.model.StatusStyle
import uk.gov.govuk.dvla.ui.model.StatusUiModel
import uk.gov.govuk.dvla.ui.model.UrlModel
import uk.gov.govuk.dvla.util.StringProvider
import uk.gov.govuk.dvla.util.boldifySubstring
import uk.gov.govuk.dvla.util.getNumberOfDaysFromNow
import uk.gov.govuk.dvla.util.getNumberOfDaysWithinDayRangeAsPercentage
import uk.gov.govuk.dvla.util.isDateWithinDayRange
import uk.gov.govuk.dvla.util.isInThePast
import uk.gov.govuk.dvla.util.resolveDaysUntil
import uk.gov.govuk.dvla.util.resolveSummaryDescription
import uk.gov.govuk.dvla.util.toSummaryDisplayFormat
import uk.gov.govuk.govkit.browser.Urls

@Suppress("TooManyFunctions")
internal class LicenceSummaryMapper @Inject constructor(
    private val stringProvider: StringProvider
) {
    private companion object {
        const val UPPER_RANGE_OF_EXPIRY_DAYS = 56

        val NO_LICENCE_STATUSES = setOf(
            LicenceStatus.SURRENDERED,
            LicenceStatus.SURRENDERED_VOLUNTARILY,
            LicenceStatus.SURRENDERED_FOR_MEDICAL_REASONS,
            LicenceStatus.EXCHANGED
        )
    }

    @Suppress("ReturnCount")
    fun toUiModel(
        details: LicenceDetails,
        dvlaUrls: DvlaUrls?
    ): LicenceSummaryUiState {
        if (details.statusQualifier == StatusQualifier.PHOTO_LICENCE_INVITATION_SENT) {
            return LicenceSummaryUiState.NotAvailable(notAvailableUrl(dvlaUrls))
        }

        if (details.licenceStatus in NO_LICENCE_STATUSES) {
            return LicenceSummaryUiState.NoLicence
        }

        if (details.licenceStatus == LicenceStatus.REVOKED_FOR_MEDICAL_REASONS) {
            return LicenceSummaryUiState.LicenceRevokedForMedicalReasons(reapplyUrl(dvlaUrls))
        }

        if (details.licenceStatus == LicenceStatus.DISQUALIFIED) {
            return getDisqualified(details, dvlaUrls)
        }

        if (details.licenceStatus != LicenceStatus.VALID && details.licenceStatus != LicenceStatus.EXPIRED) {
            return LicenceSummaryUiState.NotAvailable(notAvailableUrl(dvlaUrls))
        }

        return LicenceSummaryUiState.Success(
            LicenceSummaryUiModel(
                licenceType = getLicenceTypeString(details.licenceType),
                licenceNumber = details.drivingLicenceNumber,
                name = details.fullName,
                addressLines = details.driverFullAddress.asAddressLines(),
                statusUi = getLicenceStatusUiModel(
                    details = details,
                    dvlaUrls = dvlaUrls
                ),
                menuItems = buildMenuItems(
                    licenceNumber = details.drivingLicenceNumber,
                    dvlaUrls = dvlaUrls
                ),
                notValidIdNote = when (details.licenceType) {
                    LicenceType.FULL, LicenceType.PROVISIONAL -> stringProvider.getString(R.string.licence_id_footnote)
                    else -> null
                },
                offencesAndPoints = getOffencesAndPointsUrl(
                    status = details.licenceStatus,
                    dvlaUrls = dvlaUrls
                )
            )
        )
    }

    private fun getDisqualified(
        details: LicenceDetails,
        dvlaUrls: DvlaUrls?
    ): LicenceSummaryUiState = when (details.statusQualifier) {
        StatusQualifier.UNTIL_TEST_PASSED ->
            getDisqualifiedUntilTestPassed(details.disqualifiedUntil, dvlaUrls)

        StatusQualifier.UNTIL_EXTENDED_TEST_PASSED ->
            getDisqualifiedUntilExtendedTestPassed(details.disqualifiedUntil, dvlaUrls)

        StatusQualifier.FOR_LIFE -> getDisqualifiedForLife(dvlaUrls)

        StatusQualifier.PENDING_SENTENCE -> getDisqualifiedPendingSentence(dvlaUrls)

        StatusQualifier.SHORT_PERIOD_DISQUALIFICATION ->
            getShortTermDisqualified(details.disqualifiedUntil, dvlaUrls)

        null -> getDisqualifiedNoQualifier(details.disqualifiedUntil, dvlaUrls)

        else -> LicenceSummaryUiState.NotAvailable(notAvailableUrl(dvlaUrls))
    }

    // statusQualifier null (GOVUKAPP-4518)
// disqualifiedUntil: no date or today/future -> Disqualified, date in the past -> NotAvailable
    private fun getDisqualifiedNoQualifier(
        banEndDate: LocalDate?,
        dvlaUrls: DvlaUrls?
    ): LicenceSummaryUiState {
        if (banEndDate.isInThePast()) {
            return LicenceSummaryUiState.NotAvailable(notAvailableUrl(dvlaUrls))
        }
        return LicenceSummaryUiState.Disqualified(
            description = if (banEndDate == null) {
                AccessibleAnnotatedString(stringProvider.getString(R.string.licence_disqualified_no_qualifier_description))
            } else {
                getUntilDateDescription(R.string.licence_disqualified_no_qualifier_description, banEndDate)
            },
            url = disqualificationsUrl(dvlaUrls)
        )
    }

    // statusQualifier 'Until test passed'
// no date or date in past (GOVUKAPP-4522), date not in the past (GOVUKAPP-4519)
    private fun getDisqualifiedUntilTestPassed(
        banEndDate: LocalDate?,
        dvlaUrls: DvlaUrls?
    ) = LicenceSummaryUiState.Disqualified(
        description = if (banEndDate == null || banEndDate.isInThePast()) {
            AccessibleAnnotatedString(stringProvider.getString(R.string.licence_disqualified_utp_description))
        } else {
            getUntilDateDescription(R.string.licence_disqualified_utp_with_date_description, banEndDate)
        },
        url = disqualifiedUntilTestPassedUrl(dvlaUrls)
    )

    // statusQualifier 'Until extended test passed'
    // no date or date in past (GOVUKAPP-4526), date not in the past (GOVUKAPP-4523)
    private fun getDisqualifiedUntilExtendedTestPassed(
        banEndDate: LocalDate?,
        dvlaUrls: DvlaUrls?
    ) = LicenceSummaryUiState.Disqualified(
        description = if (banEndDate == null || banEndDate.isInThePast()) {
            AccessibleAnnotatedString(stringProvider.getString(R.string.licence_disqualified_uetp_no_date_description))
        } else {
            getUntilDateDescription(R.string.licence_disqualified_uetp_with_date_description, banEndDate)
        },
        url = disqualifiedUntilTestPassedUrl(dvlaUrls)
    )

    // statusQualifier 'For life' (GOVUKAPP-4530)
    private fun getDisqualifiedForLife(
        dvlaUrls: DvlaUrls?
    ) = LicenceSummaryUiState.Disqualified(
        description = AccessibleAnnotatedString(
            stringProvider.getString(R.string.licence_disqualified_for_life_description)
        ),
        url = disqualificationsUrl(dvlaUrls)
    )

    // statusQualifier 'Pending sentence' (GOVUKAPP-4538)
    private fun getDisqualifiedPendingSentence(
        dvlaUrls: DvlaUrls?
    ) = LicenceSummaryUiState.Disqualified(
        description = AccessibleAnnotatedString(
            stringProvider.getString(R.string.licence_disqualified_pending_sentence_description)
        ),
        url = disqualificationsUrl(dvlaUrls)
    )

    // statusQualifier 'Short period disqualification' (GOVUKAPP-4527)
    // date in the future or today -> countdown, no date or date in the past -> NotAvailable
    private fun getShortTermDisqualified(
        banEndDate: LocalDate?,
        dvlaUrls: DvlaUrls?
    ): LicenceSummaryUiState {
        if (banEndDate == null || banEndDate.isInThePast()) {
            return LicenceSummaryUiState.NotAvailable(notAvailableUrl(dvlaUrls))
        }
        // ban includes the end date, today counts as a remaining day
        val daysRemaining = banEndDate.getNumberOfDaysFromNow() + 1
        return LicenceSummaryUiState.ShortTermDisqualified(
            description = getUntilDateDescription(R.string.licence_disqualified_short_term_description, banEndDate),
            daysRemaining = stringProvider.getQuantityString(
                R.plurals.licence_disqualified_short_term_days_remaining,
                daysRemaining,
                daysRemaining
            )
        )
    }

    private fun getUntilDateDescription(
        bodyResId: Int,
        banEndDate: LocalDate
    ): AccessibleAnnotatedString {
        val date = banEndDate.toSummaryDisplayFormat()
        val body = stringProvider.getString(bodyResId)
        return AccessibleAnnotatedString(
            displayText = stringProvider
                .getString(R.string.licence_disqualified_until_date_description, date, body)
                .boldifySubstring(date),
            altText = stringProvider
                .getString(R.string.licence_disqualified_until_date_alt_text, date, body)
        )
    }

    internal fun notAvailableUrl(
        dvlaUrls: DvlaUrls?
    ) = UrlModel(dvlaUrls?.account?.takeIf { it.isNotBlank() } ?: Urls.GOV_UK_HOME)

    private fun getOffencesAndPointsUrl(
        status: LicenceStatus,
        dvlaUrls: DvlaUrls?
    ): String? {
        if (status != LicenceStatus.VALID) return null
        return dvlaUrls?.endorsements?.takeIf { it.isNotBlank() }
    }

    private fun reapplyUrl(
        dvlaUrls: DvlaUrls?
    ) = UrlModel(dvlaUrls?.reapplyForLicenceHealthCondition?.takeIf { it.isNotBlank() } ?: Urls.GOV_UK_HOME)

    private fun String?.asAddressLines() = this
        ?.split("\n")
        ?.filter { it.isNotBlank() }
        ?: emptyList()

    // Only reached for VALID/EXPIRED - toUiModel() short-circuits every other status to NotAvailable
    private fun getLicenceStatusUiModel(
        details: LicenceDetails,
        dvlaUrls: DvlaUrls?
    ): StatusUiModel {
        val expiryDate = details.tokenValidToDate
        return when {
            details.isPreviouslyDisqualified() -> getPreviouslyDisqualified(dvlaUrls)
            details.licenceStatus == LicenceStatus.EXPIRED || expiryDate.isInThePast() ->
                getExpired(expiryDate, dvlaUrls)
            expiryDate?.isDateWithinDayRange(UPPER_RANGE_OF_EXPIRY_DAYS) == true ->
                getExpiring(expiryDate, dvlaUrls)
            else -> getValid(expiryDate)
        }
    }

    // licenceType == PROVISIONAL,
    // licenceStatus == VALID,
    // statusQualifier 'Until extended test passed' (GOVUKAPP-4542)
    private fun LicenceDetails.isPreviouslyDisqualified() = licenceType == LicenceType.PROVISIONAL &&
        licenceStatus == LicenceStatus.VALID &&
        statusQualifier == StatusQualifier.UNTIL_EXTENDED_TEST_PASSED

    private fun getPreviouslyDisqualified(
        dvlaUrls: DvlaUrls?
    ) = StatusUiModel.MessageAndLink(
        messageAndLinkUi = MessageAndLinkUiModel(
            message = AccessibleString(stringProvider.getString(R.string.licence_previously_disqualified_description)),
            linkText = AccessibleString(stringProvider.getString(R.string.licence_disqualified_link_text)),
            url = disqualifiedUntilTestPassedUrl(dvlaUrls)
        )
    )

    private fun getValid(
        expiryDate: LocalDate?
    ): StatusUiModel {
        val expiryDate = expiryDate?.toSummaryDisplayFormat()
        return StatusUiModel.StatusRow(
            statusRowUi = StatusRowUiModel(
                description = AccessibleString(
                    displayText = expiryDate?.let {
                        stringProvider.resolveSummaryDescription(
                            R.string.valid_until,
                            expiryDate
                        )
                    } ?: run { stringProvider.getString(R.string.valid) }
                ),
                iconStyle = StatusListItemIconStyle.Success
            )
        )
    }

    private fun getExpiring(
        expiryDate: LocalDate,
        dvlaUrls: DvlaUrls?
    ): StatusUiModel {
        val formattedExpiryDate = expiryDate.toSummaryDisplayFormat()
        return StatusUiModel.CountdownRow(
            countdownBarUi = StatusCountdownUiModel(
                topText = AccessibleString(
                    displayText = stringProvider.resolveSummaryDescription(
                        R.string.expiring_status_date,
                        formattedExpiryDate
                    ),
                    altText = stringProvider.resolveSummaryDescription(
                        R.string.expiring_licence_date_alt_text,
                        formattedExpiryDate
                    )
                ),
                percentage = expiryDate.getNumberOfDaysWithinDayRangeAsPercentage(
                    UPPER_RANGE_OF_EXPIRY_DAYS
                ),
                bottomText = AccessibleString(
                    displayText = getExpiringBottomText(expiryDate)
                ),
                style = getLicenceExpiringStyle(dvlaUrls)
            )
        )
    }

    private fun getExpiringBottomText(
        expiryDate: LocalDate
    ) = stringProvider.resolveDaysUntil(
        expiryDate,
        R.string.today,
        R.plurals.expiring_status_days_left
    )

    private fun getExpired(
        expiryDate: LocalDate?,
        dvlaUrls: DvlaUrls?
    ): StatusUiModel {
        val expiryDate = expiryDate?.toSummaryDisplayFormat() ?: ""
        val description = stringProvider.resolveSummaryDescription(
            R.string.expired_on,
            expiryDate
        )
        return StatusUiModel.StatusRow(
            statusRowUi = StatusRowUiModel(
                description = AccessibleString(
                    displayText = description,
                    altText = stringProvider.getString(
                        R.string.licence_expiration_alt_text,
                        description
                    )
                ),
                iconStyle = StatusListItemIconStyle.Warning,
                style = getLicenceExpiringStyle(dvlaUrls)
            )
        )
    }

    private fun disqualifiedUntilTestPassedUrl(
        dvlaUrls: DvlaUrls?
    ) = UrlModel(dvlaUrls?.disqualificationUntilTest?.takeIf { it.isNotBlank() } ?: Urls.GOV_UK_HOME)

    private fun disqualificationsUrl(
        dvlaUrls: DvlaUrls?
    ) = UrlModel(dvlaUrls?.disqualifications?.takeIf { it.isNotBlank() } ?: Urls.GOV_UK_HOME)

    private fun getLicenceExpiringStyle(
        dvlaUrls: DvlaUrls?
    ) = dvlaUrls?.renewLicence?.let { taxVehicleUrl ->
        StatusStyle.ActionButton(
            text = AccessibleString(stringProvider.getString(R.string.renew_licence_button)),
            url = UrlModel(taxVehicleUrl),
            caption = AccessibleString(displayText = stringProvider.getString(R.string.renew_licence_caption))
        )
    }

    private fun buildMenuItems(
        licenceNumber: String,
        dvlaUrls: DvlaUrls?
    ): List<OverflowMenuItem> {
        dvlaUrls ?: return emptyList()
        return buildList {
            add(
                OverflowMenuItem(
                    text = AccessibleString(
                        stringProvider.getString(R.string.menu_copy_licence_number)
                    ),
                    action = MenuAction.ClipboardCopy(licenceNumber)
                )
            )
            add(
                OverflowMenuItem(
                    text = AccessibleString(
                        stringProvider.getString(R.string.menu_change_licence_address),
                        stringProvider.getString(R.string.menu_change_licence_address_alt_text)
                    ),
                    action = MenuAction.WebLink(dvlaUrls.changeLicenceAddress)
                )
            )
            add(
                OverflowMenuItem(
                    text = AccessibleString(
                        stringProvider.getString(R.string.menu_change_licence_name_gender),
                        stringProvider.getString(R.string.menu_change_licence_name_gender_alt_text)
                    ),
                    action = MenuAction.WebLink(dvlaUrls.changeNameGenderLicence)
                )
            )
            add(
                OverflowMenuItem(
                    text = AccessibleString(
                        stringProvider.getString(R.string.menu_replace_licence)
                    ),
                    action = MenuAction.WebLink(dvlaUrls.replaceLicence)
                )
            )
        }
    }

    private fun getLicenceTypeString(
        type: LicenceType
    ): String = stringProvider.getString(
        when (type) {
            LicenceType.FULL -> R.string.licence_type_full
            LicenceType.PROVISIONAL -> R.string.licence_type_provisional
            LicenceType.UNKNOWN -> R.string.value_unknown
        }
    )
}
