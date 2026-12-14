package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

data class AwardDetailData(
    @SerializedName("award_name") val awardName: String,
    @SerializedName("award_start_date") val awardStartDate: String,
    @SerializedName("award_amount_breakdown") val awardBreakdown: List<AwardBreakdown>,
    @SerializedName("award_amount") val awardAmount: Double? = null,
    @SerializedName("award_end_date") val awardEndDate: String? = null,
    @SerializedName("award_type") val awardType: String? = null,
    @SerializedName("deduction_amount") val deductionAmount: Double? = null,
    @SerializedName("deduction_amount_breakdown") val deductionBreakdown: Map<String, JsonElement>? = null,
    @SerializedName("payment_frequency") val paymentFrequency: Int? = null
)
