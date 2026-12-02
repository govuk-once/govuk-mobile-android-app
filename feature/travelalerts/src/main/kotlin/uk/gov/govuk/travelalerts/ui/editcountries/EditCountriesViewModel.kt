package uk.gov.govuk.travelalerts.ui.editcountries

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uk.gov.govuk.analytics.AnalyticsClient
import uk.gov.govuk.data.model.Result
import uk.gov.govuk.notifications.data.NotificationsRepo
import uk.gov.govuk.travelalerts.data.TravelAlertsRepo
import uk.gov.govuk.travelalerts.data.model.Country
import uk.gov.govuk.travelalerts.data.model.Group
import uk.gov.govuk.travelalerts.data.model.Subgroup
import uk.gov.govuk.travelalerts.navigation.SHOW_ERROR_ARG

@Suppress("TooManyFunctions")
@HiltViewModel
class EditCountriesViewModel @Inject constructor(
    private val travelAlertsRepo: TravelAlertsRepo,
    private val notificationsRepo: NotificationsRepo,
    private val analyticsClient: AnalyticsClient,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    companion object {
        private const val SCREEN_CLASS = "EditCountriesScreen"
        private const val SCREEN_NAME = "Edit countries"
        private const val TITLE = "Edit countries"
        private const val SECTION = "Travel Abroad Notifications"
        private const val UNFOLLOW_ACTION = "Remove"
        private const val NOTIFICATIONS_ON_ACTION = "On"
        private const val NOTIFICATIONS_OFF_ACTION = "Off"
    }

    sealed class State {
        data object Loading : State()
        data class Loaded(
            val countries: List<Country>,
            val groups: List<Group>,
            val selectedSlug: String? = null,
            val devicePermissionGranted: Boolean = false,
            val isTogglingNotifications: Boolean = false,
            val isUnfollowing: Boolean = false,
            val toggleError: Boolean = false,
            val unfollowError: Boolean = false,
            val followError: Boolean = false
        ) : State()
        data object Error : State()
        data object DeviceOffline : State()
    }

    sealed class NavigationEvent {
        data class ToNotificationsOptIn(
            val slug: String
        ) : NavigationEvent()
        data object PopBack : NavigationEvent()
    }

    private val _uiState: MutableStateFlow<State> = MutableStateFlow(State.Loading)
    val uiState = _uiState.asStateFlow()

    private val _navigationEvent = MutableSharedFlow<NavigationEvent>()
    val navigationEvent: SharedFlow<NavigationEvent> = _navigationEvent

    private var allCountries: List<Country> = emptyList()

    private var selectedSlug: String?
        get() = savedStateHandle["selectedSlug"]
        set(value) = savedStateHandle.set("selectedSlug", value)

    fun onPageView() {
        analyticsClient.screenView(
            screenClass = SCREEN_CLASS,
            screenName = SCREEN_NAME,
            title = TITLE
        )
        fetchFollowedCountries()
    }

    fun onResume() {
        viewModelScope.launch {
            val devicePermissionGranted = notificationsRepo.permissionGranted()
            updateLoaded { copy(devicePermissionGranted = devicePermissionGranted) }
        }
    }

    fun onRetry() {
        fetchFollowedCountries()
    }

    private fun updateLoaded(
        block: State.Loaded.() -> State.Loaded
    ) {
        (_uiState.value as? State.Loaded)?.let { _uiState.value = it.block() }
    }

    fun onFollowAnotherCountryClick(
        text: String
    ) {
        analyticsClient.buttonClick(text = text, external = false, section = SECTION)
    }

    fun toggleNotifications(
        slug: String,
        enabled: Boolean
    ) {
        // Tracks the tap itself, before any hand-off to the notifications permission screen
        followedCountryName(slug)?.let {
            analyticsClient.toggleFunction(
                text = it,
                section = SECTION,
                action = if (enabled) NOTIFICATIONS_ON_ACTION else NOTIFICATIONS_OFF_ACTION
            )
        }
        viewModelScope.launch {
            if (enabled && !notificationsRepo.permissionGranted()) {
                selectedSlug = slug
                _navigationEvent.emit(NavigationEvent.ToNotificationsOptIn(slug))
                return@launch
            }
            updateLoaded { copy(isTogglingNotifications = true, toggleError = false) }
            val result = travelAlertsRepo.toggleNotifications(slug, enabled)
            handleToggleResult(slug, enabled, result)
        }
    }

    private fun handleToggleResult(
        slug: String,
        enabled: Boolean,
        result: Result<*>
    ) {
        if (result is Result.Success) {
            val newSubgroup = if (enabled) Subgroup.INSTANT else Subgroup.NONE
            updateLoaded {
                copy(
                    isTogglingNotifications = false,
                    groups = groups.map { group ->
                        if (group.group == slug) group.copy(subgroup = newSubgroup) else group
                    }
                )
            }
        } else {
            updateLoaded {
                copy(
                    isTogglingNotifications = false,
                    toggleError = true
                )
            }
        }
    }

    fun unfollowCountry(
        slug: String
    ) {
        followedCountryName(slug)?.let {
            analyticsClient.toggleFunction(text = it, section = SECTION, action = UNFOLLOW_ACTION)
        }
        viewModelScope.launch {
            updateLoaded { copy(isUnfollowing = true, unfollowError = false) }
            val result = travelAlertsRepo.unfollowCountry(slug)
            if (result is Result.Success) {
                fetchFollowedCountries()
            } else {
                updateLoaded { copy(isUnfollowing = false, unfollowError = true) }
            }
        }
    }

    private fun followedCountryName(
        slug: String
    ): String? = (_uiState.value as? State.Loaded)?.countries?.find { it.slug == slug }?.name

    fun onOptInResult(
        slug: String,
        error: Boolean,
        notificationsEnabled: Boolean = false
    ) {
        if (error) {
            selectedSlug = slug
            updateLoaded { copy(toggleError = true) }
        } else {
            val newSubgroup = if (notificationsEnabled) Subgroup.INSTANT else Subgroup.NONE
            val newGroup = Group(namespace = "travel", group = slug, subgroup = newSubgroup)
            // selectedSlug reopens the bottom sheet — only needed when toggling an already-followed country,
            // not when following a new one (which would incorrectly pop open the sheet on return)
            val wasAlreadyFollowing = (_uiState.value as? State.Loaded)?.groups?.any { it.group == slug } == true
            if (wasAlreadyFollowing) selectedSlug = slug
            updateLoaded {
                val newGroups = groups.filterNot { it.group == slug } + newGroup
                val countriesBySlug = allCountries.associateBy(Country::slug)
                val newFollowed = newGroups.mapNotNull { g -> countriesBySlug[g.group] }.sortedBy { it.name }
                copy(
                    selectedSlug = if (wasAlreadyFollowing) slug else null,
                    countries = newFollowed,
                    groups = newGroups
                )
            }
            fetchFollowedCountries()
        }
    }

    fun notificationsEnabled(
        slug: String
    ): Boolean {
        val loaded = _uiState.value as? State.Loaded ?: return false
        val subgroup = loaded.groups.find { it.group == slug }?.subgroup
        return subgroup == Subgroup.INSTANT && loaded.devicePermissionGranted
    }

    fun clearSelectedSlug() {
        selectedSlug = null
        updateLoaded { copy(selectedSlug = null) }
    }

    fun clearToggleError() = updateLoaded { copy(toggleError = false) }

    fun clearUnfollowError() = updateLoaded { copy(unfollowError = false) }

    fun clearFollowError() = updateLoaded { copy(followError = false) }

    private fun fetchFollowedCountries() {
        viewModelScope.launch {
            val isAlreadyLoaded = _uiState.value is State.Loaded
            if (!isAlreadyLoaded) {
                _uiState.value = State.Loading
            }
            val groupsDeferred = async { travelAlertsRepo.getGroups() }
            val countriesDeferred = async { travelAlertsRepo.getCountries() }
            val groupsResult = groupsDeferred.await()
            val countriesResult = countriesDeferred.await()
            if (groupsResult is Result.Success && countriesResult is Result.Success) {
                allCountries = countriesResult.value
                val countriesBySlug = countriesResult.value.associateBy(Country::slug)
                val followed = groupsResult.value
                    .mapNotNull { group -> countriesBySlug[group.group] }
                    .sortedBy { it.name }
                if (isAlreadyLoaded && followed.isEmpty()) {
                    _navigationEvent.emit(NavigationEvent.PopBack)
                    return@launch
                }
                val followError = savedStateHandle.get<Boolean>(SHOW_ERROR_ARG) == true
                if (followError) savedStateHandle[SHOW_ERROR_ARG] = false
                val devicePermissionGranted =
                    ((_uiState.value as? State.Loaded)?.devicePermissionGranted) ?: notificationsRepo.permissionGranted()
                _uiState.value =
                    State.Loaded(
                        followed,
                        groupsResult.value,
                        selectedSlug = selectedSlug,
                        devicePermissionGranted = devicePermissionGranted,
                        followError = followError
                    )
            } else if (groupsResult is Result.DeviceOffline || countriesResult is Result.DeviceOffline) {
                _uiState.value = State.DeviceOffline
            } else {
                _uiState.value = State.Error
            }
        }
    }
}
