package uk.gov.govuk.dwp.data.remote

import kotlinx.coroutines.CancellationException
import retrofit2.Response
import uk.gov.govuk.data.auth.AuthRepo
import uk.gov.govuk.data.remote.withAuthRetry

internal suspend fun <T> safeBenefitsApiCall(
    apiCall: suspend () -> Response<T>,
    authRepo: AuthRepo
): BenefitsResult<T> = safeBenefitsApiCall(apiCall, authRepo) { it.body() }

internal suspend fun safeEmptyBenefitsApiCall(
    apiCall: suspend () -> Response<Unit>,
    authRepo: AuthRepo
): BenefitsResult<Unit> = safeBenefitsApiCall(apiCall, authRepo) { Unit }

@Suppress("TooGenericExceptionCaught", "SwallowedException", "MagicNumber")
private suspend fun <T> safeBenefitsApiCall(
    apiCall: suspend () -> Response<T>,
    authRepo: AuthRepo,
    successBody: (Response<T>) -> T?
): BenefitsResult<T> = try {
    val response = withAuthRetry(apiCall, authRepo)

    when {
        response.isSuccessful -> successBody(response)?.let { BenefitsResult.Success(it) }
            ?: BenefitsResult.Error()

        response.code() == 404 -> BenefitsResult.NotFound()

        else -> BenefitsResult.Error()
    }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    BenefitsResult.DeviceOffline()
}
