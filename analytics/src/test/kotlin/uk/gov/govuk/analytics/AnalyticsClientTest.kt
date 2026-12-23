package uk.gov.govuk.analytics

import com.google.firebase.analytics.FirebaseAnalytics
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import uk.gov.govuk.analytics.data.AnalyticsRepo
import uk.gov.govuk.analytics.data.local.AnalyticsEnabledState.DISABLED
import uk.gov.govuk.analytics.data.local.AnalyticsEnabledState.ENABLED
import uk.gov.govuk.analytics.data.local.AnalyticsEnabledState.NOT_SET
import uk.gov.govuk.analytics.data.local.model.AbTestEvent
import uk.gov.govuk.analytics.data.local.model.EcommerceEvent

class AnalyticsClientTest {

    private val analyticsRepo = mockk<AnalyticsRepo>(relaxed = true)
    private val firebaseAnalyticClient = mockk<FirebaseAnalyticsClient>(relaxed = true)
    private val analyticsCoordinator = mockk<AnalyticsCoordinatorInterface>(relaxed = true)

    private lateinit var analyticsClient: AnalyticsClient

    @Before
    fun setup() {
        analyticsClient = AnalyticsClient(
            analyticsRepo,
            firebaseAnalyticClient,
            analyticsCoordinator
        )

        every { analyticsRepo.analyticsEnabledState } returns ENABLED
        analyticsClient.isUserSessionActive = { true }
    }

    @Test
    fun `Given analytics are disabled, when an event is logged, then do not log event`() = runTest {
        coEvery { analyticsRepo.analyticsEnabledState } returns DISABLED

        analyticsClient.screenView(
            screenClass = "screenClass",
            screenName = "screenName",
            title = "title"
        )

        verify(exactly = 0) {
            analyticsCoordinator.logEvent(any(), any())
        }
    }

    @Test
    fun `Given analytics are not set, when an event is logged, then do not log event`() = runTest {
        analyticsClient.isUserSessionActive = { false }

        analyticsClient.screenView(
            screenClass = "screenClass",
            screenName = "screenName",
            title = "title"
        )

        verify(exactly = 0) {
            analyticsCoordinator.logEvent(any(), any())
        }
    }

    @Test
    fun `Given user session is not active, when an event is logged, then do not log event`() = runTest {
        coEvery { analyticsRepo.analyticsEnabledState } returns NOT_SET

        analyticsClient.screenView(
            screenClass = "screenClass",
            screenName = "screenName",
            title = "title"
        )

        verify(exactly = 0) {
            analyticsCoordinator.logEvent(any(), any())
        }
    }

    @Test
    fun `Given analytics are disabled, when a select item ecommerce event is logged, then do not log event`() = runTest {
        coEvery { analyticsRepo.analyticsEnabledState } returns DISABLED

        analyticsClient.selectItemEvent(
            ecommerceEvent = EcommerceEvent(
                itemListName = "Topics",
                itemListId = "Benefits",
                items = emptyList(),
                totalItemCount = 0
            ),
            selectedItemIndex = 42
        )

        verify(exactly = 0) {
            analyticsCoordinator.logEcommerceEvent(any(), any(), null)
        }
    }

    @Test
    fun `Given analytics are not set, when a select item ecommerce event is logged, then do not log event`() = runTest {
        coEvery { analyticsRepo.analyticsEnabledState } returns NOT_SET

        analyticsClient.selectItemEvent(
            ecommerceEvent = EcommerceEvent(
                itemListName = "Topics",
                itemListId = "Benefits",
                items = emptyList(),
                totalItemCount = 0
            ),
            selectedItemIndex = 42
        )

        verify(exactly = 0) {
            analyticsCoordinator.logEcommerceEvent(any(), any(), 42)
        }
    }

