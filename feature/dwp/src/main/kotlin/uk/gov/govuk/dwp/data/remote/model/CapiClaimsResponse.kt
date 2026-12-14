package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class CapiClaimsResponse(
    @SerializedName("data") val data: List<CapiClaim>
)

data class CapiClaim(
    @SerializedName("claim_start_date") val startDate: String,
    @SerializedName("claim_end_date") val endDate: String,
    @SerializedName("entitlementStartDate") val entitlementStartDate: String,
    @SerializedName("periodicity") val periodicity: String,
    @SerializedName("benefitType") val benefitType: String,
    @SerializedName("claim_status") val status: String,
    @SerializedName("awards") val awards: List<CapiAward>
)

data class CapiAward(
    @SerializedName("award_start_date") val startDate: String,
    @SerializedName("award_end_date") val endDate: String,
    @SerializedName("award_status") val status: String,
    @SerializedName("award_amount") val amount: Double,
    @SerializedName("is_joint_claim") val isJointClaim: Boolean,
    @SerializedName("award_Type") val type: String,
    @SerializedName("award_totalEntitlementAmount") val totalEntitlementAmount: Double,
    @SerializedName("awardComponents") val components: List<CapiAwardComponent>
)

data class CapiAwardComponent(
    @SerializedName("type") val type: String,
    @SerializedName("componentRate") val rate: String,
    @SerializedName("componentRateType") val rateType: String,
    @SerializedName("componentAwardAmount") val awardAmount: Double,
    @SerializedName("componentBenefitType") val benefitType: String,
    @SerializedName("jointClaimant") val jointClaimant: CapiJointClaimant
)

data class CapiJointClaimant(
    @SerializedName("id") val id: String,
    @SerializedName("type") val type: String
)
