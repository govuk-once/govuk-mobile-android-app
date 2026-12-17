package uk.gov.govuk.dvla.domain

import uk.gov.govuk.dvla.remote.model.common.EntitlementStatus as RemoteEntitlementStatus

enum class EntitlementStatus {
    VALID,
    REVOKED,
    REVOKED_UNTIL_TEST_PASS,
    REVOKED_FOR_MEDICAL_REASONS,
    EXPIRED,
    SURRENDERED,
    DISQUALIFIED,
    DISQUALIFIED_UNTIL_TEST_PASS,
    DISQUALIFIED_UNTIL_EXTENDED_TEST_PASS,
    SUSPENDED,
    LAPSED,
    REFUSED,
    REFUSED_FOR_MEDICAL_REASONS,
    UNKNOWN
}

internal fun RemoteEntitlementStatus?.toDomain(): EntitlementStatus = when (this) {
    RemoteEntitlementStatus.VALID -> EntitlementStatus.VALID
    RemoteEntitlementStatus.REVOKED -> EntitlementStatus.REVOKED
    RemoteEntitlementStatus.REVOKED_UNTIL_TEST_PASS -> EntitlementStatus.REVOKED_UNTIL_TEST_PASS
    RemoteEntitlementStatus.REVOKED_FOR_MEDICAL_REASONS -> EntitlementStatus.REVOKED_FOR_MEDICAL_REASONS
    RemoteEntitlementStatus.EXPIRED -> EntitlementStatus.EXPIRED
    RemoteEntitlementStatus.SURRENDERED -> EntitlementStatus.SURRENDERED
    RemoteEntitlementStatus.DISQUALIFIED -> EntitlementStatus.DISQUALIFIED
    RemoteEntitlementStatus.DISQUALIFIED_UNTIL_TEST_PASS -> EntitlementStatus.DISQUALIFIED_UNTIL_TEST_PASS
    RemoteEntitlementStatus.DISQUALIFIED_UNTIL_EXTENDED_TEST_PASS -> EntitlementStatus.DISQUALIFIED_UNTIL_EXTENDED_TEST_PASS
    RemoteEntitlementStatus.SUSPENDED -> EntitlementStatus.SUSPENDED
    RemoteEntitlementStatus.LAPSED -> EntitlementStatus.LAPSED
    RemoteEntitlementStatus.REFUSED -> EntitlementStatus.REFUSED
    RemoteEntitlementStatus.REFUSED_FOR_MEDICAL_REASONS -> EntitlementStatus.REFUSED_FOR_MEDICAL_REASONS
    else -> EntitlementStatus.UNKNOWN
}

internal fun EntitlementStatus.isDisqualified() = this == EntitlementStatus.DISQUALIFIED ||
    this == EntitlementStatus.DISQUALIFIED_UNTIL_TEST_PASS ||
    this == EntitlementStatus.DISQUALIFIED_UNTIL_EXTENDED_TEST_PASS
