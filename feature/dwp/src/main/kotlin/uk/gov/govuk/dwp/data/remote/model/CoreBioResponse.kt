package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class CoreBioResponse(
    @SerializedName("status") val status: String? = null,
    @SerializedName("statusCode") val statusCode: Int? = null,
    @SerializedName("dob") val dob: String? = null,
    @SerializedName("firstName") val firstName: String? = null,
    @SerializedName("lastName") val lastName: String? = null,
    @SerializedName("middleName") val middleName: String? = null
)
