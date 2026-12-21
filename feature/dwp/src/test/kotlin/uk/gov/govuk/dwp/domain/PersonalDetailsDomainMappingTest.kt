package uk.gov.govuk.dwp.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import uk.gov.govuk.dwp.data.remote.model.CoreBioResponse

class PersonalDetailsDomainMappingTest {
    @Test
    fun `maps core bio response to domain model`() {
        assertEquals(
            PersonalDetails(name = "Jane Ann Doe", dateOfBirth = LocalDate.of(1978, 1, 5)),
            toDomainModel(
                CoreBioResponse(dob = "1978-01-05", firstName = "Jane", lastName = "Doe", middleName = "Ann"),
                preferences = null,
                nino = null
            )
        )
    }

    @Test
    fun `omits blank middle name when building full name`() {
        assertEquals(
            PersonalDetails(name = "Sarah Philips", dateOfBirth = LocalDate.of(1978, 1, 5)),
            toDomainModel(
                CoreBioResponse(dob = "1978-01-05", firstName = "Sarah", lastName = "Philips", middleName = ""),
                preferences = null,
                nino = null
            )
        )
    }
}
