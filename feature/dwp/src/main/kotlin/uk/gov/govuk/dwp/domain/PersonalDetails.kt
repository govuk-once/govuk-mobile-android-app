package uk.gov.govuk.dwp.domain

import uk.gov.govuk.dwp.data.remote.model.CitizenPreferenceResponse
import uk.gov.govuk.dwp.data.remote.model.CoreBioResponse
import uk.gov.govuk.dwp.data.remote.model.NinoResponse

internal data class PersonalDetails(
    val name: String? = null,
    val dateOfBirth: String? = null,
    val nationalInsuranceNumber: String? = null,
    val address: List<String> = emptyList(),
    val mobilePhone: String? = null,
    val email: String? = null
)

internal fun CoreBioResponse.toDomainModel(): PersonalDetails = PersonalDetails(
    name = listOfNotNull(data.firstName, data.middleName, data.lastName)
        .filter(String::isNotBlank)
        .joinToString(" ")
        .takeIf(String::isNotBlank),
    dateOfBirth = data.dob.takeIf(String::isNotBlank)
)

internal fun CitizenPreferenceResponse.toDomainModel(): PersonalDetails = PersonalDetails(
    address = data.correspondenceAddresses.filter(String::isNotBlank),
    mobilePhone = data.mobileNumbers.firstOrNull()?.takeIf(String::isNotBlank),
    email = data.emailAddresses.firstOrNull()?.takeIf(String::isNotBlank)
)

internal fun NinoResponse.toDomainModel(): PersonalDetails = PersonalDetails(
    nationalInsuranceNumber = data.identifier.takeIf(String::isNotBlank)
)

internal operator fun PersonalDetails.plus(
    other: PersonalDetails
) = PersonalDetails(
    name = name ?: other.name,
    dateOfBirth = dateOfBirth ?: other.dateOfBirth,
    nationalInsuranceNumber = nationalInsuranceNumber ?: other.nationalInsuranceNumber,
    address = address.ifEmpty { other.address },
    mobilePhone = mobilePhone ?: other.mobilePhone,
    email = email ?: other.email
)
