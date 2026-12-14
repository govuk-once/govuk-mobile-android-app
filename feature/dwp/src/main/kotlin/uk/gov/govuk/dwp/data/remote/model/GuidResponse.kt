package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class GuidResponse(
    @SerializedName("data") val data: CitizenIdentifier
)
