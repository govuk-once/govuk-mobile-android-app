package uk.gov.govuk.dwp.data.remote

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import uk.gov.govuk.dwp.data.remote.model.BenefitTypeResponse

interface BenefitTypeApi {
    @GET("benefit-types")
    suspend fun getBenefitTypes(): Response<List<BenefitTypeResponse>>

    @GET("benefit-types/{code}")
    suspend fun getBenefitType(
        @Path("code") code: String
    ): Response<BenefitTypeResponse>
}
