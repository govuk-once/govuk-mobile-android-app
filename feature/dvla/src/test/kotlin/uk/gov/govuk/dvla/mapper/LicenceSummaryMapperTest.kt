package uk.gov.govuk.dvla.mapper

import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import uk.gov.govuk.config.data.remote.model.DvlaUrls
import uk.gov.govuk.dvla.R
import uk.gov.govuk.dvla.domain.LicenceDetails
import uk.gov.govuk.dvla.domain.LicenceStatus
import uk.gov.govuk.dvla.domain.LicenceType
import uk.gov.govuk.dvla.domain.StatusQualifier
import uk.gov.govuk.dvla.ui.model.LicenceSummaryUiState
import uk.gov.govuk.dvla.ui.model.StatusUiModel
import uk.gov.govuk.dvla.ui.model.dvlaUrls
import uk.gov.govuk.dvla.util.StringProvider
import uk.gov.govuk.dvla.util.toSummaryDisplayFormat
import uk.gov.govuk.govkit.browser.Urls

class LicenceSummaryMapperTest {

    private val stringProvider = mockk<StringProvider>()
    private val mapper = LicenceSummaryMapper(stringProvider)

    @Before
    fun setup() {
        every { stringProvider.getString(any<Int>(), *anyVararg()) } returns ""
        every { stringProvider.getQuantityString(any(), any(), *anyVararg()) } returns ""
        every { stringProvider.getString(R.string.licence_id_footnote, *anyVararg()) } returns "This is not a valid form of identification"
        every {
            stringProvider.getString(R.string.licence_disqualified_utp_description, *anyVararg())
        } returns "No date description"
        every {
            stringProvider.getString(R.string.licence_disqualified_utp_with_date_description, *anyVararg())
        } returns "UTP body"
        every {
            stringProvider.getString(R.string.licence_disqualified_uetp_with_date_description, *anyVararg())
        } returns "UETP body"
        every {
            stringProvider.getString(R.string.licence_disqualified_no_qualifier_description, *anyVararg())
        } returns "No qualifier body"
        every {
            stringProvider.getString(R.string.licence_disqualified_uetp_no_date_description, *anyVararg())
        } returns "UETP no date description"
        every {
            stringProvider.getString(R.string.licence_disqualified_for_life_description, *anyVararg())
        } returns "For life description"
        every {
            stringProvider.getString(R.string.licence_disqualified_pending_sentence_description, *anyVararg())
        } returns "Pending sentence description"
        every {
            stringProvider.getString(R.string.licence_disqualified_short_term_description, *anyVararg())
        } returns "Short term body"
        every {
            stringProvider.getQuantityString(R.plurals.licence_disqualified_short_term_days_remaining, any(), *anyVararg())
        } answers {
            val days = secondArg<Int>()
            if (days == 1) "1 day remaining" else "$days days remaining"
        }
        every {
            stringProvider.getString(R.string.licence_previously_disqualified_description, *anyVararg())
        } returns "Previously disqualified message"
    }

    private fun makeLicenceDetails(
        status: LicenceStatus,
        expiryDate: LocalDate? = LocalDate.now().plusYears(1),
        type: LicenceType = LicenceType.FULL,
        statusQualifier: StatusQualifier? = null,
        disqualifiedUntil: LocalDate? = null
    ) = LicenceDetails(
        licenceType = type,
        drivingLicenceNumber = "ARENO803236AA170",
        driverTitle = "Ms",
        driverFirstNames = "Anna Ornella",
        driverLastName = "Areno",
        driverFullAddress = "29 Orchard Drive\nMilton Keynes\nPA98 J83",
        tokenValidToDate = expiryDate,
        licenceStatus = status,
        statusQualifier = statusQualifier,
        disqualifiedUntil = disqualifiedUntil
    )

