package uk.gov.govuk.dwp.data

import javax.inject.Inject
import javax.inject.Singleton
import uk.gov.govuk.data.auth.AuthRepo
import uk.gov.govuk.dwp.data.remote.BenefitTypeApi
import uk.gov.govuk.dwp.data.remote.BenefitsResult
import uk.gov.govuk.dwp.data.remote.model.BenefitTypeResponse
import uk.gov.govuk.dwp.data.remote.safeBenefitsApiCall

@Singleton
internal class BenefitTypeRepo
@Inject
constructor(
    private val benefitTypeApi: BenefitTypeApi,
    private val authRepo: AuthRepo
) {
    suspend fun getBenefitTypes(): BenefitsResult<List<BenefitTypeResponse>> = safeBenefitsApiCall(
        apiCall = { benefitTypeApi.getBenefitTypes() },
        authRepo = authRepo
    )

    suspend fun getBenefitType(
        code: String
    ): BenefitsResult<BenefitTypeResponse> = safeBenefitsApiCall(
        apiCall = { benefitTypeApi.getBenefitType(code) },
        authRepo = authRepo
    )
}
