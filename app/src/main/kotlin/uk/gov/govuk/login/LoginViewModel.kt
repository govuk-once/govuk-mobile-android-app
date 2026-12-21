package uk.gov.govuk.login

import android.content.Intent
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Date
import javax.inject.Inject
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uk.gov.govuk.R
import uk.gov.govuk.analytics.AnalyticsClient
import uk.gov.govuk.config.data.ConfigRepo
import uk.gov.govuk.config.data.flags.FlagRepo
import uk.gov.govuk.data.AppRepo
import uk.gov.govuk.data.auth.AuthRepo
import uk.gov.govuk.data.auth.ErrorEvent
import uk.gov.govuk.data.model.Result
import uk.gov.govuk.data.model.Result.Success
import uk.gov.govuk.data.user.UserRepo
import uk.gov.govuk.login.data.LoginRepo
import uk.gov.govuk.messages.MessagesFeature
import uk.gov.govuk.notifications.data.NotificationsRepo
import uk.gov.govuk.terms.data.TermsRepo

internal sealed class LoginEvent {
    internal data object BiometricLogin : LoginEvent()
    internal data class WebLogin(
        val isBiometricsEnabled: Boolean
    ) : LoginEvent()
}

@Suppress("LongParameterList")
@HiltViewModel
internal class LoginViewModel @Inject constructor(
    private val appRepo: AppRepo,
    private val authRepo: AuthRepo,
    private val loginRepo: LoginRepo,
    private val configRepo: ConfigRepo,
    private val notificationsRepo: NotificationsRepo,
    private val userRepo: UserRepo,
    private val flagRepo: FlagRepo,
    private val termsRepo: TermsRepo,
    private val messagesFeature: MessagesFeature,
    private val analyticsClient: AnalyticsClient
) : ViewModel() {

    companion object {
        const val DEFAULT_TERMS_URL = "https://www.gov.uk/guidance/govuk-app-terms-and-conditions"
    }

    internal val termsAndConditionsUrl: String
        get() = configRepo.termsAndConditions?.url?.takeIf { it.isNotEmpty() } ?: DEFAULT_TERMS_URL

    private val _isLoading: MutableStateFlow<Boolean?> = MutableStateFlow(null)
    val isLoading = _isLoading.asStateFlow()

    private val _loginCompleted = MutableSharedFlow<LoginEvent>()
    val loginCompleted: SharedFlow<LoginEvent> = _loginCompleted

    private val _errorEvent = MutableSharedFlow<ErrorEvent>()
    val errorEvent: SharedFlow<ErrorEvent> = _errorEvent

    val authIntent: Intent by lazy {
        authRepo.authIntent
    }

    fun init(
        activity: FragmentActivity
    ) {
        if (!authRepo.isUserSignedIn()) {
            return
        }

        viewModelScope.launch {
            if (shouldRefreshTokens()) {
                authRepo.refreshTokens(
                    activity = activity,
                    title = activity.getString(R.string.login_biometric_prompt_title)
                ).collect { status ->
                    when (status) {
                        AuthRepo.RefreshStatus.Loading -> {
                            _isLoading.value = true
                        }

                        AuthRepo.RefreshStatus.Success -> {
                            attemptUserInitialisation()
                            _loginCompleted.emit(LoginEvent.BiometricLogin)
                        }

                        is AuthRepo.RefreshStatus.Error -> {
                            status.exception?.let {
                                analyticsClient.logException(it)
                            }
                            _isLoading.value = false
                        }
                    }
                }
            } else {
                authRepo.endUserSession()
                authRepo.clear()
            }
        }
    }

    fun onAuthResponse(
        data: Intent?
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = authRepo.handleAuthResponse(data)
            if (result) {
                saveRefreshTokenIssuedAtDate()
                attemptUserInitialisation()
                termsRepo.termsAccepted()
                _loginCompleted.emit(
                    LoginEvent.WebLogin(
                        isBiometricsEnabled = authRepo.isAuthenticationEnabled() &&
                            !appRepo.hasSkippedBiometrics()
                    )
                )
            } else {
                _errorEvent.emit(ErrorEvent.UnableToSignInError)
            }
        }
    }

    // Runs while the loading screen is showing, so Home has the unread count when it first draws
    // and the unread banner never pops in. The two calls run side by side and neither's failure
    // stops the other.
    private suspend fun attemptUserInitialisation() {
        coroutineScope {
            launch { initUser() }
            launch { fetchMessages() }
        }
    }

    private suspend fun fetchMessages() {
        if (flagRepo.isMessagesEnabled()) {
            // refresh() clears the cache first, so a failed fetch can't leave the previous
            // user's messages behind for Home to show
            messagesFeature.refresh()
        }
    }

    private suspend fun initUser() {
        if (flagRepo.isFlexEnabled()) {
            when (val result = userRepo.initUser()) {
                is Result.AuthError<*> -> logUserInitFailure("Auth error")
                is Result.DeviceOffline<*> -> { /* Ignore */ }
                is Result.Error<*> -> logUserInitFailure("Unknown")
                is Result.InvalidSignature<*> -> { /* Ignore */ }
                is Result.ServiceNotResponding<*> -> logUserInitFailure("Http error - ${result.code}")
                is Success<*> -> {
                    notificationsRepo.login()
                }
            }
        }
    }

    private fun logUserInitFailure(
        message: String
    ) {
        analyticsClient.logException(RuntimeException("Hello UDP error - $message"))
    }

    private suspend fun shouldRefreshTokens(): Boolean {
        val tokenExpirySeconds = getTokenExpirySeconds()
        return tokenExpirySeconds == null || tokenExpirySeconds > Date().toInstant().epochSecond
    }

    private suspend fun getTokenExpirySeconds(): Long? {
        val issuedAtDate = loginRepo.getRefreshTokenIssuedAtDate()
        val expirySeconds = configRepo.refreshTokenExpirySeconds
        return if (issuedAtDate != null && expirySeconds != null) {
            issuedAtDate + expirySeconds
        } else {
            loginRepo.getRefreshTokenExpiryDate()
        }
    }

    private suspend fun saveRefreshTokenIssuedAtDate() {
        authRepo.getIdTokenIssuedAtDate()?.let { idTokenIssuedAtDate ->
            loginRepo.setRefreshTokenIssuedAtDate(idTokenIssuedAtDate)
        }
    }
}