    private fun successLicence(
        status: LicenceStatus,
        expiryDate: LocalDate? = LocalDate.now().plusYears(1),
        type: LicenceType = LicenceType.FULL
    ) = (
        mapper.toUiModel(
            makeLicenceDetails(status, expiryDate, type),
            dvlaUrls
        ) as LicenceSummaryUiState.Success
        ).licence

    private fun disqualifiedLicence(
        statusQualifier: StatusQualifier? = StatusQualifier.UNTIL_TEST_PASSED,
        disqualifiedUntil: LocalDate? = null,
        urls: DvlaUrls? = dvlaUrls
    ) = mapper.toUiModel(
        makeLicenceDetails(
            status = LicenceStatus.DISQUALIFIED,
            statusQualifier = statusQualifier,
            disqualifiedUntil = disqualifiedUntil
        ),
        urls
    )

    private fun stubUntilDate(
        banEndDate: LocalDate,
        body: String = "UTP body"
    ): String {
        val date = banEndDate.toSummaryDisplayFormat()
        every {
            stringProvider.getString(R.string.licence_disqualified_until_date_description, date, body)
        } returns "Until $date\n\n$body"
        every {
            stringProvider.getString(R.string.licence_disqualified_until_date_alt_text, date, body)
        } returns "Disqualified until $date. $body"
        return date
    }

    @Test
    fun `Given licence status is valid, then result is Success and offencesAndPointsUrl is populated from dvlaUrls`() {
        val licence = successLicence(status = LicenceStatus.VALID)

        assertEquals(dvlaUrls.endorsements, licence.offencesAndPoints)
    }

    @Test
    fun `Given licence status is valid and expiring soon, then result is Success and offencesAndPointsUrl is still populated`() {
        val licence = successLicence(status = LicenceStatus.VALID, expiryDate = LocalDate.now().plusDays(10))

        assertEquals(dvlaUrls.endorsements, licence.offencesAndPoints)
    }

    @Test
    fun `Given licence status is valid and expiry date is in the past, then result is Success and offencesAndPointsUrl is still populated`() {
        val licence = successLicence(status = LicenceStatus.VALID, expiryDate = LocalDate.now().minusDays(10))

        assertEquals(dvlaUrls.endorsements, licence.offencesAndPoints)
    }

    @Test
    fun `Given licence status is expired, then result is Success and offencesAndPointsUrl is null`() {
        val licence = successLicence(status = LicenceStatus.EXPIRED)

        assertNull(licence.offencesAndPoints)
    }

    @Test
    fun `Given dvlaUrls is null, then result is Success and offencesAndPointsUrl is null even when licence is valid`() {
        val result = mapper.toUiModel(makeLicenceDetails(status = LicenceStatus.VALID), dvlaUrls = null)

        assertTrue(result is LicenceSummaryUiState.Success)
        assertNull((result as LicenceSummaryUiState.Success).licence.offencesAndPoints)
    }

    @Test
    fun `Given dvlaUrls endorsements is blank, then result is Success and offencesAndPointsUrl is null even when licence is valid`() {
        val blankUrls = dvlaUrls.copy(endorsements = "")

        val licence = (
            mapper.toUiModel(
                makeLicenceDetails(status = LicenceStatus.VALID),
                blankUrls
            ) as LicenceSummaryUiState.Success
            ).licence

        assertNull(licence.offencesAndPoints)
    }

    @Test
    fun `Given licence status is unknown, then result is NotAvailable with the account url`() {
        val result = mapper.toUiModel(makeLicenceDetails(status = LicenceStatus.UNKNOWN), dvlaUrls)

        assertTrue(result is LicenceSummaryUiState.NotAvailable)
        assertEquals(dvlaUrls.account, (result as LicenceSummaryUiState.NotAvailable).url.originalUrl)
    }

    @Test
    fun `Given licence status is revoked, then result is NotAvailable with the account url`() {
        val result = mapper.toUiModel(makeLicenceDetails(status = LicenceStatus.REVOKED), dvlaUrls)

        assertTrue(result is LicenceSummaryUiState.NotAvailable)
        assertEquals(dvlaUrls.account, (result as LicenceSummaryUiState.NotAvailable).url.originalUrl)
    }

