package uk.gov.govuk.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemColors
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navigation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import uk.gov.govuk.AppUiState
import uk.gov.govuk.AppViewModel
import uk.gov.govuk.BuildConfig
import uk.gov.govuk.R
import uk.gov.govuk.analytics.navigation.analyticsGraph
import uk.gov.govuk.chat.navigation.CHAT_GRAPH_ROUTE
import uk.gov.govuk.chat.navigation.chatGraph
import uk.gov.govuk.config.data.local.model.HomeWidget
import uk.gov.govuk.design.ui.component.FullScreenWrapper
import uk.gov.govuk.design.ui.component.InfoAlert
import uk.gov.govuk.design.ui.component.LoadingScreen
import uk.gov.govuk.design.ui.component.StatusBar
import uk.gov.govuk.design.ui.component.error.AppUnavailableScreen
import uk.gov.govuk.design.ui.component.error.DeviceOfflineScreen
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dvla.navigation.DVLA_GRAPH_ROUTE
import uk.gov.govuk.dvla.navigation.LICENCE_CATEGORIES_ROUTE
import uk.gov.govuk.dvla.navigation.LICENCE_CATEGORY_DETAIL_ROUTE
import uk.gov.govuk.dvla.navigation.VEHICLE_DETAILS_ROUTE
import uk.gov.govuk.dvla.navigation.VEHICLE_SEARCH_RESULT_ROUTE
import uk.gov.govuk.dvla.navigation.dvlaGraph
import uk.gov.govuk.dvla.navigation.navigateToDrivingCategories
import uk.gov.govuk.dvla.navigation.navigateToDvlaLink
import uk.gov.govuk.dvla.navigation.navigateToDvlaLinkIntro
import uk.gov.govuk.dvla.navigation.navigateToLicenceCategoryDetail
import uk.gov.govuk.dvla.navigation.navigateToVehicleDetails
import uk.gov.govuk.dvla.navigation.navigateToVehicleDetailsByRegistration
import uk.gov.govuk.dvla.ui.DvlaLinkHeader
import uk.gov.govuk.dvla.ui.VehiclesAndLicenceSummaryWidget
import uk.gov.govuk.dvla.ui.component.CheckVehicleWidget
import uk.gov.govuk.dwp.navigation.DWP_GRAPH_ROUTE
import uk.gov.govuk.dwp.navigation.HISTORICAL_PAYMENTS_ROUTE
import uk.gov.govuk.dwp.navigation.PERSONAL_DETAILS_ROUTE
import uk.gov.govuk.dwp.navigation.dwpGraph
import uk.gov.govuk.dwp.navigation.navigateToCurrentPayments
import uk.gov.govuk.dwp.navigation.navigateToDwpLinkIntro
import uk.gov.govuk.dwp.navigation.navigateToHistoricalPayments
import uk.gov.govuk.dwp.navigation.navigateToPersonalDetails
import uk.gov.govuk.dwp.ui.DwpLinkHeader
import uk.gov.govuk.govkit.browser.Urls
import uk.gov.govuk.govkit.browser.rememberBrowserLauncher
import uk.gov.govuk.home.navigation.HOME_CONTAINER_ROUTE
import uk.gov.govuk.home.navigation.HOME_GRAPH_ROUTE
import uk.gov.govuk.home.navigation.HOME_GRAPH_START_DESTINATION
import uk.gov.govuk.home.navigation.homeGraph
import uk.gov.govuk.login.navigation.BIOMETRIC_SETTINGS_ROUTE
import uk.gov.govuk.login.navigation.LOGIN_GRAPH_ROUTE
import uk.gov.govuk.login.navigation.loginGraph
import uk.gov.govuk.messages.navigation.MESSAGES_GRAPH_ROUTE
import uk.gov.govuk.messages.navigation.MESSAGES_ROUTE
import uk.gov.govuk.messages.navigation.messagesGraph
import uk.gov.govuk.messages.navigation.navigateToMessages
import uk.gov.govuk.navigation.AppNavigation
import uk.gov.govuk.navigation.TopLevelDestination
import uk.gov.govuk.notifications.navigation.notificationsGraph
import uk.gov.govuk.search.navigation.SEARCH_GRAPH_ROUTE
import uk.gov.govuk.search.navigation.searchGraph
import uk.gov.govuk.search.ui.widget.SearchWidget
import uk.gov.govuk.settings.navigation.settingsGraph
import uk.gov.govuk.settings.navigation.signOutGraph
import uk.gov.govuk.settings.navigation.unlinkAccountErrorGraph
import uk.gov.govuk.settings.navigation.yourAccountsGraph
import uk.gov.govuk.terms.navigation.termsGraph
import uk.gov.govuk.topics.navigation.topicSelectionGraph
import uk.gov.govuk.topics.navigation.topicsGraph
import uk.gov.govuk.topics.ui.model.isBenefitsTopic
import uk.gov.govuk.topics.ui.model.isDrivingTopic
import uk.gov.govuk.topics.ui.model.isTravelTopic
import uk.gov.govuk.travelalerts.navigation.COUNTRY_LIST_ROUTE
import uk.gov.govuk.travelalerts.navigation.EDIT_COUNTRIES_ROUTE
import uk.gov.govuk.travelalerts.navigation.NOTIFICATIONS_RATIONALE_ROUTE
import uk.gov.govuk.travelalerts.navigation.travelAlertsGraph
import uk.gov.govuk.travelalerts.ui.widget.TravelAlertsWidget
import uk.gov.govuk.visited.navigation.visitedGraph
import uk.gov.govuk.widgets.ui.contains
import uk.gov.govuk.widgets.ui.homeWidgets
import uk.govuk.app.local.navigation.localGraph

