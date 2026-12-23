package uk.gov.govuk.chat.data

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import uk.gov.govuk.chat.data.local.ChatDataStore
import uk.gov.govuk.chat.data.remote.ChatApi
import uk.gov.govuk.chat.data.remote.ChatResult.AuthError
import uk.gov.govuk.chat.data.remote.ChatResult.DeviceOffline
import uk.gov.govuk.chat.data.remote.ChatResult.Error
import uk.gov.govuk.chat.data.remote.ChatResult.NotFound
import uk.gov.govuk.chat.data.remote.ChatResult.RateLimitExceeded
import uk.gov.govuk.chat.data.remote.ChatResult.Success
import uk.gov.govuk.chat.data.remote.model.Answer
import uk.gov.govuk.chat.data.remote.model.AnswerFeedbackRequest
import uk.gov.govuk.chat.data.remote.model.AnsweredQuestion
import uk.gov.govuk.chat.data.remote.model.ConversationQuestionRequest
import uk.gov.govuk.chat.data.remote.model.ConversationQuestions
import uk.gov.govuk.config.data.ConfigRepo
import uk.gov.govuk.data.auth.AuthRepo

class ChatRepoTest {

    private val chatApi = mockk<ChatApi>(relaxed = true)
    private val dataStore = mockk<ChatDataStore>(relaxed = true)
    private val configRepo = mockk<ConfigRepo>(relaxed = true)
    private val authRepo = mockk<AuthRepo>(relaxed = true)
    private val questionResponse = mockk<Response<AnsweredQuestion>>(relaxed = true)
    private val answeredQuestion = mockk<AnsweredQuestion>(relaxed = true)
    private val answerResponse = mockk<Response<Answer>>(relaxed = true)
    private val answer = mockk<Answer>(relaxed = true)
    private val feedbackResponse = mockk<Response<Unit>>(relaxed = true)
    private val questionsResponse = mockk<Response<ConversationQuestions>>(relaxed = true)
    private val conversationQuestions = mockk<ConversationQuestions>(relaxed = true)

    private lateinit var chatRepo: ChatRepo

    @Before
    fun setup() {
        chatRepo = ChatRepo(chatApi, dataStore, configRepo, authRepo)
    }

    @Test
    fun `Get conversation returns null when there is no conversation id`() = runTest {
        coEvery { dataStore.conversationId() } returns null

        assertNull(chatRepo.getConversation())
    }

    @Test
    fun `Get conversation performs API call when there is a conversation id`() = runTest {
        coEvery { dataStore.conversationId() } returns "123"

        chatRepo.getConversation()

        coVerify {
            chatApi.getConversation("123")
        }
    }

    @Test
    fun `Ask question updates existing conversation`() = runTest {
        coEvery { dataStore.conversationId() } returns "123"

        chatRepo.askQuestion("question")

        coVerify {
            chatApi.updateConversation(
                "123",
                ConversationQuestionRequest("question")
            )
        }

        coVerify(exactly = 0) {
            chatApi.startConversation(any())
        }
    }

    @Test
    fun `Ask question creates a new conversation and persists id`() = runTest {
        coEvery { dataStore.conversationId() } returns null
        coEvery { chatApi.startConversation(any()) } returns questionResponse
        coEvery { questionResponse.isSuccessful } returns true
        coEvery { questionResponse.body() } returns answeredQuestion
        coEvery { answeredQuestion.conversationId } returns "123"

        chatRepo.askQuestion("question")

        coVerify {
            chatApi.startConversation(
                ConversationQuestionRequest("question")
            )
            dataStore.saveConversationId("123")
        }

        coVerify(exactly = 0) {
            chatApi.updateConversation(any(), any())
        }
    }

    @Test
    fun `Ask question with suggestedPrompt creates a new conversation with suggestedPrompt`() = runTest {
        coEvery { dataStore.conversationId() } returns null
        coEvery { chatApi.startConversation(any()) } returns questionResponse
        coEvery { questionResponse.isSuccessful } returns true
        coEvery { questionResponse.body() } returns answeredQuestion
        coEvery { answeredQuestion.conversationId } returns "123"

        chatRepo.askQuestion("question", isSuggestedPrompt = true)

        coVerify {
            chatApi.startConversation(
                ConversationQuestionRequest("question", suggestedPrompt = true)
            )
        }

        coVerify(exactly = 0) {
            chatApi.updateConversation(any(), any())
        }
    }