    @Test
    fun `Given licence status is exchanged, then result is NoLicence`() {
        val result = mapper.toUiModel(makeLicenceDetails(status = LicenceStatus.EXCHANGED), dvlaUrls)

        assertEquals(LicenceSummaryUiState.NoLicence, result)
    }

    @Test
    fun `Given licence status is surrendered, then result is NoLicence`() {
        val result = mapper.toUiModel(makeLicenceDetails(status = LicenceStatus.SURRENDERED), dvlaUrls)

        assertEquals(LicenceSummaryUiState.NoLicence, result)
    }

    @Test
    fun `Given licence status is surrendered voluntarily, then result is NoLicence`() {
        val result = mapper.toUiModel(makeLicenceDetails(status = LicenceStatus.SURRENDERED_VOLUNTARILY), dvlaUrls)

        assertEquals(LicenceSummaryUiState.NoLicence, result)
    }

    @Test
    fun `Given licence status is surrendered for medical reasons, then result is NoLicence`() {
        val result = mapper.toUiModel(makeLicenceDetails(status = LicenceStatus.SURRENDERED_FOR_MEDICAL_REASONS), dvlaUrls)

        assertEquals(LicenceSummaryUiState.NoLicence, result)
    }

    @Test
    fun `Given licence status is not available and dvlaUrls is null, then NotAvailable falls back to the GOV_UK url`() {
        val result = mapper.toUiModel(makeLicenceDetails(status = LicenceStatus.REVOKED), dvlaUrls = null)

        assertTrue(result is LicenceSummaryUiState.NotAvailable)
        assertEquals(Urls.GOV_UK_HOME, (result as LicenceSummaryUiState.NotAvailable).url.originalUrl)
    }

    @Test
    fun `Given a full licence, then the not valid ID note is shown`() {
        val licence = successLicence(status = LicenceStatus.VALID, type = LicenceType.FULL)

        assertEquals("This is not a valid form of identification", licence.notValidIdNote)
    }

    @Test
    fun `Given a provisional licence, then the not valid ID note is shown`() {
        val licence = successLicence(status = LicenceStatus.VALID, type = LicenceType.PROVISIONAL)

        assertEquals("This is not a valid form of identification", licence.notValidIdNote)
    }

    @Test
    fun `Given an unknown licence type, then there is no not valid ID note`() {
        val licence = successLicence(status = LicenceStatus.VALID, type = LicenceType.UNKNOWN)

        assertNull(licence.notValidIdNote)
    }

    @Test
    fun `Given licence status is revoked for medical reasons, then result is LicenceRevokedForMedicalReasons`() {
        val result = mapper.toUiModel(makeLicenceDetails(status = LicenceStatus.REVOKED_FOR_MEDICAL_REASONS), dvlaUrls)

        assertTrue(result is LicenceSummaryUiState.LicenceRevokedForMedicalReasons)
    }

    @Test
    fun `Given licence status is revoked for medical reasons, then result url is reapplyForLicenceHealthCondition`() {
        val result = mapper.toUiModel(makeLicenceDetails(status = LicenceStatus.REVOKED_FOR_MEDICAL_REASONS), dvlaUrls)

        assertEquals(
            dvlaUrls.reapplyForLicenceHealthCondition,
            (result as LicenceSummaryUiState.LicenceRevokedForMedicalReasons).url.originalUrl
        )
    }

    @Test
    fun `Given licence status is revoked for medical reasons and dvlaUrls is null, then result url falls back to GOV_UK_HOME`() {
        val result = mapper.toUiModel(makeLicenceDetails(status = LicenceStatus.REVOKED_FOR_MEDICAL_REASONS), dvlaUrls = null)

        assertEquals(
            Urls.GOV_UK_HOME,
            (result as LicenceSummaryUiState.LicenceRevokedForMedicalReasons).url.originalUrl
        )
    }

