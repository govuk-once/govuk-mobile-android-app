package uk.gov.govuk.terms.data

import java.time.Instant
import java.time.OffsetDateTime
import javax.inject.Inject
import javax.inject.Singleton
import uk.gov.govuk.analytics.AnalyticsClient
import uk.gov.govuk.config.data.ConfigRepo
import uk.gov.govuk.terms.data.local.TermsDataStore

internal sealed class TermsAcceptanceState {
    internal data object Accepted : TermsAcceptanceState()
    internal data class NewUser(
        val termsUrl: String
    ) : TermsAcceptanceState()
    internal data class Updated(
        val termsUrl: String
    ) : TermsAcceptanceState()
    internal data object Error : TermsAcceptanceState()
}

@Singleton
internal class TermsRepo @Inject constructor(
    private val termsDataStore: TermsDataStore,
    private val configRepo: ConfigRepo,
    private val analyticsClient: AnalyticsClient
) {
    internal suspend fun termsAccepted(
        acceptedDate: Long = Instant.now().toEpochMilli()
    ) {
        termsDataStore.setTermsAcceptedDate(acceptedDate)
    }

    @Suppress("ReturnCount", "TooGenericExceptionCaught")
    internal suspend fun getTermsAcceptanceState(): TermsAcceptanceState {
        val terms = configRepo.termsAndConditions ?: return TermsAcceptanceState.Error
        val termsAcceptedAt = getTermsAcceptedDate() ?: return TermsAcceptanceState.NewUser(terms.url)

        return try {
            val termsUpdatedAt = OffsetDateTime.parse(terms.lastUpdated).toInstant()
            if (termsUpdatedAt.isAfter(Instant.ofEpochMilli(termsAcceptedAt))) {
                TermsAcceptanceState.Updated(terms.url)
            } else {
                TermsAcceptanceState.Accepted
            }
        } catch (e: Exception) {
            analyticsClient.logException(e)
            TermsAcceptanceState.Error
        }
    }

    private suspend fun getTermsAcceptedDate() = termsDataStore.getTermsAcceptedDate()

    internal suspend fun clear() = termsDataStore.clear()
}