    @Test
    fun `Ask question with suggestedPrompt updates existing conversation with suggestedPrompt`() = runTest {
        coEvery { dataStore.conversationId() } returns "123"

        chatRepo.askQuestion("question", isSuggestedPrompt = true)

        coVerify {
            chatApi.updateConversation(
                "123",
                ConversationQuestionRequest("question", suggestedPrompt = true)
            )
        }

        coVerify(exactly = 0) {
            chatApi.startConversation(any())
        }
    }

    @Test
    fun `Get answer retries and returns answer when api returns an answer`() = runTest {
        coEvery { chatApi.getAnswer(any(), any()) } returns answerResponse
        every { answerResponse.isSuccessful } returns true
        every { answerResponse.code() } returns 202 andThen 202 andThen 200
        every { answerResponse.body() } returns answer

        val expected = Success(answer)

        assertEquals(expected, chatRepo.getAnswer("123", "abc", wait = 1.0))
    }

    @Test
    fun `Get answer retries and returns error when api returns an error`() = runTest {
        coEvery { chatApi.getAnswer(any(), any()) } returns answerResponse
        every { answerResponse.isSuccessful } returns true andThen false
        every { answerResponse.code() } returns 202 andThen 202 andThen 404

        val result = chatRepo.getAnswer("123", "abc", wait = 1.0)

        assertTrue(result is NotFound)
    }

    @Test
    fun `Given a conversation id, when cleared the conversation id is removed`() = runTest {
        coEvery { dataStore.conversationId() } returns "123"

        chatRepo.getConversation()

        coVerify {
            chatApi.getConversation("123")
        }

        chatRepo.clearConversation()

        coVerify {
            dataStore.clearConversation()
        }

        coEvery { dataStore.conversationId() } returns null

        assertNull(chatRepo.getConversation())
    }

    @Test
    fun `Remove legacy chat intro seen delegates to the data store`() = runTest {
        coEvery { dataStore.removeLegacyChatIntroSeen() } returns true

        assertTrue(chatRepo.removeLegacyChatIntroSeen())

        coVerify {
            dataStore.removeLegacyChatIntroSeen()
        }
    }

    @Test
    fun `Clear the data store`() = runTest {
        chatRepo.clear()

        coVerify {
            dataStore.clear()
        }
    }

    @Test
    fun `Give feedback calls API with reaction and returns success`() = runTest {
        coEvery { chatApi.giveFeedback(any(), any(), any()) } returns feedbackResponse
        every { feedbackResponse.isSuccessful } returns true
        every { feedbackResponse.code() } returns 201
        every { feedbackResponse.body() } returns Unit

        val result = chatRepo.giveFeedback("123", "abc", "positive")

        coVerify {
            chatApi.giveFeedback(
                conversationId = "123",
                answerId = "abc",
                requestBody = AnswerFeedbackRequest(reaction = "positive")
            )
        }
        assertEquals(Success(Unit), result)
    }

    @Test
    fun `Give feedback returns success when feedback has already been given`() = runTest {
        coEvery { chatApi.giveFeedback(any(), any(), any()) } returns feedbackResponse
        every { feedbackResponse.isSuccessful } returns false
        every { feedbackResponse.code() } returns 409

        val result = chatRepo.giveFeedback("123", "abc", "positive")

        assertEquals(Success(Unit), result)
    }

    @Test
    fun `Give feedback returns error when API returns an error`() = runTest {
        coEvery { chatApi.giveFeedback(any(), any(), any()) } returns feedbackResponse
        every { feedbackResponse.isSuccessful } returns false
        every { feedbackResponse.code() } returns 404

        val result = chatRepo.giveFeedback("123", "abc", "positive")

        assertTrue(result is NotFound)
    }

    @Test
    fun `Get earlier questions requests the page before the cursor in the earlier questions url`() = runTest {
        givenEarlierQuestionsResponse(code = 200)

        val result = chatRepo.getEarlierQuestions(
            conversationId = "123",
            earlierQuestionsUrl = "/api/v1/conversation/123/questions?before=abc"
        )

        coVerify {
            chatApi.getConversationQuestions("123", "abc")
        }
        assertEquals(Success(conversationQuestions), result)
    }

