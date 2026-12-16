package uk.gov.govuk.dvla.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import uk.gov.govuk.dvla.remote.model.common.CategoryStatus as RemoteCategoryStatus

@RunWith(Parameterized::class)
class CategoryStatusTest(
    private val remote: RemoteCategoryStatus?,
    private val expected: CategoryStatus,
    private val isDisqualified: Boolean
) {

    @Test
    fun `given a remote categoryStatus, when mapped, then it matches the expected domain value`() {
        assertEquals(expected, remote.toDomain())
    }

    @Test
    fun `given a remote categoryStatus, when mapped and isDisqualified called, then it matches the expected value`() {
        assertEquals(isDisqualified, remote.toDomain().isDisqualified())
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0} -> {1}")
        fun data() = listOf(
            arrayOf<Any>(RemoteCategoryStatus.VALID, CategoryStatus.VALID, false),
            arrayOf<Any>(RemoteCategoryStatus.REVOKED, CategoryStatus.REVOKED, false),
            arrayOf<Any>(RemoteCategoryStatus.REVOKED_UNTIL_TEST_PASS, CategoryStatus.REVOKED_UNTIL_TEST_PASS, false),
            arrayOf<Any>(RemoteCategoryStatus.REVOKED_FOR_MEDICAL_REASONS, CategoryStatus.REVOKED_FOR_MEDICAL_REASONS, false),
            arrayOf<Any>(RemoteCategoryStatus.EXPIRED, CategoryStatus.EXPIRED, false),
            arrayOf<Any>(RemoteCategoryStatus.SURRENDERED, CategoryStatus.SURRENDERED, false),
            arrayOf<Any>(RemoteCategoryStatus.DISQUALIFIED, CategoryStatus.DISQUALIFIED, true),
            arrayOf<Any>(RemoteCategoryStatus.DISQUALIFIED_UNTIL_TEST_PASS, CategoryStatus.DISQUALIFIED_UNTIL_TEST_PASS, true),
            arrayOf<Any>(
                RemoteCategoryStatus.DISQUALIFIED_UNTIL_EXTENDED_TEST_PASS,
                CategoryStatus.DISQUALIFIED_UNTIL_EXTENDED_TEST_PASS,
                true
            ),
            arrayOf<Any>(RemoteCategoryStatus.SUSPENDED, CategoryStatus.SUSPENDED, false),
            arrayOf<Any>(RemoteCategoryStatus.LAPSED, CategoryStatus.LAPSED, false),
            arrayOf<Any>(RemoteCategoryStatus.REFUSED, CategoryStatus.REFUSED, false),
            arrayOf<Any>(RemoteCategoryStatus.REFUSED_FOR_MEDICAL_REASONS, CategoryStatus.REFUSED_FOR_MEDICAL_REASONS, false),
            arrayOf<Any?>(null, CategoryStatus.UNKNOWN, false)
        )
    }
}
