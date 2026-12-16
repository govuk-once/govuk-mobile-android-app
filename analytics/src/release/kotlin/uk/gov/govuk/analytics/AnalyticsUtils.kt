package uk.gov.govuk.analytics

internal object AnalyticsUtils {

    @Suppress("UnusedParameter")
    fun checkFirebaseLimits(
        name: String,
        parameters: Map<String, Any>
    ) = Unit
    // No-op in Release builds
}
