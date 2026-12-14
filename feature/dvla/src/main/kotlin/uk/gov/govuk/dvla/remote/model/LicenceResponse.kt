package uk.gov.govuk.dvla.remote.model

import com.google.gson.annotations.SerializedName
import uk.gov.govuk.dvla.remote.model.common.EntitlementStatus
import uk.gov.govuk.dvla.remote.model.common.EntitlementType
import uk.gov.govuk.dvla.remote.model.common.LicenceStatus
import uk.gov.govuk.dvla.remote.model.common.LicenceType
import uk.gov.govuk.dvla.remote.model.common.StatusQualifier

data class LicenceResponse(
    @SerializedName("customerDrivingLicence") val drivingLicence: DrivingLicence
)

data class DrivingLicence(
    @SerializedName("licenceType") val licenceType: LicenceType,
    @SerializedName("drivingLicenceNumber") val drivingLicenceNumber: String,
    @SerializedName("driverTitle") val driverTitle: String?,
    @SerializedName("driverFirstNames") val driverFirstNames: String?,
    @SerializedName("driverLastName") val driverLastName: String?,
    @SerializedName("driverFullAddress") val driverFullAddress: String?,
    @SerializedName("tokenValidToDate") val tokenValidToDate: String?,
    @SerializedName("licenceStatus") val licenceStatus: LicenceStatus,
    @SerializedName("entitlements") val entitlements: List<Entitlement>?,
    @SerializedName("statusQualifier") val statusQualifier: StatusQualifier?,
    @SerializedName("disqualifiedUntil") val disqualifiedUntil: String?
)

data class Entitlement(
    @SerializedName("categoryCode") val categoryCode: String?,
    @SerializedName("categoryType") val categoryType: EntitlementType?,
    @SerializedName("fromDate") val fromDate: String?,
    @SerializedName("expiryDate") val expiryDate: String?,
    @SerializedName("categoryStatus") val categoryStatus: EntitlementStatus?,
    @SerializedName("restrictions") val restrictions: List<Restriction>?,
    @SerializedName("categoryLegalLiteral") val categoryLegalLiteral: String?
)

data class Restriction(
    @SerializedName("restrictionCode") val restrictionCode: String?,
    @SerializedName("restrictionLiteral") val restrictionLiteral: String?
)