    @Test
    fun `Given analytics are disabled, when a view list item ecommerce event is logged, then do not log event`() = runTest {
        coEvery { analyticsRepo.analyticsEnabledState } returns DISABLED

        analyticsClient.viewItemListEvent(
            ecommerceEvent = EcommerceEvent(
                itemListName = "Topics",
                itemListId = "Benefits",
                items = emptyList(),
                totalItemCount = 0
            )
        )

        verify(exactly = 0) {
            analyticsCoordinator.logEcommerceEvent(any(), any(), null)
        }
    }

    @Test
    fun `Given analytics are not set, when a view list item ecommerce event is logged, then do not log event`() = runTest {
        coEvery { analyticsRepo.analyticsEnabledState } returns NOT_SET

        analyticsClient.viewItemListEvent(
            ecommerceEvent = EcommerceEvent(
                itemListName = "Topics",
                itemListId = "Benefits",
                items = emptyList(),
                totalItemCount = 0
            )
        )

        verify(exactly = 0) {
            analyticsCoordinator.logEcommerceEvent(any(), any(), null)
        }
    }

    @Test
    fun `Given a user session is not active, when an ecommerce event is logged, then do not log event`() = runTest {
        analyticsClient.isUserSessionActive = { false }

        analyticsClient.selectItemEvent(
            ecommerceEvent = EcommerceEvent(
                itemListName = "Topics",
                itemListId = "Benefits",
                items = emptyList(),
                totalItemCount = 0
            ),
            selectedItemIndex = 42
        )

        verify(exactly = 0) {
            analyticsCoordinator.logEcommerceEvent(any(), any(), null)
        }
    }

    @Test
    fun `Given a screen view, then log event`() {
        analyticsClient.screenView(
            screenClass = "screenClass",
            screenName = "screenName",
            title = "title"
        )

        verify {
            analyticsCoordinator.logEvent(
                FirebaseAnalytics.Event.SCREEN_VIEW,
                mapOf(
                    FirebaseAnalytics.Param.SCREEN_CLASS to "screenClass",
                    FirebaseAnalytics.Param.SCREEN_NAME to "screenName",
                    "screen_title" to "title",
                    "language" to Locale.getDefault().language
                )
            )
        }
    }

    @Test
    fun `Given a home screen view, then log event with a type`() {
        analyticsClient.screenViewWithType(
            screenClass = "screenClass",
            screenName = "screenName",
            title = "title",
            type = "type"
        )

        verify {
            analyticsCoordinator.logEvent(
                FirebaseAnalytics.Event.SCREEN_VIEW,
                mapOf(
                    FirebaseAnalytics.Param.SCREEN_CLASS to "screenClass",
                    FirebaseAnalytics.Param.SCREEN_NAME to "screenName",
                    "screen_title" to "title",
                    "type" to "type",
                    "language" to Locale.getDefault().language
                )
            )
        }
    }

