package uk.gov.govuk

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import uk.gov.govuk.analytics.AnalyticsClient
import uk.gov.govuk.analytics.data.local.model.EcommerceEvent
import uk.gov.govuk.chat.ChatFeature
import uk.gov.govuk.config.data.ConfigRepo
import uk.gov.govuk.config.data.flags.FlagRepo
import uk.gov.govuk.config.data.local.model.HOME_BANNERS
import uk.gov.govuk.config.data.local.model.HomeWidget
import uk.gov.govuk.config.data.local.model.toAnalyticsItems
import uk.gov.govuk.config.data.remote.model.QuarterlySurvey
import uk.gov.govuk.data.AppRepo
import uk.gov.govuk.data.auth.AuthRepo
import uk.gov.govuk.data.identity.IdentityRepo
import uk.gov.govuk.data.model.Result.DeviceOffline
import uk.gov.govuk.data.model.Result.InvalidSignature
import uk.gov.govuk.data.model.Result.Success
import uk.gov.govuk.dvla.data.DvlaRepo
import uk.gov.govuk.login.data.LoginRepo
import uk.gov.govuk.messages.MessagesFeature
import uk.gov.govuk.messages.UnreadSummary
import uk.gov.govuk.notifications.data.NotificationsRepo
import uk.gov.govuk.notifications.navigation.NOTIFICATIONS_CONSENT_ON_NEXT_ROUTE
import uk.gov.govuk.search.SearchFeature
import uk.gov.govuk.terms.data.TermsAcceptanceState
import uk.gov.govuk.terms.data.TermsRepo
import uk.gov.govuk.topics.TopicsFeature
import uk.gov.govuk.visited.Visited
import uk.govuk.app.local.LocalFeature

