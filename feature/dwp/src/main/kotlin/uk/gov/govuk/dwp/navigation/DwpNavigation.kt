package uk.gov.govuk.dwp.navigation

import android.net.Uri
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.navigation
import uk.gov.govuk.dwp.ui.CurrentPaymentsRoute
import uk.gov.govuk.dwp.ui.DwpLinkingRoute
import uk.gov.govuk.dwp.ui.HistoricalPaymentsRoute

const val DWP_GRAPH_ROUTE = "dwp_graph_route"
internal const val DWP_LINK_ROUTE = "dwp_link_route"
internal const val CURRENT_PAYMENTS_ROUTE = "current_payments_route"
const val HISTORICAL_PAYMENTS_ROUTE = "historical_payments_route/{benefitCode}/{benefitName}?frequency={frequency}"

fun NavGraphBuilder.dwpGraph(
    navController: NavController,
    launchBrowser: (url: String) -> Unit,
    onClose: () -> Unit,
    onLinkComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    navigation(route = DWP_GRAPH_ROUTE, startDestination = DWP_LINK_ROUTE) {
        composable(DWP_LINK_ROUTE) {
            DwpLinkingRoute(onClose = onClose, onLinkComplete = onLinkComplete, modifier = modifier)
        }
        composable(CURRENT_PAYMENTS_ROUTE) {
            CurrentPaymentsRoute(
                onClick = navController::navigateToHistoricalPayments,
                launchBrowser = launchBrowser,
                modifier = modifier
            )
        }
        composable(
            route = HISTORICAL_PAYMENTS_ROUTE,
            arguments = listOf(
                navArgument("benefitCode") { type = NavType.StringType },
                navArgument("benefitName") { type = NavType.StringType },
                navArgument("frequency") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val arguments = backStackEntry.arguments

            HistoricalPaymentsRoute(
                benefitCode = arguments?.getString("benefitCode").orEmpty(),
                benefitName = arguments?.getString("benefitName").orEmpty(),
                frequency = arguments?.getString("frequency").orEmpty(),
                launchBrowser = launchBrowser,
                onBack = { navController.popBackStack() },
                modifier = modifier
            )
        }
    }
}

fun NavController.navigateToDwpLinkIntro() {
    navigate(DWP_GRAPH_ROUTE) { launchSingleTop = true }
}

fun NavController.navigateToHistoricalPayments(
    benefitCode: String,
    benefitName: String,
    frequency: String
) {
    val route = "historical_payments_route/${Uri.encode(benefitCode)}/${Uri.encode(benefitName)}"
    val frequencyQuery = if (frequency.isBlank()) "" else "?frequency=${Uri.encode(frequency)}"
    navigate(route + frequencyQuery) { launchSingleTop = true }
}
