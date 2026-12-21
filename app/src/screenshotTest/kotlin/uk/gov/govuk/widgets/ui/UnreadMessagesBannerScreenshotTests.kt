package uk.gov.govuk.widgets.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.android.tools.screenshot.PreviewTest

internal class UnreadMessagesBannerScreenshotTests {
    @PreviewTest
    @PreviewLightDark
    @Composable
    fun UnreadMessagesBannerSingleScreenshots() {
        UnreadMessagesBannerSinglePreview()
    }

    @PreviewTest
    @PreviewLightDark
    @Composable
    fun UnreadMessagesBannerPluralScreenshots() {
        UnreadMessagesBannerPluralPreview()
    }
}
