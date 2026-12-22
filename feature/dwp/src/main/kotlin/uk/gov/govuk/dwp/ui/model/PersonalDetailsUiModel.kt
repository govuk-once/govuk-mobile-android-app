package uk.gov.govuk.dwp.ui.model

internal data class PersonalDetailsUiModel(
    val name: String? = null,
    val dateOfBirth: String? = null,
    val nationalInsuranceNumber: String? = null,
    val address: List<String> = emptyList(),
    val mobilePhone: String? = null,
    val email: String? = null
)
