package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class AwardDetailsResponse(
    @SerializedName("status") val status: String? = null,
    @SerializedName("statusCode") val statusCode: String? = null,
    @SerializedName("ame_last_issued") val lastIssued: Payment? = null,
    @SerializedName("ame_upcoming") val upcoming: Payment? = null,
    @SerializedName("sas_award_details") val awardDetail: AwardBenefit? = null
)
