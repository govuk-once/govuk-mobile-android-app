package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class ResidencyResponse(
    @SerializedName("data") val data: ResidencyData
)

data class ResidencyData(
    @SerializedName("address_line1") val addressLine1: String,
    @SerializedName("address_line2") val addressLine2: String,
    @SerializedName("post_town") val postTown: String,
    @SerializedName("postcode") val postcode: String
)
