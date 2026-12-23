package uk.gov.govuk.chat.data

import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import okhttp3.HttpUrl.Companion.toHttpUrl
import uk.gov.govuk.chat.data.local.ChatDataStore
import uk.gov.govuk.chat.data.remote.ChatApi
import uk.gov.govuk.chat.data.remote.ChatResult
import uk.gov.govuk.chat.data.remote.ChatResult.AwaitingAnswer
import uk.gov.govuk.chat.data.remote.ChatResult.Success
import uk.gov.govuk.chat.data.remote.model.Answer
import uk.gov.govuk.chat.data.remote.model.AnswerFeedbackRequest
import uk.gov.govuk.chat.data.remote.model.AnsweredQuestion
import uk.gov.govuk.chat.data.remote.model.Conversation
import uk.gov.govuk.chat.data.remote.model.ConversationQuestionRequest
import uk.gov.govuk.chat.data.remote.model.ConversationQuestions
import uk.gov.govuk.chat.data.remote.safeChatApiCall
import uk.gov.govuk.config.data.ConfigRepo
import uk.gov.govuk.data.auth.AuthRepo

@Singleton
internal class ChatRepo @Inject constructor(
    private val chatApi: ChatApi,
    private val dataStore: ChatDataStore,
    private val configRepo: ConfigRepo,
    private val authRepo: AuthRepo
) {

    suspend fun removeLegacyChatIntroSeen(): Boolean = dataStore.removeLegacyChatIntroSeen()

    suspend fun getConversation(): ChatResult<Conversation>? {
        val conversationId = dataStore.conversationId()
        return if (conversationId != null) {
            safeChatApiCall(
                apiCall = { chatApi.getConversation(conversationId) },
                authRepo = authRepo
            )
        } else {
            null
        }
    }

    /**
     * Gets the page of questions before those already loaded.
     *
     * [earlierQuestionsUrl] is the relative url the api returns, e.g.
     * `/api/v1/conversation/{id}/questions?before={questionId}`. It isn't requested directly, as its
     * path is relative to the Chat service rather than our base url (which ends in a stage, e.g.
     * `/staging/`), so only its `before` cursor is used. If the cursor can't be found this is an
     * error, not the end of the conversation.
     */
    suspend fun getEarlierQuestions(
        conversationId: String,
        earlierQuestionsUrl: String
    ): ChatResult<ConversationQuestions> {
        val before = beforeCursor(earlierQuestionsUrl) ?: return ChatResult.Error()
        return safeChatApiCall(
            apiCall = { chatApi.getConversationQuestions(conversationId, before) },
            authRepo = authRepo
        )
    }

    suspend fun askQuestion(
        question: String,
        isSuggestedPrompt: Boolean = false
    ): ChatResult<AnsweredQuestion> {
        val requestBody = ConversationQuestionRequest(
            userQuestion = question,
            suggestedPrompt = if (isSuggestedPrompt) true else null
        )
        val conversationId = dataStore.conversationId()
        return if (conversationId != null) {
            updateConversation(
                conversationId = conversationId,
                requestBody = requestBody
            )
        } else {
            startConversation(requestBody)
        }
    }

    private suspend fun startConversation(
        requestBody: ConversationQuestionRequest
    ): ChatResult<AnsweredQuestion> {
        val result = safeChatApiCall(
            apiCall = { chatApi.startConversation(requestBody) },
            authRepo = authRepo
        )
        if (result is Success) {
            dataStore.saveConversationId(result.value.conversationId)
        }
        return result
    }

    private suspend fun updateConversation(
        conversationId: String,
        requestBody: ConversationQuestionRequest
    ): ChatResult<AnsweredQuestion> = safeChatApiCall(
        apiCall = { chatApi.updateConversation(conversationId, requestBody) },
        authRepo = authRepo
    )

    suspend fun giveFeedback(
        conversationId: String,
        answerId: String,
        reaction: String
    ): ChatResult<Unit> {
        val requestBody = AnswerFeedbackRequest(
            reaction = reaction
        )

        return safeChatApiCall(
            apiCall = { chatApi.giveFeedback(conversationId, answerId, requestBody) },
            authRepo = authRepo,
            onAlreadyGiven = { } // Feedback has already been given, to treat this as success
        )
    }

    suspend fun getAnswer(
        conversationId: String,
        questionId: String,
        wait: Double? = null
    ): ChatResult<Answer> {
        val pollInterval = wait ?: configRepo.chatPollIntervalSeconds

        while (true) {
            delay(pollInterval.seconds)

            val result = safeChatApiCall(
                apiCall = { chatApi.getAnswer(conversationId, questionId) },
                authRepo = authRepo
            )

            if (result !is AwaitingAnswer) {
                return result
            }
        }
    }

    suspend fun clearConversation() {
        dataStore.clearConversation()
    }

    suspend fun clear() {
        dataStore.clear()
    }
}

// Only used to resolve the relative url so its query can be read
private const val PLACEHOLDER_BASE_URL = "https://localhost/"
private const val BEFORE_QUERY_PARAMETER = "before"

private fun beforeCursor(
    url: String
): String? = PLACEHOLDER_BASE_URL.toHttpUrl()
    .resolve(url)
    ?.queryParameter(BEFORE_QUERY_PARAMETER)
    ?.takeIf { it.isNotBlank() }
