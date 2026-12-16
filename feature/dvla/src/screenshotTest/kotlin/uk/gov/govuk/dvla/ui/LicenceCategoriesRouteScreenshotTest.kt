package uk.gov.govuk.dvla.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.android.tools.screenshot.PreviewTest

internal class LicenceCategoriesRouteScreenshotTest {

    @PreviewTest
    @PreviewLightDark
    @Composable
    fun LicenceCategoriesScreenScreenshots() {
        LicenceCategoriesScreenPreview()
    }

    @PreviewTest
    @PreviewLightDark
    @Composable
    fun LicenceCategoriesScreenEmptyStatePreviewScreenshots() {
        LicenceCategoriesScreenEmptyStatePreview()
    }
}