    @Test
    fun `Given a button click, then log event`() {
        analyticsClient.buttonClick("text")

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "Button",
                    "external" to false,
                    "language" to Locale.getDefault().language,
                    "text" to "text"
                )
            )
        }
    }

    @Test
    fun `Given a button click with optional parameters, then log event`() {
        analyticsClient.buttonClick(
            text = "text",
            url = "url",
            external = true,
            section = "section"
        )

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "Button",
                    "external" to true,
                    "url" to "url",
                    "section" to "section",
                    "language" to Locale.getDefault().language,
                    "text" to "text"
                )
            )
        }
    }

    @Test
    fun `Given a chat question, then log event`() {
        analyticsClient.chat()

        verify {
            analyticsCoordinator.logEvent(
                "Chat",
                mapOf(
                    "action" to "Ask Question",
                    "type" to "typed"
                )
            )
        }
    }

    @Test
    fun `Given a chat suggestion is selected, then log event`() {
        analyticsClient.chat(type = "suggestion", section = "chat")

        verify {
            analyticsCoordinator.logEvent(
                "Chat",
                mapOf(
                    "action" to "Ask Question",
                    "type" to "suggestion",
                    "section" to "chat"
                )
            )
        }
    }

    @Test
    fun `Given a chat feedback item is clicked, then log event`() {
        analyticsClient.chatFeedback(text = "text", action = "action", questionId = "questionId")

        verify {
            analyticsCoordinator.logEvent(
                "ChatFeedback",
                mapOf(
                    "text" to "text",
                    "action" to "action",
                    "questionId" to "questionId",
                    "type" to "Feedback",
                    "section" to "Chat"
                )
            )
        }
    }

    @Test
    fun `Given a Notification Centre URL is launched, then log event`() {
        val testUrl = "Test"
        analyticsClient.messagesUrlLaunched(testUrl)

        verify {
            analyticsCoordinator.logEvent(
                "MessagesUrlLaunched",
                mapOf(
                    "url" to testUrl
                )
            )
        }
    }

    @Test
    fun `Given a Notification is marked unread, then log event`() {
        analyticsClient.messagesMarkUnread()

        verify {
            analyticsCoordinator.logEvent(
                "MessagesMarkUnread",
                mapOf()
            )
        }
    }

    @Test
    fun `Given a Notification is clicked for delete, then log event`() {
        analyticsClient.messagesDelete()

        verify {
            analyticsCoordinator.logEvent(
                "MessagesDelete",
                mapOf(
                    "action" to "tap"
                )
            )
        }
    }

    @Test
    fun `Given a Notification is confirmed for delete, then log event`() {
        analyticsClient.messagesConfirmDelete()

        verify {
            analyticsCoordinator.logEvent(
                "MessagesDelete",
                mapOf(
                    "action" to "confirm"
                )
            )
        }
    }

    @Test
    fun `Given a Notification delete is cancelled, then log event`() {
        analyticsClient.messagesCancelDelete()

        verify {
            analyticsCoordinator.logEvent(
                "MessagesDelete",
                mapOf(
                    "action" to "cancel"
                )
            )
        }
    }

    @Test
    fun `Given a Notification is not found, then log event`() {
        analyticsClient.messagesNotFound()

        verify {
            analyticsCoordinator.logEvent(
                "MessagesNotFound",
                mapOf()
            )
        }
    }

    @Test
    fun `Given an AB test event, then log event`() {
        val event = mockk<AbTestEvent> {
            every { eventName } returns "test_event"
        }

        analyticsClient.abTestEvent(event)

        verify {
            analyticsCoordinator.logEvent(
                "test_event",
                mapOf()
            )
        }
    }

    @Test
    fun `Given a search, then log event`() {
        analyticsClient.search("search term")

        verify {
            analyticsCoordinator.logEvent(
                "Search",
                mapOf(
                    "type" to "typed",
                    "text" to "search term"
                )
            )
        }
    }

    @Test
    fun `Given a search with postcode, then redact and log event`() {
        analyticsClient.search("search term A1 1AA")

        verify {
            analyticsCoordinator.logEvent(
                "Search",
                mapOf(
                    "type" to "typed",
                    "text" to "search term [postcode]"
                )
            )
        }
    }

    @Test
    fun `Given a search with email address, then redact and log event`() {
        analyticsClient.search("search term test@email.com")

        verify {
            analyticsCoordinator.logEvent(
                "Search",
                mapOf(
                    "type" to "typed",
                    "text" to "search term [email]"
                )
            )
        }
    }

    @Test
    fun `Given a search with NI number, then redact and log event`() {
        analyticsClient.search("search term AA 00 00 00 A")

        verify {
            analyticsCoordinator.logEvent(
                "Search",
                mapOf(
                    "type" to "typed",
                    "text" to "search term [NI number]"
                )
            )
        }
    }

    @Test
    fun `Given a search with a section, then section is included in log event`() {
        analyticsClient.search("france", section = "country_search")

        verify {
            analyticsCoordinator.logEvent(
                "Search",
                mapOf(
                    "type" to "typed",
                    "text" to "france",
                    "section" to "country_search"
                )
            )
        }
    }

    @Test
    fun `Given a search with a results count, then results is included in log event`() {
        analyticsClient.search("narnia", section = "country_search", extraParams = mapOf("results" to 0))

        verify {
            analyticsCoordinator.logEvent(
                "Search",
                mapOf(
                    "type" to "typed",
                    "text" to "narnia",
                    "section" to "country_search",
                    "results" to 0
                )
            )
        }
    }

    @Test
    fun `Given a search with a results count and postcode, then redact and log event with results`() {
        analyticsClient.search("A1 1AA", section = "country_search", extraParams = mapOf("results" to 0))

        verify {
            analyticsCoordinator.logEvent(
                "Search",
                mapOf(
                    "type" to "typed",
                    "text" to "[postcode]",
                    "section" to "country_search",
                    "results" to 0
                )
            )
        }
    }

    @Test
    fun `Given an autocomplete, then log event`() {
        analyticsClient.autocomplete("input")

        verify {
            analyticsCoordinator.logEvent(
                "Search",
                mapOf(
                    "type" to "autocomplete",
                    "text" to "input"
                )
            )
        }
    }

    @Test
    fun `Given an autocomplete with postcode, then redact and log event`() {
        analyticsClient.autocomplete("input A1 1AA")

        verify {
            analyticsCoordinator.logEvent(
                "Search",
                mapOf(
                    "type" to "autocomplete",
                    "text" to "input [postcode]"
                )
            )
        }
    }

    @Test
    fun `Given an autocomplete with email address, then redact and log event`() {
        analyticsClient.autocomplete("input test@email.com")

        verify {
            analyticsCoordinator.logEvent(
                "Search",
                mapOf(
                    "type" to "autocomplete",
                    "text" to "input [email]"
                )
            )
        }
    }

    @Test
    fun `Given an autocomplete with NI number, then redact and log event`() {
        analyticsClient.autocomplete("input AA 00 00 00 A")

        verify {
            analyticsCoordinator.logEvent(
                "Search",
                mapOf(
                    "type" to "autocomplete",
                    "text" to "input [NI number]"
                )
            )
        }
    }

    @Test
    fun `Given a history search, then log event`() {
        analyticsClient.history("input")

        verify {
            analyticsCoordinator.logEvent(
                "Search",
                mapOf(
                    "type" to "history",
                    "text" to "input"
                )
            )
        }
    }

    @Test
    fun `Given a history search with postcode, then redact and log event`() {
        analyticsClient.history("input A1 1AA")

        verify {
            analyticsCoordinator.logEvent(
                "Search",
                mapOf(
                    "type" to "history",
                    "text" to "input [postcode]"
                )
            )
        }
    }

    @Test
    fun `Given a history search with email address, then redact and log event`() {
        analyticsClient.history("input test@email.com")

        verify {
            analyticsCoordinator.logEvent(
                "Search",
                mapOf(
                    "type" to "history",
                    "text" to "input [email]"
                )
            )
        }
    }

    @Test
    fun `Given a history search with NI number, then redact and log event`() {
        analyticsClient.history("input AA 00 00 00 A")

        verify {
            analyticsCoordinator.logEvent(
                "Search",
                mapOf(
                    "type" to "history",
                    "text" to "input [NI number]"
                )
            )
        }
    }

    @Test
    fun `Given a search result click, then log event`() {
        analyticsClient.searchResultClick("search result title", "search result link")

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "SearchResult",
                    "external" to true,
                    "language" to Locale.getDefault().language,
                    "text" to "search result title",
                    "url" to "search result link"
                )
            )
        }
    }

    @Test
    fun `Given a question answer is returned in chat, then log event`() {
        analyticsClient.chatQuestionAnswerReturnedEvent()

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "ChatQuestionAnswerReturned",
                    "external" to false,
                    "language" to Locale.getDefault().language,
                    "text" to "Chat Question Answer Returned"
                )
            )
        }
    }

    @Test
    fun `Given chat earlier questions are loaded, then log event`() {
        analyticsClient.chatEarlierQuestionsLoadedEvent()

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "ChatEarlierQuestionsLoaded",
                    "external" to false,
                    "language" to Locale.getDefault().language,
                    "text" to "Chat Earlier Questions Loaded"
                )
            )
        }
    }

    @Test
    fun `Given a chat response markdown link click, then log event`() {
        analyticsClient.chatMarkdownLinkClick("chat title", "chat link")

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "ChatMarkdownLink",
                    "external" to true,
                    "language" to Locale.getDefault().language,
                    "text" to "chat title",
                    "url" to "chat link"
                )
            )
        }
    }

    @Test
    fun `Given a visited item click, then log event`() {
        analyticsClient.visitedItemClick("visited item title", "visited item link")

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "VisitedItem",
                    "external" to true,
                    "language" to Locale.getDefault().language,
                    "text" to "visited item title",
                    "url" to "visited item link"
                )
            )
        }
    }

    @Test
    fun `Given an external settings item click, then log event`() {
        analyticsClient.settingsItemClick("settings item title", "settings item link")

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "SettingsItem",
                    "external" to true,
                    "language" to Locale.getDefault().language,
                    "text" to "settings item title",
                    "url" to "settings item link"
                )
            )
        }
    }

    @Test
    fun `Given a internal settings item click, then log event`() {
        analyticsClient.settingsItemClick("settings item title", external = false)

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "SettingsItem",
                    "external" to false,
                    "language" to Locale.getDefault().language,
                    "text" to "settings item title"
                )
            )
        }
    }

    @Test
    fun `Given a tab click, then log event`() {
        analyticsClient.tabClick("text")

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "Tab",
                    "external" to false,
                    "language" to Locale.getDefault().language,
                    "text" to "text"
                )
            )
        }
    }

    @Test
    fun `Given a widget click with no url, then log event`() {
        analyticsClient.widgetClick(
            text = "text",
            external = false,
            section = "section"
        )

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "Widget",
                    "external" to false,
                    "language" to Locale.getDefault().language,
                    "text" to "text",
                    "section" to "section"
                )
            )
        }
    }

    @Test
    fun `Given a widget click with url, then log event`() {
        analyticsClient.widgetClick(
            text = "text",
            url = "url",
            external = true,
            section = "section"
        )

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "Widget",
                    "url" to "url",
                    "external" to true,
                    "language" to Locale.getDefault().language,
                    "text" to "text",
                    "section" to "section"
                )
            )
        }
    }

    @Test
    fun `Given a suppress widget click, then log event`() {
        analyticsClient.suppressWidgetClick("id", "section")

        verify {
            analyticsCoordinator.logEvent(
                "Function",
                mapOf(
                    "type" to "Widget",
                    "language" to Locale.getDefault().language,
                    "text" to "id",
                    "section" to "section",
                    "action" to "Remove"
                )
            )
        }
    }

    @Test
    fun `Given a widget function, then log event`() {
        analyticsClient.widgetFunction(
            text = "text",
            section = "section",
            action = "action"
        )

        verify {
            analyticsCoordinator.logEvent(
                "Function",
                mapOf(
                    "type" to "Widget",
                    "language" to Locale.getDefault().language,
                    "text" to "text",
                    "section" to "section",
                    "action" to "action"
                )
            )
        }
    }

    @Test
    fun `Given a deep link event, When the app has the deep link, then log event`() {
        analyticsClient.deepLinkEvent(true, "url")

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "DeepLink",
                    "external" to false,
                    "language" to Locale.getDefault().language,
                    "text" to "Opened",
                    "url" to "url"
                )
            )
        }
    }

    @Test
    fun `Given a deep link event, When the app doesn't have the deep link, then log event`() {
        analyticsClient.deepLinkEvent(false, "url")

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "DeepLink",
                    "external" to false,
                    "language" to Locale.getDefault().language,
                    "text" to "Failed",
                    "url" to "url"
                )
            )
        }
    }

    @Test
    fun `Given a toggle function, then log event`() {
        analyticsClient.toggleFunction(
            text = "text",
            section = "section",
            action = "action"
        )

        verify {
            analyticsCoordinator.logEvent(
                "Function",
                mapOf(
                    "type" to "Toggle",
                    "language" to Locale.getDefault().language,
                    "text" to "text",
                    "section" to "section",
                    "action" to "action"
                )
            )
        }
    }

    @Test
    fun `Given a granted notification permission result, then log event`() {
        analyticsClient.notificationPermissionResult(
            type = "System",
            granted = true,
            section = "section"
        )

        verify {
            analyticsCoordinator.logEvent(
                "Function",
                mapOf(
                    "type" to "System",
                    "language" to Locale.getDefault().language,
                    "text" to "Notification permission",
                    "section" to "section",
                    "action" to "Granted"
                )
            )
        }
    }

    @Test
    fun `Given a denied notification permission result, then log event`() {
        analyticsClient.notificationPermissionResult(
            type = "Settings",
            granted = false,
            section = "section"
        )

        verify {
            analyticsCoordinator.logEvent(
                "Function",
                mapOf(
                    "type" to "Settings",
                    "language" to Locale.getDefault().language,
                    "text" to "Notification permission",
                    "section" to "section",
                    "action" to "Denied"
                )
            )
        }
    }

    @Test
    fun `Given a button function, then log event`() {
        analyticsClient.buttonFunction(
            text = "text",
            section = "section",
            action = "action"
        )

        verify {
            analyticsCoordinator.logEvent(
                "Function",
                mapOf(
                    "type" to "Button",
                    "language" to Locale.getDefault().language,
                    "text" to "text",
                    "section" to "section",
                    "action" to "action"
                )
            )
        }
    }

    @Test
    fun `Given analytics are not set, when is analytics consent required, then return true`() {
        coEvery { analyticsRepo.analyticsEnabledState } returns NOT_SET

        runTest {
            assertTrue(analyticsClient.isAnalyticsConsentRequired())
        }
    }

    @Test
    fun `Given analytics are enabled, when is analytics consent required, then return false`() {
        coEvery { analyticsRepo.analyticsEnabledState } returns ENABLED

        runTest {
            assertFalse(analyticsClient.isAnalyticsConsentRequired())
        }
    }

    @Test
    fun `Given analytics are disabled, when is analytics consent required, then return false`() {
        coEvery { analyticsRepo.analyticsEnabledState } returns DISABLED

        runTest {
            assertFalse(analyticsClient.isAnalyticsConsentRequired())
        }
    }

    @Test
    fun `Given analytics are not set, when is analytics enabled, then return false`() {
        coEvery { analyticsRepo.analyticsEnabledState } returns NOT_SET

        runTest {
            assertFalse(analyticsClient.isAnalyticsEnabled())
        }
    }

    @Test
    fun `Given analytics are enabled, when is analytics enabled, then return true`() {
        coEvery { analyticsRepo.analyticsEnabledState } returns ENABLED

        runTest {
            assertTrue(analyticsClient.isAnalyticsEnabled())
        }
    }

    @Test
    fun `Given analytics are disabled, when is analytics enabled, then return false`() {
        coEvery { analyticsRepo.analyticsEnabledState } returns DISABLED

        runTest {
            assertFalse(analyticsClient.isAnalyticsEnabled())
        }
    }

    @Test
    fun `Given analytics are not set, when is analytics enabled flow, then emit false`() = runTest {
        every { analyticsRepo.analyticsEnabledStateFlow } returns MutableStateFlow(NOT_SET)

        assertFalse(analyticsClient.isAnalyticsEnabledFlow.first())
    }

    @Test
    fun `Given analytics are enabled, when is analytics enabled flow, then emit true`() = runTest {
        every { analyticsRepo.analyticsEnabledStateFlow } returns MutableStateFlow(ENABLED)

        assertTrue(analyticsClient.isAnalyticsEnabledFlow.first())
    }

    @Test
    fun `Given analytics are disabled, when is analytics enabled flow, then emit false`() = runTest {
        every { analyticsRepo.analyticsEnabledStateFlow } returns MutableStateFlow(DISABLED)

        assertFalse(analyticsClient.isAnalyticsEnabledFlow.first())
    }

    @Test
    fun `Given analytics state changes, when is analytics enabled flow, then emit distinct values`() = runTest {
        val stateFlow = MutableStateFlow(NOT_SET)
        every { analyticsRepo.analyticsEnabledStateFlow } returns stateFlow

        val results = mutableListOf<Boolean>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            analyticsClient.isAnalyticsEnabledFlow.take(3).toList(results)
        }

        stateFlow.value = DISABLED
        stateFlow.value = ENABLED
        stateFlow.value = DISABLED

        job.join()
        assertEquals(listOf(false, true, false), results)
    }

    @Test
    fun `Given analytics have been enabled, then enable`() {
        runTest {
            analyticsClient.enable()

            coVerify {
                analyticsRepo.analyticsEnabled()
                analyticsCoordinator.initialize()
            }
        }
    }

    @Test
    fun `Given analytics have been disabled, then disable`() {
        runTest {
            analyticsClient.disable()

            coVerify {
                analyticsRepo.analyticsDisabled()
                firebaseAnalyticClient.disable()
            }
        }
    }

    @Test
    fun `Given analytics have been cleared, then clear`() {
        runTest {
            analyticsClient.clear()

            coVerify {
                analyticsRepo.clear()
            }
        }
    }

    @Test
    fun `Given topics have been customised, then set user property`() {
        analyticsClient.topicsCustomised()

        verify {
            firebaseAnalyticClient.setUserProperty("topics_customised", "true")
        }
    }

    @Test
    fun `Given a topic has been selected, then log an event`() {
        val topicItems = listOf(
            EcommerceEvent.Item(
                itemName = "Universal Credit",
                itemCategory = "Popular pages in this topic",
                locationId = "/universal-credit"
            )
        )

        val ecommerceEvent = EcommerceEvent(
            itemListName = "Topics",
            itemListId = "Benefits",
            items = topicItems,
            totalItemCount = 5
        )

        analyticsClient.selectItemEvent(
            ecommerceEvent = ecommerceEvent,
            selectedItemIndex = 42
        )

        verify {
            analyticsCoordinator.logEcommerceEvent(
                event = FirebaseAnalytics.Event.SELECT_ITEM,
                ecommerceEvent = ecommerceEvent,
                selectedItemIndex = 42
            )
        }
    }

    @Test
    fun `Given a topic has been viewed and it has items, then log an event`() {
        val topicItems = listOf(
            EcommerceEvent.Item(
                itemName = "Universal Credit",
                itemCategory = "Popular pages in this topic",
                locationId = "/universal-credit"
            ),
            EcommerceEvent.Item(
                itemName = "How to claim Universal Credit",
                itemCategory = "Step by Step guides",
                locationId = "/how-to-claim-universal-credit"
            ),
            EcommerceEvent.Item(
                itemName = "Managing your benefits",
                itemCategory = "Browse",
                locationId = ""
            )
        )

        val ecommerceEvent = EcommerceEvent(
            itemListName = "Topics",
            itemListId = "Benefits",
            items = topicItems,
            totalItemCount = 5
        )

        analyticsClient.viewItemListEvent(
            ecommerceEvent = ecommerceEvent
        )

        verify {
            analyticsCoordinator.logEcommerceEvent(
                event = FirebaseAnalytics.Event.VIEW_ITEM_LIST,
                ecommerceEvent = ecommerceEvent,
                null
            )
        }
    }

    @Test
    fun `Given a topic has been viewed and it has no items, then log an event`() {
        val topicItems = emptyList<EcommerceEvent.Item>()

        val ecommerceEvent = EcommerceEvent(
            itemListName = "Topics",
            itemListId = "Benefits",
            items = topicItems,
            totalItemCount = 5
        )

        analyticsClient.viewItemListEvent(
            ecommerceEvent = ecommerceEvent
        )

        verify {
            analyticsCoordinator.logEcommerceEvent(
                event = FirebaseAnalytics.Event.VIEW_ITEM_LIST,
                ecommerceEvent = ecommerceEvent,
                null
            )
        }
    }

    @Test
    fun `Given an exception is logged, then log an exception`() {
        val exception = IllegalArgumentException()

        analyticsClient.logException(exception)

        verify {
            firebaseAnalyticClient.logException(exception)
        }
    }

    @Test
    fun `Given a card click, then log event`() {
        analyticsClient.cardClick("text")

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "trigger card",
                    "external" to false,
                    "language" to Locale.getDefault().language,
                    "text" to "text"
                )
            )
        }
    }

    @Test
    fun `Given a card click with optional parameters, then log event`() {
        analyticsClient.cardClick(
            text = "text",
            url = "url",
            external = true,
            section = "section"
        )

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "trigger card",
                    "external" to true,
                    "url" to "url",
                    "section" to "section",
                    "language" to Locale.getDefault().language,
                    "text" to "text"
                )
            )
        }
    }

    @Test
    fun `Given an icon click, then log event`() {
        analyticsClient.iconClick(
            type = "Icon type",
            external = false
        )

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "Icon type",
                    "external" to false,
                    "language" to Locale.getDefault().language,
                    "text" to "N/A"
                )
            )
        }
    }

    @Test
    fun `Given an account card click, then log event`() {
        analyticsClient.accountCardClick("text")

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "Account card",
                    "external" to false,
                    "language" to Locale.getDefault().language,
                    "text" to "text"
                )
            )
        }
    }

    @Test
    fun `Given a menu item click, then log event`() {
        analyticsClient.menuItemClick("text")

        verify {
            analyticsCoordinator.logEvent(
                "Navigation",
                mapOf(
                    "type" to "menu",
                    "external" to false,
                    "language" to Locale.getDefault().language,
                    "text" to "text"
                )
            )
        }
    }

    @Test
    fun `Given a menu item function, then log event`() {
        analyticsClient.menuItemFunction(
            text = "text",
            section = "section",
            action = "action"
        )

        verify {
            analyticsCoordinator.logEvent(
                "Function",
                mapOf(
                    "type" to "Menu",
                    "language" to Locale.getDefault().language,
                    "text" to "text",
                    "section" to "section",
                    "action" to "action"
                )
            )
        }
    }

    @Test
    fun `Given notifications rationale viewed, then log event`() {
        analyticsClient.notificationsRationaleView("FOLLOW")

        verify {
            analyticsCoordinator.logEvent(
                "notifications_rationale_view",
                mapOf("origin" to "FOLLOW")
            )
        }
    }

    @Test
    fun `Given notifications rationale settings continue tapped, then log event`() {
        analyticsClient.notificationsRationaleSettings(action = "continue", origin = "EDIT")

        verify {
            analyticsCoordinator.logEvent(
                "notifications_rationale_settings",
                mapOf("action" to "continue", "origin" to "EDIT")
            )
        }
    }

    @Test
    fun `Given notifications rationale settings cancelled, then log event`() {
        analyticsClient.notificationsRationaleSettings(action = "cancel", origin = "FOLLOW")

        verify {
            analyticsCoordinator.logEvent(
                "notifications_rationale_settings",
                mapOf("action" to "cancel", "origin" to "FOLLOW")
            )
        }
    }
}
