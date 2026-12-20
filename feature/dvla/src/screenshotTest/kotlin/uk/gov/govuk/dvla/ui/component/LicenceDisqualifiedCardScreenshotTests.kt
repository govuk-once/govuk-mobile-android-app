package uk.gov.govuk.dvla.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.android.tools.screenshot.PreviewTest

internal class LicenceDisqualifiedCardScreenshotTests {
    @PreviewTest
    @PreviewLightDark
    @Composable
    fun LicenceDisqualifiedCardScreenshots() {
        LicenceDisqualifiedCardPreview()
    }

    @PreviewTest
    @PreviewLightDark
    @Composable
    fun LicenceDisqualifiedUntilTestCardWithDateScreenshots() {
        LicenceDisqualifiedUntilTestCardWithDatePreview()
    }

    @PreviewTest
    @PreviewLightDark
    @Composable
    fun LicenceDisqualifiedUntilExtendedTestCardWithDateScreenshots() {
        LicenceDisqualifiedUntilExtendedTestCardWithDatePreview()
    }

    @PreviewTest
    @PreviewLightDark
    @Composable
    fun LicenceDisqualifiedNoQualifierCardScreenshots() {
        LicenceDisqualifiedNoQualifierCardPreview()
    }

    @PreviewTest
    @PreviewLightDark
    @Composable
    fun LicenceDisqualifiedNoQualifierCardWithDateScreenshots() {
        LicenceDisqualifiedNoQualifierCardWithDatePreview()
    }

    @PreviewTest
    @PreviewLightDark
    @Composable
    fun LicenceDisqualifiedUntilExtendedTestCardScreenshots() {
        LicenceDisqualifiedUntilExtendedTestCardPreview()
    }

    @PreviewTest
    @PreviewLightDark
    @Composable
    fun LicenceDisqualifiedForLifeCardScreenshots() {
        LicenceDisqualifiedForLifeCardPreview()
    }

    @PreviewTest
    @PreviewLightDark
    @Composable
    fun LicenceDisqualifiedPendingSentenceCardScreenshots() {
        LicenceDisqualifiedPendingSentenceCardPreview()
    }

    @PreviewTest
    @PreviewLightDark
    @Composable
    fun LicenceDisqualifiedShortTermCardScreenshots() {
        LicenceDisqualifiedShortTermCardPreview()
    }
}
