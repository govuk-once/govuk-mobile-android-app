package uk.gov.govuk.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import uk.gov.govuk.chat.ui.AnalyticsEvents
import uk.gov.govuk.chat.ui.ChatScreen
import uk.gov.govuk.chat.ui.UiEvents
import uk.gov.govuk.chat.ui.model.ChatEntry
import uk.gov.govuk.config.data.remote.model.ChatUrls
import uk.gov.govuk.design.ui.theme.GovUkTheme

/**
 * Shows the chat screen with a conversation, standing in for the view model's earlier questions loading so
 * tests can choose when a page arrives or fails.
 */
internal class EarlierQuestionsHost(
    firstPage: IntRange,
    hasEarlierQuestions: Boolean = true,
    private val longAnswers: Boolean = true
) {
    var uiState by mutableStateOf(
        ChatUiState.Default(
            chatEntries = entries(firstPage),
            isWelcomeVisible = false,
            earlierQuestions = if (hasEarlierQuestions) {
                EarlierQuestions.Available(CONVERSATION_ID, earlierUrl(firstPage.first))
            } else {
                EarlierQuestions.None
            }
        )
    )

    // Every request to load earlier questions, including those the view model would ignore
    var loadRequests = 0
        private set

    private fun onLoadEarlierQuestions() {
        loadRequests++
        val earlierQuestions = uiState.earlierQuestions
        if (earlierQuestions is EarlierQuestions.Available) {
            uiState = uiState.copy(
                earlierQuestions = EarlierQuestions.Loading(
                    conversationId = earlierQuestions.conversationId,
                    url = earlierQuestions.url,
                    pagesLoaded = earlierQuestions.pagesLoaded
                )
            )
        }
    }

    fun completeLoad(
        page: IntRange,
        hasMore: Boolean
    ) {
        val loading = uiState.earlierQuestions as EarlierQuestions.Loading
        uiState = uiState.copy(
            chatEntries = LinkedHashMap(entries(page)).apply { putAll(uiState.chatEntries) },
            earlierQuestions = if (hasMore) {
                EarlierQuestions.Available(CONVERSATION_ID, earlierUrl(page.first), loading.pagesLoaded + 1)
            } else {
                EarlierQuestions.End(loading.pagesLoaded + 1)
            }
        )
    }

    fun failLoad() {
        val loading = uiState.earlierQuestions as EarlierQuestions.Loading
        uiState = uiState.copy(
            earlierQuestions = EarlierQuestions.Available(
                conversationId = loading.conversationId,
                url = loading.url,
                pagesLoaded = loading.pagesLoaded,
                lastLoadFailed = true
            )
        )
    }

    // Like the view model on resume
    fun resume() {
        val earlierQuestions = uiState.earlierQuestions
        if (earlierQuestions is EarlierQuestions.Available) {
            uiState = uiState.copy(earlierQuestions = earlierQuestions.copy(lastLoadFailed = false))
        }
    }

    @Composable
    fun Content(
        isTalkBackActive: Boolean = false
    ) {
        GovUkTheme {
            ChatScreen(
                uiState = uiState,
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
                isTalkBackActive = isTalkBackActive,
                uiEvents = UiEvents(
                    onQuestionUpdated = { question -> uiState = uiState.copy(question = question) },
                    onSubmit = { _, _ -> },
                    onClear = { },
                    onFeedbackClick = { _, _, _ -> },
                    onFeedbackGiven = { _, _, _ -> },
                    onExampleQuestionSelected = { _, _ -> },
                    onLoadEarlierQuestions = ::onLoadEarlierQuestions
                )
            )
        }
    }

    private fun entries(
        range: IntRange
    ): LinkedHashMap<String, ChatEntry> = range.associateTo(LinkedHashMap()) { number ->
        "question$number" to ChatEntry(
            id = "question$number",
            question = "Question $number",
            answer = if (longAnswers) "Answer $number. $LONG_ANSWER" else "Answer $number.",
            sources = null,
            shouldAnimate = false,
            conversationId = CONVERSATION_ID,
            answerId = "answer$number"
        )
    }

    private fun earlierUrl(
        before: Int
    ) = "/api/v1/conversation/$CONVERSATION_ID/questions?before=question$before"

    companion object {
        const val CONVERSATION_ID = "conversation"
        val LONG_ANSWER = "You can renew your passport online. It costs less to apply online than by post. ".repeat(3)
    }
}
