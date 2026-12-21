package uk.gov.govuk

import android.content.Context
import io.mockk.clearAllMocks
import io.mockk.clearMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import uk.gov.govuk.AppViewModel.TimeoutEvent
import uk.gov.govuk.analytics.AnalyticsClient
import uk.gov.govuk.analytics.data.local.model.EcommerceEvent
import uk.gov.govuk.chat.ChatFeature
import uk.gov.govuk.config.data.ConfigRepo
import uk.gov.govuk.config.data.flags.FlagRepo
import uk.gov.govuk.config.data.local.model.HomeWidget
import uk.gov.govuk.config.data.remote.model.ChatBanner
import uk.gov.govuk.config.data.remote.model.EmergencyBanner
import uk.gov.govuk.config.data.remote.model.EmergencyBannerType
import uk.gov.govuk.config.data.remote.model.Link
import uk.gov.govuk.config.data.remote.model.PromoBanner
import uk.gov.govuk.config.data.remote.model.QuarterlySurvey
import uk.gov.govuk.data.AppRepo
import uk.gov.govuk.data.auth.AuthRepo
import uk.gov.govuk.data.identity.IdentityRepo
import uk.gov.govuk.data.identity.model.ServiceLinkStatus
import uk.gov.govuk.data.model.Result.Error
import uk.gov.govuk.data.model.Result.InvalidSignature
import uk.gov.govuk.data.model.Result.Success
import uk.gov.govuk.dvla.data.DvlaRepo
import uk.gov.govuk.login.data.LoginRepo
import uk.gov.govuk.messages.MessagesFeature
import uk.gov.govuk.messages.UnreadSummary
import uk.gov.govuk.notifications.data.NotificationsRepo
import uk.gov.govuk.search.SearchFeature
import uk.gov.govuk.terms.data.TermsAcceptanceState
import uk.gov.govuk.terms.data.TermsRepo
import uk.gov.govuk.topics.TopicsFeature
import uk.gov.govuk.visited.Visited
import uk.govuk.app.local.LocalFeature

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val timeoutManager = mockk<TimeoutManager>(relaxed = true)
    private val appRepo = mockk<AppRepo>(relaxed = true)
    private val loginRepo = mockk<LoginRepo>(relaxed = true)
    private val termsRepo = mockk<TermsRepo>(relaxed = true)
    private val configRepo = mockk<ConfigRepo>(relaxed = true)
    private val flagRepo = mockk<FlagRepo>(relaxed = true)
    private val authRepo = mockk<AuthRepo>(relaxed = true)
    private val topicsFeature = mockk<TopicsFeature>(relaxed = true)
    private val localFeature = mockk<LocalFeature>(relaxed = true)
    private val searchFeature = mockk<SearchFeature>(relaxed = true)
    private val visited = mockk<Visited>(relaxed = true)
    private val chatFeature = mockk<ChatFeature>(relaxed = true)
    private val analyticsClient = mockk<AnalyticsClient>(relaxed = true)
    private val notificationsRepo = mockk<NotificationsRepo>(relaxed = true)
    private val dvlaRepo = mockk<DvlaRepo>(relaxed = true)
    private val identityRepo = mockk<IdentityRepo>(relaxed = true)
    private val messagesFeature = mockk<MessagesFeature>(relaxed = true)
    private val context = mockk<Context>(relaxed = true)

    private lateinit var viewModel: AppViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)

        // Default setup state, overridden by individual tests if/when required
        coEvery { configRepo.initConfig() } returns Success(Unit)
        every { appRepo.suppressedHomeWidgets } returns flowOf(emptySet())
        coEvery { chatFeature.removeLegacyChatIntroSeen() } returns false
        every { flagRepo.isAppAvailable() } returns true

        coEvery { termsRepo.getTermsAcceptanceState() } returns TermsAcceptanceState.Accepted
        every { analyticsClient.isAnalyticsConsentRequired() } returns false
        every { analyticsClient.isAnalyticsEnabledFlow } returns flowOf(true)
        every { flagRepo.isTopicsEnabled() } returns false
        every { flagRepo.isNotificationsEnabled() } returns false
        every { dvlaRepo.linkState } returns MutableStateFlow(ServiceLinkStatus.UNLINKED)
        every { messagesFeature.unreadSummary } returns MutableStateFlow(null)

        viewModel = AppViewModel(
            timeoutManager,
            appRepo,
            loginRepo,
            termsRepo,
            configRepo,
            flagRepo,
            authRepo,
            topicsFeature,
            localFeature,
            searchFeature,
            visited,
            chatFeature,
            analyticsClient,
            notificationsRepo,
            dvlaRepo,
            identityRepo,
            messagesFeature,
            context
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `Given there is an error when retrieving the remote config, When init, then should display app unavailable`() {
        coEvery { configRepo.initConfig() } returns Error()

        val viewModel = AppViewModel(
            timeoutManager,
            appRepo,
            loginRepo,
            termsRepo,
            configRepo,
            flagRepo,
            authRepo,
            topicsFeature,
            localFeature,
            searchFeature,
            visited,
            chatFeature,
            analyticsClient,
            notificationsRepo,
            dvlaRepo,
            identityRepo,
            messagesFeature,
            context
        )

        runTest {
            val result = viewModel.uiState.first()
            assertTrue(result is AppUiState.AppUnavailable)
        }
    }

    @Test
    fun `Given the config signature is invalid, When init, then should display forced update`() {
        coEvery { configRepo.initConfig() } returns InvalidSignature()

        val viewModel = AppViewModel(
            timeoutManager,
            appRepo,
            loginRepo,
            termsRepo,
            configRepo,
            flagRepo,
            authRepo,
            topicsFeature,
            localFeature,
            searchFeature,
            visited,
            chatFeature,
            analyticsClient,
            notificationsRepo,
            dvlaRepo,
            identityRepo,
            messagesFeature,
            context
        )

        runTest {
            val result = viewModel.uiState.first()
            assertTrue(result is AppUiState.ForcedUpdate)
        }
    }

    @Test
    fun `Given the app is unavailable, When init, then should display app unavailable`() {
        every { flagRepo.isAppAvailable() } returns false

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            val result = viewModel.uiState.first()
            assertTrue(result is AppUiState.AppUnavailable)
        }
    }

    @Test
    fun `Given the app is available, When init, then should not display app unavailable`() {
        runTest {
            val result = viewModel.uiState.first()
            assertTrue(result is AppUiState.Default)
        }
    }

    @Test
    fun `Given forced update, When init, then should display forced update`() {
        every { flagRepo.isForcedUpdate(any()) } returns true

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            val result = viewModel.uiState.first()
            assertTrue(result is AppUiState.ForcedUpdate)
        }
    }

    @Test
    fun `Given don't forced update, When init, then should not display forced update`() {
        every { flagRepo.isForcedUpdate(any()) } returns false

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            val result = viewModel.uiState.first()
            assertTrue(result is AppUiState.Default)
        }
    }

    @Test
    fun `Given recommend update, When init, then should display recommend update`() {
        every { flagRepo.isRecommendUpdate(any()) } returns true

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            val result = viewModel.uiState.first() as AppUiState.Default
            assertTrue(result.shouldDisplayRecommendUpdate)
        }
    }

    @Test
    fun `Given don't recommend update, When init, then should not display recommend update`() {
        every { flagRepo.isRecommendUpdate(any()) } returns false

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            val result = viewModel.uiState.first() as AppUiState.Default
            assertFalse(result.shouldDisplayRecommendUpdate)
        }
    }

    @Test
    fun `Given external browser enabled, When init, then should show external browser`() {
        every { flagRepo.isExternalBrowserEnabled() } returns true

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            val result = viewModel.uiState.first() as AppUiState.Default
            assertTrue(result.shouldShowExternalBrowser)
        }
    }

    @Test
    fun `Given external browser enabled is false, When init, then should not show external browser`() {
        every { flagRepo.isExternalBrowserEnabled() } returns false

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            val result = viewModel.uiState.first() as AppUiState.Default
            assertFalse(result.shouldShowExternalBrowser)
        }
    }

    @Test
    fun `Given the search feature is enabled, When init, then emit search enabled state`() {
        coEvery { flagRepo.isSearchEnabled() } returns true

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            viewModel.homeWidgets.first()
                ?.let { assertTrue(it.contains(HomeWidget.Search)) }
        }
    }

    @Test
    fun `Given the search feature is disabled, When init, then emit search disabled state`() {
        coEvery { flagRepo.isSearchEnabled() } returns false

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            viewModel.homeWidgets.first()
                ?.let { assertFalse(it.contains(HomeWidget.Search)) }
        }
    }

    @Test
    fun `Given the recent activity feature is enabled, When init, then emit recent activity enabled state`() {
        coEvery { flagRepo.isRecentActivityEnabled() } returns true

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            viewModel.homeWidgets.first()
                ?.let { assertTrue(it.contains(HomeWidget.RecentActivity)) }
        }
    }

    @Test
    fun `Given the recent activity feature is disabled, When init, then emit recent activity disabled state`() {
        coEvery { flagRepo.isRecentActivityEnabled() } returns false

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            viewModel.homeWidgets.first()
                ?.let { assertFalse(it.contains(HomeWidget.RecentActivity)) }
        }
    }

    @Test
    fun `Given the quarterly survey feature is enabled and analytics are enabled, When init, then emit quarterly survey enabled state`() {
        val quarterlySurvey = QuarterlySurvey(id = "", title = "")

        coEvery { flagRepo.isQuarterlySurveyEnabled() } returns true
        every { analyticsClient.isAnalyticsEnabledFlow } returns flowOf(true)

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            val quarterlyFeedback = HomeWidget.QuarterlyFeedback(quarterlySurvey = quarterlySurvey)
            assertTrue(viewModel.homeWidgets.value!!.contains(quarterlyFeedback))
        }
    }

    @Test
    fun `Given the quarterly survey feature is enabled and analytics are disabled, When init, then emit quarterly survey disabled state`() {
        val quarterlySurvey = QuarterlySurvey(id = "", title = "")

        coEvery { flagRepo.isQuarterlySurveyEnabled() } returns true
        every { analyticsClient.isAnalyticsEnabledFlow } returns flowOf(false)

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            val quarterlyFeedback = HomeWidget.QuarterlyFeedback(quarterlySurvey = quarterlySurvey)
            assertFalse(viewModel.homeWidgets.value!!.contains(quarterlyFeedback))
        }
    }

    @Test
    fun `Given the quarterly survey feature is enabled, When analytics consent changes, then update quarterly survey state`() {
        val quarterlySurvey = QuarterlySurvey(id = "", title = "")
        val quarterlyFeedback = HomeWidget.QuarterlyFeedback(quarterlySurvey = quarterlySurvey)
        val isAnalyticsEnabled = MutableStateFlow(true)

        coEvery { flagRepo.isQuarterlySurveyEnabled() } returns true
        every { analyticsClient.isAnalyticsEnabledFlow } returns isAnalyticsEnabled

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            assertTrue(viewModel.homeWidgets.value!!.contains(quarterlyFeedback))

            isAnalyticsEnabled.value = false
            assertFalse(viewModel.homeWidgets.value!!.contains(quarterlyFeedback))

            isAnalyticsEnabled.value = true
            assertTrue(viewModel.homeWidgets.value!!.contains(quarterlyFeedback))
        }
    }

    @Test
    fun `Given the quarterly survey feature is disabled, When init, then emit quarterly survey disabled state`() {
        val quarterlySurvey = QuarterlySurvey(id = "", title = "")

        coEvery { flagRepo.isQuarterlySurveyEnabled() } returns false

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            val quarterlyFeedback = HomeWidget.QuarterlyFeedback(quarterlySurvey = quarterlySurvey)
            assertFalse(viewModel.homeWidgets.value!!.contains(quarterlyFeedback))
        }
    }

    @Test
    fun `Given the topics feature is enabled, When init, then emit topics enabled state`() {
        coEvery { flagRepo.isTopicsEnabled() } returns true

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            viewModel.homeWidgets.first()
                ?.let { assertTrue(it.contains(HomeWidget.Topics)) }
        }
    }

    @Test
    fun `Given the topics feature is disabled, When init, then emit topics disabled state`() {
        coEvery { flagRepo.isTopicsEnabled() } returns false

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            viewModel.homeWidgets.first()
                ?.let { assertFalse(it.contains(HomeWidget.Topics)) }
        }
    }

    @Test
    fun `When topic selection completed, then call repo topic selection completed`() = runTest(dispatcher) {
        val navEvent = async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }
        coEvery { appRepo.topicSelectionCompleted() } returns Unit

        viewModel.topicSelectionCompleted()
        advanceUntilIdle()

        coVerify {
            appRepo.topicSelectionCompleted()
        }
        assertEquals(AppViewModel.NavigationEvent.NavigateToHome, navEvent.await())
    }

    @Test
    fun `When tab is clicked, then log analytics`() {
        runTest {
            viewModel.onTabClick("text")

            coVerify {
                analyticsClient.tabClick("text")
            }
        }
    }

    @Test
    fun `When an external widget is clicked, then log analytics`() {
        runTest {
            viewModel.onWidgetClick("text", "govuk://gov.uk/web?url=https://www.example.com", "section")

            coVerify {
                analyticsClient.widgetClick("text", "govuk://gov.uk/web?url=https://www.example.com", true, "section")
            }
        }
    }

    @Test
    fun `When an external widget is clicked with an HTTP URL, then log analytics`() {
        runTest {
            viewModel.onWidgetClick("text", "http://www.example.com", "section")

            coVerify {
                analyticsClient.widgetClick("text", "http://www.example.com", true, "section")
            }
        }
    }

    @Test
    fun `When an external widget is clicked with an HTTPS URL, then log analytics`() {
        runTest {
            viewModel.onWidgetClick("text", "https://www.example.com", "section")

            coVerify {
                analyticsClient.widgetClick("text", "https://www.example.com", true, "section")
            }
        }
    }

    @Test
    fun `When an internal widget is clicked, then log analytics`() {
        runTest {
            viewModel.onWidgetClick("text", "govuk://gov.uk/internal", "section")

            coVerify(exactly = 1) {
                analyticsClient.widgetClick("text", "govuk://gov.uk/internal", false, "section")
            }
        }
    }

    @Test
    fun `When an suppress widget is clicked, then log analytics`() {
        runTest {
            viewModel.onSuppressWidgetClick("id", "text", "section")

            coVerify {
                appRepo.suppressHomeWidget("id")
                analyticsClient.suppressWidgetClick("text", "section")
            }
        }
    }

    @Test
    fun `Given a deep link is received, When the app has the deep link, then log analytics`() {
        runTest {
            viewModel.onDeepLinkReceived(true, "url")

            coVerify {
                analyticsClient.deepLinkEvent(true, "url")
            }
        }
    }

    @Test
    fun `Given a deep link is received, When the app doesn't have the deep link, then log analytics`() {
        runTest {
            viewModel.onDeepLinkReceived(false, "url")

            coVerify {
                analyticsClient.deepLinkEvent(false, "url")
            }
        }
    }

    @Test
    fun `Given the user tries again, then emit loading state and fetch config`() {
        runTest {
            val uiStates = mutableListOf<AppUiState?>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.toList(uiStates)
            }

            clearMocks(configRepo)
            coEvery { configRepo.initConfig() } returns Success(Unit)

            viewModel.onTryAgain()
            assertTrue(uiStates[1] is AppUiState.Loading)
            coVerify {
                configRepo.initConfig()
            }
        }
    }

    @Test
    fun `Given the config has no chat banner, When init, then home widgets do not contain a chat banner`() {
        every { configRepo.chatBanner } returns null

        val viewModel =
            AppViewModel(
                timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature, localFeature,
                searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
                context
            )

        runTest {
            val homeWidgets = viewModel.homeWidgets.value!!
            assertFalse(homeWidgets.any { it is HomeWidget.Chat })
        }
    }

    @Test
    fun `Given the chat feature is disabled, When init, then home widgets do not contain a chat banner`() {
        every { configRepo.chatBanner } returns ChatBanner("", "", "", Link("", ""))
        coEvery { flagRepo.isChatEnabled() } returns false

        val viewModel =
            AppViewModel(
                timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature, localFeature,
                searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
                context
            )

        runTest {
            val homeWidgets = viewModel.homeWidgets.value!!
            assertFalse(homeWidgets.any { it is HomeWidget.Chat })
        }
    }

    @Test
    fun `Given the chat banner has been suppressed, When init, then home widgets do not contain a chat banner`() {
        every { configRepo.chatBanner } returns ChatBanner("chat_banner_id", "", "", Link("", ""))
        coEvery { flagRepo.isChatEnabled() } returns true
        every { appRepo.suppressedHomeWidgets } returns flowOf(setOf("chat_banner_id"))

        val viewModel =
            AppViewModel(
                timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature, localFeature,
                searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
                context
            )

        runTest {
            val homeWidgets = viewModel.homeWidgets.value!!
            assertFalse(homeWidgets.any { it is HomeWidget.Chat })
        }
    }

    @Test
    fun `When init, then remove the legacy chat intro seen flag`() {
        // Ignore calls made by the view model created in setup
        clearMocks(chatFeature, appRepo, answers = false)
        AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature, localFeature,
            searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        coVerify(exactly = 1) { chatFeature.removeLegacyChatIntroSeen() }
    }

    @Test
    fun `Given the user completed the old chat onboarding, When init, then suppress the chat banner`() {
        // Ignore calls made by the view model created in setup
        clearMocks(chatFeature, appRepo, answers = false)
        every { configRepo.chatBanner } returns ChatBanner("chat_banner_id", "", "", Link("", ""))
        coEvery { chatFeature.removeLegacyChatIntroSeen() } returns true

        AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature, localFeature,
            searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        coVerify(exactly = 1) { appRepo.suppressHomeWidget("chat_banner_id") }
    }

    @Test
    fun `Given the user did not complete the old chat onboarding, When init, then do not suppress the chat banner`() {
        // Ignore calls made by the view model created in setup
        clearMocks(chatFeature, appRepo, answers = false)
        every { configRepo.chatBanner } returns ChatBanner("chat_banner_id", "", "", Link("", ""))
        coEvery { chatFeature.removeLegacyChatIntroSeen() } returns false

        AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature, localFeature,
            searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        coVerify(exactly = 0) { appRepo.suppressHomeWidget(any()) }
    }

    @Test
    fun `Given a chat banner, When chat is opened, then suppress the chat banner`() {
        // Ignore calls made by the view model created in setup
        clearMocks(chatFeature, appRepo, answers = false)
        every { configRepo.chatBanner } returns ChatBanner("chat_banner_id", "", "", Link("", ""))

        viewModel.onChatOpened()

        coVerify(exactly = 1) { appRepo.suppressHomeWidget("chat_banner_id") }
    }

    @Test
    fun `Given no chat banner, When chat is opened, then do not suppress a widget`() {
        // Ignore calls made by the view model created in setup
        clearMocks(chatFeature, appRepo, answers = false)
        every { configRepo.chatBanner } returns null

        viewModel.onChatOpened()

        coVerify(exactly = 0) { appRepo.suppressHomeWidget(any()) }
    }

    @Test
    fun `Given a chat banner, When init, then home widgets contains a chat banner`() {
        val chatBanner = ChatBanner(
            "id",
            "title",
            "body",
            Link(
                "title",
                "url"
            )
        )
        every { configRepo.chatBanner } returns chatBanner
        coEvery { flagRepo.isChatEnabled() } returns true

        val viewModel =
            AppViewModel(
                timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature, localFeature,
                searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
                context
            )

        runTest {
            val homeWidgets = viewModel.homeWidgets.value!!
            assertTrue(homeWidgets.any { it == HomeWidget.Chat(chatBanner) })
        }
    }

    @Test
    fun `Given the local feature is disabled, When init, then emit local disabled state`() {
        coEvery { flagRepo.isLocalServicesEnabled() } returns false

        val viewModel =
            AppViewModel(
                timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature, localFeature,
                searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
                context
            )

        runTest {
            viewModel.homeWidgets.first()
                ?.let { assertFalse(it.contains(HomeWidget.Local)) }
        }
    }

    @Test
    fun `Given the local feature is enabled, When init, then emit local enabled state`() {
        coEvery { flagRepo.isLocalServicesEnabled() } returns true
        coEvery { flagRepo.isTopicsEnabled() } returns true

        val viewModel =
            AppViewModel(
                timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature, localFeature,
                searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
                context
            )

        runTest {
            val homeWidgets = viewModel.homeWidgets.value!!
            assertEquals(HomeWidget.Topics, homeWidgets[0])
            assertEquals(HomeWidget.Local, homeWidgets[1])
        }
    }

    @Test
    fun `Given a new user or the same user has logged in, When on login, then navigate to next nav destination`() = runTest(dispatcher) {
        val navEvent =
            async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }
        coEvery { authRepo.isDifferentUser() } returns false
        every { flagRepo.isDvlaLinkEnabled() } returns true

        viewModel.onLogin()
        advanceUntilIdle()

        coVerify(exactly = 0) {
            authRepo.clear()
            appRepo.clear()
            loginRepo.clear()
            termsRepo.clear()
            topicsFeature.clear()
            localFeature.clear()
            searchFeature.clear()
            visited.clear()
            chatFeature.clear()
            analyticsClient.clear()
            configRepo.clearRemoteConfigValues()
            dvlaRepo.clear()
        }

        coVerify(exactly = 1) { identityRepo.getLinkedServices() }

        assertEquals(AppViewModel.NavigationEvent.NavigateToHome, navEvent.await())
    }

    @Test
    fun `Given a different user has logged in, When on login, then clear data and navigate to next destination`() = runTest(dispatcher) {
        val navEvent =
            async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }
        coEvery { authRepo.isDifferentUser() } returns true
        every { flagRepo.isDvlaLinkEnabled() } returns true

        viewModel.onLogin()
        advanceUntilIdle()

        coVerify(exactly = 0) {
            authRepo.clear()
        }
        coVerify(exactly = 1) {
            appRepo.clear()
            loginRepo.clear()
            topicsFeature.clear()
            localFeature.clear()
            searchFeature.clear()
            visited.clear()
            chatFeature.clear()
            analyticsClient.clear()
            dvlaRepo.clear()
        }

        coVerify(exactly = 1) { identityRepo.getLinkedServices() }

        assertEquals(AppViewModel.NavigationEvent.NavigateToHome, navEvent.await())
    }

    @Test
    fun `Given a user has interacted with the app, When on user interaction, then call timeout manager`() {
        viewModel.onUserInteraction(0L)

        verify {
            timeoutManager.onUserInteraction(0L, onWarning = any(), onTimeout = any())
        }
    }

    @Test
    fun `Given user session is not active, When the app times out, do nothing`() = runTest(dispatcher) {
        clearAllMocks()

        val events = mutableListOf<TimeoutEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.timeOutEvent.toList(events)
        }

        val slot = slot<(() -> Unit)>()
        every { timeoutManager.onUserInteraction(any(), onWarning = any(), onTimeout = capture(slot)) } returns Unit
        every { authRepo.isUserSessionActive() } returns false

        viewModel.onUserInteraction(0L)
        slot.captured.invoke()

        advanceUntilIdle()

        assertTrue(events.isEmpty())
        coVerify(exactly = 0) {
            authRepo.endUserSession()
        }
    }

    @Test
    fun `Given a user session is active, When the app is about to time out, emit warning`() = runTest {
        clearAllMocks()

        val slot = slot<(() -> Unit)>()
        every { timeoutManager.onUserInteraction(any(), onWarning = capture(slot), onTimeout = any()) } returns Unit
        every { authRepo.isUserSessionActive() } returns true

        viewModel.onUserInteraction(0L)
        slot.captured.invoke()

        val event = viewModel.timeOutEvent.first()
        assertEquals(TimeoutEvent.WARNING, event)

        verify(exactly = 0) {
            authRepo.endUserSession()
        }
    }

    @Test
    fun `Given a user session is active, When the app times out, end user session and emit timeout`() = runTest {
        clearAllMocks()

        val slot = slot<(() -> Unit)>()
        every { timeoutManager.onUserInteraction(any(), onWarning = any(), onTimeout = capture(slot)) } returns Unit
        every { authRepo.isUserSessionActive() } returns true

        viewModel.onUserInteraction(0L)
        slot.captured.invoke()

        val event = viewModel.timeOutEvent.first()
        assertEquals(TimeoutEvent.TIMEOUT, event)

        coVerify {
            authRepo.endUserSession()
        }
    }

    @Test
    fun `Given chat remote and local flags are true, When init, then should show chat`() = runTest {
        every { flagRepo.isChatEnabled() } returns true

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        val uiState = viewModel.uiState.first() as AppUiState.Default
        assertTrue(uiState.isChatEnabled)
    }

    @Test
    fun `Given chat remote flag is true and the local flag is false, When init, then do not show chat`() = runTest {
        every { flagRepo.isChatEnabled() } returns false

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        val uiState = viewModel.uiState.first() as AppUiState.Default
        assertFalse(uiState.isChatEnabled)
    }

    @Test
    fun `Given analytics is enabled, when analytics consent completed, then refresh remote config`() = runTest(dispatcher) {
        val navEvent = async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }
        every { analyticsClient.isAnalyticsEnabled() } returns true
        coEvery { configRepo.refreshRemoteConfig() } returns Unit

        viewModel.onAnalyticsConsentCompleted()
        advanceUntilIdle()

        coVerify {
            configRepo.refreshRemoteConfig()
        }
        assertEquals(AppViewModel.NavigationEvent.NavigateToHome, navEvent.await())
    }

    @Test
    fun `Given analytics is disabled, when analytics consent completed, then do not activate remote config`() = runTest(dispatcher) {
        val navEvent = async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }
        every { analyticsClient.isAnalyticsEnabled() } returns false

        viewModel.onAnalyticsConsentCompleted()
        advanceUntilIdle()

        coVerify(exactly = 0) { configRepo.refreshRemoteConfig() }
        coVerify(exactly = 0) { configRepo.activateRemoteConfig() }
        assertEquals(AppViewModel.NavigationEvent.NavigateToHome, navEvent.await())
    }

    @Test
    fun `Given a returning user with analytics enabled, when initialising with config, then activate remote config`() {
        every { analyticsClient.isAnalyticsEnabled() } returns true

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo,
            dvlaRepo, identityRepo, messagesFeature, context
        )

        runTest {
            viewModel.uiState.first()
            coVerify { configRepo.activateRemoteConfig() }
        }
    }

    @Test
    fun `Given multiple emergency banners where one is suppressed, When init, then show only unsuppressed banners`() {
        val banner1 = EmergencyBanner(
            id = "id1",
            title = "Title 1",
            body = "Body 1",
            link = Link("Link Title", "http://url1"),
            type = EmergencyBannerType.INFORMATION,
            allowsDismissal = true,
            dismissAltText = "Dismiss"
        )

        val banner2 = EmergencyBanner(
            id = "id2",
            title = "Title 2",
            body = "Body 2",
            link = Link("Link Title", "http://url2"),
            type = EmergencyBannerType.NATIONAL_EMERGENCY,
            allowsDismissal = false
        )

        coEvery { flagRepo.isLocalServicesEnabled() } returns true
        every { configRepo.emergencyBanners } returns listOf(banner1, banner2)
        every { appRepo.suppressedHomeWidgets } returns flowOf(setOf("id1"))

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
            context
        )

        runTest {
            val homeWidgets = viewModel.homeWidgets.first { it != null }!!
            val bannerWidget1 = HomeWidget.Banner(banner1)
            val bannerWidget2 = HomeWidget.Banner(banner2)
            assertFalse("Suppressed banner (id1) should NOT be shown", homeWidgets.contains(bannerWidget1))
            assertTrue("Unsuppressed banner (id2) SHOULD be shown", homeWidgets.contains(bannerWidget2))
        }
    }

    @Test
    fun `Given multiple promo banners where one is suppressed, When init, then show only unsuppressed banners`() {
        val banner1 = PromoBanner(
            id = "id1",
            title = "Title 1",
            body = "Body 1",
            link = Link("Link Title", "http://url1")
        )

        val banner2 = PromoBanner(
            id = "id2",
            title = "Title 2",
            body = "Body 2",
            link = Link("Link Title", "http://url2")
        )

        coEvery { flagRepo.isLocalServicesEnabled() } returns true
        every { configRepo.promoBanners } returns listOf(banner1, banner2)
        every { appRepo.suppressedHomeWidgets } returns flowOf(setOf("id1"))

        val viewModel = AppViewModel(
            timeoutManager,
            appRepo,
            loginRepo,
            termsRepo,
            configRepo,
            flagRepo,
            authRepo,
            topicsFeature,
            localFeature,
            searchFeature,
            visited,
            chatFeature,
            analyticsClient,
            notificationsRepo,
            dvlaRepo,
            identityRepo,
            messagesFeature,
            context
        )

        runTest {
            val homeWidgets = viewModel.homeWidgets.first { it != null }!!
            val bannerWidget1 = HomeWidget.Promo(banner1)
            val bannerWidget2 = HomeWidget.Promo(banner2)
            assertFalse("Suppressed banner (id1) should NOT be shown", homeWidgets.contains(bannerWidget1))
            assertTrue("Unsuppressed banner (id2) SHOULD be shown", homeWidgets.contains(bannerWidget2))
        }
    }

    // --- onNext() routing tests ---

    @Test
    fun `When onNext and terms not accepted, then emit NavigateToTerms`() = runTest(dispatcher) {
        coEvery { termsRepo.getTermsAcceptanceState() } returns TermsAcceptanceState.NewUser("")

        val navEvent = async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }
        viewModel.onNext()

        assertEquals(AppViewModel.NavigationEvent.NavigateToTerms, navEvent.await())
    }

    @Test
    fun `When onNext and analytics required, then emit NavigateToAnalytics`() = runTest(dispatcher) {
        // terms accepted, but analytics required
        every { analyticsClient.isAnalyticsConsentRequired() } returns true

        val navEvent = async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }
        viewModel.onNext()

        assertEquals(AppViewModel.NavigationEvent.NavigateToAnalytics, navEvent.await())
    }

    @Test
    fun `When onNext and topics selection required, then emit NavigateToTopicSelection`() = runTest(dispatcher) {
        every { flagRepo.isTopicsEnabled() } returns true
        coEvery { appRepo.isTopicSelectionCompleted() } returns false
        coEvery { topicsFeature.hasTopics() } returns true

        val navEvent = async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }
        viewModel.onNext()

        assertEquals(AppViewModel.NavigationEvent.NavigateToTopicSelection, navEvent.await())
    }

    @Test
    fun `When onNext and notifications onboarding required, then emit NavigateToNotificationsOnboarding`() = runTest(dispatcher) {
        every { flagRepo.isNotificationsEnabled() } returns true
        coEvery { notificationsRepo.isNotificationsOnboardingCompleted() } returns false

        val navEvent = async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }
        viewModel.onNext()

        assertEquals(AppViewModel.NavigationEvent.NavigateToNotificationsOnboarding, navEvent.await())
    }

    @Test
    fun `When onNext and notifications consent required, then emit NavigateToNotificationsConsentOnNext`() = runTest(dispatcher) {
        every { flagRepo.isNotificationsEnabled() } returns true
        coEvery { notificationsRepo.isNotificationsOnboardingCompleted() } returns true
        every { notificationsRepo.permissionGranted() } returns true
        every { notificationsRepo.consentGiven() } returns false

        val navEvent = async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }
        viewModel.onNext()

        assertEquals(AppViewModel.NavigationEvent.NavigateToNotificationsConsentOnNext, navEvent.await())
    }

    @Test
    fun `When onNext and all onboarding complete, then emit NavigateToHome`() = runTest(dispatcher) {
        val navEvent = async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }
        viewModel.onNext()

        assertEquals(AppViewModel.NavigationEvent.NavigateToHome, navEvent.await())
    }

    // onResume() routing tests

    @Test
    fun `When onResume and user session not active, then emit NavigateToLogin`() = runTest(dispatcher) {
        every { authRepo.isUserSessionActive() } returns false

        val navEvent = async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }
        viewModel.onResume("route")

        assertEquals(AppViewModel.NavigationEvent.NavigateToLogin, navEvent.await())
    }

    @Test
    fun `When onResume, notifications enabled, permission denied, flex enabled and current route is consent, then remove consent and call onNext`() =
        runTest(dispatcher) {
            every { authRepo.isUserSessionActive() } returns true
            every { flagRepo.isNotificationsEnabled() } returns true
            every { flagRepo.isFlexEnabled() } returns true
            every { notificationsRepo.permissionGranted() } returns false
            coEvery { notificationsRepo.isNotificationsOnboardingCompleted() } returns true

            val navEvent = async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }

            viewModel.onResume(uk.gov.govuk.notifications.navigation.NOTIFICATIONS_CONSENT_ON_NEXT_ROUTE)
            advanceUntilIdle()

            // Todo - will be re-added for phase 2 or 3 of Hello UDP
