package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class CitizenPreferenceResponse(
    @SerializedName("mobileNumbers") val mobileNumbers: List<String> = emptyList(),
    @SerializedName("landlinesNumber") val landlineNumbers: List<String> = emptyList(),
    @SerializedName("emailAddresses") val emailAddresses: List<String> = emptyList(),
    @SerializedName("correspondenceIsResidential") val correspondenceIsResidential: Boolean = false,
    @SerializedName("correspondenceAddresses") val correspondenceAddresses: List<String> = emptyList(),
    @SerializedName("reasonableAdjustments") val reasonableAdjustments: List<String> = emptyList(),
    @SerializedName("languagePreferences") val languagePreferences: String? = null
)