/** Routes that draw status bar, add any routes that draw status bar here */
private val TRANSPARENT_STATUS_BAR_ROUTES = setOf(
    CHAT_GRAPH_ROUTE,
    DVLA_GRAPH_ROUTE,
    DWP_GRAPH_ROUTE,
    COUNTRY_LIST_ROUTE
)

/** Routes that draw system nav bar, add any routes that draw system nav bar here */
private val EDGE_TO_EDGE_BOTTOM_ROUTES = setOf(
    DVLA_GRAPH_ROUTE,
    DWP_GRAPH_ROUTE
)

/** Routes where the bottom nav bar should be hidden */
private val HIDE_BOTTOM_NAV_ROUTES = setOf(
    COUNTRY_LIST_ROUTE,
    NOTIFICATIONS_RATIONALE_ROUTE
)

@Composable
internal fun GovUkApp(
    intentFlow: Flow<Intent>,
    appNavigation: AppNavigation
) {
    val viewModel: AppViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()
    val homeWidgets by viewModel.homeWidgets.collectAsState()
    var isSplashDone by rememberSaveable { mutableStateOf(false) }
    var isRecommendUpdateSkipped by rememberSaveable { mutableStateOf(false) }
    val externalLauncher = rememberBrowserLauncher(shouldShowExternalBrowser = true)
    var showBrowserNotFoundAlert by remember { mutableStateOf(false) }

    fun launchUrl(
        url: String
    ) {
        externalLauncher.launch(url) { showBrowserNotFoundAlert = true }
    }

    if (isSplashDone && uiState != null) {
        uiState?.let {
            when (it) {
                is AppUiState.Loading -> LoadingScreen()

                is AppUiState.AppUnavailable -> AppUnavailableScreen(
                    onGoToGovUkClick = { launchUrl(Urls.GOV_UK_HOME) }
                )

                is AppUiState.DeviceOffline -> FullScreenWrapper {
                    DeviceOfflineScreen(
                        onTryAgain = { viewModel.onTryAgain() }
                    )
                }

                is AppUiState.ForcedUpdate -> ForcedUpdateScreen(
                    onUpdateClick = { launchUrl(Urls.PLAY_STORE) }
                )

                is AppUiState.Default -> {
                    if (it.shouldDisplayRecommendUpdate && !isRecommendUpdateSkipped) {
                        RecommendUpdateScreen(
                            onUpdateClick = { launchUrl(Urls.PLAY_STORE) },
                            recommendUpdateSkipped = { isRecommendUpdateSkipped = true }
                        )
                    } else {
                        BottomNavScaffold(
                            intentFlow = intentFlow,
                            viewModel = viewModel,
                            appNavigation = appNavigation,
                            uiState = it,
                            homeWidgets = homeWidgets
                        )
                    }
                }
            }
        }
    } else {
        Column {
            StatusBar(
                hideBackground = false,
                useDarkIcons = false
            )
            SplashScreen { isSplashDone = true }
        }
    }

    if (showBrowserNotFoundAlert) {
        BrowserNotFoundAlert(onDismiss = { showBrowserNotFoundAlert = false })
    }
}

