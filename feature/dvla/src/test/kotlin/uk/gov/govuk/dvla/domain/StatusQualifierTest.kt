package uk.gov.govuk.dvla.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import uk.gov.govuk.dvla.remote.model.common.StatusQualifier as RemoteStatusQualifier

class StatusQualifierTest {

    @Test
    fun `RemoteStatusQualifier toDomain maps enum values correctly`() {
        assertEquals(StatusQualifier.FOR_REASSESSMENT_ONLY, RemoteStatusQualifier.FOR_REASSESSMENT_ONLY.toDomain())
        assertEquals(StatusQualifier.PHOTO_LICENCE_INVITATION_SENT, RemoteStatusQualifier.PHOTO_LICENCE_INVITATION_SENT.toDomain())
        assertEquals(StatusQualifier.SHORT_PERIOD_DISQUALIFICATION, RemoteStatusQualifier.SHORT_PERIOD_DISQUALIFICATION.toDomain())
        assertEquals(StatusQualifier.UNTIL_TEST_PASSED, RemoteStatusQualifier.UNTIL_TEST_PASSED.toDomain())
        assertEquals(StatusQualifier.UNTIL_EXTENDED_TEST_PASSED, RemoteStatusQualifier.UNTIL_EXTENDED_TEST_PASSED.toDomain())
        assertEquals(StatusQualifier.PENDING_SENTENCE, RemoteStatusQualifier.PENDING_SENTENCE.toDomain())
        assertEquals(StatusQualifier.FOR_LIFE, RemoteStatusQualifier.FOR_LIFE.toDomain())
    }
}
