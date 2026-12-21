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
import uk.gov.govuk.dwp.ui.PersonalDetailsRoute

const val DWP_GRAPH_ROUTE = "dwp_graph_route"
internal const val DWP_LINK_ROUTE = "dwp_link_route"
internal const val CURRENT_PAYMENTS_ROUTE = "current_payments_route"
const val PERSONAL_DETAILS_ROUTE = "personal_details_route"
private const val HISTORICAL_PAYMENTS_BASE_ROUTE = "historical_payments_route"
private const val ARG_BENEFIT_CODE = "benefitCode"
const val HISTORICAL_PAYMENTS_ROUTE = "$HISTORICAL_PAYMENTS_BASE_ROUTE/{$ARG_BENEFIT_CODE}"

fun NavGraphBuilder.dwpGraph(
    launchBrowser: (url: String) -> Unit,
    onClose: () -> Unit,
    onLinkComplete: () -> Unit,
    onPaymentHistoryClick: (String) -> Unit,
    onPersonalDetailsClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    navigation(route = DWP_GRAPH_ROUTE, startDestination = DWP_LINK_ROUTE) {
        composable(DWP_LINK_ROUTE) {
            DwpLinkingRoute(onClose = onClose, onLinkComplete = onLinkComplete, modifier = modifier)
        }
        composable(CURRENT_PAYMENTS_ROUTE) {
            CurrentPaymentsRoute(
                onPaymentHistoryClick = onPaymentHistoryClick,
                onPersonalDetailsClick = onPersonalDetailsClick,
                launchBrowser = launchBrowser,
                modifier = modifier
            )
        }
        composable(PERSONAL_DETAILS_ROUTE) {
            PersonalDetailsRoute(onBack = onBack, modifier = modifier)
        }
        composable(
            route = HISTORICAL_PAYMENTS_ROUTE,
            arguments = listOf(navArgument(ARG_BENEFIT_CODE) { type = NavType.StringType })
        ) { backStackEntry ->
            HistoricalPaymentsRoute(
                benefitCode = backStackEntry.arguments?.getString(ARG_BENEFIT_CODE).orEmpty(),
                launchBrowser = launchBrowser,
                onBack = onBack,
                modifier = modifier
            )
        }
    }
}

fun NavController.navigateToDwpLinkIntro() {
    navigate(DWP_GRAPH_ROUTE) { launchSingleTop = true }
}

fun NavController.navigateToCurrentPayments() {
    navigate(CURRENT_PAYMENTS_ROUTE) { launchSingleTop = true }
}

fun NavController.navigateToHistoricalPayments(
    benefitCode: String
) {
    navigate("$HISTORICAL_PAYMENTS_BASE_ROUTE/${Uri.encode(benefitCode)}") { launchSingleTop = true }
}

fun NavController.navigateToPersonalDetails() {
    navigate(PERSONAL_DETAILS_ROUTE) { launchSingleTop = true }
}
