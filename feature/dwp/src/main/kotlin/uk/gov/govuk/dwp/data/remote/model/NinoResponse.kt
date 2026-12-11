package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class NinoResponse(
    @SerializedName("data") val data: CitizenIdentifier
)
