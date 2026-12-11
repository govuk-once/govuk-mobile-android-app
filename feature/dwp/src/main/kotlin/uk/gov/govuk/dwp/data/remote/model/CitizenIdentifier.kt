package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class CitizenIdentifier(
    @SerializedName("type") val type: String,
    @SerializedName("identifier") val identifier: String
)
