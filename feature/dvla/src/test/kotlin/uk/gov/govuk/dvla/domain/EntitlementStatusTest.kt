package uk.gov.govuk.dvla.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import uk.gov.govuk.dvla.remote.model.common.EntitlementStatus as RemoteEntitlementStatus

@RunWith(Parameterized::class)
class EntitlementStatusTest(
    private val remote: RemoteEntitlementStatus?,
    private val expected: EntitlementStatus,
    private val isDisqualified: Boolean
) {

    @Test
    fun `given a remote entitlementStatus, when mapped, then it matches the expected domain value`() {
        assertEquals(expected, remote.toDomain())
    }

    @Test
    fun `given a remote entitlementStatus, when mapped and isDisqualified called, then it matches the expected value`() {
        assertEquals(isDisqualified, remote.toDomain().isDisqualified())
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0} -> {1}")
        fun data() = listOf(
            arrayOf<Any>(RemoteEntitlementStatus.VALID, EntitlementStatus.VALID, false),
            arrayOf<Any>(RemoteEntitlementStatus.REVOKED, EntitlementStatus.REVOKED, false),
            arrayOf<Any>(RemoteEntitlementStatus.REVOKED_UNTIL_TEST_PASS, EntitlementStatus.REVOKED_UNTIL_TEST_PASS, false),
            arrayOf<Any>(RemoteEntitlementStatus.REVOKED_FOR_MEDICAL_REASONS, EntitlementStatus.REVOKED_FOR_MEDICAL_REASONS, false),
            arrayOf<Any>(RemoteEntitlementStatus.EXPIRED, EntitlementStatus.EXPIRED, false),
            arrayOf<Any>(RemoteEntitlementStatus.SURRENDERED, EntitlementStatus.SURRENDERED, false),
            arrayOf<Any>(RemoteEntitlementStatus.DISQUALIFIED, EntitlementStatus.DISQUALIFIED, true),
            arrayOf<Any>(RemoteEntitlementStatus.DISQUALIFIED_UNTIL_TEST_PASS, EntitlementStatus.DISQUALIFIED_UNTIL_TEST_PASS, true),
            arrayOf<Any>(
                RemoteEntitlementStatus.DISQUALIFIED_UNTIL_EXTENDED_TEST_PASS,
                EntitlementStatus.DISQUALIFIED_UNTIL_EXTENDED_TEST_PASS,
                true
            ),
            arrayOf<Any>(RemoteEntitlementStatus.SUSPENDED, EntitlementStatus.SUSPENDED, false),
            arrayOf<Any>(RemoteEntitlementStatus.LAPSED, EntitlementStatus.LAPSED, false),
            arrayOf<Any>(RemoteEntitlementStatus.REFUSED, EntitlementStatus.REFUSED, false),
            arrayOf<Any>(RemoteEntitlementStatus.REFUSED_FOR_MEDICAL_REASONS, EntitlementStatus.REFUSED_FOR_MEDICAL_REASONS, false),
            arrayOf<Any?>(null, EntitlementStatus.UNKNOWN, false)
        )
    }
}
