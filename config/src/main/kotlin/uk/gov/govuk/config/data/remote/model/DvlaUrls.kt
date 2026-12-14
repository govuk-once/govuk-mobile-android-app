package uk.gov.govuk.config.data.remote.model

import com.google.gson.annotations.SerializedName

data class DvlaUrls(
    @SerializedName("addVehicle") val addVehicle: String,
    @SerializedName("renewLicence") val renewLicence: String,
    @SerializedName("soldVehicle") val soldVehicle: String,
    @SerializedName("sornRules") val sornRules: String,
    @SerializedName("makeSorn") val makeSorn: String,
    @SerializedName("getLogbook") val getLogbook: String,
    @SerializedName("changeLogbookAddress") val changeLogbookAddress: String,
    @SerializedName("cancelTax") val cancelTax: String,
    @SerializedName("changeLicenceAddress") val changeLicenceAddress: String,
    @SerializedName("changeNameGenderLicence") val changeNameGenderLicence: String,
    @SerializedName("replaceLicence") val replaceLicence: String,
    @SerializedName("manageTaxPayment") val manageTaxPayment: String,
    @SerializedName("taxVehicle") val taxVehicle: String,
    @SerializedName("historicVehicles") val historicVehicles: String,
    @SerializedName("checkMot") val checkMot: String,
    @SerializedName("driverDetails") val driverDetails: String,
    @SerializedName("account") val account: String,
    @SerializedName("contact") val contact: String,
    @SerializedName("buyingUsedCarChecks") val buyingUsedCarChecks: String,
    @SerializedName("reportAbandonedVehicle") val reportAbandonedVehicle: String,
    @SerializedName("reportUntaxedVehicle") val reportUntaxedVehicle: String,
    @SerializedName("reportNoMot") val reportNoMot: String,
    @SerializedName("compareOldNewLicenceCategories") val compareLicenceCategories: String,
    @SerializedName("vehicleWeightExplained") val vehicleWeightExplained: String,
    @SerializedName("addCategoriesToLicence") val addLicenceCategories: String,
    @SerializedName("endorsements") val endorsements: String,
    @SerializedName("reapplyForLicenceHealthCondition") val reapplyForLicenceHealthCondition: String,
    @SerializedName("disqualifications") val disqualifications: String,
    @SerializedName("disqualificationUntilTest") val disqualificationUntilTest: String
)
