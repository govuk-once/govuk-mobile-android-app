package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class NationalityResponse(
    @SerializedName("data") val data: String
)
