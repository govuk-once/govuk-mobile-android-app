package uk.gov.govuk.dwp.data.remote

import kotlinx.coroutines.CancellationException
import retrofit2.Response
import uk.gov.govuk.data.auth.AuthRepo
import uk.gov.govuk.data.remote.withAuthRetry

@Suppress("TooGenericExceptionCaught", "SwallowedException")
internal suspend fun <T> safeBenefitsApiCall(
    apiCall: suspend () -> Response<T>,
    authRepo: AuthRepo
): BenefitsResult<T> = try {
    val response = withAuthRetry(apiCall, authRepo)
    val body = response.body()
    val code = response.code()

    println(body)

    when {
        response.isSuccessful -> {
            when {
                body != null -> BenefitsResult.Success(body)
                else -> BenefitsResult.Error()
            }
        }

        else -> {
            when {
                @Suppress("MagicNumber")
                code == 404 -> BenefitsResult.NotFound()

                else -> BenefitsResult.Error()
            }
        }
    }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    BenefitsResult.DeviceOffline()
}