    @Test
    fun `Given licence status is revoked for medical reasons and reapplyForLicenceHealthCondition is blank, then result url falls back to GOV_UK_HOME`() {
        val blankUrls = dvlaUrls.copy(reapplyForLicenceHealthCondition = "")

        val result = mapper.toUiModel(makeLicenceDetails(status = LicenceStatus.REVOKED_FOR_MEDICAL_REASONS), blankUrls)

        assertEquals(
            Urls.GOV_UK_HOME,
            (result as LicenceSummaryUiState.LicenceRevokedForMedicalReasons).url.originalUrl
        )
    }

    @Test
    fun `Given licence is disqualified until test passed with no ban end date, then result is Disqualified with the disqualification url`() {
        val result = disqualifiedLicence(disqualifiedUntil = null)

        assertTrue(result is LicenceSummaryUiState.Disqualified)
        assertEquals(
            dvlaUrls.disqualificationUntilTest,
            (result as LicenceSummaryUiState.Disqualified).url.originalUrl
        )
        assertEquals("No date description", result.description.displayText.text)
        assertNull(result.description.altText)
    }

    @Test
    fun `Given licence is disqualified until test passed with a ban end date in the past, then result is Disqualified`() {
        val result = disqualifiedLicence(disqualifiedUntil = LocalDate.now().minusDays(1))

        assertTrue(result is LicenceSummaryUiState.Disqualified)
        assertNull((result as LicenceSummaryUiState.Disqualified).description.altText)
    }

    @Test
    fun `Given licence is disqualified until test passed and dvlaUrls is null, then result url falls back to GOV_UK_HOME`() {
        val result = disqualifiedLicence(urls = null)

        assertEquals(
            Urls.GOV_UK_HOME,
            (result as LicenceSummaryUiState.Disqualified).url.originalUrl
        )
    }

    @Test
    fun `Given licence is disqualified until test passed and disqualificationUntilTest is blank, then result url falls back to GOV_UK_HOME`() {
        val result = disqualifiedLicence(urls = dvlaUrls.copy(disqualificationUntilTest = ""))

        assertEquals(
            Urls.GOV_UK_HOME,
            (result as LicenceSummaryUiState.Disqualified).url.originalUrl
        )
    }

    @Test
    fun `Given licence is disqualified until test passed with a ban ending today, then the description includes the date`() {
        val banEndDate = LocalDate.now()
        val date = stubUntilDate(banEndDate)

        val result = disqualifiedLicence(disqualifiedUntil = banEndDate) as LicenceSummaryUiState.Disqualified

        assertEquals("Until $date\n\nUTP body", result.description.displayText.text)
    }

    @Test
    fun `Given licence is disqualified until test passed with a future ban end date, then the date is bold with alt text`() {
        val banEndDate = LocalDate.now().plusDays(1)
        val date = stubUntilDate(banEndDate)

        val description = (disqualifiedLicence(disqualifiedUntil = banEndDate) as LicenceSummaryUiState.Disqualified).description

        assertEquals("Until $date\n\nUTP body", description.displayText.text)
        assertEquals("Disqualified until $date. UTP body", description.altText)
        val bold = description.displayText.spanStyles.single()
        assertEquals(date, description.displayText.text.substring(bold.start, bold.end))
    }

    @Test
    fun `Given statusQualifier is photo licence invitation sent, then result is NotAvailable`() {
        val result = mapper.toUiModel(
            makeLicenceDetails(status = LicenceStatus.VALID, statusQualifier = StatusQualifier.PHOTO_LICENCE_INVITATION_SENT),
            dvlaUrls
        )

        assertTrue(result is LicenceSummaryUiState.NotAvailable)
    }

