package uk.gov.govuk.chat

import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import uk.gov.govuk.analytics.AnalyticsClient
import uk.gov.govuk.chat.data.ChatRepo
import uk.gov.govuk.chat.data.remote.ChatResult
import uk.gov.govuk.chat.data.remote.model.Answer
import uk.gov.govuk.chat.data.remote.model.AnsweredQuestion
import uk.gov.govuk.chat.data.remote.model.Conversation
import uk.gov.govuk.chat.data.remote.model.ConversationQuestions
import uk.gov.govuk.config.data.ConfigRepo
import uk.gov.govuk.data.auth.AuthRepo

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelEarlierQuestionsTest {
    private val chatRepo = mockk<ChatRepo>(relaxed = true)
    private val authRepo = mockk<AuthRepo>(relaxed = true)
    private val analyticsClient = mockk<AnalyticsClient>(relaxed = true)
    private val configRepo = mockk<ConfigRepo>(relaxed = true)

    private val dispatcher = UnconfinedTestDispatcher()

    private lateinit var viewModel: ChatViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        coEvery { chatRepo.getConversation() } returns null
        clearAllMocks(answers = false)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // --- First page ---

    @Test
    fun `Given the first page has earlier questions, then earlier questions are available`() = runTest {
        givenChat(firstPage = conversation(ids = 51..100, earlierBefore = 51))

        assertEquals(
            EarlierQuestions.Available(conversationId = CONVERSATION_ID, url = earlierUrl(51)),
            state().earlierQuestions
        )
    }

    @Test
    fun `Given the first page has no earlier questions, then there are none`() = runTest {
        givenChat(firstPage = conversation(ids = 1..10, earlierBefore = null))

        assertEquals(EarlierQuestions.None, state().earlierQuestions)
    }

    @Test
    fun `Given there is no conversation, then there are no earlier questions and loading does nothing`() = runTest {
        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        assertEquals(EarlierQuestions.None, state().earlierQuestions)
        coVerify(exactly = 0) { chatRepo.getEarlierQuestions(any(), any()) }
    }

    @Test
    fun `Given there are no earlier questions, when loading earlier questions, then nothing is requested`() = runTest {
        givenChat(firstPage = conversation(ids = 1..10, earlierBefore = null))

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        coVerify(exactly = 0) { chatRepo.getEarlierQuestions(any(), any()) }
    }

    // --- Loading pages ---

    @Test
    fun `When loading earlier questions, then the earlier page is requested and shown as loading`() = runTest {
        givenChat(firstPage = conversation(ids = 51..100, earlierBefore = 51))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } coAnswers {
            delay(1000)
            ChatResult.Success(page(ids = 1..50, earlierBefore = null))
        }

        viewModel.loadEarlierQuestions()

        assertEquals(
            EarlierQuestions.Loading(conversationId = CONVERSATION_ID, url = earlierUrl(51), pagesLoaded = 0),
            state().earlierQuestions
        )
        coVerify(exactly = 1) { chatRepo.getEarlierQuestions(CONVERSATION_ID, earlierUrl(51)) }
    }

    @Test
    fun `When loading earlier questions, then sending a question and clearing the chat stay enabled`() = runTest {
        givenChat(firstPage = conversation(ids = 51..100, earlierBefore = 51))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } coAnswers {
            delay(1000)
            ChatResult.Success(page(ids = 1..50, earlierBefore = null))
        }

        viewModel.loadEarlierQuestions()

        assertIs<EarlierQuestions.Loading>(state().earlierQuestions)
        assertFalse(state().isLoading)
    }

    @Test
    fun `When earlier questions are loaded repeatedly while loading, then they are only requested once`() = runTest {
        givenChat(firstPage = conversation(ids = 51..100, earlierBefore = 51))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } coAnswers {
            delay(1000)
            ChatResult.Success(page(ids = 1..50, earlierBefore = null))
        }

        repeat(5) { viewModel.loadEarlierQuestions() }
        advanceUntilIdle()

        coVerify(exactly = 1) { chatRepo.getEarlierQuestions(any(), any()) }
    }

    @Test
    fun `Given several earlier pages, when each is loaded, then they are shown oldest first without duplicates until the end`() = runTest {
        givenChat(firstPage = conversation(ids = 101..150, earlierBefore = 101))
        coEvery { chatRepo.getEarlierQuestions(CONVERSATION_ID, earlierUrl(101)) } returns
            ChatResult.Success(page(ids = 51..100, earlierBefore = 51))
        // Overlaps the page after it, which shouldn't duplicate anything
        coEvery { chatRepo.getEarlierQuestions(CONVERSATION_ID, earlierUrl(51)) } returns
            ChatResult.Success(page(ids = 1..55, earlierBefore = null))

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        assertEquals(
            EarlierQuestions.Available(conversationId = CONVERSATION_ID, url = earlierUrl(51), pagesLoaded = 1),
            state().earlierQuestions
        )
        assertEquals(ids(51..150), state().chatEntries.keys.toList())

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        assertEquals(EarlierQuestions.End(pagesLoaded = 2), state().earlierQuestions)
        assertEquals(ids(1..150), state().chatEntries.keys.toList())
        assertEquals("Question 1", state().chatEntries.values.first().question)
        assertEquals("Answer 1", state().chatEntries.values.first().answer)
        assertFalse(state().chatEntries.values.any { it.shouldAnimate })

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        coVerify(exactly = 2) { chatRepo.getEarlierQuestions(any(), any()) }
    }

    // --- Failures ---

    @Test
    fun `Given the device is offline, when loading earlier questions, then the chat and cursor are kept`() = runTest {
        assertLoadFailureKeepsTheChat(ChatResult.DeviceOffline())
    }

    @Test
    fun `Given the rate limit is exceeded, when loading earlier questions, then the chat and cursor are kept`() = runTest {
        assertLoadFailureKeepsTheChat(ChatResult.RateLimitExceeded())
    }

    @Test
    fun `Given a server error, when loading earlier questions, then the chat and cursor are kept`() = runTest {
        assertLoadFailureKeepsTheChat(ChatResult.Error())
    }

    @Test
    fun `Given a validation error, when loading earlier questions, then the chat and cursor are kept`() = runTest {
        assertLoadFailureKeepsTheChat(ChatResult.ValidationError())
    }

    private suspend fun kotlinx.coroutines.test.TestScope.assertLoadFailureKeepsTheChat(
        failure: ChatResult<ConversationQuestions>
    ) {
        givenChat(firstPage = conversation(ids = 51..100, earlierBefore = 51))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } returns failure

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        val uiState = state()
        assertEquals(ids(51..100), uiState.chatEntries.keys.toList())
        assertEquals(
            EarlierQuestions.Available(
                conversationId = CONVERSATION_ID,
                url = earlierUrl(51),
                lastLoadFailed = true
            ),
            uiState.earlierQuestions
        )
        assertFalse(uiState.isLoading)
        assertFalse(uiState.isPiiError)
        // Not retried automatically
        coVerify(exactly = 1) { chatRepo.getEarlierQuestions(any(), any()) }
        verify(exactly = 0) { analyticsClient.chatEarlierQuestionsLoadedEvent() }

        // The next attempt asks for the same page
        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        coVerify(exactly = 2) { chatRepo.getEarlierQuestions(CONVERSATION_ID, earlierUrl(51)) }
    }

    @Test
    fun `Given a load failed, when the next load succeeds, then the page is shown and logged once`() = runTest {
        givenChat(firstPage = conversation(ids = 51..100, earlierBefore = 51))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } returns
            ChatResult.DeviceOffline() andThen
            ChatResult.Success(page(ids = 1..50, earlierBefore = null))

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()
        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        assertEquals(ids(1..100), state().chatEntries.keys.toList())
        assertEquals(EarlierQuestions.End(pagesLoaded = 1), state().earlierQuestions)
        verify(exactly = 1) { analyticsClient.chatEarlierQuestionsLoadedEvent() }
    }

    @Test
    fun `Given the first earlier page is not found, then there are no earlier questions and none are requested again`() = runTest {
        givenChat(firstPage = conversation(ids = 51..100, earlierBefore = 51))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } returns ChatResult.NotFound()

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()
        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        assertEquals(EarlierQuestions.None, state().earlierQuestions)
        assertEquals(ids(51..100), state().chatEntries.keys.toList())
        coVerify(exactly = 1) { chatRepo.getEarlierQuestions(any(), any()) }
        verify(exactly = 0) { analyticsClient.chatEarlierQuestionsLoadedEvent() }
    }

    @Test
    fun `Given an earlier page was loaded, when the next is not found, then it's the end of the conversation`() = runTest {
        givenChat(firstPage = conversation(ids = 101..150, earlierBefore = 101))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } returns
            ChatResult.Success(page(ids = 51..100, earlierBefore = 51)) andThen
            ChatResult.NotFound()

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()
        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        assertEquals(EarlierQuestions.End(pagesLoaded = 1), state().earlierQuestions)
        assertEquals(ids(51..150), state().chatEntries.keys.toList())
        verify(exactly = 1) { analyticsClient.chatEarlierQuestionsLoadedEvent() }
    }

    @Test
    fun `Given an auth error, when loading earlier questions, then the user is signed out without a chat error`() = runTest {
        givenChat(firstPage = conversation(ids = 51..100, earlierBefore = 51))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } returns ChatResult.AuthError()

        val authErrors = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.authError.toList(authErrors)
        }

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        coVerify { authRepo.clear() }
        assertEquals(1, authErrors.size)
        assertEquals(ids(51..100), state().chatEntries.keys.toList())
        assertEquals(
            EarlierQuestions.Available(conversationId = CONVERSATION_ID, url = earlierUrl(51)),
            state().earlierQuestions
        )
        verify(exactly = 0) { analyticsClient.chatEarlierQuestionsLoadedEvent() }
    }

    // --- Resume ---

    @Test
    fun `Given an earlier page was loaded, when resumed, then the earlier page and cursor are kept`() = runTest {
        givenChat(firstPage = conversation(ids = 101..150, earlierBefore = 101))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } returns
            ChatResult.Success(page(ids = 51..100, earlierBefore = 51))
        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        viewModel.onPause()
        viewModel.onResume()
        advanceUntilIdle()

        assertEquals(ids(51..150), state().chatEntries.keys.toList())
        assertEquals(
            EarlierQuestions.Available(conversationId = CONVERSATION_ID, url = earlierUrl(51), pagesLoaded = 1),
            state().earlierQuestions
        )
    }

    @Test
    fun `Given an earlier page was loaded, when resumed with newer questions, then the refreshed questions follow the earlier ones`() =
        runTest {
            givenChat(firstPage = conversation(ids = 101..150, earlierBefore = 101))
            coEvery { chatRepo.getEarlierQuestions(any(), any()) } returns
                ChatResult.Success(page(ids = 51..100, earlierBefore = 51))
            viewModel.loadEarlierQuestions()
            advanceUntilIdle()

            // Two questions were asked elsewhere, and an answer was updated
            coEvery { chatRepo.getConversation() } returns ChatResult.Success(
                conversation(ids = 103..152, earlierBefore = 103, answerPrefix = "Updated answer")
            )
            viewModel.onResume()
            advanceUntilIdle()

            assertEquals(ids(51..152), state().chatEntries.keys.toList())
            assertEquals("Answer 102", state().chatEntries["question102"]?.answer)
            assertEquals("Updated answer 103", state().chatEntries["question103"]?.answer)
            assertEquals(
                EarlierQuestions.Available(conversationId = CONVERSATION_ID, url = earlierUrl(51), pagesLoaded = 1),
                state().earlierQuestions
            )
        }

    @Test
    fun `Given a different conversation, when resumed, then it replaces the chat and its cursor`() = runTest {
        givenChat(firstPage = conversation(ids = 101..150, earlierBefore = 101))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } returns
            ChatResult.Success(page(ids = 51..100, earlierBefore = 51))
        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        coEvery { chatRepo.getConversation() } returns ChatResult.Success(
            conversation(ids = 1..3, earlierBefore = 1, conversationId = "other")
        )
        viewModel.onResume()
        advanceUntilIdle()

        assertEquals(ids(1..3), state().chatEntries.keys.toList())
        assertEquals(
            EarlierQuestions.Available(conversationId = "other", url = earlierUrl(1, "other")),
            state().earlierQuestions
        )
    }

    @Test
    fun `Given a load is in progress, when the conversation is replaced, then the late page is discarded`() = runTest {
        givenChat(firstPage = conversation(ids = 101..150, earlierBefore = 101))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } coAnswers {
            delay(1000)
            ChatResult.Success(page(ids = 51..100, earlierBefore = 51))
        }
        viewModel.loadEarlierQuestions()

        coEvery { chatRepo.getConversation() } returns ChatResult.Success(
            conversation(ids = 1..3, earlierBefore = null, conversationId = "other")
        )
        viewModel.onResume()
        advanceUntilIdle()

        assertEquals(ids(1..3), state().chatEntries.keys.toList())
        assertEquals(EarlierQuestions.None, state().earlierQuestions)
        verify(exactly = 0) { analyticsClient.chatEarlierQuestionsLoadedEvent() }
    }

    @Test
    fun `Given a load is in progress, when paused and resumed, then it still loads and is logged once`() = runTest {
        givenChat(firstPage = conversation(ids = 101..150, earlierBefore = 101))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } coAnswers {
            delay(1000)
            ChatResult.Success(page(ids = 51..100, earlierBefore = 51))
        }
        viewModel.loadEarlierQuestions()

        viewModel.onPause()
        viewModel.onResume()

        // The refresh keeps the load in progress
        assertIs<EarlierQuestions.Loading>(state().earlierQuestions)

        advanceUntilIdle()

        assertEquals(ids(51..150), state().chatEntries.keys.toList())
        assertEquals(
            EarlierQuestions.Available(conversationId = CONVERSATION_ID, url = earlierUrl(51), pagesLoaded = 1),
            state().earlierQuestions
        )
        coVerify(exactly = 1) { chatRepo.getEarlierQuestions(any(), any()) }
        verify(exactly = 1) { analyticsClient.chatEarlierQuestionsLoadedEvent() }
    }

    @Test
    fun `Given a load failed, when resumed, then it can be tried again without a scroll`() = runTest {
        givenChat(firstPage = conversation(ids = 51..100, earlierBefore = 51))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } returns ChatResult.DeviceOffline()
        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        viewModel.onPause()
        viewModel.onResume()
        advanceUntilIdle()

        assertEquals(
            EarlierQuestions.Available(conversationId = CONVERSATION_ID, url = earlierUrl(51)),
            state().earlierQuestions
        )
        assertEquals(ids(51..100), state().chatEntries.keys.toList())
        // Resuming doesn't retry by itself
        coVerify(exactly = 1) { chatRepo.getEarlierQuestions(any(), any()) }
    }

    // --- Clearing ---

    @Test
    fun `Given a load is in progress, when the chat is cleared, then the late page is never shown`() = runTest {
        givenChat(firstPage = conversation(ids = 51..100, earlierBefore = 51))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } coAnswers {
            delay(1000)
            ChatResult.Success(page(ids = 1..50, earlierBefore = null))
        }
        viewModel.loadEarlierQuestions()

        viewModel.clearConversation()
        advanceUntilIdle()

        assertTrue(state().chatEntries.isEmpty())
        assertEquals(EarlierQuestions.None, state().earlierQuestions)
        verify(exactly = 0) { analyticsClient.chatEarlierQuestionsLoadedEvent() }
    }

    @Test
    fun `Given a load failed, when the chat is cleared, then there are no earlier questions to load`() = runTest {
        givenChat(firstPage = conversation(ids = 51..100, earlierBefore = 51))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } returns ChatResult.DeviceOffline()
        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        viewModel.clearConversation()
        advanceUntilIdle()
        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        assertTrue(state().chatEntries.isEmpty())
        assertEquals(EarlierQuestions.None, state().earlierQuestions)
        coVerify(exactly = 1) { chatRepo.getEarlierQuestions(any(), any()) }
    }

    // --- Chatting while loading ---

    @Test
    fun `Given a load is in progress, when a question is asked, answered and given feedback, then all of it is kept`() = runTest {
        givenChat(firstPage = conversation(ids = 51..100, earlierBefore = 51))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } coAnswers {
            delay(10_000)
            ChatResult.Success(page(ids = 1..50, earlierBefore = null))
        }
        givenAQuestionIsAnswered()

        viewModel.loadEarlierQuestions()
        askAQuestionAndGiveFeedback()

        assertIs<EarlierQuestions.Loading>(state().earlierQuestions)

        advanceUntilIdle()

        assertEquals(ids(1..100) + "new", state().chatEntries.keys.toList())
        assertEquals("New answer", state().chatEntries["new"]?.answer)
        assertEquals("positive", state().chatEntries["new"]?.feedbackReaction)
        assertFalse(state().isLoading)
        verify(exactly = 1) { analyticsClient.chatEarlierQuestionsLoadedEvent() }
    }

    @Test
    fun `Given a load failed, when a question is asked, answered and given feedback, then it works as normal`() = runTest {
        givenChat(firstPage = conversation(ids = 51..100, earlierBefore = 51))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } returns ChatResult.DeviceOffline()
        givenAQuestionIsAnswered()

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()
        askAQuestionAndGiveFeedback()
        advanceUntilIdle()

        assertEquals(ids(51..100) + "new", state().chatEntries.keys.toList())
        assertEquals("New answer", state().chatEntries["new"]?.answer)
        assertEquals("positive", state().chatEntries["new"]?.feedbackReaction)
        assertFalse(state().isLoading)
        assertEquals(
            EarlierQuestions.Available(
                conversationId = CONVERSATION_ID,
                url = earlierUrl(51),
                lastLoadFailed = true
            ),
            state().earlierQuestions
        )
    }

    // --- Analytics ---

    @Test
    fun `Loading the first page and refreshing it don't log earlier questions loaded`() = runTest {
        givenChat(firstPage = conversation(ids = 51..100, earlierBefore = 51))

        viewModel.onResume()
        advanceUntilIdle()

        verify(exactly = 0) { analyticsClient.chatEarlierQuestionsLoadedEvent() }
    }

    @Test
    fun `Each earlier page loaded logs earlier questions loaded once`() = runTest {
        givenChat(firstPage = conversation(ids = 101..150, earlierBefore = 101))
        coEvery { chatRepo.getEarlierQuestions(any(), any()) } returns
            ChatResult.Success(page(ids = 51..100, earlierBefore = 51)) andThen
            ChatResult.Success(page(ids = 1..50, earlierBefore = null))

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()
        verify(exactly = 1) { analyticsClient.chatEarlierQuestionsLoadedEvent() }

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()
        verify(exactly = 2) { analyticsClient.chatEarlierQuestionsLoadedEvent() }
    }

    private suspend fun kotlinx.coroutines.test.TestScope.givenChat(
        firstPage: Conversation
    ) {
        coEvery { chatRepo.getConversation() } returns ChatResult.Success(firstPage)
        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()
    }

    private fun givenAQuestionIsAnswered() {
        coEvery { chatRepo.askQuestion(any(), any()) } returns ChatResult.Success(
            AnsweredQuestion(
                id = "new",
                answer = null,
                conversationId = CONVERSATION_ID,
                createdAt = "",
                message = "New question"
            )
        )
        coEvery { chatRepo.getAnswer(CONVERSATION_ID, "new", any()) } returns ChatResult.Success(
            answer(id = "newAnswer", message = "New answer")
        )
        coEvery { chatRepo.giveFeedback(any(), any(), any()) } returns ChatResult.Success(Unit)
    }

    private fun askAQuestionAndGiveFeedback() {
        assertTrue(viewModel.onSubmit("New question", isSuggestedPrompt = false))
        viewModel.onFeedbackGiven(CONVERSATION_ID, "newAnswer", "positive")
    }

    private fun state() = viewModel.uiState.value as ChatUiState.Default

    private fun ids(
        range: IntRange
    ) = range.map { "question$it" }

    private fun earlierUrl(
        before: Int,
        conversationId: String = CONVERSATION_ID
    ) = "/api/v1/conversation/$conversationId/questions?before=question$before"

    private fun answer(
        id: String,
        message: String
    ) = Answer(
        id = id,
        createdAt = "",
        feedbackUrl = null,
        feedback = null,
        message = message,
        status = "answered",
        sources = null
    )

    private fun answeredQuestions(
        ids: IntRange,
        conversationId: String,
        answerPrefix: String = "Answer"
    ) = ids.map { number ->
        AnsweredQuestion(
            id = "question$number",
            answer = answer(id = "answer$number", message = "$answerPrefix $number"),
            conversationId = conversationId,
            createdAt = "",
            message = "Question $number"
        )
    }

    private fun conversation(
        ids: IntRange,
        earlierBefore: Int?,
        conversationId: String = CONVERSATION_ID,
        answerPrefix: String = "Answer"
    ) = Conversation(
        id = conversationId,
        answeredQuestions = answeredQuestions(ids, conversationId, answerPrefix),
        createdAt = "",
        pendingQuestion = null,
        earlierQuestionsUrl = earlierBefore?.let { earlierUrl(it, conversationId) }
    )

    private fun page(
        ids: IntRange,
        earlierBefore: Int?
    ) = ConversationQuestions(
        questions = answeredQuestions(ids, CONVERSATION_ID),
        earlierQuestionsUrl = earlierBefore?.let { earlierUrl(it) }
    )

    private companion object {
        const val CONVERSATION_ID = "conversation"
    }
}
