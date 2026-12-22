package uk.gov.govuk.dwp.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import uk.gov.govuk.dwp.data.remote.model.AwardAggregatorResponse
import uk.gov.govuk.dwp.data.remote.model.AwardDetailsResponse
import uk.gov.govuk.dwp.data.remote.model.BankValidation
import uk.gov.govuk.dwp.data.remote.model.CapiClaimsResponse
import uk.gov.govuk.dwp.data.remote.model.PaymentsQueryResponse

interface PaymentsApi {
    @GET("award-details")
    suspend fun getAwardDetails(): Response<AwardDetailsResponse>

    @GET("payments-query")
    suspend fun getPaymentsQuery(): Response<List<PaymentsQueryResponse>>

    @GET("award-aggregator")
    suspend fun getAwardAggregator(): Response<AwardAggregatorResponse>

    @GET("capi-claims")
    suspend fun getCapiClaims(): Response<CapiClaimsResponse>

    @POST("bank-validation")
    suspend fun bankValidation(
        @Header("correlation-id") id: String,
        @Header("instigating-system") system: String,
        @Body requestBody: BankValidation
    ): Response<Unit>
}
