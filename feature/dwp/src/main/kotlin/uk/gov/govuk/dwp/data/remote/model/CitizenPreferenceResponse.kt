package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class CitizenPreferenceResponse(
    @SerializedName("data") val data: CitizenPreferenceData
)

data class CitizenPreferenceData(
    @SerializedName("mobileNumbers") val mobileNumbers: List<String>,
    @SerializedName("landlinesNumber") val landlineNumbers: List<String>,
    @SerializedName("emailAddresses") val emailAddresses: List<String>,
    @SerializedName("correspondenceIsResidential") val correspondenceIsResidential: Boolean,
    @SerializedName("correspondenceAddresses") val correspondenceAddresses: List<String>,
    @SerializedName("reasonableAdjustments") val reasonableAdjustments: List<String>,
    @SerializedName("languagePreferences") val languagePreferences: String? = null
)
