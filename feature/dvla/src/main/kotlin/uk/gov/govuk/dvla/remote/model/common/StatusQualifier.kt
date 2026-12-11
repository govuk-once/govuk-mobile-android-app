package uk.gov.govuk.dvla.remote.model.common

import com.google.gson.annotations.SerializedName

enum class StatusQualifier {
    @SerializedName("For re-assessment only")
    FOR_RE_ASSESSMENT_ONLY,

    @SerializedName("Photo licence invitation sent")
    PHOTO_LICENCE_INVITATION_SENT,

    @SerializedName("Short period disqualification")
    SHORT_PERIOD_DISQUALIFICATION,

    @SerializedName("Until test passed")
    UNTIL_TEST_PASSED,

    @SerializedName("Until extended test passed")
    UNTIL_EXTENDED_TEST_PASSED,

    @SerializedName("Pending sentence")
    PENDING_SENTENCE,

    @SerializedName("For life")
    FOR_LIFE
}
