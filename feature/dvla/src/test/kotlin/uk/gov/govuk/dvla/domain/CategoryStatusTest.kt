package uk.gov.govuk.dvla.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import uk.gov.govuk.dvla.remote.model.common.CategoryStatus as RemoteCategoryStatus

@RunWith(Parameterized::class)
class CategoryStatusTest(
    private val remote: RemoteCategoryStatus?,
    private val expected: CategoryStatus
) {

    @Test
    fun `given a remote categoryStatus, when mapped, then it matches the expected domain value`() {
        assertEquals(expected, remote.toDomain())
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0} -> {1}")
        fun data() = listOf(
            arrayOf(RemoteCategoryStatus.VALID, CategoryStatus.VALID),
            arrayOf(RemoteCategoryStatus.REVOKED, CategoryStatus.REVOKED),
            arrayOf(RemoteCategoryStatus.REVOKED_UNTIL_TEST_PASS, CategoryStatus.REVOKED_UNTIL_TEST_PASS),
            arrayOf(RemoteCategoryStatus.REVOKED_FOR_MEDICAL_REASONS, CategoryStatus.REVOKED_FOR_MEDICAL_REASONS),
            arrayOf(RemoteCategoryStatus.EXPIRED, CategoryStatus.EXPIRED),
            arrayOf(RemoteCategoryStatus.SURRENDERED, CategoryStatus.SURRENDERED),
            arrayOf(RemoteCategoryStatus.DISQUALIFIED, CategoryStatus.DISQUALIFIED),
            arrayOf(RemoteCategoryStatus.DISQUALIFIED_UNTIL_TEST_PASS, CategoryStatus.DISQUALIFIED_UNTIL_TEST_PASS),
            arrayOf(RemoteCategoryStatus.DISQUALIFIED_UNTIL_EXTENDED_TEST_PASS, CategoryStatus.DISQUALIFIED_UNTIL_EXTENDED_TEST_PASS),
            arrayOf(RemoteCategoryStatus.SUSPENDED, CategoryStatus.SUSPENDED),
            arrayOf(RemoteCategoryStatus.LAPSED, CategoryStatus.LAPSED),
            arrayOf(RemoteCategoryStatus.REFUSED, CategoryStatus.REFUSED),
            arrayOf(RemoteCategoryStatus.REFUSED_FOR_MEDICAL_REASONS, CategoryStatus.REFUSED_FOR_MEDICAL_REASONS),
            arrayOf(null, CategoryStatus.UNKNOWN)
        )
    }
}
