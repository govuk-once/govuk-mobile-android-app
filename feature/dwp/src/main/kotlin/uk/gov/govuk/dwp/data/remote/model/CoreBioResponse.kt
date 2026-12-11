package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class CoreBioResponse(
    @SerializedName("status") val status: String? = null,
    @SerializedName("statusCode") val statusCode: Int? = null,
    @SerializedName("data") val data: BioData
)
