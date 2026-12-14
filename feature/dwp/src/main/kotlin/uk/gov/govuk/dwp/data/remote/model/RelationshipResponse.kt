package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class RelationshipResponse(
    @SerializedName("data") val data: RelationshipsData
)

data class RelationshipsData(
    @SerializedName("pab") val pab: List<RelationshipData>,
    @SerializedName("partner") val partner: List<RelationshipData>,
    @SerializedName("care") val care: List<RelationshipData>
)

data class RelationshipData(
    @SerializedName("firstName") val firstName: String,
    @SerializedName("middleName") val middleName: String,
    @SerializedName("lastName") val lastName: String,
    @SerializedName("dob") val dob: String,
    @SerializedName("relationshipType") val relationshipType: String,
    @SerializedName("relationshipTypeName") val relationshipTypeName: String,
    @SerializedName("guid") val guid: String
)
