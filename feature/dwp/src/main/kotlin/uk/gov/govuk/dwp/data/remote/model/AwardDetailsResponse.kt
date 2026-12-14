package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class AwardDetailsResponse(
    @SerializedName("status") val status: String? = null,
    @SerializedName("statusCode") val statusCode: String? = null,
    @SerializedName("data") val data: AwardData
)
