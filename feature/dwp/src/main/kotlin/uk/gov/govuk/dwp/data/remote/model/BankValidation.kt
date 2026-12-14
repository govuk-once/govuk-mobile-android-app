package uk.gov.govuk.dwp.data.remote.model

import com.google.gson.annotations.SerializedName

data class BankValidation(
    @SerializedName("sortCode") val sortCode: String,
    @SerializedName("accountNumber") val accountNumber: String,
    @SerializedName("rollNumber") val rollNumber: String
)
