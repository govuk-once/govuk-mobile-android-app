package uk.gov.govuk.widgets.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import uk.gov.govuk.config.data.local.model.HomeWidget
import uk.gov.govuk.config.data.remote.model.Link
import uk.gov.govuk.config.data.remote.model.PromoBanner
import uk.gov.govuk.govkit.browser.Urls
import uk.gov.govuk.home.navigation.HOME_CONTAINER_ROUTE
import uk.gov.govuk.messages.navigation.MESSAGES_ROUTE
import uk.gov.govuk.messages.navigation.navigateToMessagesDetail
import uk.gov.govuk.settings.navigation.SETTINGS_GRAPH_ROUTE
import uk.gov.govuk.topics.navigation.navigateToTopic
import uk.gov.govuk.topics.navigation.navigateToTopicsEdit
import uk.gov.govuk.topics.ui.widget.TopicsWidget
import uk.gov.govuk.visited.navigation.VISITED_GRAPH_ROUTE
import uk.gov.govuk.visited.ui.widget.VisitedWidget
import uk.govuk.app.local.navigation.LOCAL_GRAPH_ROUTE
import uk.govuk.app.local.navigation.LOCAL_LOOKUP_ROUTE
import uk.govuk.app.local.ui.LocalWidget

internal fun List<HomeWidget>?.contains(
    widget: HomeWidget
) = this?.contains(widget) == true

@Suppress("LongMethod")
internal fun homeWidgets(
    navController: NavHostController,
    homeWidgets: List<HomeWidget>?,
    onWidgetClick: (text: String, url: String?) -> Unit,
    onSuppressClick: (id: String, text: String) -> Unit,
    launchBrowser: (url: String) -> Unit
): List<@Composable (Modifier) -> Unit> {
    val widgets = mutableListOf<@Composable (Modifier) -> Unit>()
    homeWidgets?.forEach {
        when (it) {
            is HomeWidget.Banner -> {
                widgets.add { modifier ->
                    EmergencyBanner(
                        emergencyBanner = it.emergencyBanner,
                        onClick = { text, url ->
                            onWidgetClick(text, url)
                        },
                        launchBrowser = launchBrowser,
                        onSuppressClick = onSuppressClick,
                        modifier = modifier
                    )
                }
            }

            is HomeWidget.UnreadMessages -> {
                widgets.add { modifier ->
                    // Logged like the other widgets' taps, with the same text as iOS
                    val messagesTitle = stringResource(uk.gov.govuk.messages.R.string.messages_title)
                    UnreadMessagesBanner(
                        count = it.count,
                        onClick = {
                            onWidgetClick(messagesTitle, null)
                            navController.navigateToMessagesInSettingsTab(it.singleUnreadId)
                        },
                        modifier = modifier
                    )
                }
            }

            is HomeWidget.Chat -> {
                widgets.add { modifier ->
                    val promoBanner = PromoBanner(
                        id = it.chatBanner.id,
                        title = it.chatBanner.title,
                        body = it.chatBanner.body,
                        link = Link(
                            title = it.chatBanner.link.title,
                            url = "govuk://gov.uk/chat" // hard code for now
                        ),
                        image = "background_chat_banner" // hard code for now
                    )

                    PromoBanner(
                        promoBanner = promoBanner,
                        onClick = { text, url ->
                            onWidgetClick(text, url)
                            if (url != null) {
                                launchBrowser(url)
                            }
                        },
                        onDismiss = { text ->
                            onSuppressClick(promoBanner.id, text)
                        },
                        modifier = modifier
                    )
                }
            }

            is HomeWidget.Promo -> {
                widgets.add { modifier ->
                    PromoBanner(
                        promoBanner = it.promoBanner,
                        onClick = { text, url ->
                            onWidgetClick(text, url)
                            if (url != null) {
                                launchBrowser(url)
                            }
                        },
                        onDismiss = { text ->
                            onSuppressClick(it.promoBanner.id, text)
                        },
                        modifier = modifier
                    )
                }
            }

            is HomeWidget.RecentActivity -> {
                widgets.add { modifier ->
                    VisitedWidget(
                        onSeeAllClick = { text ->
                            onWidgetClick(text, null)
                            navController.navigate(VISITED_GRAPH_ROUTE)
                        },
                        launchBrowser = launchBrowser,
                        modifier = modifier
                    )
                }
            }

            is HomeWidget.Topics -> {
                widgets.add { modifier ->
                    TopicsWidget(
                        onTopicClick = { ref, title ->
                            onWidgetClick(title, null)
                            navController.navigateToTopic(ref)
                        },
                        onEditClick = { text ->
                            onWidgetClick(text, null)
                            navController.navigateToTopicsEdit()
                        },
                        onGovUkClick = {
                            launchBrowser(Urls.GOV_UK_HOME)
                        },
                        modifier = modifier
                    )
                }
            }

            is HomeWidget.Local -> {
                widgets.add { modifier ->
                    LocalWidget(
                        onLookupClick = { text ->
                            onWidgetClick(text, null)
                            navController.navigate(LOCAL_GRAPH_ROUTE)
                        },
                        onLocalAuthorityClick = { text, url ->
                            onWidgetClick(text, url)
                        },
                        onChangeClick = {
                            navController.navigate(LOCAL_LOOKUP_ROUTE)
                        },
                        launchBrowser = launchBrowser,
                        modifier = modifier
                    )
                }
            }

            is HomeWidget.QuarterlyFeedback -> {
                widgets.add { modifier ->
                    QuarterlyFeedbackBanner(
                        onClick = { text ->
                            onWidgetClick(text, null)
                        },
                        modifier = modifier
                    )
                }
            }
            else -> { /* Do nothing */ }
        }
    }
    return widgets
}

/**
 * Opens Messages on the Settings tab, as though the user had gone there themselves, so back from
 * Messages lands on Settings rather than Home. With [messageId] (exactly one unread, NOT-682) it
 * also opens that message on top of the list, as iOS does, so back goes message, list, Settings.
 */
private fun NavHostController.navigateToMessagesInSettingsTab(
    messageId: String?
) {
    // The same tab switch as the bottom nav, except it starts Settings afresh rather than
    // restoring wherever the user left it, so Messages always sits directly on top of Settings
    navigate(SETTINGS_GRAPH_ROUTE) {
        popUpTo(HOME_CONTAINER_ROUTE) {
            saveState = true
        }
        launchSingleTop = true
    }
    navigate(MESSAGES_ROUTE) {
        launchSingleTop = true
    }
    messageId?.let { navigateToMessagesDetail(it) }
}
