package uk.gov.govuk.analytics

import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.perf.FirebasePerformance
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class FirebaseAnalyticsClientDebugTest {

    private val firebaseAnalytics = mockk<FirebaseAnalytics>(relaxed = true)
    private val firebaseCrashlytics = mockk<FirebaseCrashlytics>(relaxed = true)
    private val firebasePerformance = mockk<FirebasePerformance>(relaxed = true)
    private val firebaseIdentifiers = mockk<FirebaseIdentifiers>(relaxed = true)

    private lateinit var firebaseAnalyticsClient: FirebaseAnalyticsClient

    @Before
    fun setup() {
        firebaseAnalyticsClient = FirebaseAnalyticsClient(
            firebaseAnalytics,
            firebaseCrashlytics,
            firebasePerformance,
            firebaseIdentifiers
        )
    }

    @Test
    fun `Given a debug build, when an event name is over 40 characters, then throw and don't log it`() {
        val name = "a".repeat(41)

        assertThrows(IllegalStateException::class.java) {
            firebaseAnalyticsClient.logEvent(name, mapOf("param" to "value"))
        }

        verify(exactly = 0) {
            firebaseAnalytics.logEvent(any(), any())
        }
    }

    @Test
    fun `Given a debug build, when a parameter name is over 40 characters, then throw and don't log it`() {
        val parameters = mapOf("p".repeat(41) to "value")

        assertThrows(IllegalStateException::class.java) {
            firebaseAnalyticsClient.logEvent("event_name", parameters)
        }

        verify(exactly = 0) {
            firebaseAnalytics.logEvent(any(), any())
        }
    }

    @Test
    fun `Given a debug build, when names are 40 characters, then log the event`() {
        val name = "a".repeat(40)

        firebaseAnalyticsClient.logEvent(name, mapOf("p".repeat(40) to "value"))

        verify(exactly = 1) {
            firebaseAnalytics.logEvent(name, any())
        }
    }

    @Test
    fun `Given a debug build, when a parameter value is over 100 characters, then log the event`() {
        firebaseAnalyticsClient.logEvent("event_name", mapOf("text" to "v".repeat(101)))

        verify(exactly = 1) {
            firebaseAnalytics.logEvent("event_name", any())
        }
    }
}
