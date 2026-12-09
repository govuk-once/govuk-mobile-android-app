package uk.gov.govuk.chat.data

import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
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

    val isChatIntroSeen: Flow<Boolean> = dataStore.isChatIntroSeen

    suspend fun saveChatIntroSeen() {
        dataStore.saveChatIntroSeen()
    }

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
     * Fetches the page of questions that precede those already loaded.
     *
     * [earlierQuestionsUrl] is the relative URL returned by the API (e.g.
     * `/api/v1/conversation/{id}/questions?before={questionId}`). It is not followed directly
     * because its path is relative to the Chat service root rather than our API gateway base URL
     * (which carries an environment prefix such as `/staging/`), so only the `before` cursor is
     * taken from it.
     */
    suspend fun getEarlierQuestions(
        earlierQuestionsUrl: String
    ): ChatResult<ConversationQuestions> {
        val conversationId = dataStore.conversationId()
        val before = beforeCursor(earlierQuestionsUrl)
        return if (conversationId != null && before != null) {
            safeChatApiCall(
                apiCall = { chatApi.getQuestions(conversationId, before) },
                authRepo = authRepo
            )
        } else {
            ChatResult.Error()
        }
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

// Only used to resolve relative URLs so their query parameters can be read
private const val PLACEHOLDER_BASE_URL = "https://localhost/"
private const val BEFORE_QUERY_PARAM = "before"

private fun beforeCursor(url: String): String? =
    PLACEHOLDER_BASE_URL.toHttpUrl()
        .resolve(url)
        ?.queryParameter(BEFORE_QUERY_PARAM)
        ?.takeIf { it.isNotBlank() }