@Suppress("CyclomaticComplexMethod")
@Composable
private fun BottomNavScaffold(
    intentFlow: Flow<Intent>,
    viewModel: AppViewModel,
    appNavigation: AppNavigation,
    uiState: AppUiState.Default,
    homeWidgets: List<HomeWidget>?
) {
    val navController = rememberNavController()
    val lifecycleOwner = LocalLifecycleOwner.current
    val layoutDirection = LocalLayoutDirection.current
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues()
    val section = stringResource(R.string.homepage)

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentNavParentRoute = navBackStackEntry?.destination?.parent?.route
    val currentRoute = navBackStackEntry?.destination?.route

    // status & system nav bars flags
    val isMessagesDetailRoute = currentNavParentRoute == MESSAGES_GRAPH_ROUTE &&
        currentRoute != MESSAGES_ROUTE // Cleaner than trying to work around the Detail route having a path parameter, but still not ideal
    val isChatRoute = currentNavParentRoute == CHAT_GRAPH_ROUTE
    val isCountryListRoute = currentRoute == COUNTRY_LIST_ROUTE
    val isLicenceCategoriesRoute = currentRoute == LICENCE_CATEGORIES_ROUTE
    val isLicenceCategoryDetailRoute = currentRoute?.startsWith(LICENCE_CATEGORY_DETAIL_ROUTE) == true
    val isVehicleDetailsRoute = currentRoute?.startsWith(VEHICLE_DETAILS_ROUTE) == true
    val isVehicleSearchResultRoute = currentRoute?.startsWith(VEHICLE_SEARCH_RESULT_ROUTE) == true
    val isHistoricalPaymentsRoute = currentRoute == HISTORICAL_PAYMENTS_ROUTE

    val hideStatusBarBackground = currentRoute in TRANSPARENT_STATUS_BAR_ROUTES ||
        currentNavParentRoute in TRANSPARENT_STATUS_BAR_ROUTES ||
        isMessagesDetailRoute
    val hideBottomPadding = currentRoute in EDGE_TO_EDGE_BOTTOM_ROUTES ||
        currentNavParentRoute in EDGE_TO_EDGE_BOTTOM_ROUTES
    val useDarkIcons = (
        isChatRoute ||
            isMessagesDetailRoute ||
            isCountryListRoute ||
            isLicenceCategoriesRoute ||
            isLicenceCategoryDetailRoute ||
            isVehicleDetailsRoute ||
            isVehicleSearchResultRoute ||
            isHistoricalPaymentsRoute
        ) &&
        !isSystemInDarkTheme()

    var showTimeoutWarningDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.timeOutEvent.collect {
                when (it) {
                    AppViewModel.TimeoutEvent.WARNING -> showTimeoutWarningDialog = true

                    AppViewModel.TimeoutEvent.TIMEOUT -> {
                        showTimeoutWarningDialog = false
                        // Deliberately no OneSignal logout here: an inactivity timeout only ends
                        // the session, and the same person signs back in, so they should keep
                        // getting their notifications. iOS behaves the same way.
                        appNavigation.onSignOut(navController)
                    }
                }
            }
        }
    }

    if (showTimeoutWarningDialog) {
        InfoAlert(
            title = R.string.timeout_warning_dialog_title,
            message = R.string.timeout_warning_dialog_message,
            buttonText = R.string.timeout_warning_dialog_button,
            onDismiss = {
                viewModel.onUserInteraction()
                showTimeoutWarningDialog = false
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        bottomBar = {
            BottomNav(
                uiState.isChatEnabled,
                navController,
                onHomeTabReselected = { appNavigation.onHomeTabReselected(navController) }
            ) { tabText ->
                viewModel.onTabClick(tabText)
            }
        },
        modifier = Modifier
            .padding(
                start = navBarPadding.calculateStartPadding(layoutDirection),
                bottom = if (hideBottomPadding) 0.dp else navBarPadding.calculateBottomPadding(),
                end = navBarPadding.calculateEndPadding(layoutDirection)
            )
    ) { paddingValues ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent()
                            viewModel.onUserInteraction()
                        }
                    }
                },
            color = GovUkTheme.colourScheme.surfaces.background
        ) {
            Column {
                StatusBar(
                    hideBackground = hideStatusBarBackground,
                    useDarkIcons = useDarkIcons
                )
                GovUkNavHost(
                    intentFlow = intentFlow,
                    viewModel = viewModel,
                    appNavigation = appNavigation,
                    navController = navController,
                    homeWidgets = homeWidgets,
                    onWidgetClick = { text, url ->
                        viewModel.onWidgetClick(
                            text = text,
                            section = section
                        )

                        if (url != null) {
                            viewModel.onBannerClick(url)
                        }
                    },
                    onSuppressWidgetClick = { id, text ->
                        viewModel.onSuppressWidgetClick(id, text, section)
                    },
                    shouldShowExternalBrowser = uiState.shouldShowExternalBrowser,
                    paddingValues = paddingValues
                )
                HandleOnResumeNavigation(
                    navController = { navController },
                    viewModel = viewModel
                )
            }
        }
    }
}

