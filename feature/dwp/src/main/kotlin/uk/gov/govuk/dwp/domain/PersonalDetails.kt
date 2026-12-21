package uk.gov.govuk.dwp.domain

import java.time.LocalDate
import uk.gov.govuk.data.extension.toLocalDateOrNull
import uk.gov.govuk.dwp.data.remote.model.CitizenPreferenceResponse
import uk.gov.govuk.dwp.data.remote.model.CoreBioResponse
import uk.gov.govuk.dwp.data.remote.model.NinoResponse

internal data class PersonalDetails(
    val name: String? = null,
    val dateOfBirth: LocalDate? = null,
    val nationalInsuranceNumber: String? = null,
    val address: List<String> = emptyList(),
    val mobilePhone: String? = null,
    val email: String? = null
)

internal fun toDomainModel(
    bio: CoreBioResponse?,
    preferences: CitizenPreferenceResponse?,
    nino: NinoResponse?
): PersonalDetails = PersonalDetails(
    name = bio?.let { response ->
        listOfNotNull(response.firstName, response.middleName, response.lastName)
            .filter(String::isNotBlank)
            .joinToString(" ")
            .takeIf(String::isNotBlank)
    },
    dateOfBirth = bio?.dob?.takeIf(String::isNotBlank)?.toLocalDateOrNull(),
    nationalInsuranceNumber = nino?.identifier?.takeIf(String::isNotBlank),
    address = preferences?.correspondenceAddresses.orEmpty().filter(String::isNotBlank),
    mobilePhone = preferences?.mobileNumbers?.firstOrNull(String::isNotBlank),
    email = preferences?.emailAddresses?.firstOrNull(String::isNotBlank)
)
