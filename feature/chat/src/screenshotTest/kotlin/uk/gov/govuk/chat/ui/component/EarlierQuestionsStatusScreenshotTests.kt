package uk.gov.govuk.chat.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.android.tools.screenshot.PreviewTest

internal class EarlierQuestionsStatusScreenshotTests {
    @PreviewTest
    @PreviewLightDark
    @LargeFontPreviews
    @Composable
    fun EarlierQuestionsLoadingScreenshots() {
        EarlierQuestionsLoadingPreview()
    }

    @PreviewTest
    @PreviewLightDark
    @LargeFontPreviews
    @Composable
    fun EarlierQuestionsEndScreenshots() {
        EarlierQuestionsEndPreview()
    }
}