@Composable
private fun HandleOnResumeNavigation(
    navController: () -> NavHostController,
    viewModel: AppViewModel
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsState()

    LaunchedEffect(lifecycleState) {
        when (lifecycleState) {
            Lifecycle.State.RESUMED -> {
                val controller = navController()
                try {
                    controller.graph
                } catch (_: IllegalStateException) {
                    // Nav graph has not been set
                    return@LaunchedEffect
                }
                viewModel.onResume(controller.currentDestination?.route)
            }

            else -> { /* Do nothing */ }
        }
    }
}

@Suppress("MagicNumber")
@Composable
private fun BottomNav(
    isChatEnabled: Boolean,
    navController: NavHostController,
    onHomeTabReselected: () -> Unit,
    onTabClick: (String) -> Unit
) {
    val topLevelDestinations = remember(isChatEnabled) {
        TopLevelDestination.values(isChatEnabled)
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val currentParentRoute = navBackStackEntry?.destination?.parent?.route

    val selectedIndex = remember(topLevelDestinations, currentRoute, currentParentRoute) {
        topLevelDestinations.indexOfFirst { topLevelDestination ->
            topLevelDestination.route == currentParentRoute ||
                topLevelDestination.associatedRoutes.any {
                    currentRoute?.startsWith(it) == true
                }
        }
    }

    // Display the nav bar if the current destination has a tab index (is a top level destination
    // or associated route) and is not explicitly excluded
    val displayBottomNavBar = selectedIndex != -1 && HIDE_BOTTOM_NAV_ROUTES.none { currentRoute?.startsWith(it) == true }

    if (displayBottomNavBar) {
        Column {
            HorizontalDivider(
                thickness = 1.dp,
                color = GovUkTheme.colourScheme.strokes.fixedContainer
            )
            NavigationBar(
                containerColor = GovUkTheme.colourScheme.surfaces.background,
                windowInsets = WindowInsets(0.dp)
            ) {
                topLevelDestinations.forEachIndexed { index, destination ->
                    val tabText = stringResource(destination.stringResId)
                    val isSelected = index == selectedIndex

                    val interactionSource = remember { MutableInteractionSource() }
                    val isFocused by interactionSource.collectIsFocusedAsState()

                    NavigationBarItem(
                        selected = isSelected,
                        onClick = {
                            onTabClick(tabText)

                            if (isSelected && destination is TopLevelDestination.Home) {
                                onHomeTabReselected()
                            } else {
                                navController.navigate(destination.route) {
                                    // Pop up to the start destination of the graph to
                                    // avoid building up a large stack of destinations
                                    // on the back stack as users select items
                                    popUpTo(TopLevelDestination.Home.route) {
                                        saveState = true
                                    }

                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = {
                            Icon(painterResource(destination.icon), contentDescription = null)
                        },
                        label = {
                            Text(
                                text = tabText,
                                style = GovUkTheme.typography.captionBold,
                                letterSpacing = TextUnit(0.05f, TextUnitType.Sp)
                            )
                        },
                        modifier = Modifier.background(
                            if (isFocused) GovUkTheme.colourScheme.surfaces.focused else Color.Transparent
                        ),
                        interactionSource = interactionSource,
                        colors = resolveNavBarItemColours(isFocused)
                    )
                }
            }
        }
    }
}

@Suppress("CyclomaticComplexMethod", "LongParameterList")
@Composable
private fun resolveNavBarItemColours(
    isFocused: Boolean
): NavigationBarItemColors {
    val focusedContent = GovUkTheme.colourScheme.textAndIcons.focused

    return NavigationBarItemDefaults.colors(
        selectedIconColor = GovUkTheme.colourScheme.textAndIcons.buttonPrimary,
        selectedTextColor = if (isFocused) focusedContent else GovUkTheme.colourScheme.textAndIcons.link,
        indicatorColor = GovUkTheme.colourScheme.surfaces.primary,
        unselectedIconColor = if (isFocused) focusedContent else GovUkTheme.colourScheme.textAndIcons.secondary,
        unselectedTextColor = if (isFocused) focusedContent else GovUkTheme.colourScheme.textAndIcons.secondary
    )
}

@Suppress("LongParameterList", "CyclomaticComplexMethod")
@Composable
private fun GovUkNavHost(
    intentFlow: Flow<Intent>,
    viewModel: AppViewModel,
    appNavigation: AppNavigation,
    navController: NavHostController,
    homeWidgets: List<HomeWidget>?,
    onWidgetClick: (text: String, url: String?) -> Unit,
    onSuppressWidgetClick: (id: String, text: String) -> Unit,
    shouldShowExternalBrowser: Boolean,
    paddingValues: PaddingValues
) {
    val browserLauncher = rememberBrowserLauncher(shouldShowExternalBrowser)
    val externalLauncher = rememberBrowserLauncher(shouldShowExternalBrowser = true)
    val context = LocalContext.current
    var showDeepLinkNotFoundAlert by remember { mutableStateOf(false) }
    var showBrowserNotFoundAlert by remember { mutableStateOf(false) }

    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val sysNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeBottomPadding = maxOf(
        paddingValues.calculateBottomPadding(),
        (imeBottom - sysNavBottom).coerceAtLeast(0.dp)
    )
    val layoutDirection = LocalLayoutDirection.current

    LaunchedEffect(Unit) {
        viewModel.navigationEvent.collect { event ->
            when (event) {
                AppViewModel.NavigationEvent.NavigateToLogin ->
                    appNavigation.navigateToLogin(navController)

                AppViewModel.NavigationEvent.NavigateToNotificationsConsent ->
                    appNavigation.navigateToNotificationsConsent(navController)

                AppViewModel.NavigationEvent.NavigateToTerms ->
                    appNavigation.navigateToTerms(navController)

                AppViewModel.NavigationEvent.NavigateToAnalytics ->
                    appNavigation.navigateToAnalytics(navController)

                AppViewModel.NavigationEvent.NavigateToTopicSelection ->
                    appNavigation.navigateToTopicSelection(navController)

                AppViewModel.NavigationEvent.NavigateToNotificationsOnboarding ->
                    appNavigation.navigateToNotificationsOnboarding(navController)

                AppViewModel.NavigationEvent.NavigateToNotificationsConsentOnNext ->
                    appNavigation.navigateToNotificationsConsentOnNext(navController)

                AppViewModel.NavigationEvent.NavigateToHome ->
                    appNavigation.navigateToHome(navController)
            }
        }
    }

    LaunchedEffect(Unit) {
        appNavigation.setOnLaunchBrowser { url ->
            browserLauncher.launch(url) { showBrowserNotFoundAlert = true }
        }

        appNavigation.setOnDeeplinkNotFound {
            showDeepLinkNotFoundAlert = true
        }

        appNavigation.setOnNotificationRead { id ->
            viewModel.onNotificationRead(id)
        }

        intentFlow.collectLatest { intent ->
            appNavigation.setDeeplink(navController, intent.data)
        }
    }

    NavHost(
        navController = navController,
        startDestination = LOGIN_GRAPH_ROUTE
    ) {
        loginGraph(
            navController = navController,
            onLoginCompleted = {
                viewModel.onLogin()
            },
            launchBrowser = { url ->
                browserLauncher.launch(url) { showBrowserNotFoundAlert = true }
            }
        )
        termsGraph(
            launchBrowser = { url ->
                browserLauncher.launchPartial(
                    context = context,
                    url = url
                ) { showBrowserNotFoundAlert = true }
            },
            onCompleted = {
                viewModel.onNext()
            },
            onSignOut = {
                // Log out of OneSignal, otherwise this device keeps receiving the signed-out
                // user's notifications (and the next user's if their login never succeeds).
                viewModel.onSignOut()
                appNavigation.onSignOut(navController)
            }
        )
        analyticsGraph(
            analyticsConsentCompleted = {
                viewModel.onAnalyticsConsentCompleted()
            },
            launchBrowser = { url ->
                browserLauncher.launchPartial(
                    context = context,
                    url = url
                ) { showBrowserNotFoundAlert = true }
            }
        )
        topicSelectionGraph(
            topicSelectionCompleted = {
                viewModel.topicSelectionCompleted()
            }
        )

        notificationsGraph(
            notificationsOnboardingCompleted = {
                viewModel.onNotificationsOnboardingCompleted()
            },
            notificationsConsentOnNextCompleted = {
                viewModel.onNext()
            },
            notificationsConsentCompleted = {
                navController.popBackStack()
            },
            notificationsPermissionCompleted = {
                navController.popBackStack()
            },
            launchBrowser = { url ->
                browserLauncher.launchPartial(
                    context = context,
                    url = url
                ) { showBrowserNotFoundAlert = true }
            }
        )

        navigation(route = HOME_CONTAINER_ROUTE, startDestination = HOME_GRAPH_ROUTE) {
            homeGraph(
                widgets = homeWidgets(
                    navController = navController,
                    homeWidgets = homeWidgets,
                    onWidgetClick = onWidgetClick,
                    onSuppressClick = onSuppressWidgetClick,
                    launchBrowser = { url ->
                        browserLauncher.launch(url) {
                            showBrowserNotFoundAlert = true
                        }
                    }
                ),
                homeWidgets = homeWidgets,
                modifier = Modifier.padding(paddingValues),
                headerWidget = if (homeWidgets.contains(HomeWidget.Search)) {
                    { modifier ->
                        SearchWidget(
                            onClick = { text ->
                                onWidgetClick(text, null)
                                navController.navigate(SEARCH_GRAPH_ROUTE)
                            },
                            modifier = modifier
                        )
                    }
                } else {
                    null
                },
                transitionOverrideRoutes = listOf(SEARCH_GRAPH_ROUTE)
            )
            topicsGraph(
                navController = navController,
                launchBrowser = { url ->
                    browserLauncher.launch(url) {
                        showBrowserNotFoundAlert = true
                    }
                },
                topicHeader = { topicRef, onShowTopicContent ->
                    when {
                        topicRef.isDrivingTopic() && viewModel.isDvlaLinkEnabled() -> {
                            Column(
                                modifier = Modifier
                                    .padding(horizontal = GovUkTheme.spacing.medium),
                                verticalArrangement = Arrangement.spacedBy(GovUkTheme.spacing.medium)
                            ) {
                                // drop in the self-managed public header from the DVLA module
                                DvlaLinkHeader(
                                    onActionClick = { navController.navigateToDvlaLinkIntro() }
                                )

                                // and vehicles/licence summary widget from DVLA module
                                VehiclesAndLicenceSummaryWidget(
                                    launchBrowser = { url ->
                                        externalLauncher.launch(url) {
                                            showBrowserNotFoundAlert = true
                                        }
                                    },
                                    onVehicleDetailsClick = { vehicleId ->
                                        navController.navigateToVehicleDetails(vehicleId)
                                    },
                                    onDrivingCategoriesClick = { navController.navigateToDrivingCategories() },
                                    vehiclesFooter = {
                                        CheckVehicleWidget(
                                            onVehicleFound = { reg ->
                                                navController.navigateToVehicleDetailsByRegistration(
                                                    reg
                                                )
                                            }
                                        )
                                    }
                                )
                            }
                        }

                        topicRef.isTravelTopic() && viewModel.isTravelAlertsEnabled() -> {
                            Column(
                                modifier = Modifier
                                    .padding(horizontal = GovUkTheme.spacing.medium),
                                verticalArrangement = Arrangement.spacedBy(GovUkTheme.spacing.medium)
                            ) {
                                TravelAlertsWidget(
                                    launchBrowser = { url ->
                                        externalLauncher.launch(url) {
                                            showBrowserNotFoundAlert = true
                                        }
                                    },
                                    onFollowCountry = { navController.navigate(COUNTRY_LIST_ROUTE) },
                                    onEditCountries = { navController.navigate(EDIT_COUNTRIES_ROUTE) }
                                )
                            }
                        }

                        topicRef.isBenefitsTopic() && viewModel.isDwpLinkEnabled() -> {
                            Column(
                                modifier = Modifier
                                    .padding(horizontal = GovUkTheme.spacing.medium),
                                verticalArrangement = Arrangement.spacedBy(GovUkTheme.spacing.medium)
                            ) {
                                DwpLinkHeader(
                                    onActionClick = { navController.navigateToDwpLinkIntro() },
                                    onShowTopicContent = onShowTopicContent,
                                    onPaymentHistoryClick = navController::navigateToHistoricalPayments,
                                    onPersonalDetailsClick = navController::navigateToPersonalDetails,
                                    launchBrowser = { url ->
                                        browserLauncher.launch(url) { showBrowserNotFoundAlert = true }
                                    }
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.padding(paddingValues)
            )
            searchGraph(
                navController,
                launchBrowser = { url -> browserLauncher.launch(url) { showBrowserNotFoundAlert = true } }
            )
            visitedGraph(
                navController = navController,
                launchBrowser = { url -> browserLauncher.launch(url) { showBrowserNotFoundAlert = true } },
                modifier = Modifier.padding(paddingValues)
            )

            val exitLocal: () -> Unit =
                { navController.popBackStack(HOME_GRAPH_START_DESTINATION, false) }

            localGraph(
                navController = navController,
                onLocalAuthoritySelected = exitLocal,
                onCancel = exitLocal,
                modifier = Modifier.padding(paddingValues)
            )

            dwpGraph(
                onPaymentHistoryClick = navController::navigateToHistoricalPayments,
                onPersonalDetailsClick = { navController.navigate(PERSONAL_DETAILS_ROUTE) },
                onBack = { navController.popBackStack() },
                onClose = { navController.popBackStack(DWP_GRAPH_ROUTE, inclusive = true) },
                onLinkComplete = navController::navigateToCurrentPayments,
                launchBrowser = { url ->
                    browserLauncher.launch(url) { showBrowserNotFoundAlert = true }
                }
            )
            dvlaGraph(
                onBack = {
                    navController.popBackStack()
                },
                onContinueToLink = {
                    navController.navigateToDvlaLink()
                },
                launchBrowser = { url ->
                    externalLauncher.launch(url) { showBrowserNotFoundAlert = true }
                },
                onLinkComplete = {
                    navController.popBackStack(DVLA_GRAPH_ROUTE, inclusive = true)
                },
                onUnlinkComplete = {
                    navController.popBackStack(DVLA_GRAPH_ROUTE, inclusive = true)
                },
                onIntroClose = {
                    navController.popBackStack(DVLA_GRAPH_ROUTE, inclusive = true)
                },
                onWebFlowClosed = {
                    navController.popBackStack()
                },
                onVehicleFound = { regNumber ->
                    navController.navigateToVehicleDetailsByRegistration(regNumber)
                },
                onCategoryInfoClick = { code, type ->
                    navController.navigateToLicenceCategoryDetail(code, type)
                }
            )
            travelAlertsGraph(
                navController = navController,
                launchBrowser = { url -> browserLauncher.launch(url) { showBrowserNotFoundAlert = true } },
                appVersion = BuildConfig.VERSION_NAME_USER_FACING,
                modifier = Modifier.padding(paddingValues)
            )
        }

        messagesGraph(
            navController,
            launchBrowser = { url -> browserLauncher.launch(url) { showBrowserNotFoundAlert = true } },
            modifier = Modifier.padding(paddingValues)
        )
        settingsGraph(
            navController = navController,
            onBiometricsClick = { navController.navigate(BIOMETRIC_SETTINGS_ROUTE) },
            onMessagesClick = { navController.navigateToMessages() },
            appVersion = BuildConfig.VERSION_NAME_USER_FACING,
            launchBrowser = { url ->
                browserLauncher.launchPartial(
                    context = context,
                    url = url
                ) { showBrowserNotFoundAlert = true }
            },
            modifier = Modifier.padding(paddingValues)
        )
        yourAccountsGraph(
            navController = navController
        )
        signOutGraph(
            navController = navController,
            onSignOut = {
                // Log out of OneSignal, otherwise this device keeps receiving the signed-out
                // user's notifications (and the next user's if their login never succeeds).
                viewModel.onSignOut()
                appNavigation.onSignOut(navController)
            }
        )
        unlinkAccountErrorGraph(
            navController = navController
        )

        chatGraph(
            launchBrowser = { url -> browserLauncher.launch(url) { showBrowserNotFoundAlert = true } },
            onAuthError = { appNavigation.onSignOut(navController) },
            onChatOpened = { viewModel.onChatOpened() },
            modifier = Modifier.padding(
                top = paddingValues.calculateTopPadding(),
                start = paddingValues.calculateStartPadding(layoutDirection),
                bottom = imeBottomPadding,
                end = paddingValues.calculateEndPadding(layoutDirection)
            )
        )
    }

    if (showDeepLinkNotFoundAlert) {
        InfoAlert(
            title = R.string.deep_link_not_found_alert_title,
            message = R.string.deep_link_not_found_alert_message,
            buttonText = R.string.close_alert_button
        ) {
            showDeepLinkNotFoundAlert = false
        }
    }

    if (showBrowserNotFoundAlert) {
        BrowserNotFoundAlert(onDismiss = { showBrowserNotFoundAlert = false })
    }
}

@Composable
private fun BrowserNotFoundAlert(
    onDismiss: () -> Unit
) {
    InfoAlert(
        title = R.string.browser_not_found_alert_title,
        message = R.string.browser_not_found_alert_message,
        buttonText = R.string.close_alert_button,
        onDismiss = onDismiss
    )
}
