package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class NinoResponse(
    @SerializedName("type") val type: String? = null,
    @SerializedName("identifier") val identifier: String? = null
)
