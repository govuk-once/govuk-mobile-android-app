package uk.gov.govuk.navigation

import android.net.Uri
import androidx.navigation.NavController
import javax.inject.Inject
import kotlin.collections.get
import uk.gov.govuk.analytics.AnalyticsClient
import uk.gov.govuk.chat.navigation.chatDeepLinks
import uk.gov.govuk.config.data.flags.FlagRepo
import uk.gov.govuk.data.identity.model.LinkedService
import uk.gov.govuk.dvla.navigation.ARG_DVLA_TOKEN
import uk.gov.govuk.dvla.navigation.DVLA_DEEP_LINK_PATH
import uk.gov.govuk.dvla.navigation.DVLA_LINK_ROUTE
import uk.gov.govuk.extension.getUrlParam
import uk.gov.govuk.home.navigation.HOME_GRAPH_ROUTE
import uk.gov.govuk.home.navigation.homeDeepLinks
import uk.gov.govuk.messages.navigation.messagesDeepLinks
import uk.gov.govuk.search.navigation.searchDeepLinks
import uk.gov.govuk.settings.navigation.settingsDeepLinks
import uk.gov.govuk.topics.navigation.TopicsDeepLinksProvider
import uk.gov.govuk.topics.navigation.navigateToTopic
import uk.gov.govuk.topics.ui.model.DRIVING_TOPIC_REF
import uk.gov.govuk.topics.ui.model.TRAVEL_ABROAD_TOPIC_REF
import uk.gov.govuk.travelalerts.navigation.EDIT_COUNTRIES_ROUTE
import uk.gov.govuk.visited.navigation.visitedDeepLinks

