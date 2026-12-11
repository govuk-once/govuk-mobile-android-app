package uk.gov.govuk.chat.navigation

import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import uk.gov.govuk.chat.ui.ChatRoute

const val CHAT_GRAPH_ROUTE = "chat_graph_route"
const val CHAT_ROUTE = "chat_route"

val chatDeepLinks = mapOf("/chat" to listOf(CHAT_ROUTE))

fun NavGraphBuilder.chatGraph(
    launchBrowser: (url: String) -> Unit,
    onAuthError: () -> Unit,
    onChatOpened: () -> Unit,
    modifier: Modifier = Modifier
) {
    navigation(
        route = CHAT_GRAPH_ROUTE,
        startDestination = CHAT_ROUTE
    ) {
        composable(CHAT_ROUTE) {
            ChatRoute(
                launchBrowser = launchBrowser,
                onAuthError = onAuthError,
                onChatOpened = onChatOpened,
                modifier = modifier
            )
        }
    }
}
