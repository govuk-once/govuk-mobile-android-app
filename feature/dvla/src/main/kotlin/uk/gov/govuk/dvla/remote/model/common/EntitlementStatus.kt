package uk.gov.govuk.dvla.remote.model.common

import com.google.gson.annotations.SerializedName

enum class EntitlementStatus {
    @SerializedName("Valid")
    VALID,

    @SerializedName("Revoked")
    REVOKED,

    @SerializedName("Revoked until Test Pass")
    REVOKED_UNTIL_TEST_PASS,

    @SerializedName("Revoked for medical reasons")
    REVOKED_FOR_MEDICAL_REASONS,

    @SerializedName("Expired")
    EXPIRED,

    @SerializedName("Surrendered")
    SURRENDERED,

    @SerializedName("Disqualified")
    DISQUALIFIED,

    @SerializedName("Disqualified until Test Pass")
    DISQUALIFIED_UNTIL_TEST_PASS,

    @SerializedName("Disqualified until Extended Test Pass")
    DISQUALIFIED_UNTIL_EXTENDED_TEST_PASS,

    @SerializedName("Suspended")
    SUSPENDED,

    @SerializedName("Lapsed")
    LAPSED,

    @SerializedName("Refused")
    REFUSED,

    @SerializedName("Refused for medical reasons")
    REFUSED_FOR_MEDICAL_REASONS
}