internal class DeeplinkHandler @Inject constructor(
    private val flagRepo: FlagRepo,
    private val analyticsClient: AnalyticsClient,
    private val topicsDeepLinksProvider: TopicsDeepLinksProvider
) {

    private object LinkedServiceCallbackParams {
        const val CALLBACK_PREFIX = "callback"
        const val AUTH_SUFFIX = "auth"
        const val SEGMENT_COUNT = 3

        const val PARAM_FAILURE = "failure"
        const val PARAM_ERROR_MESSAGE = "errorMessage"
    }

    private object NotificationDeeplinkParams {
        const val PARAM_NOTIFICATION_ID = "notificationID"
    }

    var deepLink: Uri? = null

    private val deepLinks: Map<String, List<String>> by lazy {
        buildMap {
            putAll(homeDeepLinks)
            putAll(settingsDeepLinks)
            putAll(messagesDeepLinks)
            if (flagRepo.isChatEnabled()) {
                putAll(chatDeepLinks)
            }

            if (flagRepo.isSearchEnabled()) {
                putAll(searchDeepLinks)
            }

            if (flagRepo.isTopicsEnabled()) {
                putAll(topicsDeepLinksProvider.deepLinks)
            }

            if (flagRepo.isRecentActivityEnabled()) {
                putAll(visitedDeepLinks)
            }
        }
    }

    var onLaunchBrowser: ((String) -> Unit)? = null
    var onDeeplinkNotFound: (() -> Unit)? = null
    var onNotificationRead: ((String) -> Unit)? = null

    @Suppress("ReturnCount")
    fun handleDeeplink(
        navController: NavController
    ) {
        deepLink?.let {
            markNotificationAsReadIfRequired(it)

            // check for intercepted routes first
            if (interceptLinkedServiceCallback(it, navController)) {
                deepLink = null
                return
            }

            if (interceptMessagesDetailDeeplink(it, navController)) {
                deepLink = null
                return
            }

            if (interceptTravelAlertsEditDeeplink(it, navController)) {
                deepLink = null
                return
            }

            var validDeeplink = true

            deepLinks[it.path]?.let { routes ->
                navController.navigate(HOME_GRAPH_ROUTE) {
                    popUpTo(0) { inclusive = true }
                }

                // Construct backstack and navigate to deeplink route
                for (route in routes) {
                    navController.navigate(route) {
                        launchSingleTop = true
                    }
                }
            } ?: run {
                val uri = it.getUrlParam(DeepLink.allowedGovUkUrls)
                if (uri != null) {
                    onLaunchBrowser?.invoke(uri.toString())
                } else {
                    validDeeplink = false
                    onDeeplinkNotFound?.invoke()
                }
            }

            analyticsClient.deepLinkEvent(validDeeplink, it.toString())
            deepLink = null
        }
    }

    /**
     * If the deeplink comes from a push, and it has a destination other than Messages,
     * it will have a parameter we can use to mark it as read
     */
    private fun markNotificationAsReadIfRequired(
        uri: Uri
    ) {
        uri.getQueryParameter(NotificationDeeplinkParams.PARAM_NOTIFICATION_ID)
            ?.takeIf { it.isNotBlank() }
            ?.let { notificationId -> onNotificationRead?.invoke(notificationId) }
    }

    /** Intercepts /callback/{service}/auth routes */
    @Suppress("ReturnCount")
    private fun interceptLinkedServiceCallback(
        uri: Uri,
        navController: NavController
    ): Boolean {
        val segments = uri.pathSegments

        // prevent accidentally handling longer paths
        if (segments.size != LinkedServiceCallbackParams.SEGMENT_COUNT) return false

        val (prefix, serviceName, suffix) = segments
        if (prefix != LinkedServiceCallbackParams.CALLBACK_PREFIX || suffix != LinkedServiceCallbackParams.AUTH_SUFFIX) return false

        val service = LinkedService.entries.find { it.serviceName == serviceName }

        return when (service) {
            LinkedService.DVLA -> handleDvlaCallback(uri, navController)
            // add any future linked service callbacks here
            null -> false
        }
    }

    /** Intercepts the DVLA auth callback */
    private fun handleDvlaCallback(
        uri: Uri,
        navController: NavController
    ): Boolean {
        if (uri.path != DVLA_DEEP_LINK_PATH) return false

        val token = uri.getQueryParameter(ARG_DVLA_TOKEN)

        if (!token.isNullOrBlank()) {
            navController.navigate("$DVLA_LINK_ROUTE?$ARG_DVLA_TOKEN=$token") {
                popUpTo(DVLA_LINK_ROUTE) { inclusive = true }
                launchSingleTop = true
            }
        } else {
            // error messages are shown in the web flow and the user is taken back to the app
            val isFailure = uri.getQueryParameterIgnoreCase(LinkedServiceCallbackParams.PARAM_FAILURE)
                ?.toBoolean() == true

            if (isFailure) {
                val errorMessage = uri.getQueryParameterIgnoreCase(LinkedServiceCallbackParams.PARAM_ERROR_MESSAGE)

                analyticsClient.logException(RuntimeException("DVLA auth callback error - ${errorMessage ?: "Unknown"}"))
            }

            navController.navigate(HOME_GRAPH_ROUTE) {
                popUpTo(0) { inclusive = true }
            }
            navController.navigateToTopic(DRIVING_TOPIC_REF)
        }

        return true
    }

    /** Matches a query parameter name case-insensitively, since callback URLs are outside our control */
    private fun Uri.getQueryParameterIgnoreCase(
        name: String
    ): String? {
        val actualKey = queryParameterNames.firstOrNull { it.equals(name, ignoreCase = true) }
        return actualKey?.let { getQueryParameter(it) }
    }

    private fun interceptTravelAlertsEditDeeplink(
        uri: Uri,
        navController: NavController
    ): Boolean {
        if (uri.path != "/travelalerts/edit") return false

        navController.navigate(HOME_GRAPH_ROUTE) {
            popUpTo(0) { inclusive = true }
        }
        navController.navigateToTopic(TRAVEL_ABROAD_TOPIC_REF)
        navController.navigate(EDIT_COUNTRIES_ROUTE) {
            launchSingleTop = true
        }
        analyticsClient.deepLinkEvent(true, uri.toString())
        return true
    }

    private fun interceptMessagesDetailDeeplink(
        uri: Uri,
        navController: NavController
    ): Boolean {
        if (uri.path != "/notificationcentre/detail") return false

        val id = uri.getQueryParameter("id")
        if (id != null) {
            deepLinks[uri.path]?.let { routes ->
                navController.navigate(HOME_GRAPH_ROUTE) {
                    popUpTo(0) { inclusive = true }
                }

                for (route in routes) {
                    navController.navigate("$route/$id") {
                        launchSingleTop = true
                    }

                    analyticsClient.deepLinkEvent(true, uri.toString())
                    break
                }
            }
        } else {
            analyticsClient.deepLinkEvent(false, uri.toString())
            onDeeplinkNotFound?.invoke()
        }
        return true
    }
}