    @Test
    fun `Get earlier questions uses the given conversation id, not the stored one`() = runTest {
        coEvery { dataStore.conversationId() } returns "456"
        givenEarlierQuestionsResponse(code = 200)

        chatRepo.getEarlierQuestions(
            conversationId = "123",
            earlierQuestionsUrl = "/api/v1/conversation/123/questions?before=abc"
        )

        coVerify(exactly = 1) {
            chatApi.getConversationQuestions("123", "abc")
        }
    }

    @Test
    fun `Get earlier questions reads the cursor from an absolute earlier questions url`() = runTest {
        givenEarlierQuestionsResponse(code = 200)

        chatRepo.getEarlierQuestions(
            conversationId = "123",
            earlierQuestionsUrl = "https://chat.example/api/v1/conversation/123/questions?after=xyz&before=abc"
        )

        coVerify {
            chatApi.getConversationQuestions("123", "abc")
        }
    }

    @Test
    fun `Get earlier questions returns an error without calling the api when the url has no before cursor`() = runTest {
        val result = chatRepo.getEarlierQuestions(
            conversationId = "123",
            earlierQuestionsUrl = "/api/v1/conversation/123/questions?after=abc"
        )

        assertIs<Error<ConversationQuestions>>(result)
        coVerify(exactly = 0) {
            chatApi.getConversationQuestions(any(), any())
        }
    }

    @Test
    fun `Get earlier questions returns an error without calling the api when the before cursor is blank`() = runTest {
        val result = chatRepo.getEarlierQuestions(
            conversationId = "123",
            earlierQuestionsUrl = "/api/v1/conversation/123/questions?before="
        )

        assertIs<Error<ConversationQuestions>>(result)
        coVerify(exactly = 0) {
            chatApi.getConversationQuestions(any(), any())
        }
    }

    @Test
    fun `Get earlier questions returns an error without calling the api when the url is empty`() = runTest {
        val result = chatRepo.getEarlierQuestions(
            conversationId = "123",
            earlierQuestionsUrl = ""
        )

        assertIs<Error<ConversationQuestions>>(result)
        coVerify(exactly = 0) {
            chatApi.getConversationQuestions(any(), any())
        }
    }

    @Test
    fun `Get earlier questions returns an error without calling the api when the url is malformed`() = runTest {
        val result = chatRepo.getEarlierQuestions(
            conversationId = "123",
            earlierQuestionsUrl = "http://[not a url/questions?before=abc"
        )

        assertIs<Error<ConversationQuestions>>(result)
        coVerify(exactly = 0) {
            chatApi.getConversationQuestions(any(), any())
        }
    }

    @Test
    fun `Get earlier questions returns not found when the api returns 404`() = runTest {
        givenEarlierQuestionsResponse(code = 404)

        assertIs<NotFound<ConversationQuestions>>(getEarlierQuestions())
    }

    @Test
    fun `Get earlier questions returns rate limit exceeded when the api returns 429`() = runTest {
        givenEarlierQuestionsResponse(code = 429)

        assertIs<RateLimitExceeded<ConversationQuestions>>(getEarlierQuestions())
    }

    @Test
    fun `Get earlier questions returns an error when the api returns a server error`() = runTest {
        givenEarlierQuestionsResponse(code = 500)

        assertIs<Error<ConversationQuestions>>(getEarlierQuestions())
    }

    @Test
    fun `Get earlier questions returns an auth error when the api returns 403 and the tokens cannot be refreshed`() = runTest {
        givenEarlierQuestionsResponse(code = 403)
        coEvery { authRepo.refreshTokens() } returns false

        assertIs<AuthError<ConversationQuestions>>(getEarlierQuestions())
    }

    @Test
    fun `Get earlier questions returns device offline when the request fails`() = runTest {
        coEvery { chatApi.getConversationQuestions(any(), any()) } throws IOException()

        assertIs<DeviceOffline<ConversationQuestions>>(getEarlierQuestions())
    }

    private fun givenEarlierQuestionsResponse(
        code: Int
    ) {
        coEvery { chatApi.getConversationQuestions(any(), any()) } returns questionsResponse
        every { questionsResponse.isSuccessful } returns (code in 200..299)
        every { questionsResponse.code() } returns code
        every { questionsResponse.body() } returns if (code in 200..299) conversationQuestions else null
    }

    private suspend fun getEarlierQuestions() = chatRepo.getEarlierQuestions(
        conversationId = "123",
        earlierQuestionsUrl = "/api/v1/conversation/123/questions?before=abc"
    )
}
