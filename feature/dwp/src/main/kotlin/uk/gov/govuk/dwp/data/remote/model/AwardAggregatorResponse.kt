package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class AwardAggregatorResponse(
    @SerializedName("data") val data: List<AwardClaimGroup>
)

data class AwardClaimGroup(
    @SerializedName("claimType") val claimType: String,
    @SerializedName("claims") val claims: List<AwardClaim>? = null
)

data class AwardClaim(
    @SerializedName("claimStatus") val claimStatus: String,
    @SerializedName("startDate") val startDate: String,
    @SerializedName("endDate") val endDate: String
)
