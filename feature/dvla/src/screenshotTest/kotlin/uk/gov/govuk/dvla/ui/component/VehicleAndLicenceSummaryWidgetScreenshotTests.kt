package uk.gov.govuk.dvla.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.android.tools.screenshot.PreviewTest
import uk.gov.govuk.dvla.ui.LicenceViewContentPreview
import uk.gov.govuk.dvla.ui.VehiclesViewContentPreview

internal class VehicleAndLicenceSummaryWidgetScreenshotTests {

    @PreviewTest
    @PreviewLightDark
    @Composable
    fun VehicleSummaryWidgetScreenshots() {
        VehiclesViewContentPreview()


    }

    @PreviewTest
    @PreviewLightDark
    @Composable
    fun LicenceSummaryWidgetScreenshots() {
        LicenceViewContentPreview()
    }
}