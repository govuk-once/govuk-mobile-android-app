package uk.gov.govuk.navigation

import android.net.Uri
import androidx.core.net.toUri
import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.verify
import org.junit.Before
import org.junit.Test
import uk.gov.govuk.analytics.AnalyticsClient
import uk.gov.govuk.chat.navigation.CHAT_ROUTE
import uk.gov.govuk.config.data.flags.FlagRepo
import uk.gov.govuk.dvla.navigation.ARG_DVLA_TOKEN
import uk.gov.govuk.dvla.navigation.DVLA_DEEP_LINK_PATH
import uk.gov.govuk.dvla.navigation.DVLA_LINK_ROUTE
import uk.gov.govuk.home.navigation.HOME_GRAPH_ROUTE
import uk.gov.govuk.messages.navigation.MESSAGES_DETAIL_ROUTE
import uk.gov.govuk.search.navigation.SEARCH_ROUTE
import uk.gov.govuk.topics.navigation.TOPICS_EDIT_ROUTE
import uk.gov.govuk.topics.navigation.TOPIC_ROUTE
import uk.gov.govuk.topics.navigation.TopicsDeepLinksProvider
import uk.gov.govuk.topics.ui.model.DRIVING_TOPIC_REF
import uk.gov.govuk.travelalerts.navigation.EDIT_COUNTRIES_ROUTE
import uk.gov.govuk.visited.navigation.VISITED_ROUTE

class DeeplinkHandlerTest {

    private val flagRepo = mockk<FlagRepo>(relaxed = true)
    private val analyticsClient = mockk<AnalyticsClient>(relaxed = true)
    private val topicsDeepLinksProvider = mockk<TopicsDeepLinksProvider>(relaxed = true)
    private val navController = mockk<NavController>(relaxed = true)
    private val onLaunchBrowser = mockk<((String) -> Unit)>(relaxed = true)
    private val onDeeplinkNotFound = mockk<(() -> Unit)>(relaxed = true)
    private val onNotificationRead = mockk<((String) -> Unit)>(relaxed = true)
    private val deeplink = mockk<Uri>(relaxed = true)
    private val urlParam = mockk<Uri>(relaxed = true)

    private lateinit var deeplinkHandler: DeeplinkHandler

    @Before
    fun setup() {
        mockkStatic(Uri::class)

        deeplinkHandler = DeeplinkHandler(flagRepo, analyticsClient, topicsDeepLinksProvider)
        deeplinkHandler.onLaunchBrowser = onLaunchBrowser
        deeplinkHandler.onDeeplinkNotFound = onDeeplinkNotFound
        deeplinkHandler.onNotificationRead = onNotificationRead
        deeplinkHandler.deepLink = deeplink
    }

    @Test
    fun `Handle null deeplink`() {
        deeplinkHandler.deepLink = null

        deeplinkHandler.handleDeeplink(navController)

        verify(exactly = 0) {
            navController.navigate(any(), any<NavOptionsBuilder.() -> Unit>())
            analyticsClient.deepLinkEvent(any(), any())
            onLaunchBrowser.invoke(any())
            onDeeplinkNotFound.invoke()
        }
    }

    @Test
    fun `Reset deeplink after handling`() {
        every { deeplink.path } returns "/home"
        every { deeplink.toString() } returns "govuk://gov.uk/home"

        deeplinkHandler.handleDeeplink(navController)

        clearAllMocks()

        deeplinkHandler.handleDeeplink(navController)

        verify(exactly = 0) {
            navController.navigate(any(), any<NavOptionsBuilder.() -> Unit>())
            analyticsClient.deepLinkEvent(any(), any())
            onLaunchBrowser.invoke(any())
            onDeeplinkNotFound.invoke()
        }
    }