    @Test
    fun `Given licence is disqualified until extended test passed with a future ban end date, then the date is bold with alt text`() {
        val banEndDate = LocalDate.now().plusDays(1)
        val date = stubUntilDate(banEndDate, "UETP body")

        val result = disqualifiedLicence(
            statusQualifier = StatusQualifier.UNTIL_EXTENDED_TEST_PASSED,
            disqualifiedUntil = banEndDate
        ) as LicenceSummaryUiState.Disqualified

        assertEquals("Until $date\n\nUETP body", result.description.displayText.text)
        assertEquals("Disqualified until $date. UETP body", result.description.altText)
        val bold = result.description.displayText.spanStyles.single()
        assertEquals(date, result.description.displayText.text.substring(bold.start, bold.end))
        assertEquals(dvlaUrls.disqualificationUntilTest, result.url.originalUrl)
    }

    @Test
    fun `Given licence is disqualified until extended test passed with a ban ending today, then result is Disqualified`() {
        val banEndDate = LocalDate.now()
        stubUntilDate(banEndDate, "UETP body")

        val result = disqualifiedLicence(
            statusQualifier = StatusQualifier.UNTIL_EXTENDED_TEST_PASSED,
            disqualifiedUntil = banEndDate
        )

        assertTrue(result is LicenceSummaryUiState.Disqualified)
    }

    @Test
    fun `Given until extended test passed and no ban end date, then result is Disqualified with the no date description`() {
        val result = disqualifiedLicence(
            statusQualifier = StatusQualifier.UNTIL_EXTENDED_TEST_PASSED,
            disqualifiedUntil = null
        ) as LicenceSummaryUiState.Disqualified

        assertEquals("UETP no date description", result.description.displayText.text)
        assertNull(result.description.altText)
        assertEquals(dvlaUrls.disqualificationUntilTest, result.url.originalUrl)
    }

    @Test
    fun `Given until extended test passed and a past ban end date, then result is Disqualified with the no date description`() {
        val result = disqualifiedLicence(
            statusQualifier = StatusQualifier.UNTIL_EXTENDED_TEST_PASSED,
            disqualifiedUntil = LocalDate.now().minusDays(1)
        ) as LicenceSummaryUiState.Disqualified

        assertEquals("UETP no date description", result.description.displayText.text)
        assertNull(result.description.altText)
    }

    @Test
    fun `Given no qualifier and no ban end date, then result is Disqualified with the disqualifications url`() {
        val result = disqualifiedLicence(statusQualifier = null, disqualifiedUntil = null)

        assertTrue(result is LicenceSummaryUiState.Disqualified)
        val disqualified = result as LicenceSummaryUiState.Disqualified
        assertEquals("No qualifier body", disqualified.description.displayText.text)
        assertTrue(disqualified.description.displayText.spanStyles.isEmpty())
        assertNull(disqualified.description.altText)
        assertEquals(dvlaUrls.disqualifications, disqualified.url.originalUrl)
    }

    @Test
    fun `Given no qualifier and a future ban end date, then the date is bold with alt text`() {
        val banEndDate = LocalDate.now().plusDays(1)
        val date = stubUntilDate(banEndDate, "No qualifier body")

        val result = disqualifiedLicence(
            statusQualifier = null,
            disqualifiedUntil = banEndDate
        ) as LicenceSummaryUiState.Disqualified

        assertEquals("Until $date\n\nNo qualifier body", result.description.displayText.text)
        assertEquals("Disqualified until $date. No qualifier body", result.description.altText)
        val bold = result.description.displayText.spanStyles.single()
        assertEquals(date, result.description.displayText.text.substring(bold.start, bold.end))
        assertEquals(dvlaUrls.disqualifications, result.url.originalUrl)
    }

    @Test
    fun `Given no qualifier and a ban ending today, then result is Disqualified`() {
        val banEndDate = LocalDate.now()
        stubUntilDate(banEndDate, "No qualifier body")

        val result = disqualifiedLicence(statusQualifier = null, disqualifiedUntil = banEndDate)

        assertTrue(result is LicenceSummaryUiState.Disqualified)
    }

