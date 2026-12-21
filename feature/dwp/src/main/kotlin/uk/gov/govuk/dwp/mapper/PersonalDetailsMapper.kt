package uk.gov.govuk.dwp.mapper

import javax.inject.Inject
import uk.gov.govuk.dwp.domain.PersonalDetails
import uk.gov.govuk.dwp.ui.model.PersonalDetailsUiModel
import uk.gov.govuk.dwp.util.toSummaryDisplayFormat

internal class PersonalDetailsMapper @Inject constructor() {
    fun toUiModel(
        details: PersonalDetails
    ) = PersonalDetailsUiModel(
        name = details.name,
        dateOfBirth = details.dateOfBirth?.toSummaryDisplayFormat(),
        nationalInsuranceNumber = details.nationalInsuranceNumber,
        address = details.address,
        mobilePhone = details.mobilePhone,
        email = details.email
    )
}
