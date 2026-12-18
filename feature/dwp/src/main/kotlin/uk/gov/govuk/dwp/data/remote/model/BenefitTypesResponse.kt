package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class BenefitTypesResponse(
    @SerializedName("benefits") val benefits: List<BenefitTypeResponse>
)

data class BenefitTypeResponse(
    @SerializedName("code") val code: String,
    @SerializedName("name") val name: String,
    @SerializedName("frequency") val frequency: String,
    @SerializedName("url") val url: String
)
