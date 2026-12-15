package uk.gov.govuk.dvla.domain

import uk.gov.govuk.dvla.remote.model.common.CategoryStatus as RemoteCategoryStatus

enum class CategoryStatus {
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

internal fun RemoteCategoryStatus?.toDomain(): CategoryStatus = when (this) {
    RemoteCategoryStatus.VALID -> CategoryStatus.VALID
    RemoteCategoryStatus.REVOKED -> CategoryStatus.REVOKED
    RemoteCategoryStatus.REVOKED_UNTIL_TEST_PASS -> CategoryStatus.REVOKED_UNTIL_TEST_PASS
    RemoteCategoryStatus.REVOKED_FOR_MEDICAL_REASONS -> CategoryStatus.REVOKED_FOR_MEDICAL_REASONS
    RemoteCategoryStatus.EXPIRED -> CategoryStatus.EXPIRED
    RemoteCategoryStatus.SURRENDERED -> CategoryStatus.SURRENDERED
    RemoteCategoryStatus.DISQUALIFIED -> CategoryStatus.DISQUALIFIED
    RemoteCategoryStatus.DISQUALIFIED_UNTIL_TEST_PASS -> CategoryStatus.DISQUALIFIED_UNTIL_TEST_PASS
    RemoteCategoryStatus.DISQUALIFIED_UNTIL_EXTENDED_TEST_PASS -> CategoryStatus.DISQUALIFIED_UNTIL_EXTENDED_TEST_PASS
    RemoteCategoryStatus.SUSPENDED -> CategoryStatus.SUSPENDED
    RemoteCategoryStatus.LAPSED -> CategoryStatus.LAPSED
    RemoteCategoryStatus.REFUSED -> CategoryStatus.REFUSED
    RemoteCategoryStatus.REFUSED_FOR_MEDICAL_REASONS -> CategoryStatus.REFUSED_FOR_MEDICAL_REASONS
    else -> CategoryStatus.UNKNOWN
}

internal fun CategoryStatus.isDisqualified() = this == CategoryStatus.DISQUALIFIED ||
    this == CategoryStatus.DISQUALIFIED_UNTIL_TEST_PASS ||
    this == CategoryStatus.DISQUALIFIED_UNTIL_EXTENDED_TEST_PASS
