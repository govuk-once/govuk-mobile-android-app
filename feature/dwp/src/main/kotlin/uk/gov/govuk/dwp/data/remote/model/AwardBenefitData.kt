package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class AwardBenefitData(
    @SerializedName("status") val status: String,
    @SerializedName("statusCode") val statusCode: Int,
    @SerializedName("data") val data: AwardDetailData? = null,
    @SerializedName("message") val message: String? = null
)
