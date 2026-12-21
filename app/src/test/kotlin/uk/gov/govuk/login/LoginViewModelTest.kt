package uk.gov.govuk.login

import androidx.fragment.app.FragmentActivity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.Date
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import uk.gov.govuk.analytics.AnalyticsClient
import uk.gov.govuk.config.data.ConfigRepo
import uk.gov.govuk.config.data.flags.FlagRepo
import uk.gov.govuk.data.AppRepo
import uk.gov.govuk.data.auth.AuthRepo
import uk.gov.govuk.data.auth.AuthRepo.RefreshStatus.Error
import uk.gov.govuk.data.auth.AuthRepo.RefreshStatus.Loading
import uk.gov.govuk.data.auth.AuthRepo.RefreshStatus.Success
import uk.gov.govuk.data.auth.ErrorEvent
import uk.gov.govuk.data.model.Result
import uk.gov.govuk.data.user.UserRepo
import uk.gov.govuk.data.user.model.User
import uk.gov.govuk.login.data.LoginRepo
import uk.gov.govuk.messages.MessagesFeature
import uk.gov.govuk.notifications.data.NotificationsRepo
import uk.gov.govuk.terms.data.TermsRepo

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private val appRepo = mockk<AppRepo>(relaxed = true)
    private val authRepo = mockk<AuthRepo>(relaxed = true)
    private val loginRepo = mockk<LoginRepo>(relaxed = true)
    private val configRepo = mockk<ConfigRepo>(relaxed = true)
    private val notificationsRepo = mockk<NotificationsRepo>(relaxed = true)
    private val userRepo = mockk<UserRepo>(relaxed = true)
    private val user = mockk<User>(relaxed = true)
    private val flagRepo = mockk<FlagRepo>(relaxed = true)
    private val termsRepo = mockk<TermsRepo>(relaxed = true)
    private val messagesFeature = mockk<MessagesFeature>(relaxed = true)
    private val analyticsClient = mockk<AnalyticsClient>(relaxed = true)
    private val activity = mockk<FragmentActivity>(relaxed = true)
    private val dispatcher = UnconfinedTestDispatcher()

    private lateinit var viewModel: LoginViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        viewModel = LoginViewModel(
            appRepo,
            authRepo,
            loginRepo,
            configRepo,
            notificationsRepo,
            userRepo,
            flagRepo,
            termsRepo,
            messagesFeature,
            analyticsClient
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `Given the user is not signed in, when init, then do nothing`() {
        every { authRepo.isUserSignedIn() } returns false

        viewModel.init(activity)

        coVerify(exactly = 0) {
            authRepo.refreshTokens(any(), any())
        }
    }

    @Test
    fun `Given the terms url is in the remote config, when init, use the remote config`() {
        coEvery { configRepo.termsAndConditions?.url ?: "" } returns "https://terms.gov.uk"

        assertEquals(viewModel.termsAndConditionsUrl, "https://terms.gov.uk")
    }

    @Test
    fun `Given the terms url is not in the remote config, when init, use the default`() {
        coEvery { configRepo.termsAndConditions?.url ?: "" } returns ""

        assertEquals(viewModel.termsAndConditionsUrl, LoginViewModel.DEFAULT_TERMS_URL)
    }

    @Test
    fun `Given the termsAndConditions is not in the remote config, when init, use the default`() {
        coEvery { configRepo.termsAndConditions } returns null

        assertEquals(viewModel.termsAndConditionsUrl, LoginViewModel.DEFAULT_TERMS_URL)
    }

    @Test
    fun `Given the user is signed in and the refresh token issued at date and the refresh token expiry date are null, then emit loading and login event`() {
        every { authRepo.isUserSignedIn() } returns true
        coEvery { loginRepo.getRefreshTokenExpiryDate() } returns null
        coEvery { loginRepo.getRefreshTokenIssuedAtDate() } returns null
        coEvery { authRepo.refreshTokens(any(), any()) } returns flowOf(Loading, Success)
        coEvery { userRepo.initUser() } returns Result.Success(user)
        every { flagRepo.isFlexEnabled() } returns true

        runTest {
            val isLoading = mutableListOf<Boolean?>()
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.isLoading.toList(isLoading)
            }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.init(activity)

            coVerify(exactly = 1) { notificationsRepo.login() }
            assertTrue(isLoading.last() == true)
            assertTrue(events.first() is LoginEvent.BiometricLogin)
        }
    }

    @Test
    fun `Given the user is signed in and the refresh token expiry date and the refresh token expiry seconds are null and the refresh token expiry issued at date is not null, then emit loading and login event`() {
        every { authRepo.isUserSignedIn() } returns true
        coEvery { loginRepo.getRefreshTokenExpiryDate() } returns null
        coEvery { loginRepo.getRefreshTokenIssuedAtDate() } returns Date().toInstant().epochSecond
        coEvery { configRepo.refreshTokenExpirySeconds } returns null
        coEvery { authRepo.refreshTokens(any(), any()) } returns flowOf(Loading, Success)
        coEvery { userRepo.initUser() } returns Result.Success(user)
        every { flagRepo.isFlexEnabled() } returns true

        runTest {
            val isLoading = mutableListOf<Boolean?>()
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.isLoading.toList(isLoading)
            }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.init(activity)

            coVerify(exactly = 1) { notificationsRepo.login() }
            assertTrue(isLoading.last() == true)
            assertTrue(events.first() is LoginEvent.BiometricLogin)
        }
    }

    @Test
    fun `Given the user is signed in and the refresh token expiry seconds are in the future, then emit loading and login event`() {
        every { authRepo.isUserSignedIn() } returns true
        coEvery { loginRepo.getRefreshTokenIssuedAtDate() } returns Date().toInstant().epochSecond
        coEvery { configRepo.refreshTokenExpirySeconds } returns Date().toInstant().epochSecond + 10000
        coEvery { authRepo.refreshTokens(any(), any()) } returns flowOf(Loading, Success)
        coEvery { userRepo.initUser() } returns Result.Success(user)
        every { flagRepo.isFlexEnabled() } returns true

        runTest {
            val isLoading = mutableListOf<Boolean?>()
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.isLoading.toList(isLoading)
            }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.init(activity)

            coVerify(exactly = 1) { notificationsRepo.login() }
            assertTrue(isLoading.last() == true)
            assertTrue(events.first() is LoginEvent.BiometricLogin)
        }
    }

    @Test
    fun `Given the user is signed in and the refresh token expiry seconds are not in the future, then end user session and clear auth repo`() {
        every { authRepo.isUserSignedIn() } returns true
        coEvery { loginRepo.getRefreshTokenIssuedAtDate() } returns Date().toInstant().epochSecond
        coEvery { configRepo.refreshTokenExpirySeconds } returns 0

        runTest {
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.init(activity)

            assertTrue(events.isEmpty())

            coVerify(exactly = 0) {
                authRepo.refreshTokens(any(), any())
            }

            coVerify {
                authRepo.endUserSession()
                authRepo.clear()
            }
        }
    }

    @Test
    fun `Given the user is signed in and the refresh token issued at date and refresh expiry seconds are null and the refresh token expiry date is in the future, then emit loading and login event`() {
        every { authRepo.isUserSignedIn() } returns true
        coEvery { loginRepo.getRefreshTokenExpiryDate() } returns Date().toInstant().epochSecond + 10000
        coEvery { loginRepo.getRefreshTokenIssuedAtDate() } returns null
        coEvery { configRepo.refreshTokenExpirySeconds } returns null
        coEvery { authRepo.refreshTokens(any(), any()) } returns flowOf(Loading, Success)
        coEvery { userRepo.initUser() } returns Result.Success(user)
        every { flagRepo.isFlexEnabled() } returns true

        runTest {
            val isLoading = mutableListOf<Boolean?>()
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.isLoading.toList(isLoading)
            }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.init(activity)

            coVerify(exactly = 1) { notificationsRepo.login() }
            assertTrue(isLoading.last() == true)
            assertTrue(events.first() is LoginEvent.BiometricLogin)
        }
    }

    @Test
    fun `Given the user is signed in, flex is not enabled and the refresh token issued at date and refresh expiry seconds are null and the refresh token expiry date is in the future, then emit loading and login event`() {
        every { authRepo.isUserSignedIn() } returns true
        coEvery { loginRepo.getRefreshTokenExpiryDate() } returns Date().toInstant().epochSecond + 10000
        coEvery { loginRepo.getRefreshTokenIssuedAtDate() } returns null
        coEvery { configRepo.refreshTokenExpirySeconds } returns null
        coEvery { authRepo.refreshTokens(any(), any()) } returns flowOf(Loading, Success)
        every { flagRepo.isFlexEnabled() } returns false

        runTest {
            val isLoading = mutableListOf<Boolean?>()
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.isLoading.toList(isLoading)
            }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.init(activity)

            coVerify(exactly = 0) {
                userRepo.initUser()
                notificationsRepo.login()
            }
            assertTrue(isLoading.last() == true)
            assertTrue(events.first() is LoginEvent.BiometricLogin)
        }
    }

    @Test
    fun `Given the user is signed in and null token issue date and expiry seconds, refresh token expiry date is in the future and init user is unsuccessful, then log error and emit login completed`() {
        every { authRepo.isUserSignedIn() } returns true
        coEvery { loginRepo.getRefreshTokenExpiryDate() } returns Date().toInstant().epochSecond + 10000
        coEvery { loginRepo.getRefreshTokenIssuedAtDate() } returns null
        coEvery { configRepo.refreshTokenExpirySeconds } returns null
        coEvery { authRepo.refreshTokens(any(), any()) } returns flowOf(Loading, Success)
        coEvery { userRepo.initUser() } returns Result.Error()
        every { flagRepo.isFlexEnabled() } returns true

        runTest {
            val isLoading = mutableListOf<Boolean?>()
            val loginEvents = mutableListOf<LoginEvent>()
            val errorEvents = mutableListOf<ErrorEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.isLoading.toList(isLoading)
            }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(loginEvents)
            }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.errorEvent.toList(errorEvents)
            }
            viewModel.init(activity)

            coVerify(exactly = 0) {
                notificationsRepo.login()
            }
            assertTrue(isLoading.last() == true)
            assertTrue(errorEvents.isEmpty())
            assertTrue(loginEvents.first() is LoginEvent.BiometricLogin)
            verify { analyticsClient.logException(any()) }
        }
    }

    @Test
    fun `Given the user is signed in and the refresh token issued at date and refresh expiry seconds are null and the refresh token expiry date is not in the future, then end user session and clear auth repo`() {
        every { authRepo.isUserSignedIn() } returns true
        coEvery { loginRepo.getRefreshTokenExpiryDate() } returns 0
        coEvery { loginRepo.getRefreshTokenIssuedAtDate() } returns null
        coEvery { configRepo.refreshTokenExpirySeconds } returns null

        runTest {
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.init(activity)

            assertTrue(events.isEmpty())

            coVerify(exactly = 0) {
                authRepo.refreshTokens(any(), any())
            }

            coVerify {
                authRepo.endUserSession()
                authRepo.clear()
            }
        }
    }

    @Test
    fun `Given the user is signed in and the biometric login is successful, then terms are not accepted`() {
        every { authRepo.isUserSignedIn() } returns true
        coEvery { loginRepo.getRefreshTokenExpiryDate() } returns null
        coEvery { loginRepo.getRefreshTokenIssuedAtDate() } returns null
        coEvery { authRepo.refreshTokens(any(), any()) } returns flowOf(Loading, Success)
        coEvery { userRepo.initUser() } returns Result.Success(user)
        every { flagRepo.isFlexEnabled() } returns true

        runTest {
            viewModel.init(activity)

            coVerify(exactly = 0) {
                termsRepo.termsAccepted(any())
            }
        }
    }

    @Test
    fun `Given the user is signed in, when init is unsuccessful, then emit loading`() {
        val exception = Exception("exception")
        every { authRepo.isUserSignedIn() } returns true
        coEvery { configRepo.refreshTokenExpirySeconds } returns 10000L
        coEvery { loginRepo.getRefreshTokenIssuedAtDate() } returns Date().toInstant().epochSecond
        coEvery { authRepo.refreshTokens(any(), any()) } returns flowOf(Loading, Error(exception))

        runTest {
            val isLoading = mutableListOf<Boolean?>()
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.isLoading.toList(isLoading)
            }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.init(activity)

            assertTrue(isLoading.last() == false)
            assertTrue(events.isEmpty())

            verify { analyticsClient.logException(exception) }
        }
    }

    @Test
    fun `Given an auth response, when success, user api returns a push id and id token issued at date is not stored, then emit loading and login event`() {
        coEvery { authRepo.handleAuthResponse(any()) } returns true
        every { authRepo.getIdTokenIssuedAtDate() } returns null
        coEvery { userRepo.initUser() } returns Result.Success(user)
        every { flagRepo.isFlexEnabled() } returns true

        runTest {
            val isLoading = mutableListOf<Boolean?>()
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.isLoading.toList(isLoading)
            }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.onAuthResponse(null)

            assertTrue(isLoading.last() == true)
            assertTrue(events.first() is LoginEvent.WebLogin)

            coVerify(exactly = 1) { notificationsRepo.login() }
            coVerify(exactly = 0) {
                loginRepo.setRefreshTokenIssuedAtDate(any())
            }
            coVerify {
                termsRepo.termsAccepted(any())
            }
        }
    }

    @Test
    fun `Given an auth response, when success, user api returns a push id and id token issued at date is stored, then emit loading, login event and set token expiry`() {
        coEvery { authRepo.handleAuthResponse(any()) } returns true
        every { authRepo.getIdTokenIssuedAtDate() } returns 12345L
        every { configRepo.refreshTokenExpirySeconds } returns 601200L
        coEvery { userRepo.initUser() } returns Result.Success(user)
        every { flagRepo.isFlexEnabled() } returns true

        runTest {
            val isLoading = mutableListOf<Boolean?>()
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.isLoading.toList(isLoading)
            }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.onAuthResponse(null)

            assertTrue(isLoading.last() == true)
            assertTrue(events.first() is LoginEvent.WebLogin)

            coVerify(exactly = 1) { notificationsRepo.login() }
            coVerify(exactly = 1) {
                authRepo.getIdTokenIssuedAtDate()
                loginRepo.setRefreshTokenIssuedAtDate(12345L)
            }
            coVerify {
                termsRepo.termsAccepted(any())
            }
        }
    }

    @Test
    fun `Given an auth response, when success, flex is not enabled, user api returns a push id and id token issued at date is stored, then emit loading, login event and set token expiry`() {
        coEvery { authRepo.handleAuthResponse(any()) } returns true
        every { authRepo.getIdTokenIssuedAtDate() } returns 12345L
        every { configRepo.refreshTokenExpirySeconds } returns 601200L
        every { flagRepo.isFlexEnabled() } returns false

        runTest {
            val isLoading = mutableListOf<Boolean?>()
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.isLoading.toList(isLoading)
            }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.onAuthResponse(null)

            assertTrue(isLoading.last() == true)
            assertTrue(events.first() is LoginEvent.WebLogin)

            coVerify(exactly = 0) {
                userRepo.initUser()
                notificationsRepo.login()
            }
            coVerify(exactly = 1) {
                authRepo.getIdTokenIssuedAtDate()
                loginRepo.setRefreshTokenIssuedAtDate(12345L)
            }
            coVerify {
                termsRepo.termsAccepted(any())
            }
        }
    }

    @Test
    fun `Given an auth response, when success, and user api returns error, then log user error and emit login completed`() {
        coEvery { authRepo.handleAuthResponse(any()) } returns true
        every { authRepo.getIdTokenIssuedAtDate() } returns 12345L
        every { configRepo.refreshTokenExpirySeconds } returns 601200L
        coEvery { userRepo.initUser() } returns Result.Error()
        every { flagRepo.isFlexEnabled() } returns true

        runTest {
            val isLoading = mutableListOf<Boolean?>()
            val loginEvents = mutableListOf<LoginEvent>()
            val errorEvents = mutableListOf<ErrorEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.isLoading.toList(isLoading)
            }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(loginEvents)
            }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.errorEvent.toList(errorEvents)
            }
            viewModel.onAuthResponse(null)

            coVerify(exactly = 0) {
                notificationsRepo.login()
            }

            assertTrue(isLoading.last() == true)
            assertTrue(errorEvents.isEmpty())
            assertTrue(loginEvents.first() is LoginEvent.WebLogin)

            coVerify(exactly = 1) {
                authRepo.getIdTokenIssuedAtDate()
                loginRepo.setRefreshTokenIssuedAtDate(12345L)
            }
            coVerify {
                termsRepo.termsAccepted(any())
            }
            verify {
                analyticsClient.logException(any())
            }
        }
    }

    @Test
    fun `Given a web login, when biometrics are enabled and have not been skipped, then emit login event`() {
        coEvery { authRepo.handleAuthResponse(any()) } returns true
        every { authRepo.getIdTokenIssuedAtDate() } returns 12345L
        every { configRepo.refreshTokenExpirySeconds } returns 601200L
        every { authRepo.isAuthenticationEnabled() } returns true
        coEvery { appRepo.hasSkippedBiometrics() } returns false
        coEvery { userRepo.initUser() } returns Result.Success(user)
        every { flagRepo.isFlexEnabled() } returns true

        runTest {
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.onAuthResponse(null)

            val loginEvent = events.first() as LoginEvent.WebLogin
            assertTrue(loginEvent.isBiometricsEnabled)

            coVerify {
                termsRepo.termsAccepted(any())
            }
        }
    }

    @Test
    fun `Given a web login, when biometrics are enabled and have been skipped, then emit login event`() {
        coEvery { authRepo.handleAuthResponse(any()) } returns true
        every { authRepo.getIdTokenIssuedAtDate() } returns 12345L
        every { configRepo.refreshTokenExpirySeconds } returns 601200L
        every { authRepo.isAuthenticationEnabled() } returns true
        coEvery { appRepo.hasSkippedBiometrics() } returns true
        coEvery { userRepo.initUser() } returns Result.Success(user)
        every { flagRepo.isFlexEnabled() } returns true

        runTest {
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.onAuthResponse(null)

            val loginEvent = events.first() as LoginEvent.WebLogin
            assertFalse(loginEvent.isBiometricsEnabled)

            coVerify {
                termsRepo.termsAccepted(any())
            }
        }
    }

    @Test
    fun `Given a web login, when biometrics are not enabled, then emit login event`() {
        coEvery { authRepo.handleAuthResponse(any()) } returns true
        every { authRepo.getIdTokenIssuedAtDate() } returns 12345L
        every { configRepo.refreshTokenExpirySeconds } returns 601200L
        every { authRepo.isAuthenticationEnabled() } returns false
        coEvery { userRepo.initUser() } returns Result.Success(user)
        every { flagRepo.isFlexEnabled() } returns true

        runTest {
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.onAuthResponse(null)

            val loginEvent = events.first() as LoginEvent.WebLogin
            assertFalse(loginEvent.isBiometricsEnabled)

            coVerify {
                termsRepo.termsAccepted(any())
            }
        }
    }

    @Test
    fun `Given an auth response, when success and terms acceptance suspends, then emit login event`() {
        coEvery { authRepo.handleAuthResponse(any()) } returns true
        every { authRepo.getIdTokenIssuedAtDate() } returns null
        coEvery { termsRepo.termsAccepted(any()) } coAnswers { delay(1) }
        coEvery { userRepo.initUser() } returns Result.Success(user)
        every { flagRepo.isFlexEnabled() } returns true

        runTest {
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.onAuthResponse(null)
            advanceUntilIdle()

            assertTrue(events.first() is LoginEvent.WebLogin)
        }
    }

    @Test
    fun `Given an auth response, when failure, then emit error event`() {
        coEvery { authRepo.handleAuthResponse(any()) } returns false

        runTest {
            val isLoading = mutableListOf<Boolean?>()
            val loginEvents = mutableListOf<LoginEvent>()
            val errorEvents = mutableListOf<ErrorEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.isLoading.toList(isLoading)
            }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(loginEvents)
            }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.errorEvent.toList(errorEvents)
            }
            viewModel.onAuthResponse(null)

            assertTrue(isLoading.last() == true)
            assertTrue(loginEvents.isEmpty())
            assertEquals(ErrorEvent.UnableToSignInError, errorEvents.first())

            coVerify(exactly = 0) {
                termsRepo.termsAccepted(any())
            }
        }
    }

    private fun givenBiometricLogin() {
        every { authRepo.isUserSignedIn() } returns true
        coEvery { loginRepo.getRefreshTokenExpiryDate() } returns null
        coEvery { loginRepo.getRefreshTokenIssuedAtDate() } returns null
        coEvery { authRepo.refreshTokens(any(), any()) } returns flowOf(Loading, Success)
    }

    @Test
    fun `Given messages are enabled, when biometric login is successful, then fetch messages before emitting login event`() {
        givenBiometricLogin()
        every { flagRepo.isMessagesEnabled() } returns true

        runTest {
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.init(activity)

            coVerify(exactly = 1) { messagesFeature.refresh() }
            assertTrue(events.first() is LoginEvent.BiometricLogin)
        }
    }

    @Test
    fun `Given messages are enabled, when web login is successful, then fetch messages before emitting login event`() {
        coEvery { authRepo.handleAuthResponse(any()) } returns true
        every { flagRepo.isMessagesEnabled() } returns true

        runTest {
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.onAuthResponse(null)

            coVerify(exactly = 1) { messagesFeature.refresh() }
            assertTrue(events.first() is LoginEvent.WebLogin)
        }
    }

    @Test
    fun `Given messages are disabled, when login is successful, then do not fetch messages`() {
        coEvery { authRepo.handleAuthResponse(any()) } returns true
        every { flagRepo.isMessagesEnabled() } returns false

        runTest {
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.onAuthResponse(null)

            coVerify(exactly = 0) { messagesFeature.refresh() }
            assertTrue(events.first() is LoginEvent.WebLogin)
        }
    }

    @Test
    fun `Given messages are enabled, when login is successful, then wait for the messages fetch before emitting login event`() {
        coEvery { authRepo.handleAuthResponse(any()) } returns true
        every { flagRepo.isMessagesEnabled() } returns true
        coEvery { messagesFeature.refresh() } coAnswers {
            delay(1000)
            2
        }

        runTest {
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.onAuthResponse(null)

            assertTrue(events.isEmpty())

            advanceUntilIdle()

            assertTrue(events.first() is LoginEvent.WebLogin)
        }
    }

    @Test
    fun `Given flex and messages are enabled, when login is successful, then fetch messages while the user api call is in flight`() {
        coEvery { authRepo.handleAuthResponse(any()) } returns true
        every { flagRepo.isFlexEnabled() } returns true
        every { flagRepo.isMessagesEnabled() } returns true
        coEvery { userRepo.initUser() } coAnswers {
            delay(1000)
            Result.Success(user)
        }

        runTest {
            viewModel.onAuthResponse(null)

            coVerify(exactly = 1) { messagesFeature.refresh() }
            coVerify(exactly = 0) { notificationsRepo.login() }

            advanceUntilIdle()

            coVerify(exactly = 1) { notificationsRepo.login() }
        }
    }

    @Test
    fun `Given flex and messages are enabled, when the messages fetch fails, then emit login event and do not log a user api error`() {
        coEvery { authRepo.handleAuthResponse(any()) } returns true
        every { flagRepo.isFlexEnabled() } returns true
        every { flagRepo.isMessagesEnabled() } returns true
        coEvery { userRepo.initUser() } returns Result.Success(user)
        coEvery { messagesFeature.refresh() } returns null

        runTest {
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.onAuthResponse(null)

            assertTrue(events.first() is LoginEvent.WebLogin)
            coVerify(exactly = 1) { notificationsRepo.login() }
            verify(exactly = 0) { analyticsClient.logException(any()) }
        }
    }

    @Test
    fun `Given flex and messages are enabled, when the user api call fails, then still fetch messages`() {
        coEvery { authRepo.handleAuthResponse(any()) } returns true
        every { flagRepo.isFlexEnabled() } returns true
        every { flagRepo.isMessagesEnabled() } returns true
        coEvery { userRepo.initUser() } returns Result.Error()

        runTest {
            val events = mutableListOf<LoginEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.loginCompleted.toList(events)
            }
            viewModel.onAuthResponse(null)

            coVerify(exactly = 1) { messagesFeature.refresh() }
            assertTrue(events.first() is LoginEvent.WebLogin)
        }
    }
}
