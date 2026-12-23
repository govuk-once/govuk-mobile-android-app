package uk.gov.govuk.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uk.gov.govuk.chat.ui.AnalyticsEvents
import uk.gov.govuk.chat.ui.ChatScreen
import uk.gov.govuk.chat.ui.FIRST_CHAT_ENTRY_INDEX
import uk.gov.govuk.chat.ui.UiEvents
import uk.gov.govuk.chat.ui.model.ChatEntry
import uk.gov.govuk.config.data.remote.model.ChatUrls
import uk.gov.govuk.design.ui.theme.GovUkTheme

/**
 * Rotating the device recreates the chat screen at a new width, and the answers get taller or
 * shorter as their text reflows. These tests check the user is still reading the same part of the
 * conversation after rotating.
 */
@RunWith(AndroidJUnit4::class)
class ChatScrollPositionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val restorationTester = StateRestorationTester(composeTestRule)

    // The screen the chat is shown on when it's next created.
    // Not compose state, so changing it doesn't affect the chat on screen until it's recreated - like a rotation
    private var screenForNextRecreation = LANDSCAPE

    private val chatList = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    // Earlier questions, compose state so they can change while the chat is on screen
    private var earlierQuestions by mutableStateOf<EarlierQuestions>(EarlierQuestions.None)
    private var earlierEntryCount by mutableIntStateOf(0)

    // Not compose state, so they only take effect when the chat is next created, like a page that arrives while
    // rotating, or the process being recreated with only the most recent questions
    private var earlierEntryCountForNextRecreation: Int? = null
    private var firstPageForNextRecreation: IntRange? = null

    @Test
    fun reading_halfway_through_an_answer_in_landscape_is_still_halfway_through_it_in_portrait() {
        showChat()
        scrollToHalfwayThroughAnswer(2)

        rotateTo(PORTRAIT)

        assertReadingHalfwayThroughAnswer(2)
    }

    @Test
    fun reading_halfway_through_an_answer_in_portrait_is_still_halfway_through_it_in_landscape() {
        screenForNextRecreation = PORTRAIT
        showChat()
        scrollToHalfwayThroughAnswer(2)

        rotateTo(LANDSCAPE)

        assertReadingHalfwayThroughAnswer(2)
    }

    @Test
    fun the_bottom_of_the_chat_in_landscape_is_still_the_bottom_in_portrait() {
        showChat()
        scrollToBottom()

        rotateTo(PORTRAIT)

        assertAtBottom()
    }

    @Test
    fun the_bottom_of_the_chat_in_portrait_is_still_the_bottom_in_landscape() {
        screenForNextRecreation = PORTRAIT
        showChat()
        scrollToBottom()

        rotateTo(LANDSCAPE)

        assertAtBottom()
    }

    @Test
    fun reading_halfway_through_an_answer_is_kept_when_rotating_while_earlier_questions_are_loading() {
        earlierQuestions = EarlierQuestions.Loading(CONVERSATION_ID, url = "earlier", pagesLoaded = 0)
        showChat()
        scrollToHalfwayThroughAnswer(2)

        rotateTo(PORTRAIT)

        assertReadingHalfwayThroughAnswer(2)
    }

    @Test
    fun reading_halfway_through_an_answer_is_kept_when_rotating_after_earlier_questions_failed_to_load() {
        earlierQuestions = EarlierQuestions.Available(CONVERSATION_ID, url = "earlier", lastLoadFailed = true)
        showChat()
        scrollToHalfwayThroughAnswer(2)

        rotateTo(PORTRAIT)

        assertReadingHalfwayThroughAnswer(2)
    }

    @Test
    fun reading_halfway_through_an_answer_is_kept_when_rotating_at_the_end_of_the_earlier_questions() {
        earlierQuestions = EarlierQuestions.End(pagesLoaded = 1)
        earlierEntryCount = 3
        showChat()
        scrollToHalfwayThroughAnswer(2)

        rotateTo(PORTRAIT)

        assertReadingHalfwayThroughAnswer(2)
    }

    @Test
    fun reading_halfway_through_an_answer_is_kept_when_earlier_questions_arrive_while_rotating() {
        earlierQuestions = EarlierQuestions.Loading(CONVERSATION_ID, url = "earlier", pagesLoaded = 0)
        showChat()
        scrollToHalfwayThroughAnswer(2)

        earlierEntryCountForNextRecreation = 3
        rotateTo(PORTRAIT)

        assertReadingHalfwayThroughAnswer(2)
    }

    @Test
    fun reading_halfway_through_an_answer_is_kept_when_earlier_questions_arrive_just_after_rotating() {
        earlierQuestions = EarlierQuestions.Loading(CONVERSATION_ID, url = "earlier", pagesLoaded = 0)
        showChat()
        scrollToHalfwayThroughAnswer(2)
        rotateTo(PORTRAIT)

        earlierEntryCount = 3
        earlierQuestions = EarlierQuestions.End(pagesLoaded = 1)
        composeTestRule.waitForIdle()

        assertReadingHalfwayThroughAnswer(2)
    }

    @Test
    fun the_chat_is_at_the_bottom_if_the_answer_being_read_is_gone_when_the_process_is_recreated() {
        showChat()
        scrollToHalfwayThroughAnswer(2)

        // Only the most recent questions are loaded again, without the one being read
        firstPageForNextRecreation = 3..4
        rotateTo(LANDSCAPE)

        assertAtBottom()
    }

    private fun showChat() {
        restorationTester.setContent {
            Box(Modifier.requiredSize(screenForNextRecreation)) {
                ChatScreenContent()
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun rotateTo(
        screen: DpSize
    ) {
        screenForNextRecreation = screen
        restorationTester.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()
    }

    // The answer's question is scrolled to the top of the chat, then the chat is scrolled on to halfway
    // through the answer's text
    private fun scrollToHalfwayThroughAnswer(
        number: Int
    ) {
        composeTestRule.onNode(chatList).performScrollToIndex(FIRST_CHAT_ENTRY_INDEX + earlierEntryCount + number - 1)
        composeTestRule.waitForIdle()

        val answer = answerText(number)
        val scrollBy = answer.positionInRoot.y - chatListTop() + answer.size.height / 2f
        composeTestRule.onNode(chatList).performSemanticsAction(SemanticsActions.ScrollBy) {
            it(0f, scrollBy)
        }
        composeTestRule.waitForIdle()
    }

    // The question and padding around the answer don't reflow with the text, so the answer's text isn't
    // restored to exactly halfway. Keeping the same pixel offset instead would be well outside this tolerance
    private fun assertReadingHalfwayThroughAnswer(
        number: Int
    ) {
        val answer = answerText(number)
        val readThrough = (chatListTop() - answer.positionInRoot.y) / answer.size.height
        assertEquals("Expected to be reading halfway through answer $number", 0.5f, readThrough, 0.1f)
    }

    // Each answer's text is a single paragraph, with the text as its content description
    private fun answerText(
        number: Int
    ) = composeTestRule.onNode(
        hasContentDescription("Answer $number.", substring = true),
        useUnmergedTree = true
    ).fetchSemanticsNode()

    private fun chatListTop() = composeTestRule.onNode(chatList).fetchSemanticsNode().positionInRoot.y

    private fun scrollToBottom() {
        while (canScrollFurther()) {
            composeTestRule.onNode(chatList).performTouchInput { swipeUp() }
            composeTestRule.waitForIdle()
        }
    }

    private fun assertAtBottom() {
        assertTrue("Expected the chat to be scrolled to the bottom", !canScrollFurther())
    }

    private fun canScrollFurther(): Boolean {
        val scrollRange = composeTestRule.onNode(chatList).fetchSemanticsNode()
            .config[SemanticsProperties.VerticalScrollAxisRange]
        return scrollRange.value() < scrollRange.maxValue()
    }

    @Composable
    private fun ChatScreenContent() {
        // A conversation loaded from history, so nothing animates in
        val firstPage = firstPageForNextRecreation ?: 1..4
        val earlierEntries = (1..(earlierEntryCountForNextRecreation ?: earlierEntryCount)).associate { number ->
            val chatEntry = ChatEntry(
                id = "earlier$number",
                question = "Earlier question $number",
                answer = "Earlier reply $number. $LONG_ANSWER",
                sources = null,
                shouldAnimate = false,
                conversationId = CONVERSATION_ID,
                answerId = "earlierAnswer$number"
            )
            chatEntry.id to chatEntry
        }
        val chatEntries = firstPage.associate { number ->
            val chatEntry = ChatEntry(
                id = "question$number",
                question = "Question $number",
                answer = "Answer $number. $LONG_ANSWER",
                sources = null,
                shouldAnimate = false,
                conversationId = CONVERSATION_ID,
                answerId = "answer$number"
            )
            chatEntry.id to chatEntry
        }

        GovUkTheme {
            ChatScreen(
                uiState = ChatUiState.Default(
                    chatEntries = LinkedHashMap(earlierEntries).apply { putAll(chatEntries) },
                    earlierQuestions = earlierQuestions
                ),
                analyticsEvents = AnalyticsEvents(
                    onPageView = { _, _, _ -> },
                    onNavigationActionItemClicked = { _, _ -> },
                    onFunctionActionItemClicked = { _, _, _ -> },
                    onQuestionSubmit = { },
                    onMarkdownLinkClicked = { _, _ -> },
                    onSourcesExpanded = { },
                    onExampleQuestionsViewed = { },
                    onPrivacyNoticeClicked = { _, _ -> },
                    onQuestionCopied = { },
                    onAnswerCopied = { }
                ),
                launchBrowser = { _ -> },
                hasConversation = true,
                chatUrls = ChatUrls("", "", ""),
                chatExampleQuestions = emptyList(),
                isImeVisible = false,
                uiEvents = UiEvents(
                    onQuestionUpdated = { _ -> },
                    onSubmit = { _, _ -> },
                    onClear = { },
                    onFeedbackClick = { _, _, _ -> },
                    onFeedbackGiven = { _, _, _ -> },
                    onExampleQuestionSelected = { _, _ -> }
                )
            )
        }
    }

    private companion object {
        // Roughly the size of the chat on a phone, once the status and navigation bars are taken off
        val LANDSCAPE = DpSize(400.dp, 250.dp)
        val PORTRAIT = DpSize(250.dp, 380.dp)

        const val CONVERSATION_ID = "conversationId"

        val LONG_ANSWER = "You can renew your passport online. It costs less to apply online than by post. ".repeat(6)
    }
}
