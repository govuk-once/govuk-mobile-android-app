package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class JsapsNotesResponse(
    @SerializedName("data") val data: List<JsapsNote>
)

data class JsapsNote(
    @SerializedName("createdDate") val createdDate: String,
    @SerializedName("note") val note: String
)
