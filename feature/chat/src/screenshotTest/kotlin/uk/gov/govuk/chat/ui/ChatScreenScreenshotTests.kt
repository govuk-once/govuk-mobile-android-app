package uk.gov.govuk.chat.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.android.tools.screenshot.PreviewTest
import uk.gov.govuk.chat.ui.component.LargeFontPreviews

internal class ChatScreenScreenshotTests {
    @PreviewTest
    @PreviewLightDark
    @Composable
    fun ChatScreenScreenshots() {
        ChatScreenPreview()
    }

    @PreviewTest
    @PreviewLightDark
    @LargeFontPreviews
    @Composable
    fun ChatScreenLoadingEarlierQuestionsScreenshots() {
        ChatScreenLoadingEarlierQuestionsPreview()
    }

    @PreviewTest
    @PreviewLightDark
    @LargeFontPreviews
    @Composable
    fun ChatScreenEndOfEarlierQuestionsScreenshots() {
        ChatScreenEndOfEarlierQuestionsPreview()
    }
}