//        coVerify(exactly = 1) { notificationsRepo.sendRemoveConsent() }
            verify(exactly = 1) { notificationsRepo.removeConsent() }
            assertEquals(AppViewModel.NavigationEvent.NavigateToHome, navEvent.await())
        }

    @Test
    fun `When onResume, notifications enabled, permission denied, flex not enabled and current route is consent, then remove consent and call onNext`() =
        runTest(dispatcher) {
            every { authRepo.isUserSessionActive() } returns true
            every { flagRepo.isNotificationsEnabled() } returns true
            every { flagRepo.isFlexEnabled() } returns false
            every { notificationsRepo.permissionGranted() } returns false
            coEvery { notificationsRepo.isNotificationsOnboardingCompleted() } returns true

            val navEvent = async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }

            viewModel.onResume(uk.gov.govuk.notifications.navigation.NOTIFICATIONS_CONSENT_ON_NEXT_ROUTE)
            advanceUntilIdle()

            coVerify(exactly = 0) { notificationsRepo.sendRemoveConsent() }
            verify(exactly = 1) { notificationsRepo.removeConsent() }
            assertEquals(AppViewModel.NavigationEvent.NavigateToHome, navEvent.await())
        }

    @Test
    fun `When onResume, notifications enabled, permission granted, onboarding complete, consent not given, emit NavigateToNotificationsConsent`() =
        runTest(dispatcher) {
            every { authRepo.isUserSessionActive() } returns true
            every { flagRepo.isNotificationsEnabled() } returns true
            every { notificationsRepo.permissionGranted() } returns true
            coEvery { notificationsRepo.isNotificationsOnboardingCompleted() } returns true
            every { notificationsRepo.consentGiven() } returns false

            val navEvent = async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }
            viewModel.onResume("route")

            assertEquals(AppViewModel.NavigationEvent.NavigateToNotificationsConsent, navEvent.await())
        }

    @Test
    fun `When notifications onboarding completed, update repo and call onNext`() = runTest(dispatcher) {
        val navEvent = async(UnconfinedTestDispatcher(testScheduler)) { viewModel.navigationEvent.first() }
        coEvery { notificationsRepo.notificationsOnboardingCompleted() } returns Unit

        viewModel.onNotificationsOnboardingCompleted()
        advanceUntilIdle()

        coVerify(exactly = 1) {
            notificationsRepo.notificationsOnboardingCompleted()
        }

        assertEquals(AppViewModel.NavigationEvent.NavigateToHome, navEvent.await())
    }

    @Test
    fun `When sign out, then logout of notifications`() = runTest(dispatcher) {
        viewModel.onSignOut()

        verify(exactly = 1) {
            notificationsRepo.logout()
        }
    }

    @Test
    fun `When sign out, then clear messages`() = runTest(dispatcher) {
        viewModel.onSignOut()

        verify(exactly = 1) {
            messagesFeature.clear()
        }
    }

    private fun createViewModelWithUnreadCount(
        unreadCount: MutableStateFlow<Int?>
    ): AppViewModel {
        every { messagesFeature.unreadSummary } returns unreadCount.map { count -> count?.let { UnreadSummary(it, null) } }
        return createAppViewModel()
    }

    private fun createViewModelWithUnreadSummary(
        unreadSummary: MutableStateFlow<UnreadSummary?>
    ): AppViewModel {
        every { messagesFeature.unreadSummary } returns unreadSummary
        return createAppViewModel()
    }

    private fun createAppViewModel() = AppViewModel(
        timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
        localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo, dvlaRepo, identityRepo, messagesFeature,
        context
    )

    @Test
    fun `Given messages are enabled and there are unread messages, When init, then the unread messages widget follows every banner and leads the other widgets`() {
        val emergencyBanner = EmergencyBanner(
            id = "emergency",
            title = "Title",
            body = "Body",
            link = Link("Link Title", "http://emergency"),
            allowsDismissal = true
        )
        val chatBanner = ChatBanner("chat_banner_id", "", "", Link("", ""))
        val promoBanner = PromoBanner(
            id = "promo",
            title = "Title",
            body = "Body",
            link = Link("Link Title", "http://promo")
        )
        every { flagRepo.isMessagesEnabled() } returns true
        every { flagRepo.isChatEnabled() } returns true
        every { flagRepo.isTopicsEnabled() } returns true
        every { configRepo.emergencyBanners } returns listOf(emergencyBanner)
        every { configRepo.chatBanner } returns chatBanner
        every { configRepo.promoBanners } returns listOf(promoBanner)

        val viewModel = createViewModelWithUnreadCount(MutableStateFlow(3))

        runTest {
            val homeWidgets = viewModel.homeWidgets.first { it != null }!!
            val expectedOrder = listOf(
                HomeWidget.Banner(emergencyBanner),
                HomeWidget.Chat(chatBanner),
                HomeWidget.Promo(promoBanner),
                HomeWidget.UnreadMessages(3),
                HomeWidget.Topics
            )
            assertEquals(expectedOrder, homeWidgets.filter { it in expectedOrder })
        }
    }

    @Test
    fun `Given messages are enabled and there are no unread messages, When init, then home widgets do not contain the unread messages widget`() {
        every { flagRepo.isMessagesEnabled() } returns true

        val viewModel = createViewModelWithUnreadCount(MutableStateFlow(0))

        runTest {
            val homeWidgets = viewModel.homeWidgets.first { it != null }!!
            assertFalse(homeWidgets.any { it is HomeWidget.UnreadMessages })
        }
    }

    @Test
    fun `Given messages are enabled and the unread count is unknown, When init, then home widgets do not contain the unread messages widget`() {
        every { flagRepo.isMessagesEnabled() } returns true

        val viewModel = createViewModelWithUnreadCount(MutableStateFlow(null))

        runTest {
            val homeWidgets = viewModel.homeWidgets.first { it != null }!!
            assertFalse(homeWidgets.any { it is HomeWidget.UnreadMessages })
        }
    }

    @Test
    fun `Given messages are disabled, When init, then home widgets do not contain the unread messages widget`() {
        every { flagRepo.isMessagesEnabled() } returns false

        val viewModel = createViewModelWithUnreadCount(MutableStateFlow(3))

        runTest {
            val homeWidgets = viewModel.homeWidgets.first { it != null }!!
            assertFalse(homeWidgets.any { it is HomeWidget.UnreadMessages })
        }
    }

    @Test
    fun `Given exactly one unread message, When init, then the unread messages widget carries its ID`() {
        every { flagRepo.isMessagesEnabled() } returns true

        val viewModel = createViewModelWithUnreadSummary(MutableStateFlow(UnreadSummary(1, "message-1")))

        runTest {
            assertTrue(viewModel.homeWidgets.value!!.contains(HomeWidget.UnreadMessages(1, "message-1")))
        }
    }

    @Test
    fun `Given Home is visible, When a different message is the only unread one, then the unread messages widget keeps its ID with its count until Home is left`() {
        every { flagRepo.isMessagesEnabled() } returns true
        val unreadSummary = MutableStateFlow<UnreadSummary?>(UnreadSummary(1, "message-1"))

        val viewModel = createViewModelWithUnreadSummary(unreadSummary)

        runTest {
            viewModel.onHomeVisibilityChanged(true)

            unreadSummary.value = UnreadSummary(1, "message-2")
            assertTrue(viewModel.homeWidgets.value!!.contains(HomeWidget.UnreadMessages(1, "message-1")))

            viewModel.onHomeVisibilityChanged(false)
            assertTrue(viewModel.homeWidgets.value!!.contains(HomeWidget.UnreadMessages(1, "message-2")))
        }
    }

    @Test
    fun `Given Home is not visible, When the unread count changes, then the unread messages widget follows it`() {
        every { flagRepo.isMessagesEnabled() } returns true
        val unreadCount = MutableStateFlow<Int?>(3)

        val viewModel = createViewModelWithUnreadCount(unreadCount)

        runTest {
            unreadCount.value = 1
            assertTrue(viewModel.homeWidgets.value!!.contains(HomeWidget.UnreadMessages(1)))

            unreadCount.value = 0
            assertFalse(viewModel.homeWidgets.value!!.any { it is HomeWidget.UnreadMessages })
        }
    }

    @Test
    fun `Given Home is visible, When the unread count changes, then the unread messages widget keeps its count until Home is left`() {
        every { flagRepo.isMessagesEnabled() } returns true
        val unreadCount = MutableStateFlow<Int?>(3)

        val viewModel = createViewModelWithUnreadCount(unreadCount)

        runTest {
            viewModel.onHomeVisibilityChanged(true)

            unreadCount.value = 0
            assertTrue(viewModel.homeWidgets.value!!.contains(HomeWidget.UnreadMessages(3)))

            unreadCount.value = 5
            assertTrue(viewModel.homeWidgets.value!!.contains(HomeWidget.UnreadMessages(3)))

            viewModel.onHomeVisibilityChanged(false)
            assertTrue(viewModel.homeWidgets.value!!.contains(HomeWidget.UnreadMessages(5)))
        }
    }

    @Test
    fun `Given no unread messages, When a message is marked as unread away from Home and Home is shown again, then the unread messages widget is added`() {
        every { flagRepo.isMessagesEnabled() } returns true
        val unreadCount = MutableStateFlow<Int?>(0)

        val viewModel = createViewModelWithUnreadCount(unreadCount)

        runTest {
            viewModel.onHomeVisibilityChanged(true)
            assertFalse(viewModel.homeWidgets.value!!.any { it is HomeWidget.UnreadMessages })

            viewModel.onHomeVisibilityChanged(false)
            unreadCount.value = 1

            viewModel.onHomeVisibilityChanged(true)
            assertTrue(viewModel.homeWidgets.value!!.contains(HomeWidget.UnreadMessages(1)))
        }
    }

    @Test
    fun `Given Home is visible, When the messages are read elsewhere and Home is shown again, then the unread messages widget is removed`() {
        every { flagRepo.isMessagesEnabled() } returns true
        val unreadCount = MutableStateFlow<Int?>(1)

        val viewModel = createViewModelWithUnreadCount(unreadCount)

        runTest {
            viewModel.onHomeVisibilityChanged(true)
            viewModel.onHomeVisibilityChanged(false)

            unreadCount.value = 0

            viewModel.onHomeVisibilityChanged(true)
            assertFalse(viewModel.homeWidgets.value!!.any { it is HomeWidget.UnreadMessages })
        }
    }

    @Test
    fun `Given messages are enabled, When Home becomes visible, then refresh the unread count if stale`() = runTest(dispatcher) {
        every { flagRepo.isMessagesEnabled() } returns true

        viewModel.onHomeVisibilityChanged(true)

        coVerify(exactly = 1) {
            messagesFeature.getUnreadCount()
        }
    }

    @Test
    fun `Given messages are enabled, When Home stops being visible, then do not refresh the unread count`() = runTest(dispatcher) {
        every { flagRepo.isMessagesEnabled() } returns true

        viewModel.onHomeVisibilityChanged(false)

        coVerify(exactly = 0) {
            messagesFeature.getUnreadCount()
        }
    }

    @Test
    fun `Given messages are disabled, When Home becomes visible, then do not refresh the unread count`() = runTest(dispatcher) {
        every { flagRepo.isMessagesEnabled() } returns false

        viewModel.onHomeVisibilityChanged(true)

        coVerify(exactly = 0) {
            messagesFeature.getUnreadCount()
        }
    }

    @Test
    fun `When notification read, then messages feature marks it as read`() = runTest(dispatcher) {
        viewModel.onNotificationRead("notification-id")

        coVerify(exactly = 1) {
            messagesFeature.markAsRead("notification-id")
        }
    }

    @Test
    fun `Given user session active and dvla flag enabled, When init, then check if account is linked`() = runTest(dispatcher) {
        every { authRepo.isUserSessionActive() } returns true
        every { flagRepo.isDvlaLinkEnabled() } returns true

        val viewModel = AppViewModel(
            timeoutManager,
            appRepo,
            loginRepo,
            termsRepo,
            configRepo,
            flagRepo,
            authRepo,
            topicsFeature,
            localFeature,
            searchFeature,
            visited,
            chatFeature,
            analyticsClient,
            notificationsRepo,
            dvlaRepo,
            identityRepo,
            messagesFeature,
            context
        )
        advanceUntilIdle()

        coVerify(exactly = 1) { identityRepo.getLinkedServices() }
    }

    @Test
    fun `Given a promo banner click, then log analytics`() {
        val banner1 = PromoBanner(
            id = "id1",
            title = "Title 1",
            body = "Body 1",
            link = Link("Link Title", "http://url1")
        )

        val banner2 = PromoBanner(
            id = "id2",
            title = "Title 2",
            body = "Body 2",
            link = Link("Link Title", "http://url2")
        )

        coEvery { flagRepo.isChatEnabled() } returns false
        coEvery { flagRepo.isLocalServicesEnabled() } returns false
        every { configRepo.promoBanners } returns listOf(banner1, banner2)

        val viewModel = AppViewModel(
            timeoutManager, appRepo, loginRepo, termsRepo, configRepo, flagRepo, authRepo, topicsFeature,
            localFeature, searchFeature, visited, chatFeature, analyticsClient, notificationsRepo,
            dvlaRepo, identityRepo, messagesFeature, context
        )

        viewModel.onBannerClick("http://url2")

        verify {
            analyticsClient.selectItemEvent(
                ecommerceEvent = EcommerceEvent(
                    itemListName = "home_banners",
                    itemListId = "home_banners",
                    items = listOf(
                        EcommerceEvent.Item(
                            itemId = "id1",
                            itemName = "Title 1",
                            itemCategory = "PromoBanner",
                            locationId = "http://url1"
                        ),
                        EcommerceEvent.Item(
                            itemId = "id2",
                            itemName = "Title 2",
                            itemCategory = "PromoBanner",
                            locationId = "http://url2"
                        )
                    ),
                    totalItemCount = 2
                ),
                selectedItemIndex = 1
            )
        }
    }

    @Test
    fun `Given a no promo banners to click, and a valid url onBannerClick, then do not log analytics`() {
        coEvery { flagRepo.isChatEnabled() } returns false
        coEvery { flagRepo.isLocalServicesEnabled() } returns false
        every { configRepo.promoBanners } returns emptyList()

        val viewModel = AppViewModel(
            timeoutManager,
            appRepo,
            loginRepo,
            termsRepo,
            configRepo,
            flagRepo,
            authRepo,
            topicsFeature,
            localFeature,
            searchFeature,
            visited,
            chatFeature,
            analyticsClient,
            notificationsRepo,
            dvlaRepo,
            identityRepo,
            messagesFeature,
            context
        )

        viewModel.onBannerClick("http://url1")

        verify(exactly = 0) {
            analyticsClient.selectItemEvent(
                ecommerceEvent = any(),
                selectedItemIndex = any()
            )
        }
    }

    @Test
    fun `Given a national and a local emergency alert and unread messages, When init, then the unread messages widget follows both alerts`() {
        every { flagRepo.isMessagesEnabled() } returns true
        every { configRepo.emergencyBanners } returns listOf(nationalAlert, localAlert)

        val viewModel = createViewModelWithUnreadCount(MutableStateFlow(2))

        runTest {
            val alertsAndMessages = viewModel.homeWidgets.value!!.filter {
                it is HomeWidget.Banner || it is HomeWidget.UnreadMessages
            }
            assertEquals(
                listOf(
                    HomeWidget.Banner(nationalAlert),
                    HomeWidget.Banner(localAlert),
                    HomeWidget.UnreadMessages(2)
                ),
                alertsAndMessages
            )
        }
    }

    @Test
    fun `Given Home is visible, When an alert is dismissed, then the unread messages widget keeps its count until Home is left`() {
        every { flagRepo.isMessagesEnabled() } returns true
        every { configRepo.emergencyBanners } returns listOf(nationalAlert, localAlert)
        val suppressedWidgets = MutableStateFlow<Set<String>>(emptySet())
        every { appRepo.suppressedHomeWidgets } returns suppressedWidgets
        coEvery { appRepo.suppressHomeWidget(any()) } answers {
            suppressedWidgets.value = suppressedWidgets.value + firstArg<String>()
        }
        val unreadCount = MutableStateFlow<Int?>(2)

        val viewModel = createViewModelWithUnreadCount(unreadCount)

        runTest {
            viewModel.onHomeVisibilityChanged(true)

            // Everything is read elsewhere while Home is on screen, then an alert is dismissed,
            // which rebuilds Home's widgets
            unreadCount.value = 0
            viewModel.onSuppressWidgetClick(nationalAlert.id, "text", "section")

            val widgets = viewModel.homeWidgets.value!!
            assertFalse(widgets.contains(HomeWidget.Banner(nationalAlert)))
            assertTrue(widgets.contains(HomeWidget.Banner(localAlert)))
            assertTrue(widgets.contains(HomeWidget.UnreadMessages(2)))

            viewModel.onHomeVisibilityChanged(false)
            assertFalse(viewModel.homeWidgets.value!!.any { it is HomeWidget.UnreadMessages })
        }
    }

    private val nationalAlert = EmergencyBanner(
        id = "national",
        title = "National emergency",
        body = "Body",
        link = null,
        type = EmergencyBannerType.NATIONAL_EMERGENCY,
        allowsDismissal = true
    )

    private val localAlert = EmergencyBanner(
        id = "local",
        title = "Local emergency",
        body = "Body",
        link = null,
        type = EmergencyBannerType.LOCAL_EMERGENCY,
        allowsDismissal = false
    )
}
