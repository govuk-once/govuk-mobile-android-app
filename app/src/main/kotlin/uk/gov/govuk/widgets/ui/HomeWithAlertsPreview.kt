package uk.gov.govuk.widgets.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import uk.gov.govuk.config.data.remote.model.EmergencyBanner
import uk.gov.govuk.config.data.remote.model.EmergencyBannerType
import uk.gov.govuk.config.data.remote.model.Link
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.home.ui.HomeScreen

/**
 * Home's own layout with the real alert and unread messages banners, in Home's order, so the
 * screenshot tests show how the banner sits below a national and a local emergency alert.
 */
@PreviewLightDark
@Composable
internal fun HomeWithAlertsAndUnreadMessagesPreview() {
    val nationalAlert = EmergencyBanner(
        id = "national",
        title = "National emergency",
        body = "Follow the advice of the emergency services",
        link = Link(title = "More information", url = "https://www.gov.uk"),
        type = EmergencyBannerType.NATIONAL_EMERGENCY,
        allowsDismissal = true
    )
    val localAlert = EmergencyBanner(
        id = "local",
        title = "Local emergency",
        body = "Roads are closed in your area",
        link = null,
        type = EmergencyBannerType.LOCAL_EMERGENCY,
        allowsDismissal = false
    )
    val widgets: List<@Composable (Modifier) -> Unit> = listOf(
        { modifier -> AlertPreview(nationalAlert, modifier) },
        { modifier -> AlertPreview(localAlert, modifier) },
        { modifier -> UnreadMessagesBanner(count = 2, onClick = {}, modifier = modifier) }
    )

    GovUkTheme {
        HomeScreen(
            widgets = widgets,
            onPageView = {}
        )
    }
}

@Composable
private fun AlertPreview(
    alert: EmergencyBanner,
    modifier: Modifier
) {
    EmergencyBanner(
        emergencyBanner = alert,
        onClick = { _, _ -> },
        launchBrowser = {},
        onSuppressClick = { _, _ -> },
        modifier = modifier
    )
}
