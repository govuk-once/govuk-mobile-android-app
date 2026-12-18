package uk.gov.govuk.dwp.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import uk.gov.govuk.dwp.data.remote.model.BioData
import uk.gov.govuk.dwp.data.remote.model.CoreBioResponse

class PersonalDetailsDomainMappingTest {
    @Test
    fun `maps core bio response to domain model`() {
        assertEquals(
            PersonalDetails(name = "Jane Ann Doe", dateOfBirth = "1978-01-05"),
            CoreBioResponse(data = BioData("1978-01-05", "Jane", "Doe", "Ann")).toDomainModel()
        )
    }

    @Test
    fun `omits blank middle name when building full name`() {
        assertEquals(
            PersonalDetails(name = "Sarah Philips", dateOfBirth = "1978-01-05"),
            CoreBioResponse(data = BioData("1978-01-05", "Sarah", "Philips", "")).toDomainModel()
        )
    }
}