    @Test
    fun `Given no qualifier and a past ban end date, then result is NotAvailable`() {
        val result = disqualifiedLicence(statusQualifier = null, disqualifiedUntil = LocalDate.now().minusDays(1))

        assertTrue(result is LicenceSummaryUiState.NotAvailable)
    }

    @Test
    fun `Given no qualifier and disqualifications url is blank, then url falls back to GOV_UK_HOME`() {
        val result = disqualifiedLicence(statusQualifier = null, urls = dvlaUrls.copy(disqualifications = ""))

        assertEquals(Urls.GOV_UK_HOME, (result as LicenceSummaryUiState.Disqualified).url.originalUrl)
    }

    @Test
    fun `Given an unsupported status qualifier, then result is NotAvailable`() {
        val result = disqualifiedLicence(statusQualifier = StatusQualifier.FOR_REASSESSMENT_ONLY)

        assertTrue(result is LicenceSummaryUiState.NotAvailable)
    }

    @Test
    fun `Given disqualified for life, then result is Disqualified with the disqualifications url`() {
        val result = disqualifiedLicence(statusQualifier = StatusQualifier.FOR_LIFE) as LicenceSummaryUiState.Disqualified

        assertEquals("For life description", result.description.displayText.text)
        assertNull(result.description.altText)
        assertEquals(dvlaUrls.disqualifications, result.url.originalUrl)
    }

    @Test
    fun `Given disqualified pending sentence, then result is Disqualified with the disqualifications url`() {
        val result = disqualifiedLicence(
            statusQualifier = StatusQualifier.PENDING_SENTENCE
        ) as LicenceSummaryUiState.Disqualified

        assertEquals("Pending sentence description", result.description.displayText.text)
        assertNull(result.description.altText)
        assertEquals(dvlaUrls.disqualifications, result.url.originalUrl)
    }

    @Test
    fun `Given short term disqualification with a future ban end date, then the date and countdown are shown`() {
        val banEndDate = LocalDate.now().plusDays(55)
        val date = stubUntilDate(banEndDate, "Short term body")

        val result = disqualifiedLicence(
            statusQualifier = StatusQualifier.SHORT_PERIOD_DISQUALIFICATION,
            disqualifiedUntil = banEndDate
        ) as LicenceSummaryUiState.ShortTermDisqualified

        assertEquals("Until $date\n\nShort term body", result.description.displayText.text)
        assertEquals("Disqualified until $date. Short term body", result.description.altText)
        assertEquals("56 days remaining", result.daysRemaining)
    }

    @Test
    fun `Given short term disqualification ending today, then the countdown says 1 day remaining`() {
        val banEndDate = LocalDate.now()
        stubUntilDate(banEndDate, "Short term body")

        val result = disqualifiedLicence(
            statusQualifier = StatusQualifier.SHORT_PERIOD_DISQUALIFICATION,
            disqualifiedUntil = banEndDate
        ) as LicenceSummaryUiState.ShortTermDisqualified

        assertEquals("1 day remaining", result.daysRemaining)
    }

    @Test
    fun `Given short term disqualification with no ban end date, then result is NotAvailable`() {
        val result = disqualifiedLicence(
            statusQualifier = StatusQualifier.SHORT_PERIOD_DISQUALIFICATION,
            disqualifiedUntil = null
        )

        assertTrue(result is LicenceSummaryUiState.NotAvailable)
    }

    @Test
    fun `Given a provisional valid licence with until extended test passed, then status is a message and link row`() {
        val result = mapper.toUiModel(
            makeLicenceDetails(
                status = LicenceStatus.VALID,
                type = LicenceType.PROVISIONAL,
                statusQualifier = StatusQualifier.UNTIL_EXTENDED_TEST_PASSED
            ),
            dvlaUrls
        ) as LicenceSummaryUiState.Success

        val row = (result.licence.statusUi as StatusUiModel.MessageAndLink).messageAndLinkUi
        assertEquals("Previously disqualified message", row.message.displayText)
        assertEquals(dvlaUrls.disqualificationUntilTest, row.url.originalUrl)
    }
}
