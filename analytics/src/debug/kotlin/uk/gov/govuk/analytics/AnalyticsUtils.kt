package uk.gov.govuk.analytics

import android.util.Log

private const val MAX_NAME_LENGTH = 40
private const val MAX_PARAMETER_VALUE_LENGTH = 100
private const val TAG = "FirebaseAnalyticsClient"

internal object AnalyticsUtils {

    /**
     * Firebase quietly drops an event whose name is over 40 characters, and a parameter whose name
     * is, so fail fast: names are fixed in the code. Long parameter values depend on what the user
     * typed or opened, so they're only logged.
     */
    fun checkFirebaseLimits(
        name: String,
        parameters: Map<String, Any>
    ) {
        val longNames = (listOf(name) + parameters.keys).filter { it.length > MAX_NAME_LENGTH }
        check(longNames.isEmpty()) {
            "Firebase drops names over $MAX_NAME_LENGTH characters: $longNames"
        }
        parameters.forEach { (key, value) ->
            if (value is String && value.length > MAX_PARAMETER_VALUE_LENGTH) {
                Log.w(TAG, "$name: value of '$key' is over $MAX_PARAMETER_VALUE_LENGTH characters")
            }
        }
    }
}
