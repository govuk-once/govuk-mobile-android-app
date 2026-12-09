package uk.gov.govuk.dvla.domain

import java.time.LocalDate
import uk.gov.govuk.data.extension.toLocalDateOrNull
import uk.gov.govuk.dvla.remote.model.Entitlement as RemoteEntitlement
import uk.gov.govuk.dvla.remote.model.Restriction as RemoteRestriction
import uk.gov.govuk.dvla.remote.model.common.EntitlementStatus as RemoteEntitlementStatus
import uk.gov.govuk.dvla.remote.model.common.EntitlementType as RemoteEntitlementType

data class Entitlement(
    val categoryCode: String,
    val categoryType: EntitlementType,
    val categoryStatus: EntitlementStatus,
    val fromDate: LocalDate? = null,
    val expiryDate: LocalDate? = null,
    val restrictions: List<Restriction> = emptyList(),
    val categoryLegalLiteral: String = ""
)

enum class EntitlementType {
    FULL,
    PROVISIONAL,
    UNKNOWN
}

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

data class Restriction(
    val restrictionCode: String,
    val restrictionLiteral: String
)

internal fun RemoteEntitlement.toDomain(): Entitlement? = categoryCode?.let { code ->
    Entitlement(
        categoryCode = code,
        categoryType = categoryType.toDomain(),
        categoryStatus = categoryStatus.toDomain(),
        fromDate = fromDate.toLocalDateOrNull(),
        expiryDate = expiryDate.toLocalDateOrNull(),
        restrictions = restrictions.orEmpty().mapNotNull { it.toDomain() },
        categoryLegalLiteral = categoryLegalLiteral.orEmpty()
    )
}

internal fun RemoteEntitlementType?.toDomain(): EntitlementType = when (this) {
    RemoteEntitlementType.PROVISIONAL -> EntitlementType.PROVISIONAL
    RemoteEntitlementType.FULL -> EntitlementType.FULL
    else -> EntitlementType.UNKNOWN
}

// 1:1 enum mapping, complexity comes from the number of statuses
@Suppress("CyclomaticComplexMethod")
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

internal fun RemoteRestriction.toDomain(): Restriction? = restrictionCode?.let { code ->
    Restriction(restrictionCode = code, restrictionLiteral = restrictionLiteral.orEmpty())
}
