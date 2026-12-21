package uk.gov.govuk.home

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import uk.gov.govuk.analytics.AnalyticsClient
import uk.gov.govuk.analytics.data.local.model.EcommerceEvent
import uk.gov.govuk.config.data.local.model.HOME_BANNERS
import uk.gov.govuk.config.data.local.model.HomeWidget
import uk.gov.govuk.config.data.local.model.toAnalyticsItems

@HiltViewModel
internal class HomeViewModel @Inject constructor(
    private val analyticsClient: AnalyticsClient,
    private val scrollSession: HomeScrollSession
) : ViewModel() {

    companion object {
        private const val SCREEN_CLASS = "HomeScreen"
        private const val SCREEN_NAME = "Homepage"
        private const val TITLE = "Homepage"
        private const val SCROLL_SECTION = "Home"
        private const val SCROLL_TYPE_HEADER = "header"
        private const val SCROLL_TYPE_CROWN = "crown"
        private const val SCROLL_TEXT_CROWN = "crown"
    }

    fun onHeaderScrolledTo(
        text: String
    ) {
        userScroll(text = text, type = SCROLL_TYPE_HEADER)
    }

    fun onCrownScrolledTo() {
        userScroll(text = SCROLL_TEXT_CROWN, type = SCROLL_TYPE_CROWN)
    }

    private fun userScroll(
        text: String,
        type: String
    ) {
        if (scrollSession.markSent("$type:$text")) {
            analyticsClient.userScroll(
                text = text,
                section = SCROLL_SECTION,
                type = type
            )
        }
    }

    fun onPageView(
        homeWidgets: List<HomeWidget>?
    ) {
        onHomeWidgetsView(homeWidgets)

        analyticsClient.screenView(
            screenClass = SCREEN_CLASS,
            screenName = SCREEN_NAME,
            title = TITLE
        )
    }

    fun onHomeWidgetsView(
        homeWidgets: List<HomeWidget>?
    ) {
        val items = homeWidgets?.toAnalyticsItems() ?: emptyList()

        if (items.isNotEmpty()) {
            analyticsClient.viewItemListEvent(
                ecommerceEvent = EcommerceEvent(
                    itemListName = HOME_BANNERS,
                    itemListId = HOME_BANNERS,
                    items = items,
                    totalItemCount = items.size
                )
            )
        }
    }
}
