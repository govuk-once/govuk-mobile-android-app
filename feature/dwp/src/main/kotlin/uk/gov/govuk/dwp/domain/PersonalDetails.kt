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
    name = bio?.data?.let { data ->
        listOfNotNull(data.firstName, data.middleName, data.lastName)
            .filter(String::isNotBlank)
            .joinToString(" ")
            .takeIf(String::isNotBlank)
    },
    dateOfBirth = bio?.data?.dob?.takeIf(String::isNotBlank)?.toLocalDateOrNull(),
    nationalInsuranceNumber = nino?.data?.identifier?.takeIf(String::isNotBlank),
    address = preferences?.data?.correspondenceAddresses.orEmpty().filter(String::isNotBlank),
    mobilePhone = preferences?.data?.mobileNumbers?.firstOrNull(String::isNotBlank),
    email = preferences?.data?.emailAddresses?.firstOrNull(String::isNotBlank)
)
