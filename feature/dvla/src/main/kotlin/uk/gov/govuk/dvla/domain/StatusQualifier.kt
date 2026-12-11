package uk.gov.govuk.dvla.domain

import uk.gov.govuk.dvla.remote.model.common.StatusQualifier as RemoteStatusQualifier

enum class StatusQualifier {
    FOR_RE_ASSESSMENT_ONLY,
    PHOTO_LICENCE_INVITATION_SENT,
    SHORT_PERIOD_DISQUALIFICATION,
    UNTIL_TEST_PASSED,
    UNTIL_EXTENDED_TEST_PASSED,
    PENDING_SENTENCE,
    FOR_LIFE
}

internal fun RemoteStatusQualifier?.toDomain(): StatusQualifier? {
    return when (this) {
        RemoteStatusQualifier.FOR_RE_ASSESSMENT_ONLY -> StatusQualifier.FOR_RE_ASSESSMENT_ONLY
        RemoteStatusQualifier.PHOTO_LICENCE_INVITATION_SENT -> StatusQualifier.PHOTO_LICENCE_INVITATION_SENT
        RemoteStatusQualifier.SHORT_PERIOD_DISQUALIFICATION -> StatusQualifier.SHORT_PERIOD_DISQUALIFICATION
        RemoteStatusQualifier.UNTIL_TEST_PASSED -> StatusQualifier.UNTIL_TEST_PASSED
        RemoteStatusQualifier.UNTIL_EXTENDED_TEST_PASSED -> StatusQualifier.UNTIL_EXTENDED_TEST_PASSED
        RemoteStatusQualifier.PENDING_SENTENCE -> StatusQualifier.PENDING_SENTENCE
        RemoteStatusQualifier.FOR_LIFE -> StatusQualifier.FOR_LIFE
        null -> null
    }
}