@Suppress("TooManyFunctions", "LongParameterList")
@HiltViewModel
internal class AppViewModel @Inject constructor(
    private val timeoutManager: TimeoutManager,
    private val appRepo: AppRepo,
    private val loginRepo: LoginRepo,
    private val termsRepo: TermsRepo,
    private val configRepo: ConfigRepo,
    private val flagRepo: FlagRepo,
    private val authRepo: AuthRepo,
    private val topicsFeature: TopicsFeature,
    private val localFeature: LocalFeature,
    private val searchFeature: SearchFeature,
    private val visitedFeature: Visited,
    private val chatFeature: ChatFeature,
    private val analyticsClient: AnalyticsClient,
    private val notificationsRepo: NotificationsRepo,
    private val dvlaRepo: DvlaRepo,
    private val identityRepo: IdentityRepo,
    private val messagesFeature: MessagesFeature,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState: MutableStateFlow<AppUiState?> = MutableStateFlow(null)
    val uiState = _uiState.asStateFlow()

    private val _homeWidgets: MutableStateFlow<List<HomeWidget>?> = MutableStateFlow(null)
    internal val homeWidgets = _homeWidgets.asStateFlow()

    private val isHomeVisible = MutableStateFlow(false)

    // The unread count Home draws its banner from, with the ID it opens when exactly one message
    // is unread. Held together, so the banner can't open a different message than it counts.
    // See trackHomeUnreadCount().
    private val homeUnreadSummary = MutableStateFlow<UnreadSummary?>(null)

    enum class TimeoutEvent {
        WARNING,
        TIMEOUT
    }

    private val _timeOutEvent = Channel<TimeoutEvent>(Channel.CONFLATED)
    val timeOutEvent = _timeOutEvent.receiveAsFlow()

    sealed interface NavigationEvent {
        object NavigateToLogin : NavigationEvent
        object NavigateToNotificationsConsent : NavigationEvent
        object NavigateToTerms : NavigationEvent
        object NavigateToAnalytics : NavigationEvent
        object NavigateToTopicSelection : NavigationEvent
        object NavigateToNotificationsOnboarding : NavigationEvent
        object NavigateToNotificationsConsentOnNext : NavigationEvent
        object NavigateToHome : NavigationEvent
    }

    private val _navigationEvent = Channel<NavigationEvent>(Channel.BUFFERED)
    val navigationEvent = _navigationEvent.receiveAsFlow()

    init {
        analyticsClient.isUserSessionActive = { authRepo.isUserSessionActive() }

        viewModelScope.launch {
            trackHomeUnreadCount()
        }

        viewModelScope.launch {
            initWithConfig()
        }
    }

    /**
     * Keeps [homeUnreadSummary] in step with the messages cache, except while Home is on screen.
     * Home then keeps the count it appeared with, so the unread banner never appears or
     * disappears in front of the user. Changes made meanwhile show the next time Home appears.
     */
    private suspend fun trackHomeUnreadCount() {
        combine(messagesFeature.unreadSummary, isHomeVisible) { summary, isVisible -> summary to isVisible }
            .filterNot { (_, isVisible) -> isVisible }
            .collect { (summary, _) -> homeUnreadSummary.value = summary }
    }

    /**
     * Called whenever Home comes on or goes off screen.
     */
    fun onHomeVisibilityChanged(
        isVisible: Boolean
    ) {
        isHomeVisible.value = isVisible
        if (isVisible && flagRepo.isMessagesEnabled()) {
            // Only fetches if the cache is stale. While Home is on screen the result is held
            // back by trackHomeUnreadCount(), and shows the next time Home appears.
            viewModelScope.launch {
                messagesFeature.getUnreadCount()
            }
        }
    }

    private suspend fun initWithConfig() {
        val configResult = configRepo.initConfig()

        // returning users
        if (analyticsClient.isAnalyticsEnabled()) {
            configRepo.activateRemoteConfig()
        }

        when (configResult) {
            is Success -> {
                if (!flagRepo.isAppAvailable()) {
                    _uiState.value = AppUiState.AppUnavailable
                } else if (flagRepo.isForcedUpdate(BuildConfig.VERSION_NAME)) {
                    _uiState.value = AppUiState.ForcedUpdate
                } else {
                    coroutineScope {
                        // init topics and check DVLA link status in parallel
                        val initTopics = async {
                            runCatching {
                                topicsFeature.init()
                            }
                        }

                        val checkDvlaLinkStatus =
                            if (authRepo.isUserSessionActive() && flagRepo.isDvlaLinkEnabled()) {
                                async {
                                    runCatching {
                                        identityRepo.getLinkedServices()
                                    }
                                }
                            } else {
                                null
                            }

                        initTopics.await()
                        checkDvlaLinkStatus?.await()
                    }

                    _uiState.value = AppUiState.Default(
                        shouldDisplayRecommendUpdate = flagRepo.isRecommendUpdate(BuildConfig.VERSION_NAME),
                        shouldShowExternalBrowser = flagRepo.isExternalBrowserEnabled(),
                        isChatEnabled = flagRepo.isChatEnabled()
                    )

                    removeLegacyChatIntroSeen()

                    combine(
                        appRepo.suppressedHomeWidgets,
                        analyticsClient.isAnalyticsEnabledFlow,
                        homeUnreadSummary
                    ) { suppressedWidgets, isAnalyticsEnabled, unreadSummary ->
                        updateHomeWidgets(suppressedWidgets, isAnalyticsEnabled, unreadSummary)
                    }.collect()
                }
            }
            is InvalidSignature -> _uiState.value = AppUiState.ForcedUpdate
            is DeviceOffline -> _uiState.value = AppUiState.DeviceOffline
            else -> _uiState.value = AppUiState.AppUnavailable
        }
    }

    fun onTryAgain() {
        _uiState.value = AppUiState.Loading
        viewModelScope.launch {
            initWithConfig()
        }
    }

    fun onUserInteraction(
        interactionTime: Long = SystemClock.elapsedRealtime()
    ) {
        timeoutManager.onUserInteraction(
            interactionTime,
            onWarning = {
                viewModelScope.launch {
                    _timeOutEvent.trySend(TimeoutEvent.WARNING)
                }
            },
            onTimeout = {
                if (authRepo.isUserSessionActive()) {
                    authRepo.endUserSession()
                    viewModelScope.launch {
                        _timeOutEvent.trySend(TimeoutEvent.TIMEOUT)
                    }
                }
            }
        )
    }

    fun onLogin() {
        viewModelScope.launch {
            if (authRepo.isDifferentUser()) {
                appRepo.clear()
                loginRepo.clear()
                termsRepo.clear()
                topicsFeature.clear()
                localFeature.clear()
                searchFeature.clear()
                visitedFeature.clear()
                chatFeature.clear()
                analyticsClient.clear()
                configRepo.clearRemoteConfigValues()
                dvlaRepo.clear()
            }

            // check dvla link state after login
            if (flagRepo.isDvlaLinkEnabled()) {
                // check in background
                launch {
                    runCatching {
                        identityRepo.getLinkedServices()
                    }
                }
            }

            onNext()
        }
    }

    fun onAnalyticsConsentCompleted() {
        viewModelScope.launch {
            if (analyticsClient.isAnalyticsEnabled()) {
                configRepo.refreshRemoteConfig()
            }
            onNext()
        }
    }

    fun topicSelectionCompleted() {
        viewModelScope.launch {
            appRepo.topicSelectionCompleted()
            onNext()
        }
    }

    /**
     * The removed chat onboarding flow left a flag on devices, which also hid the home chat
     * banner. Remove the flag, keeping the banner hidden for users who completed onboarding.
     */
    private suspend fun removeLegacyChatIntroSeen() {
        if (chatFeature.removeLegacyChatIntroSeen()) {
            suppressChatBanner()
        }
    }

    /**
     * Called whenever the user opens chat, from the tab bar or a deep link.
     */
    fun onChatOpened() {
        viewModelScope.launch {
            suppressChatBanner()
        }
    }

    private suspend fun suppressChatBanner() {
        configRepo.chatBanner?.let { chatBanner ->
            appRepo.suppressHomeWidget(chatBanner.id)
        }
    }

    @Suppress("CyclomaticComplexMethod")
    private fun updateHomeWidgets(
        suppressedWidgets: Set<String>,
        isAnalyticsEnabled: Boolean,
        unreadSummary: UnreadSummary?
    ) {
        viewModelScope.launch {
            with(flagRepo) {
                val widgets = mutableListOf<HomeWidget>()
                if (isSearchEnabled()) {
                    widgets.add(HomeWidget.Search)
                }

                configRepo.emergencyBanners?.forEach { emergencyBanner ->
                    if (!suppressedWidgets.contains(emergencyBanner.id)) {
                        widgets.add(HomeWidget.Banner(emergencyBanner = emergencyBanner))
                    }
                }

                configRepo.chatBanner?.let { chatBanner ->
                    if (isChatEnabled() &&
                        !suppressedWidgets.contains(chatBanner.id)
                    ) {
                        widgets.add(HomeWidget.Chat(chatBanner))
                    }
                }

                configRepo.promoBanners?.forEach { promoBanner ->
                    if (!suppressedWidgets.contains(promoBanner.id)) {
                        widgets.add(HomeWidget.Promo(promoBanner = promoBanner))
                    }
                }

                // Matches iOS: after every banner, and first of the other widgets. Only added
                // when there's something unread, because Home spaces out every widget in its
                // list, even one that draws nothing.
                if (isMessagesEnabled() && unreadSummary != null && unreadSummary.count > 0) {
                    widgets.add(HomeWidget.UnreadMessages(unreadSummary.count, unreadSummary.singleUnreadId))
                }

                if (isTopicsEnabled()) {
                    widgets.add(HomeWidget.Topics)
                }
                if (isLocalServicesEnabled()) {
                    widgets.add(HomeWidget.Local)
                }
                if (isRecentActivityEnabled()) {
                    widgets.add(HomeWidget.RecentActivity)
                }
                // The survey is triggered by an analytics event, so it can't be shown without consent
                if (isQuarterlySurveyEnabled() && isAnalyticsEnabled) {
                    widgets.add(
                        HomeWidget.QuarterlyFeedback(
                            quarterlySurvey = QuarterlySurvey(
                                id = context.getString(R.string.quarterly_feedback_id),
                                title = context.getString(R.string.quarterly_feedback_title)
                            )
                        )
                    )
                }

                _homeWidgets.value = widgets
            }
        }
    }

    fun onWidgetClick(
        text: String,
        url: String? = null,
        section: String
    ) {
        val external = url?.let { url ->
            url.startsWith("http") || url.contains("web?url=")
        } ?: false

        analyticsClient.widgetClick(
            text,
            url,
            external,
            section
        )
    }

    fun onSuppressWidgetClick(
        id: String,
        text: String,
        section: String
    ) {
        viewModelScope.launch {
            appRepo.suppressHomeWidget(id)
        }
        analyticsClient.suppressWidgetClick(
            text,
            section
        )
    }

    fun onTabClick(
        text: String
    ) {
        analyticsClient.tabClick(text)
    }

    fun onDeepLinkReceived(
        hasDeepLink: Boolean,
        url: String
    ) {
        analyticsClient.deepLinkEvent(
            hasDeepLink,
            url
        )
    }

    fun onBannerClick(
        url: String
    ) {
        val items = homeWidgets.value?.toAnalyticsItems() ?: emptyList()

        if (items.isNotEmpty()) {
            analyticsClient.selectItemEvent(
                ecommerceEvent = EcommerceEvent(
                    itemListId = HOME_BANNERS,
                    itemListName = HOME_BANNERS,
                    items = items,
                    totalItemCount = items.size
                ),
                selectedItemIndex = items.indexOfLast { item -> item.locationId == url }
            )
        }
    }

    fun onNotificationRead(
        notificationId: String
    ) {
        viewModelScope.launch { messagesFeature.markAsRead(notificationId) }
    }

    fun onNext() {
        viewModelScope.launch {
            when {
                isTermsAcceptanceRequired() ->
                    _navigationEvent.trySend(NavigationEvent.NavigateToTerms)

                isAnalyticsConsentRequired() ->
                    _navigationEvent.trySend(NavigationEvent.NavigateToAnalytics)

                isTopicSelectionRequired() ->
                    _navigationEvent.trySend(NavigationEvent.NavigateToTopicSelection)

                isNotificationsOnboardingRequired() ->
                    _navigationEvent.trySend(NavigationEvent.NavigateToNotificationsOnboarding)

                isNotificationsConsentRequired() ->
                    _navigationEvent.trySend(NavigationEvent.NavigateToNotificationsConsentOnNext)

                else ->
                    _navigationEvent.trySend(NavigationEvent.NavigateToHome)
            }
        }
    }

    private suspend fun isTermsAcceptanceRequired() = termsRepo.getTermsAcceptanceState() !is TermsAcceptanceState.Accepted

    private fun isAnalyticsConsentRequired() = analyticsClient.isAnalyticsConsentRequired()

    private suspend fun isTopicSelectionRequired() = flagRepo.isTopicsEnabled() &&
        !appRepo.isTopicSelectionCompleted() &&
        topicsFeature.hasTopics()

    private suspend fun isNotificationsOnboardingRequired() = flagRepo.isNotificationsEnabled() &&
        !notificationsRepo.isNotificationsOnboardingCompleted()

    private suspend fun isNotificationsConsentRequired() = flagRepo.isNotificationsEnabled() &&
        notificationsRepo.isNotificationsOnboardingCompleted() &&
        notificationsRepo.permissionGranted() &&
        !notificationsRepo.consentGiven()

    fun onResume(
        currentRoute: String?
    ) {
        viewModelScope.launch {
            if (!authRepo.isUserSessionActive()) {
                _navigationEvent.trySend(NavigationEvent.NavigateToLogin)
            }

            if (flagRepo.isNotificationsEnabled()) {
                handleNotificationsOnResume(currentRoute)
            }
        }
    }

    fun onNotificationsOnboardingCompleted() {
        viewModelScope.launch {
            notificationsRepo.notificationsOnboardingCompleted()
            onNext()
        }
    }

    fun isDvlaLinkEnabled() = flagRepo.isDvlaLinkEnabled()
    fun isTravelAlertsEnabled() = flagRepo.isTravelAlertsEnabled()

    fun onSignOut() {
        notificationsRepo.logout()
        // Don't keep the signed-out user's messages in memory. Not cleared in onLogin()'s
        // different-user block: that runs after LoginViewModel has fetched the new user's messages.
        messagesFeature.clear()
    }

    private suspend fun handleNotificationsOnResume(
        currentRoute: String?
    ) {
        if (!notificationsRepo.permissionGranted()) {
            if (flagRepo.isFlexEnabled()) {
                // TODO: awaiting failure requirements for sendRemoveConsent()
                // Todo - will be re-added for phase 2 or 3 of Hello UDP
//                notificationsRepo.sendRemoveConsent()
            }
            notificationsRepo.removeConsent()
            if (currentRoute == NOTIFICATIONS_CONSENT_ON_NEXT_ROUTE) {
                onNext()
            }
        } else if (
            authRepo.isUserSessionActive() &&
            notificationsRepo.isNotificationsOnboardingCompleted() &&
            !notificationsRepo.consentGiven()
        ) {
            _navigationEvent.trySend(NavigationEvent.NavigateToNotificationsConsent)
        }
    }
}