    @Test
    fun `Handle home deeplink`() {
        every { deeplink.path } returns "/home"
        every { deeplink.toString() } returns "govuk://gov.uk/home"

        deeplinkHandler.deepLink = deeplink

        deeplinkHandler.handleDeeplink(navController)

        verify {
            navController.navigate(HOME_GRAPH_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            analyticsClient.deepLinkEvent(true, "govuk://gov.uk/home")
        }
    }

    @Test
    fun `Handle settings deeplink`() {
        every { deeplink.path } returns "/settings"
        every { deeplink.toString() } returns "govuk://gov.uk/settings"

        deeplinkHandler.deepLink = deeplink

        deeplinkHandler.handleDeeplink(navController)

        verify {
            navController.navigate(HOME_GRAPH_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            analyticsClient.deepLinkEvent(true, "govuk://gov.uk/settings")
        }
    }

    @Test
    fun `Handle search deeplink`() {
        every { flagRepo.isSearchEnabled() } returns true
        every { deeplink.path } returns "/search"
        every { deeplink.toString() } returns "govuk://gov.uk/search"

        deeplinkHandler.deepLink = deeplink

        deeplinkHandler.handleDeeplink(navController)

        verify {
            navController.navigate(HOME_GRAPH_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            navController.navigate(SEARCH_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            analyticsClient.deepLinkEvent(true, "govuk://gov.uk/search")
        }
    }

    @Test
    fun `Handle search deeplink when search is disabled`() {
        every { flagRepo.isSearchEnabled() } returns false
        every { deeplink.path } returns "/search"
        every { deeplink.toString() } returns "govuk://gov.uk/search"
        every { deeplink.getQueryParameter(any()) } returns null

        deeplinkHandler.handleDeeplink(navController)

        verify {
            analyticsClient.deepLinkEvent(false, "govuk://gov.uk/search")
            onDeeplinkNotFound.invoke()
        }

        verify(exactly = 0) {
            navController.navigate(any(), any<NavOptionsBuilder.() -> Unit>())
            onLaunchBrowser.invoke(any())
        }
    }

    @Test
    fun `Handle topics edit deeplink`() {
        every { flagRepo.isTopicsEnabled() } returns true
        every { deeplink.path } returns "/topics/edit"
        every { deeplink.toString() } returns "govuk://gov.uk/topics/edit"
        every { topicsDeepLinksProvider.deepLinks } returns mapOf("/topics/edit" to listOf("topics_edit_route"))

        deeplinkHandler.deepLink = deeplink

        deeplinkHandler.handleDeeplink(navController)

        verify {
            navController.navigate(HOME_GRAPH_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            navController.navigate(TOPICS_EDIT_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            analyticsClient.deepLinkEvent(true, "govuk://gov.uk/topics/edit")
        }
    }

    @Test
    fun `Handle topics deeplink when topics is disabled`() {
        every { flagRepo.isTopicsEnabled() } returns false
        every { deeplink.path } returns "/topics/edit"
        every { deeplink.toString() } returns "govuk://gov.uk/topics/edit"
        every { deeplink.getQueryParameter(any()) } returns null

        deeplinkHandler.handleDeeplink(navController)

        verify {
            analyticsClient.deepLinkEvent(false, "govuk://gov.uk/topics/edit")
            onDeeplinkNotFound.invoke()
        }

        verify(exactly = 0) {
            navController.navigate(any(), any<NavOptionsBuilder.() -> Unit>())
            onLaunchBrowser.invoke(any())
        }
    }

    @Test
    fun `Handle visited deeplink`() {
        every { flagRepo.isRecentActivityEnabled() } returns true
        every { deeplink.path } returns "/visited"
        every { deeplink.toString() } returns "govuk://gov.uk/visited"

        deeplinkHandler.deepLink = deeplink

        deeplinkHandler.handleDeeplink(navController)

        verify {
            navController.navigate(HOME_GRAPH_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            navController.navigate(VISITED_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            analyticsClient.deepLinkEvent(true, "govuk://gov.uk/visited")
        }
    }

    @Test
    fun `Handle visited deeplink when recent activity is disabled`() {
        every { flagRepo.isRecentActivityEnabled() } returns false
        every { deeplink.path } returns "/visted"
        every { deeplink.toString() } returns "govuk://gov.uk/visited"
        every { deeplink.getQueryParameter(any()) } returns null

        deeplinkHandler.handleDeeplink(navController)

        verify {
            analyticsClient.deepLinkEvent(false, "govuk://gov.uk/visited")
            onDeeplinkNotFound.invoke()
        }

        verify(exactly = 0) {
            navController.navigate(any(), any<NavOptionsBuilder.() -> Unit>())
            onLaunchBrowser.invoke(any())
        }
    }

    @Test
    fun `Handle chat deeplink`() {
        every { flagRepo.isChatEnabled() } returns true
        every { deeplink.path } returns "/chat"
        every { deeplink.toString() } returns "govuk://gov.uk/chat"

        deeplinkHandler.deepLink = deeplink

        deeplinkHandler.handleDeeplink(navController)

        verify {
            navController.navigate(HOME_GRAPH_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            navController.navigate(CHAT_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            analyticsClient.deepLinkEvent(true, "govuk://gov.uk/chat")
        }
    }

    @Test
    fun `Handle chat deeplink when chat is disabled`() {
        every { flagRepo.isChatEnabled() } returns false
        every { deeplink.path } returns "/chat"
        every { deeplink.toString() } returns "govuk://gov.uk/chat"
        every { deeplink.getQueryParameter(any()) } returns null

        deeplinkHandler.handleDeeplink(navController)

        verify {
            analyticsClient.deepLinkEvent(false, "govuk://gov.uk/chat")
            onDeeplinkNotFound.invoke()
        }

        verify(exactly = 0) {
            navController.navigate(any(), any<NavOptionsBuilder.() -> Unit>())
            onLaunchBrowser.invoke(any())
        }
    }

    @Test
    fun `Handle deeplink to web url`() {
        every { deeplink.getQueryParameter("url")?.toUri() } returns urlParam
        every { urlParam.scheme } returns "https"
        every { urlParam.host } returns "www.gov.uk"
        every { deeplink.toString() } returns "govuk://gov.uk?url=https://www.gov.uk/page"

        deeplinkHandler.handleDeeplink(navController)

        verify {
            analyticsClient.deepLinkEvent(true, "govuk://gov.uk?url=https://www.gov.uk/page")
            onLaunchBrowser.invoke(any())
        }

        verify(exactly = 0) {
            navController.navigate(any(), any<NavOptionsBuilder.() -> Unit>())
            onDeeplinkNotFound.invoke()
        }
    }

    @Test
    fun `Handle web deeplink without notificationID does not invoke onNotificationRead`() {
        every { deeplink.getQueryParameter("url") } returns "https://www.gov.uk/page"
        every { deeplink.getQueryParameter("notificationID") } returns null
        every { Uri.parse("https://www.gov.uk/page") } returns urlParam
        every { urlParam.scheme } returns "https"
        every { urlParam.host } returns "www.gov.uk"

        deeplinkHandler.handleDeeplink(navController)

        verify(exactly = 0) {
            onNotificationRead.invoke(any())
        }
    }

    @Test
    fun `Handle web deeplink without notificationID launches browser and does not invoke onDeeplinkNotFound`() {
        every { deeplink.getQueryParameter("url") } returns "https://www.gov.uk/page"
        every { deeplink.getQueryParameter("notificationID") } returns null
        every { Uri.parse("https://www.gov.uk/page") } returns urlParam
        every { urlParam.scheme } returns "https"
        every { urlParam.host } returns "www.gov.uk"
        every { deeplink.toString() } returns "govuk://gov.uk?url=https://www.gov.uk/page"

        deeplinkHandler.handleDeeplink(navController)

        verify {
            onLaunchBrowser.invoke(any())
            analyticsClient.deepLinkEvent(true, "govuk://gov.uk?url=https://www.gov.uk/page")
        }

        verify(exactly = 0) {
            onDeeplinkNotFound.invoke()
        }
    }

    @Test
    fun `Handle web deeplink with notificationID invokes onNotificationRead`() {
        every { deeplink.getQueryParameter("url") } returns "https://www.gov.uk/page"
        every { deeplink.getQueryParameter("notificationID") } returns "12345"
        every { Uri.parse("https://www.gov.uk/page") } returns urlParam
        every { urlParam.scheme } returns "https"
        every { urlParam.host } returns "www.gov.uk"

        deeplinkHandler.handleDeeplink(navController)

        verify(exactly = 1) {
            onNotificationRead.invoke("12345")
        }
    }

    @Test
    fun `Handle topic deeplink with notificationID opens topic and invokes onNotificationRead`() {
        every { flagRepo.isTopicsEnabled() } returns true
        every { deeplink.path } returns "/topics/$DRIVING_TOPIC_REF"
        every { deeplink.getQueryParameter("notificationID") } returns "12345"
        every { deeplink.toString() } returns "govuk://app.gov.uk/topics/$DRIVING_TOPIC_REF?notificationID=12345"
        every { topicsDeepLinksProvider.deepLinks } returns mapOf(
            "/topics/$DRIVING_TOPIC_REF" to listOf("$TOPIC_ROUTE/$DRIVING_TOPIC_REF?isSubtopic=false")
        )

        deeplinkHandler.handleDeeplink(navController)

        verify {
            navController.navigate(HOME_GRAPH_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            navController.navigate(
                "$TOPIC_ROUTE/$DRIVING_TOPIC_REF?isSubtopic=false",
                any<NavOptionsBuilder.() -> Unit>()
            )
            analyticsClient.deepLinkEvent(
                true,
                "govuk://app.gov.uk/topics/$DRIVING_TOPIC_REF?notificationID=12345"
            )
        }
        verify(exactly = 1) {
            onNotificationRead.invoke("12345")
        }
        verify(exactly = 0) {
            onLaunchBrowser.invoke(any())
            onDeeplinkNotFound.invoke()
        }
    }

    @Test
    fun `Handle topic deeplink without notificationID does not invoke onNotificationRead`() {
        every { flagRepo.isTopicsEnabled() } returns true
        every { deeplink.path } returns "/topics/$DRIVING_TOPIC_REF"
        every { deeplink.getQueryParameter("notificationID") } returns null
        every { topicsDeepLinksProvider.deepLinks } returns mapOf(
            "/topics/$DRIVING_TOPIC_REF" to listOf("$TOPIC_ROUTE/$DRIVING_TOPIC_REF?isSubtopic=false")
        )

        deeplinkHandler.handleDeeplink(navController)

        verify {
            navController.navigate(
                "$TOPIC_ROUTE/$DRIVING_TOPIC_REF?isSubtopic=false",
                any<NavOptionsBuilder.() -> Unit>()
            )
        }
        verify(exactly = 0) {
            onNotificationRead.invoke(any())
        }
    }

    @Test
    fun `Handle deeplink with blank notificationID does not invoke onNotificationRead`() {
        every { deeplink.path } returns "/home"
        every { deeplink.getQueryParameter("notificationID") } returns ""

        deeplinkHandler.handleDeeplink(navController)

        verify(exactly = 0) {
            onNotificationRead.invoke(any())
        }
    }

    @Test
    fun `Handle intercepted deeplink with notificationID invokes onNotificationRead`() {
        every { deeplink.path } returns "/travelalerts/edit"
        every { deeplink.getQueryParameter("notificationID") } returns "12345"

        deeplinkHandler.handleDeeplink(navController)

        verify {
            navController.navigate(EDIT_COUNTRIES_ROUTE, any<NavOptionsBuilder.() -> Unit>())
        }
        verify(exactly = 1) {
            onNotificationRead.invoke("12345")
        }
    }

    @Test
    fun `Handle broken deeplink with notificationID still invokes onNotificationRead`() {
        every { deeplink.path } returns "/blah"
        every { deeplink.getQueryParameter(any()) } returns null
        every { deeplink.getQueryParameter("notificationID") } returns "12345"

        deeplinkHandler.handleDeeplink(navController)

        verify {
            onDeeplinkNotFound.invoke()
        }
        verify(exactly = 1) {
            onNotificationRead.invoke("12345")
        }
    }

    @Test
    fun `Handle broken deeplink`() {
        every { deeplink.path } returns "/blah"
        every { deeplink.toString() } returns "govuk://gov.uk/blah"
        every { deeplink.getQueryParameter(any()) } returns null

        deeplinkHandler.handleDeeplink(navController)

        verify {
            analyticsClient.deepLinkEvent(false, "govuk://gov.uk/blah")
            onDeeplinkNotFound.invoke()
        }

        verify(exactly = 0) {
            navController.navigate(any(), any<NavOptionsBuilder.() -> Unit>())
            onLaunchBrowser.invoke(any())
        }
    }

    @Test
    fun `Handle travelalerts edit deeplink`() {
        every { deeplink.path } returns "/travelalerts/edit"
        every { deeplink.toString() } returns "govuk://gov.uk/travelalerts/edit"

        deeplinkHandler.deepLink = deeplink

        deeplinkHandler.handleDeeplink(navController)

        verify {
            navController.navigate(HOME_GRAPH_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            navController.navigate(EDIT_COUNTRIES_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            analyticsClient.deepLinkEvent(true, "govuk://gov.uk/travelalerts/edit")
        }
    }

    @Test
    fun `Handle notifications deeplink`() {
        every { deeplink.path } returns "/notificationcentre/detail"
        every { deeplink.getQueryParameter("id") } returns "12345"
        every { deeplink.toString() } returns "govuk://gov.uk/notificationcentre/detail?id=12345"

        deeplinkHandler.deepLink = deeplink

        deeplinkHandler.handleDeeplink(navController)

        verify {
            navController.navigate(HOME_GRAPH_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            navController.navigate("$MESSAGES_DETAIL_ROUTE/12345", any<NavOptionsBuilder.() -> Unit>())
            analyticsClient.deepLinkEvent(true, "govuk://gov.uk/notificationcentre/detail?id=12345")
        }
    }

    @Test
    fun `Handle notifications deeplink with missing id`() {
        every { deeplink.path } returns "/notificationcentre/detail"
        every { deeplink.getQueryParameter("id") } returns null
        every { deeplink.toString() } returns "govuk://gov.uk/notificationcentre/detail?id:12345"

        deeplinkHandler.deepLink = deeplink

        deeplinkHandler.handleDeeplink(navController)

        verify {
            analyticsClient.deepLinkEvent(false, "govuk://gov.uk/notificationcentre/detail?id:12345")
            onDeeplinkNotFound.invoke()
        }
        verify(exactly = 0) {
            navController.navigate(any<String>(), any<NavOptionsBuilder.() -> Unit>())
        }
    }

    @Test
    fun `Handle dvla callback with token`() {
        every { deeplink.path } returns DVLA_DEEP_LINK_PATH
        every { deeplink.pathSegments } returns listOf("callback", "dvla", "auth")
        every { deeplink.getQueryParameter(ARG_DVLA_TOKEN) } returns "abc123"

        deeplinkHandler.handleDeeplink(navController)

        verify {
            navController.navigate(
                "$DVLA_LINK_ROUTE?$ARG_DVLA_TOKEN=abc123",
                any<NavOptionsBuilder.() -> Unit>()
            )
        }

        verify(exactly = 0) {
            navController.navigate(HOME_GRAPH_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            analyticsClient.deepLinkEvent(any(), any())
            analyticsClient.logException(any())
        }
    }

    @Test
    fun `Handle dvla callback with no token and no failure`() {
        every { deeplink.path } returns DVLA_DEEP_LINK_PATH
        every { deeplink.pathSegments } returns listOf("callback", "dvla", "auth")
        every { deeplink.getQueryParameter(ARG_DVLA_TOKEN) } returns null
        every { deeplink.queryParameterNames } returns emptySet()

        deeplinkHandler.handleDeeplink(navController)

        verify {
            navController.navigate(HOME_GRAPH_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            navController.navigate("$TOPIC_ROUTE/$DRIVING_TOPIC_REF?isSubtopic=false")
        }

        verify(exactly = 0) {
            analyticsClient.deepLinkEvent(any(), any())
            analyticsClient.logException(any())
        }
    }

    @Test
    fun `Handle dvla callback with failure and no error message`() {
        every { deeplink.path } returns DVLA_DEEP_LINK_PATH
        every { deeplink.pathSegments } returns listOf("callback", "dvla", "auth")
        every { deeplink.getQueryParameter(ARG_DVLA_TOKEN) } returns null
        every { deeplink.queryParameterNames } returns setOf("failure")
        every { deeplink.getQueryParameter("failure") } returns "true"

        deeplinkHandler.handleDeeplink(navController)

        verify {
            navController.navigate(HOME_GRAPH_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            navController.navigate("$TOPIC_ROUTE/$DRIVING_TOPIC_REF?isSubtopic=false")
            analyticsClient.logException(match { it.message == "DVLA auth callback error - Unknown" })
        }
    }

    @Test
    fun `Handle dvla callback with failure and error message`() {
        every { deeplink.path } returns DVLA_DEEP_LINK_PATH
        every { deeplink.pathSegments } returns listOf("callback", "dvla", "auth")
        every { deeplink.getQueryParameter(ARG_DVLA_TOKEN) } returns null
        every { deeplink.queryParameterNames } returns setOf("failure", "errorMessage")
        every { deeplink.getQueryParameter("failure") } returns "true"
        every { deeplink.getQueryParameter("errorMessage") } returns "Something went wrong"

        deeplinkHandler.handleDeeplink(navController)

        verify {
            navController.navigate(HOME_GRAPH_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            navController.navigate("$TOPIC_ROUTE/$DRIVING_TOPIC_REF?isSubtopic=false")
            analyticsClient.logException(match { it.message == "DVLA auth callback error - Something went wrong" })
        }
    }

    @Test
    fun `Handle dvla callback resolves failure param name case-insensitively`() {
        every { deeplink.path } returns DVLA_DEEP_LINK_PATH
        every { deeplink.pathSegments } returns listOf("callback", "dvla", "auth")
        every { deeplink.getQueryParameter(ARG_DVLA_TOKEN) } returns null
        every { deeplink.queryParameterNames } returns setOf("Failure")
        every { deeplink.getQueryParameter("Failure") } returns "true"

        deeplinkHandler.handleDeeplink(navController)

        verify {
            deeplink.getQueryParameter("Failure")
            navController.navigate(HOME_GRAPH_ROUTE, any<NavOptionsBuilder.() -> Unit>())
            navController.navigate("$TOPIC_ROUTE/$DRIVING_TOPIC_REF?isSubtopic=false")
        }
    }

    @Test
    fun `Handle dvla callback resolves error message param name case-insensitively`() {
        every { deeplink.path } returns DVLA_DEEP_LINK_PATH
        every { deeplink.pathSegments } returns listOf("callback", "dvla", "auth")
        every { deeplink.getQueryParameter(ARG_DVLA_TOKEN) } returns null
        every { deeplink.queryParameterNames } returns setOf("failure", "errormessage")
        every { deeplink.getQueryParameter("failure") } returns "true"
        every { deeplink.getQueryParameter("errormessage") } returns "Something went wrong"

        deeplinkHandler.handleDeeplink(navController)

        verify {
            deeplink.getQueryParameter("errormessage")
            analyticsClient.logException(match { it.message == "DVLA auth callback error - Something went wrong" })
        }
    }
}
