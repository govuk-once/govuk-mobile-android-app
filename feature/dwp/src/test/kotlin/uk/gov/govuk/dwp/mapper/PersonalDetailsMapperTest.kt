package uk.gov.govuk.dwp.mapper

import org.junit.Assert.assertEquals
import org.junit.Test
import uk.gov.govuk.dwp.data.remote.model.BioData
import uk.gov.govuk.dwp.data.remote.model.CitizenIdentifier
import uk.gov.govuk.dwp.data.remote.model.CitizenPreferenceData
import uk.gov.govuk.dwp.data.remote.model.CitizenPreferenceResponse
import uk.gov.govuk.dwp.data.remote.model.CoreBioResponse
import uk.gov.govuk.dwp.data.remote.model.NinoResponse
import uk.gov.govuk.dwp.domain.PersonalDetails
import uk.gov.govuk.dwp.domain.toDomainModel
import uk.gov.govuk.dwp.ui.model.PersonalDetailsUiModel

class PersonalDetailsMapperTest {
    private val mapper = PersonalDetailsMapper()

    @Test
    fun `maps profile response models to personal details UI model`() {
        val actual = mapper.toUiModel(
            toDomainModel(
                bio = CoreBioResponse(data = BioData("1978-01-05", "Jane", "Doe", "Ann")),
                preferences = CitizenPreferenceResponse(
                    CitizenPreferenceData(
                        mobileNumbers = listOf("07700900457"),
                        landlineNumbers = emptyList(),
                        emailAddresses = listOf("jane.doe@example.com"),
                        correspondenceIsResidential = true,
                        correspondenceAddresses = listOf("101 Street", "London", "SE23 6FH", ""),
                        reasonableAdjustments = emptyList()
                    )
                ),
                nino = NinoResponse(CitizenIdentifier("NINO", "AB 12 34 56 C"))
            )
        )

        assertEquals(
            PersonalDetailsUiModel(
                name = "Jane Ann Doe",
                dateOfBirth = "5 January 1978",
                nationalInsuranceNumber = "AB 12 34 56 C",
                address = listOf("101 Street", "London", "SE23 6FH"),
                mobilePhone = "07700900457",
                email = "jane.doe@example.com"
            ),
            actual
        )
    }

    @Test
    fun `omits unavailable and blank data`() {
        val actual = mapper.toUiModel(PersonalDetails())

        assertEquals(PersonalDetailsUiModel(), actual)
    }
}
