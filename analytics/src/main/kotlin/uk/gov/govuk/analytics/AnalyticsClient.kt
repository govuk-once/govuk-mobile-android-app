package uk.gov.govuk.analytics

import androidx.annotation.Size
import com.google.firebase.analytics.FirebaseAnalytics
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import uk.gov.govuk.analytics.data.AnalyticsRepo
import uk.gov.govuk.analytics.data.local.AnalyticsEnabledState
import uk.gov.govuk.analytics.data.local.model.AbTestEvent
import uk.gov.govuk.analytics.data.local.model.EcommerceEvent
import uk.gov.govuk.analytics.extension.redactPii

@Suppress("TooManyFunctions")
@Singleton
class AnalyticsClient @Inject constructor(
    private val analyticsRepo: AnalyticsRepo,
    private val firebaseAnalyticsClient: FirebaseAnalyticsClient,
    private val analyticsCoordinator: AnalyticsCoordinatorInterface
) {

    lateinit var isUserSessionActive: () -> Boolean

    fun isAnalyticsConsentRequired(): Boolean = analyticsRepo.analyticsEnabledState == AnalyticsEnabledState.NOT_SET

    fun isAnalyticsEnabled(): Boolean = analyticsRepo.analyticsEnabledState == AnalyticsEnabledState.ENABLED

    val isAnalyticsEnabledFlow: Flow<Boolean>
        get() = analyticsRepo.analyticsEnabledStateFlow
            .map { it == AnalyticsEnabledState.ENABLED }
            .distinctUntilChanged()

    suspend fun enable() {
        analyticsRepo.analyticsEnabled()
        analyticsCoordinator.initialize()
    }

    suspend fun disable() {
        analyticsRepo.analyticsDisabled()
        firebaseAnalyticsClient.disable()
    }

    suspend fun clear() {
        analyticsRepo.clear()
    }

    fun screenView(
        screenClass: String,
        screenName: String,
        title: String,
        format: String? = null
    ) {
        logEvent(
            FirebaseAnalytics.Event.SCREEN_VIEW,
            parametersWithLanguage(
                listOfNotNull(
                    FirebaseAnalytics.Param.SCREEN_CLASS to screenClass,
                    FirebaseAnalytics.Param.SCREEN_NAME to screenName,
                    "screen_title" to title,
                    format?.let { "format" to it }
                ).toMap()
            )
        )
    }

    fun screenViewWithType(
        screenClass: String,
        screenName: String,
        title: String,
        type: String
    ) {
        logEvent(
            FirebaseAnalytics.Event.SCREEN_VIEW,
            parametersWithLanguage(
                mapOf(
                    FirebaseAnalytics.Param.SCREEN_CLASS to screenClass,
                    FirebaseAnalytics.Param.SCREEN_NAME to screenName,
                    "screen_title" to title,
                    "type" to type
                )
            )
        )
    }

    fun buttonClick(
        text: String,
        url: String? = null,
        external: Boolean = false,
        section: String? = null
    ) {
        navigation(
            text = text,
            type = "Button",
            url = url,
            external = external,
            section = section
        )
    }

    fun cardClick(
        text: String,
        url: String? = null,
        external: Boolean = false,
        section: String? = null
    ) {
        navigation(
            text = text,
            type = "trigger card",
            url = url,
            external = external,
            section = section
        )
    }

    fun iconClick(
        type: String,
        external: Boolean = false
    ) {
        navigation(
            text = "N/A",
            type = type,
            external = external
        )
    }

    fun tabClick(
        text: String
    ) {
        navigation(text = text, type = "Tab")
    }

    fun widgetClick(
        text: String,
        url: String? = null,
        external: Boolean,
        section: String
    ) {
        navigation(
            text = text,
            type = "Widget",
            url = url,
            external = external,
            section = section
        )
    }

    fun suppressWidgetClick(
        text: String,
        section: String
    ) {
        function(
            text = text,
            type = "Widget",
            section = section,
            action = "Remove"
        )
    }

    fun widgetFunction(
        text: String,
        section: String,
        action: String
    ) {
        function(
            text = text,
            type = "Widget",
            section = section,
            action = action
        )
    }

    fun menuItemClick(
        text: String,
        url: String? = null,
        external: Boolean = false,
        section: String? = null
    ) {
        navigation(
            text = text,
            type = "menu",
            url = url,
            external = external,
            section = section
        )
    }

    fun chat(
        type: String = "typed",
        action: String = "Ask Question",
        section: String? = null
    ) {
        val parameters = mutableMapOf(
            "action" to action,
            "type" to type
        )

        section?.let {
            parameters["section"] = it
        }

        logEvent("Chat", parameters)
    }

    fun messagesUrlLaunched(
        url: String
    ) {
        logEvent(
            "MessagesUrlLaunched",
            mapOf(
                "url" to url
            )
        )
    }

    fun messagesMarkUnread() {
        logEvent("MessagesMarkUnread", mapOf())
    }

    fun messagesDelete() {
        logEvent(
            "MessagesDelete",
            mapOf(
                "action" to "tap"
            )
        )
    }

    fun messagesConfirmDelete() {
        logEvent(
            "MessagesDelete",
            mapOf(
                "action" to "confirm"
            )
        )
    }

    fun messagesCancelDelete() {
        logEvent(
            "MessagesDelete",
            mapOf(
                "action" to "cancel"
            )
        )
    }

    fun messagesNotFound() {
        logEvent("MessagesNotFound", mapOf())
    }

    fun search(
        searchTerm: String,
        section: String? = null,
        extraParams: Map<String, Any> = emptyMap()
    ) {
        redactedEvent(
            name = "Search",
            type = "typed",
            inputString = searchTerm,
            section = section,
            extraParams = extraParams
        )
    }

    fun autocomplete(
        searchTerm: String
    ) {
        redactedEvent(name = "Search", type = "autocomplete", inputString = searchTerm)
    }

    fun history(
        searchTerm: String
    ) {
        redactedEvent(name = "Search", type = "history", inputString = searchTerm)
    }

    fun chatMarkdownLinkClick(
        text: String,
        url: String
    ) {
        // external as these links will be opened in the device browser
        navigation(text = text, type = "ChatMarkdownLink", url = url, external = true)
    }

    fun chatQuestionAnswerReturnedEvent() {
        navigation(text = "Chat Question Answer Returned", type = "ChatQuestionAnswerReturned")
    }

    fun chatFeedback(
        text: String,
        action: String,
        questionId: String
    ) {
        val parameters = mapOf(
            "text" to text,
            "action" to action,
            "questionId" to questionId,
            "section" to "Chat",
            "type" to "Feedback"
        )

        logEvent("ChatFeedback", parameters)
    }

    fun searchResultClick(
        text: String,
        url: String
    ) {
        // external as these links will be opened in the device browser
        navigation(text = text, type = "SearchResult", url = url, external = true)
    }

    fun visitedItemClick(
        text: String,
        url: String
    ) {
        // external as these links will be opened in the device browser
        navigation(text = text, type = "VisitedItem", url = url, external = true)
    }

    fun settingsItemClick(
        text: String,
        url: String? = null,
        external: Boolean = true
    ) {
        navigation(text = text, type = "SettingsItem", url = url, external = external)
    }

    fun accountCardClick(
        text: String,
        url: String? = null,
        external: Boolean = false,
        section: String? = null
    ) {
        navigation(
            text = text,
            type = "Account card",
            url = url,
            external = external,
            section = section
        )
    }

    fun toggleFunction(
        text: String,
        section: String,
        action: String
    ) {
        function(
            text = text,
            type = "Toggle",
            section = section,
            action = action
        )
    }

    fun buttonFunction(
        text: String,
        section: String,
        action: String
    ) {
        function(
            text = text,
            type = "Button",
            section = section,
            action = action
        )
    }

    fun menuItemFunction(
        text: String,
        section: String,
        action: String
    ) {
        function(
            text = text,
            type = "Menu",
            section = section,
            action = action
        )
    }

    fun notificationPermissionResult(
        type: String,
        granted: Boolean,
        section: String
    ) {
        function(
            text = "Notification permission",
            type = type,
            section = section,
            action = if (granted) "Granted" else "Denied"
        )
    }

    fun topicsCustomised() {
        firebaseAnalyticsClient.setUserProperty("topics_customised", "true")
    }

    fun selectItemEvent(
        ecommerceEvent: EcommerceEvent,
        selectedItemIndex: Int
    ) {
        logEcommerceEvent(
            event = FirebaseAnalytics.Event.SELECT_ITEM,
            ecommerceEvent = ecommerceEvent,
            selectedItemIndex = selectedItemIndex
        )
    }

    fun viewItemListEvent(
        ecommerceEvent: EcommerceEvent
    ) {
        logEcommerceEvent(
            event = FirebaseAnalytics.Event.VIEW_ITEM_LIST,
            ecommerceEvent = ecommerceEvent,
            selectedItemIndex = null
        )
    }

    fun deepLinkEvent(
        hasDeepLink: Boolean,
        url: String
    ) {
        navigation(
            text = if (hasDeepLink) "Opened" else "Failed",
            type = "DeepLink",
            url = url
        )
    }

    fun userScroll(
        text: String,
        section: String,
        type: String
    ) {
        logEvent(
            "user_scroll",
            mapOf(
                "text" to text,
                "section" to section,
                "type" to type
            )
        )
    }

    fun logException(
        exception: Exception
    ) {
        firebaseAnalyticsClient.logException(exception)
    }

    private fun redactedEvent(
        name: String,
        type: String,
        inputString: String,
        section: String? = null,
        extraParams: Map<String, Any> = emptyMap()
    ) {
        val params = mutableMapOf<String, Any>(
            "type" to type,
            "text" to inputString.redactPii()
        )
        section?.let { params["section"] = it }
        params.putAll(extraParams)
        logEvent(name, params)
    }

    private fun navigation(
        text: String? = null,
        type: String,
        url: String? = null,
        external: Boolean = false,
        section: String? = null
    ) {
        val parameters = mutableMapOf(
            "type" to type,
            "external" to external
        )

        text?.let {
            parameters["text"] = it
        }

        url?.let {
            parameters["url"] = it
        }

        section?.let {
            parameters["section"] = it
        }

        logEvent("Navigation", parametersWithLanguage(parameters))
    }

    private fun function(
        text: String,
        type: String,
        section: String,
        action: String
    ) {
        val parameters = mapOf(
            "text" to text,
            "type" to type,
            "section" to section,
            "action" to action
        )

        logEvent("Function", parametersWithLanguage(parameters))
    }

    fun abTestEvent(
        event: AbTestEvent
    ) {
        logEvent(event.eventName, mapOf())
    }

    private fun parametersWithLanguage(
        parameters: Map<String, Any>
    ): Map<String, Any> = parameters + Pair("language", Locale.getDefault().language)

    fun notificationsRationaleView(
        origin: String
    ) {
        logEvent("notifications_rationale_view", mapOf("origin" to origin))
    }

    /**
     * The user answered the "Turn on notifications" message: [action] is "continue" (opens
     * Settings) or "cancel".
     */
    fun notificationsRationaleSettings(
        action: String,
        origin: String
    ) {
        logEvent("notifications_rationale_settings", mapOf("action" to action, "origin" to origin))
    }

    // Firebase drops events whose name is over 40 characters. @Size lets Lint flag a
    // longer literal here, as Firebase's own logEvent does for direct callers.
    private fun logEvent(
        @Size(max = 40) name: String,
        parameters: Map<String, Any>
    ) {
        if (isAnalyticsEnabled() && isUserSessionActive()) {
            analyticsCoordinator.logEvent(name, parameters)
        }
    }

    private fun logEcommerceEvent(
        event: String,
        ecommerceEvent: EcommerceEvent,
        selectedItemIndex: Int?
    ) {
        if (isAnalyticsEnabled() && isUserSessionActive()) {
            analyticsCoordinator.logEcommerceEvent(event, ecommerceEvent, selectedItemIndex)
        }
    }
}
