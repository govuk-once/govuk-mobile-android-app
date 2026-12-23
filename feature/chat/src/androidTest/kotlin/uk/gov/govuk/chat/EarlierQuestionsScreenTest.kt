package uk.gov.govuk.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uk.gov.govuk.chat.ui.FIRST_CHAT_ENTRY_INDEX
import uk.gov.govuk.chat.ui.component.EARLIER_QUESTIONS_ANNOUNCEMENT_TAG
import uk.gov.govuk.chat.ui.component.EARLIER_QUESTIONS_END_TAG
import uk.gov.govuk.chat.ui.component.EARLIER_QUESTIONS_LOADING_TAG

/**
 * Loading earlier questions as the user reaches the top of the chat.
 */
@RunWith(AndroidJUnit4::class)
class EarlierQuestionsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val restorationTester = StateRestorationTester(composeTestRule)

    private val chatList = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
    private val isPoliteLiveRegion = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    private lateinit var host: EarlierQuestionsHost

    // --- When to load ---

    @Test
    fun opening_the_chat_does_not_load_earlier_questions() {
        showChat()

        assertEquals(0, host.loadRequests)
    }

    @Test
    fun scrolling_to_the_top_loads_earlier_questions_once() {
        showChat()

        scrollToTop()
        composeTestRule.onNode(chatList).performTouchInput { swipeDown() }
        composeTestRule.waitForIdle()

        assertEquals(1, host.loadRequests)
        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_LOADING_TAG).assertIsDisplayed()
    }

    @Test
    fun scrolling_to_the_top_with_talkback_scroll_actions_loads_earlier_questions() {
        showChat()

        composeTestRule.onNode(chatList).performSemanticsAction(SemanticsActions.ScrollBy) {
            it(0f, -1_000_000f)
        }
        composeTestRule.waitForIdle()

        assertEquals(1, host.loadRequests)
    }

    @Test
    fun a_chat_that_fits_on_screen_loads_earlier_questions_without_scrolling() {
        showChat(firstPage = 11..11, longAnswers = false)

        assertEquals(1, host.loadRequests)
    }

    @Test
    fun a_chat_without_earlier_questions_never_loads_them() {
        showChat(hasEarlierQuestions = false)

        scrollToTop()

        assertEquals(0, host.loadRequests)
        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_LOADING_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_END_TAG).assertDoesNotExist()
    }

    // --- Reading position ---

    @Test
    fun the_question_at_the_top_stays_in_place_when_earlier_questions_are_added_above_it() {
        showChat()
        scrollToTop()
        val before = questionTop(11)

        host.completeLoad(page = 1..10, hasMore = true)
        composeTestRule.waitForIdle()

        assertEquals(before, questionTop(11), 1f)
        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_LOADING_TAG).assertDoesNotExist()
    }

    @Test
    fun the_question_at_the_top_stays_in_place_when_the_last_earlier_questions_are_added_above_it() {
        showChat()
        scrollToTop()
        val before = questionTop(11)

        host.completeLoad(page = 1..10, hasMore = false)
        composeTestRule.waitForIdle()

        assertEquals(before, questionTop(11), 1f)
    }

    @Test
    fun scrolling_to_the_top_again_loads_the_next_page() {
        showChat()
        scrollToTop()
        host.completeLoad(page = 6..10, hasMore = true)
        composeTestRule.waitForIdle()

        scrollToTop()
        host.completeLoad(page = 1..5, hasMore = false)
        composeTestRule.waitForIdle()

        assertEquals(2, host.loadRequests)
        scrollToTop()
        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_END_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText("Question 1", useUnmergedTree = true).assertExists()
    }

    // --- Failures ---

    @Test
    fun a_failed_load_hides_the_loading_indicator_and_keeps_the_chat() {
        showChat()
        scrollToTop()

        host.failLoad()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_LOADING_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_END_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithText("Question 11", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(1, host.loadRequests)
    }

    @Test
    fun after_a_failed_load_scrolling_away_and_back_to_the_top_tries_once_more() {
        showChat()
        scrollToTop()
        host.failLoad()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(chatList).performScrollToIndex(FIRST_CHAT_ENTRY_INDEX + 3)
        composeTestRule.waitForIdle()
        assertEquals(1, host.loadRequests)
        scrollToTop()

        assertEquals(2, host.loadRequests)
    }

    @Test
    fun a_failed_load_in_a_chat_that_fits_on_screen_is_not_repeated_until_resumed() {
        showChat(firstPage = 11..11, longAnswers = false)
        assertEquals(1, host.loadRequests)

        host.failLoad()
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.advanceTimeBy(5_000)
        composeTestRule.waitForIdle()

        assertEquals(1, host.loadRequests)

        host.resume()
        composeTestRule.waitForIdle()

        assertEquals(2, host.loadRequests)
    }

    // --- Accessibility ---

    @Test
    fun loading_is_announced_politely_once() {
        showChat()

        scrollToTop()

        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_LOADING_TAG)
            .assertContentDescriptionEquals("Loading earlier messages")
        assertAnnouncedOnce("Loading earlier messages")
    }

    @Test
    fun loaded_earlier_questions_are_announced_politely_once_while_the_status_is_out_of_view() {
        showChat()
        scrollToTop()
        finishAnnouncement()

        host.completeLoad(page = 1..10, hasMore = true)
        composeTestRule.waitForIdle()

        // The reading position is kept, so the status above the earlier questions is scrolled out of view
        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_LOADING_TAG).assertDoesNotExist()
        assertAnnouncedOnce("Earlier messages loaded")
    }

    @Test
    fun the_end_of_the_conversation_is_announced_politely_once_and_not_again_after_rotating() {
        showChat()
        scrollToTop()
        finishAnnouncement()

        host.completeLoad(page = 1..10, hasMore = false)
        composeTestRule.waitForIdle()

        assertAnnouncedOnce("Earlier messages loaded. There are no earlier messages")

        restorationTester.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()
        scrollToTop()

        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_END_TAG)
            .assertIsDisplayed()
            .assertTextEquals("There are no earlier messages")
        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_ANNOUNCEMENT_TAG).assertDoesNotExist()
    }

    @Test
    fun a_failed_load_is_not_announced() {
        showChat()
        scrollToTop()
        finishAnnouncement()

        host.failLoad()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_ANNOUNCEMENT_TAG).assertDoesNotExist()
    }

    @Test
    fun loading_is_not_announced_again_after_rotating_while_loading() {
        showChat()
        scrollToTop()
        finishAnnouncement()

        restorationTester.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_ANNOUNCEMENT_TAG).assertDoesNotExist()
    }

    @Test
    fun the_end_of_the_conversation_is_not_shown_if_there_were_never_earlier_questions() {
        showChat(hasEarlierQuestions = false)

        scrollToTop()

        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_END_TAG).assertDoesNotExist()
    }

    @Test
    fun with_talkback_focus_stays_on_the_question_that_was_at_the_top() {
        showChat(isTalkBackActive = true)
        scrollToTop()

        host.completeLoad(page = 1..10, hasMore = true)
        composeTestRule.waitForIdle()

        composeTestRule.onNode(isFocused() and hasText("Question 11")).assertExists()
    }

    @Test
    fun without_talkback_focus_is_not_moved_to_the_question() {
        showChat(isTalkBackActive = false)
        scrollToTop()

        host.completeLoad(page = 1..10, hasMore = true)
        composeTestRule.waitForIdle()

        composeTestRule.onNode(isFocused() and hasText("Question 11")).assertDoesNotExist()
    }

    @Test
    fun focus_is_never_taken_from_the_input() {
        showChat(isTalkBackActive = true)
        scrollToTop()
        composeTestRule.onNode(hasSetTextAction()).requestFocus()
        composeTestRule.waitForIdle()

        host.completeLoad(page = 1..10, hasMore = true)
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun at_200_percent_font_in_a_small_landscape_window_the_loading_indicator_is_below_the_header() {
        showChat(screen = SMALL_LANDSCAPE, fontScale = 2f)

        scrollToTop()

        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_LOADING_TAG).assertIsDisplayed()
        assertTrue(headerBottom() <= top(EARLIER_QUESTIONS_LOADING_TAG))
    }

    @Test
    fun at_200_percent_font_in_a_small_landscape_window_the_end_message_is_not_clipped_or_overlapping() {
        showChat(screen = SMALL_LANDSCAPE, fontScale = 2f)
        scrollToTop()
        host.completeLoad(page = 1..1, hasMore = false)
        composeTestRule.waitForIdle()

        scrollToTop()

        val end = composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_END_TAG).assertIsDisplayed().fetchSemanticsNode()
        assertTrue("Expected the end message below the header", headerBottom() <= end.boundsInRoot.top)
        // At this size the first question may be below the bottom of the window
        composeTestRule.onAllNodesWithText("Question 1", useUnmergedTree = true).fetchSemanticsNodes()
            .firstOrNull()
            ?.let { firstQuestion ->
                assertTrue(
                    "Expected the end message above the first question",
                    end.boundsInRoot.bottom <= firstQuestion.boundsInRoot.top
                )
            }
    }

    private fun showChat(
        firstPage: IntRange = 11..20,
        hasEarlierQuestions: Boolean = true,
        longAnswers: Boolean = true,
        isTalkBackActive: Boolean = false,
        screen: DpSize = PORTRAIT,
        fontScale: Float = 1f
    ) {
        host = EarlierQuestionsHost(firstPage, hasEarlierQuestions, longAnswers)
        restorationTester.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                Box(Modifier.requiredSize(screen)) {
                    host.Content(isTalkBackActive = isTalkBackActive)
                }
            }
        }
        // waitForIdle doesn't wait for delays, so move on past the scroll to the latest answer
        composeTestRule.mainClock.advanceTimeBy(AUTO_SCROLL_MILLIS)
        composeTestRule.waitForIdle()
    }

    private fun assertAnnouncedOnce(
        text: String
    ) {
        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_ANNOUNCEMENT_TAG)
            .assertContentDescriptionEquals(text)
            .assert(isPoliteLiveRegion)

        finishAnnouncement()

        composeTestRule.onNodeWithTag(EARLIER_QUESTIONS_ANNOUNCEMENT_TAG).assertDoesNotExist()
    }

    private fun finishAnnouncement() {
        composeTestRule.mainClock.advanceTimeBy(ANNOUNCEMENT_MILLIS)
        composeTestRule.waitForIdle()
    }

    private fun scrollToTop() {
        composeTestRule.onNode(chatList).performScrollToIndex(0)
        composeTestRule.waitForIdle()
    }

    private fun questionTop(
        number: Int
    ) = composeTestRule.onNodeWithText("Question $number", useUnmergedTree = true)
        .fetchSemanticsNode().positionInRoot.y

    private fun headerBottom() = composeTestRule.onNodeWithText("GOV.UK Chat", useUnmergedTree = true)
        .fetchSemanticsNode().boundsInRoot.bottom

    private fun top(
        tag: String
    ) = composeTestRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.top

    private companion object {
        val PORTRAIT = DpSize(360.dp, 640.dp)
        val SMALL_LANDSCAPE = DpSize(400.dp, 250.dp)
        const val ANNOUNCEMENT_MILLIS = 1_100L
        const val AUTO_SCROLL_MILLIS = 2_000L
    }
}
