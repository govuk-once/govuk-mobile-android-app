package uk.gov.govuk.dwp.data

import javax.inject.Inject
import javax.inject.Singleton
import uk.gov.govuk.data.auth.AuthRepo
import uk.gov.govuk.dwp.data.remote.BenefitsResult
import uk.gov.govuk.dwp.data.remote.PaymentsApi
import uk.gov.govuk.dwp.data.remote.PersonalApi
import uk.gov.govuk.dwp.data.remote.model.AwardAggregatorResponse
import uk.gov.govuk.dwp.data.remote.model.AwardDetailsResponse
import uk.gov.govuk.dwp.data.remote.model.BankValidation
import uk.gov.govuk.dwp.data.remote.model.CapiClaimsResponse
import uk.gov.govuk.dwp.data.remote.model.CitizenPreferenceResponse
import uk.gov.govuk.dwp.data.remote.model.CoreBioResponse
import uk.gov.govuk.dwp.data.remote.model.GuidResponse
import uk.gov.govuk.dwp.data.remote.model.JsapsNotesResponse
import uk.gov.govuk.dwp.data.remote.model.NationalityResponse
import uk.gov.govuk.dwp.data.remote.model.NinoResponse
import uk.gov.govuk.dwp.data.remote.model.PaymentsQueryResponse
import uk.gov.govuk.dwp.data.remote.model.RelationshipResponse
import uk.gov.govuk.dwp.data.remote.model.ResidencyResponse
import uk.gov.govuk.dwp.data.remote.safeBenefitsApiCall
import uk.gov.govuk.dwp.data.remote.safeEmptyBenefitsApiCall

@Suppress("TooManyFunctions")
@Singleton
internal class BenefitsRepo
@Inject
constructor(
    private val paymentsApi: PaymentsApi,
    private val personalApi: PersonalApi,
    private val authRepo: AuthRepo
) {
    suspend fun getAwardDetails(): BenefitsResult<AwardDetailsResponse> = safeBenefitsApiCall(
        apiCall = { paymentsApi.getAwardDetails() },
        authRepo = authRepo
    )

    suspend fun getPaymentsQuery(): BenefitsResult<List<PaymentsQueryResponse>> = safeBenefitsApiCall(
        apiCall = { paymentsApi.getPaymentsQuery() },
        authRepo = authRepo
    )

    suspend fun getAwardAggregator(): BenefitsResult<AwardAggregatorResponse> = safeBenefitsApiCall(
        apiCall = { paymentsApi.getAwardAggregator() },
        authRepo = authRepo
    )

    suspend fun getCapiClaims(): BenefitsResult<CapiClaimsResponse> = safeBenefitsApiCall(
        apiCall = { paymentsApi.getCapiClaims() },
        authRepo = authRepo
    )

    suspend fun bankValidation(
        id: String,
        system: String
    ): BenefitsResult<Unit> {
        val requestBody = BankValidation("", "", "")

        return safeEmptyBenefitsApiCall(
            apiCall = { paymentsApi.bankValidation(id, system, requestBody) },
            authRepo = authRepo
        )
    }

    suspend fun getCoreBio(): BenefitsResult<CoreBioResponse> = safeBenefitsApiCall(
        apiCall = { personalApi.getCoreBio() },
        authRepo = authRepo
    )

    suspend fun getCitizenPreference(): BenefitsResult<CitizenPreferenceResponse> = safeBenefitsApiCall(
        apiCall = { personalApi.getCitizenPreference() },
        authRepo = authRepo
    )

    suspend fun getRelationship(): BenefitsResult<RelationshipResponse> = safeBenefitsApiCall(
        apiCall = { personalApi.getRelationship() },
        authRepo = authRepo
    )

    suspend fun getNationality(): BenefitsResult<NationalityResponse> = safeBenefitsApiCall(
        apiCall = { personalApi.getNationality() },
        authRepo = authRepo
    )

    suspend fun getJsapsNotes(): BenefitsResult<JsapsNotesResponse> = safeBenefitsApiCall(
        apiCall = { personalApi.getJsapsNotes() },
        authRepo = authRepo
    )

    suspend fun getNino(): BenefitsResult<NinoResponse> = safeBenefitsApiCall(
        apiCall = { personalApi.getNino() },
        authRepo = authRepo
    )

    suspend fun getResidency(): BenefitsResult<ResidencyResponse> = safeBenefitsApiCall(
        apiCall = { personalApi.getResidency() },
        authRepo = authRepo
    )

    suspend fun getGuid(): BenefitsResult<GuidResponse> = safeBenefitsApiCall(
        apiCall = { personalApi.getGuid() },
        authRepo = authRepo
    )
}
