package uk.gov.govuk.chat.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import uk.gov.govuk.chat.ui.ChatRoute
import uk.gov.govuk.chat.ui.OnboardingPageOneRoute
import uk.gov.govuk.chat.ui.OnboardingPageThreeRoute
import uk.gov.govuk.chat.ui.OnboardingPageTwoRoute

const val CHAT_GRAPH_ROUTE = "chat_graph_route"
const val CHAT_ROUTE = "chat_route"
const val CHAT_ONBOARDING_PAGE_1_ROUTE = "chat_onboarding_1_route"
const val CHAT_ONBOARDING_PAGE_2_ROUTE = "chat_onboarding_2_route"
const val CHAT_ONBOARDING_PAGE_3_ROUTE = "chat_onboarding_3_route"

val chatDeepLinks = mapOf("/chat" to listOf(CHAT_ROUTE))

@Suppress("LongMethod")
fun NavGraphBuilder.chatGraph(
    navController: NavHostController,
    launchBrowser: (url: String) -> Unit,
    onAuthError: () -> Unit,
    onCancelOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    navigation(
        route = CHAT_GRAPH_ROUTE,
        startDestination = CHAT_ROUTE
    ) {
        composable(CHAT_ROUTE) {
            ChatRoute(
                onShowOnboarding = {
                    navController.navigateToOnboardingPageOne()
                },
                launchBrowser = launchBrowser,
                onAuthError = onAuthError,
                modifier = modifier
            )
        }
        chatOnboardingGraph(navController, launchBrowser, onCancelOnboarding, modifier)
    }
}

private fun NavGraphBuilder.chatOnboardingGraph(
    navController: NavHostController,
    launchBrowser: (url: String) -> Unit,
    onCancelOnboarding: () -> Unit,
    modifier: Modifier
) {
    composable(CHAT_ONBOARDING_PAGE_1_ROUTE) {
        OnboardingPageOneRoute(
            onClick = {
                navController.navigateToOnboardingPageTwo()
            },
            onCancel = {
                onCancelOnboarding()
            },
            modifier = modifier
                .windowInsetsPadding(WindowInsets.statusBars)
        )
    }
    composable(CHAT_ONBOARDING_PAGE_2_ROUTE) {
        OnboardingPageTwoRoute(
            onClick = {
                navController.navigateToOnboardingPageThree()
            },
            onCancel = {
                onCancelOnboarding()
            },
            onBack = {
                navController.navigateToOnboardingPageOne()
            },
            modifier = modifier
                .windowInsetsPadding(WindowInsets.statusBars)
        )
    }
    composable(CHAT_ONBOARDING_PAGE_3_ROUTE) {
        OnboardingPageThreeRoute(
            onClick = {
                navController.navigateToChat()
            },
            onCancel = {
                onCancelOnboarding()
            },
            onBack = {
                navController.navigateToOnboardingPageTwo()
            },
            launchBrowser = launchBrowser,
            modifier = modifier
                .windowInsetsPadding(WindowInsets.statusBars)
        )
    }
}

fun NavController.navigateToChat() {
    navigate(CHAT_ROUTE) {
        popUpTo(CHAT_ROUTE) { inclusive = true }
    }
}

fun NavController.navigateToOnboardingPageOne() {
    navigate(CHAT_ONBOARDING_PAGE_1_ROUTE)
}

fun NavController.navigateToOnboardingPageTwo() {
    navigate(CHAT_ONBOARDING_PAGE_2_ROUTE)
}

fun NavController.navigateToOnboardingPageThree() {
    navigate(CHAT_ONBOARDING_PAGE_3_ROUTE)
}
