package uk.gov.govuk.chat

import androidx.annotation.StringRes
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uk.gov.govuk.chat.ui.AnalyticsEvents
import uk.gov.govuk.chat.ui.ChatScreen
import uk.gov.govuk.chat.ui.UiEvents
import uk.gov.govuk.chat.ui.model.ChatEntry
import uk.gov.govuk.config.data.remote.model.ChatUrls
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.design.R as DesignR

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class EarlierQuestionsTest {
    private val loadingText = getString(R.string.earlier_questions_loading)
    private val errorTitle = getString(R.string.earlier_questions_error_title)
    private val tryAgainText = getString(DesignR.string.try_again)
    private val cancelText = getString(DesignR.string.cancel)

    @get:Rule
    val composeTestRule = createComposeRule()

    private var loadEarlierQuestionsCount = 0
    private var retryCount = 0
    private var dismissCount = 0
    private var onLoadEarlierQuestions: () -> Unit = { }
    private val uiState = mutableStateOf(ChatUiState.Default())

    @Test
    fun the_loading_indicator_is_shown_while_loading_earlier_questions() {
        setupChatScreen(isLoadingEarlierQuestions = true)

        composeTestRule.onNodeWithContentDescription(loadingText).assertExists()
    }

    @Test
    fun the_loading_indicator_is_not_shown_when_not_loading_earlier_questions() {
        setupChatScreen(isLoadingEarlierQuestions = false)

        composeTestRule.onNodeWithContentDescription(loadingText).assertDoesNotExist()
    }

    @Test
    fun the_error_dialog_try_again_button_retries() {
        setupChatScreen(isEarlierQuestionsError = true)

        composeTestRule.onNodeWithText(errorTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(tryAgainText).performClick()

        assertEquals(1, retryCount)
        assertEquals(0, dismissCount)
    }

    @Test
    fun the_error_dialog_cancel_button_dismisses() {
        setupChatScreen(isEarlierQuestionsError = true)

        composeTestRule.onNodeWithText(cancelText).performClick()

        assertEquals(1, dismissCount)
        assertEquals(0, retryCount)
    }

    @Test
    fun the_error_dialog_is_not_shown_without_an_error() {
        setupChatScreen(isEarlierQuestionsError = false)

        composeTestRule.onNodeWithText(errorTitle).assertDoesNotExist()
    }

    @Test
    fun earlier_questions_are_only_requested_when_scrolled_to_the_top() {
        setupChatScreen(entryCount = 30)

        // Wait for the initial scroll to the latest entry, including the delayed second scroll
        composeTestRule.waitUntilAtLeastOneExists(hasText("Answer 29"), timeoutMillis = 5_000)
        composeTestRule.mainClock.advanceTimeBy(2_000)
        composeTestRule.waitForIdle()
        assertEquals(0, loadEarlierQuestionsCount)

        composeTestRule.onNode(hasScrollAction()).performScrollToIndex(0)

        composeTestRule.waitUntil(timeoutMillis = 5_000) { loadEarlierQuestionsCount == 1 }
    }

    @Test
    fun the_entry_being_viewed_keeps_its_position_when_earlier_questions_are_prepended() {
        setupChatScreen(firstEntry = 30, entryCount = 30)
        onLoadEarlierQuestions = {
            uiState.value = uiState.value.copy(
                chatEntries = LinkedHashMap(chatEntries(firstEntry = 0, entryCount = 30)).apply {
                    putAll(uiState.value.chatEntries)
                },
                earlierQuestionsUrl = null
            )
        }

        composeTestRule.waitUntilAtLeastOneExists(hasText("Answer 59"), timeoutMillis = 5_000)
        composeTestRule.mainClock.advanceTimeBy(2_000)
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasScrollAction()).performScrollToIndex(0)
        composeTestRule.waitForIdle()

        // The previously first entry is still on screen rather than jumping to the oldest entry
        composeTestRule.onNodeWithText("Question 30").assertIsDisplayed()
        composeTestRule.onNodeWithText("Question 0").assertIsNotDisplayed()
        assertEquals(1, loadEarlierQuestionsCount)
    }

    private fun chatEntries(
        firstEntry: Int,
        entryCount: Int
    ) = (firstEntry until firstEntry + entryCount).associateTo(LinkedHashMap()) { index ->
        "q$index" to ChatEntry(
            id = "q$index",
            question = "Question $index",
            answer = "Answer $index",
            sources = null,
            shouldAnimate = false,
            conversationId = "conversation-id",
            answerId = "a$index"
        )
    }

    private fun setupChatScreen(
        firstEntry: Int = 0,
        entryCount: Int = 3,
        isLoadingEarlierQuestions: Boolean = false,
        isEarlierQuestionsError: Boolean = false
    ) {
        uiState.value = ChatUiState.Default(
            chatEntries = chatEntries(firstEntry, entryCount),
            earlierQuestionsUrl = "/api/v1/conversation/conversation-id/questions?before=q$firstEntry",
            isLoadingEarlierQuestions = isLoadingEarlierQuestions,
            isEarlierQuestionsError = isEarlierQuestionsError
        )

        composeTestRule.setContent {
            GovUkTheme {
                ChatScreen(
                    uiState = uiState.value,
                    analyticsEvents = AnalyticsEvents(
                        onPageView = { _, _, _ -> },
                        onNavigationActionItemClicked = { _, _ -> },
                        onFunctionActionItemClicked = { _, _, _ -> },
                        onQuestionSubmit = { },
                        onMarkdownLinkClicked = { _, _ -> },
                        onSourcesExpanded = { },
                        onExampleQuestionsViewed = { },
                        onExampleQuestionSelected = { _, _ -> }
                    ),
                    launchBrowser = { _ -> },
                    hasConversation = uiState.value.chatEntries.isNotEmpty(),
                    chatUrls = ChatUrls("", "", ""),
                    chatExampleQuestions = emptyList(),
                    uiEvents = UiEvents(
                        onQuestionUpdated = { _ -> },
                        onSubmit = { _, _ -> },
                        onClear = { },
                        onFeedbackClick = { _, _, _ -> },
                        onFeedbackGiven = { _, _, _ -> },
                        onLoadEarlierQuestions = {
                            loadEarlierQuestionsCount++
                            onLoadEarlierQuestions()
                        },
                        onEarlierQuestionsRetry = { retryCount++ },
                        onEarlierQuestionsErrorDismissed = { dismissCount++ }
                    ),
                    isTalkBackActive = false
                )
            }
        }
    }

    private fun getString(
        @StringRes id: Int
    ): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
