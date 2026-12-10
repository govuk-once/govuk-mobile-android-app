package uk.gov.govuk.chat

import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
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
import uk.gov.govuk.analytics.data.local.model.EcommerceEvent
import uk.gov.govuk.chat.data.ChatRepo
import uk.gov.govuk.chat.data.remote.ChatResult
import uk.gov.govuk.chat.data.remote.model.Answer
import uk.gov.govuk.chat.data.remote.model.AnsweredQuestion
import uk.gov.govuk.chat.data.remote.model.Conversation
import uk.gov.govuk.chat.data.remote.model.Feedback
import uk.gov.govuk.chat.data.remote.model.PendingQuestion
import uk.gov.govuk.chat.data.remote.model.Source
import uk.gov.govuk.chat.domain.Analytics
import uk.gov.govuk.config.data.ConfigRepo
import uk.gov.govuk.data.auth.AuthRepo

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    private val chatRepo = mockk<ChatRepo>(relaxed = true)
    private val authRepo = mockk<AuthRepo>(relaxed = true)
    private val conversation = mockk<Conversation>(relaxed = true)
    private val pendingQuestion = mockk<PendingQuestion>(relaxed = true)
    private val question = mockk<AnsweredQuestion>(relaxed = true)
    private val analyticsClient = mockk<AnalyticsClient>(relaxed = true)
    private val configRepo = mockk<ConfigRepo>(relaxed = true)

    private val dispatcher = UnconfinedTestDispatcher()

    private lateinit var viewModel: ChatViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)

        // Default set up that works for most tests
        coEvery { chatRepo.getConversation() } returns null

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        clearAllMocks()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `Init does not emit conversation if there is no conversation`() = runTest {
        coEvery { chatRepo.getConversation() } returns null

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        val uiState = viewModel.uiState.value as ChatUiState.Default

        assertFalse(uiState.isLoading)
        assertTrue(uiState.chatEntries.isEmpty())

        coVerify(exactly = 0) {
            chatRepo.getAnswer(any(), any(), any())
        }
    }

    @Test
    fun `Load conversation emits conversation if there is a conversation`() = runTest {
        val conversation = Conversation(
            id = "123",
            answeredQuestions =
            listOf(
                AnsweredQuestion(
                    "abc",
                    uk.gov.govuk.chat.data.remote.model.Answer(
                        "",
                        "",
                        null,
                        null,
                        "Answer 1",
                        "",
                        listOf(
                            Source(
                                "url",
                                "title"
                            )
                        )
                    ),
                    "",
                    "",
                    "Question 1"

                )
            ),
            "",
            null
        )

        coEvery { chatRepo.getConversation() } coAnswers {
            delay(100)
            ChatResult.Success(conversation)
        }

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        val chatEntries = uiState.chatEntries
        val chatEntry = chatEntries["abc"]
        val question = chatEntry?.question
        val answer = chatEntry?.answer

        assertFalse(uiState.isLoading)
        assertEquals("Question 1", question)
        assertEquals("Answer 1", answer)
        assertEquals("[title](url)", chatEntry?.sources?.first())

        coVerify(exactly = 0) {
            chatRepo.getAnswer(any(), any(), any())
        }
    }

    @Test
    fun `Load conversation emits error`() = runTest {
        coEvery { chatRepo.getConversation() } coAnswers {
            delay(100)
            ChatResult.Error()
        }

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        advanceUntilIdle()

        assertEquals(ChatUiState.Error(false), viewModel.uiState.value)

        coVerify(exactly = 0) {
            chatRepo.getAnswer(any(), any(), any())
        }
    }

    @Test
    fun `Load conversation emits retryable error`() = runTest {
        coEvery { chatRepo.getConversation() } coAnswers {
            delay(100)
            ChatResult.NotFound()
        }

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        advanceUntilIdle()

        assertEquals(ChatUiState.Error(true), viewModel.uiState.value)

        coVerify(exactly = 0) {
            chatRepo.getAnswer(any(), any(), any())
        }
    }

    @Test
    fun `Load conversation emits auth error`() = runTest {
        coEvery { chatRepo.getConversation() } coAnswers {
            delay(100)
            ChatResult.AuthError()
        }

        var authError = false
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.authError.collect {
                authError = true
            }
        }

        viewModel.loadConversation()

        advanceUntilIdle()

        assertTrue(authError)
    }

    @Test
    fun `Load conversation gets answer if there is a pending question`() = runTest {
        coEvery { chatRepo.getConversation() } coAnswers {
            delay(100)
            ChatResult.Success(conversation)
        }

        every { conversation.pendingQuestion } returns pendingQuestion

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        advanceUntilIdle()

        coVerify {
            chatRepo.getAnswer(any(), any())
        }
    }

    @Test
    fun `Clear conversation`() = runTest {
        val uiStates = mutableListOf<ChatUiState?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.toList(uiStates)
        }

        viewModel.clearConversation()

        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default

        assertFalse(uiState.isLoading)
        assertTrue(uiState.chatEntries.isEmpty())
    }

    @Test
    fun `On Submit emits PII error`() = runTest {
        viewModel.onSubmit("test@email.com", isSuggestedPrompt = false)

        val uiState = viewModel.uiState.value as ChatUiState.Default

        assertFalse(uiState.isLoading)
        assertTrue(uiState.isPiiError)

        coVerify(exactly = 0) {
            chatRepo.askQuestion(any())
            chatRepo.getAnswer(any(), any(), any())
        }
    }

    @Test
    fun `Submit emits question`() = runTest {
        val question = AnsweredQuestion(
            "abc",
            Answer(
                "",
                "",
                null,
                null,
                "",
                "",
                null
            ),
            "",
            "",
            "Question 1"
        )

        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(100)
            ChatResult.Success(question)
        }

        val uiStates = mutableListOf<ChatUiState?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.toList(uiStates)
        }

        viewModel.onSubmit("    First Question   ", isSuggestedPrompt = false)

        coVerify { chatRepo.askQuestion("First Question") }

        advanceUntilIdle()

        val loadingState = uiStates[1] as ChatUiState.Default

        assertTrue(loadingState.isLoading)
        assertEquals("First Question", loadingState.pendingQuestion)
        assertEquals(0, loadingState.chatEntries.size)

        val finalState = uiStates.last() as ChatUiState.Default
        val chatEntries = finalState.chatEntries
        val chatEntry = chatEntries["abc"]

        assertEquals("Question 1", chatEntry?.question)
    }

    @Test
    fun `Submit emits answer`() = runTest {
        val question = AnsweredQuestion(
            "abc",
            Answer(
                "",
                "",
                null,
                null,
                "",
                "",
                null
            ),
            "",
            "",
            "Question 1"
        )

        val answer = Answer(
            "",
            "",
            null,
            null,
            "Answer 1",
            "",
            listOf(
                Source(
                    "url",
                    "title"
                )
            )
        )

        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(100)
            ChatResult.Success(question)
        }

        coEvery { chatRepo.getAnswer(any(), any()) } returns ChatResult.Success(answer)

        val uiStates = mutableListOf<ChatUiState?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.toList(uiStates)
        }

        viewModel.onSubmit("First Question", isSuggestedPrompt = false)

        advanceUntilIdle()

        val loadingState = uiStates[1] as ChatUiState.Default

        assertTrue(loadingState.isLoading)
        assertEquals("First Question", loadingState.pendingQuestion)
        assertEquals(0, loadingState.chatEntries.size)

        val finalState = uiStates.last() as ChatUiState.Default
        val chatEntries = finalState.chatEntries
        val chatEntry = chatEntries["abc"]

        assertFalse(finalState.isLoading)
        assertEquals("Question 1", chatEntry?.question)
        assertEquals("Answer 1", chatEntry?.answer)
        assertEquals("[title](url)", chatEntry?.sources?.first())
    }

    @Test
    fun `Submit emits question PII error`() = runTest {
        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(100)
            ChatResult.ValidationError()
        }

        val uiStates = mutableListOf<ChatUiState?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.toList(uiStates)
        }

        viewModel.onSubmit("First Question", isSuggestedPrompt = false)

        advanceUntilIdle()

        val loadingState = uiStates[1] as ChatUiState.Default

        assertTrue(loadingState.isLoading)
        assertEquals("First Question", loadingState.pendingQuestion)
        assertEquals(0, loadingState.chatEntries.size)

        val finalState = uiStates.last() as ChatUiState.Default

        assertFalse(finalState.isLoading)
        assertTrue(finalState.chatEntries.isEmpty())
        assertTrue(finalState.isPiiError)

        coVerify(exactly = 0) {
            chatRepo.getAnswer(any(), any(), any())
        }
    }

    @Test
    fun `Submit emits question error`() = runTest {
        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(100)
            ChatResult.Error()
        }

        val uiStates = mutableListOf<ChatUiState?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.toList(uiStates)
        }

        viewModel.onSubmit("First Question", isSuggestedPrompt = false)

        advanceUntilIdle()

        val loadingState = uiStates[1] as ChatUiState.Default

        assertTrue(loadingState.isLoading)
        assertEquals("First Question", loadingState.pendingQuestion)
        assertEquals(0, loadingState.chatEntries.size)

        val finalState = uiStates.last()

        assertEquals(ChatUiState.Error(false), finalState)

        coVerify(exactly = 0) {
            chatRepo.getAnswer(any(), any(), any())
        }
    }

    @Test
    fun `Submit emits auth error`() = runTest {
        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(100)
            ChatResult.AuthError()
        }

        var authError = false
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.authError.collect {
                authError = true
            }
        }

        viewModel.onSubmit("Question", isSuggestedPrompt = false)

        advanceUntilIdle()

        assertTrue(authError)
    }

    @Test
    fun `Submit emits answer error`() = runTest {
        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(100)
            ChatResult.Success(question)
        }

        coEvery { chatRepo.getAnswer(any(), any(), any()) } returns ChatResult.Error()

        val uiStates = mutableListOf<ChatUiState?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.toList(uiStates)
        }

        viewModel.onSubmit("First Question", isSuggestedPrompt = false)

        advanceUntilIdle()

        val loadingState = uiStates[1] as ChatUiState.Default

        assertTrue(loadingState.isLoading)
        assertEquals("First Question", loadingState.pendingQuestion)
        assertEquals(0, loadingState.chatEntries.size)

        val finalState = uiStates.last()

        assertEquals(ChatUiState.Error(false), finalState)
    }

    @Test
    fun `Submit emits answer auth error`() = runTest {
        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(100)
            ChatResult.Success(question)
        }

        coEvery { chatRepo.getAnswer(any(), any(), any()) } returns ChatResult.AuthError()

        var authError = false
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.authError.collect {
                authError = true
            }
        }

        viewModel.onSubmit("Question", isSuggestedPrompt = false)

        advanceUntilIdle()

        assertTrue(authError)
    }

    @Test
    fun `Submit with suggestedPrompt passes isSuggestedPrompt true to repo`() = runTest {
        coEvery { chatRepo.askQuestion(any(), any()) } coAnswers {
            delay(100)
            ChatResult.Success(question)
        }

        viewModel.onSubmit("Question", isSuggestedPrompt = true)

        coVerify { chatRepo.askQuestion("Question", isSuggestedPrompt = true) }
    }

    @Test
    fun `Submit without suggestedPrompt passes isSuggestedPrompt false to repo`() = runTest {
        coEvery { chatRepo.askQuestion(any(), any()) } coAnswers {
            delay(100)
            ChatResult.Success(question)
        }

        viewModel.onSubmit("Question", isSuggestedPrompt = false)

        coVerify { chatRepo.askQuestion("Question", isSuggestedPrompt = false) }
    }

    @Test
    fun `Submit shows the question before the api responds`() = runTest {
        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(1000)
            ChatResult.Success(question)
        }

        viewModel.onSubmit("  First Question  ")

        val uiState = viewModel.uiState.value as ChatUiState.Default

        assertTrue(uiState.isLoading)
        assertEquals("First Question", uiState.pendingQuestion)
        assertTrue(uiState.chatEntries.isEmpty())
    }

    @Test
    fun `Submit replaces the pending question once the api responds`() = runTest {
        val question = AnsweredQuestion(
            "abc",
            Answer(
                "",
                "",
                null,
                null,
                "",
                "",
                null
            ),
            "conversation",
            "",
            "First Question"
        )

        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(100)
            ChatResult.Success(question)
        }
        coEvery { chatRepo.getAnswer(any(), any(), any()) } coAnswers {
            delay(1000)
            ChatResult.Success(Answer("", "", null, null, "Answer 1", "", null))
        }

        val uiStates = mutableListOf<ChatUiState?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.toList(uiStates)
        }

        viewModel.onSubmit("First Question")

        advanceUntilIdle()

        // The question should be shown exactly once between the pending and real question
        uiStates.drop(2).forEach { state ->
            state as ChatUiState.Default
            val shownCount = state.chatEntries.size + if (state.pendingQuestion != null) 1 else 0
            assertEquals(1, shownCount)
        }

        val finalState = uiStates.last() as ChatUiState.Default
        val chatEntry = finalState.chatEntries.values.single()

        assertNull(finalState.pendingQuestion)
        assertEquals("abc", chatEntry.id)
        assertEquals("First Question", chatEntry.question)
        assertEquals("conversation", chatEntry.conversationId)
    }

    @Test
    fun `Submit clears the pending question on auth error`() = runTest {
        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(100)
            ChatResult.AuthError()
        }

        viewModel.onSubmit("First Question")

        advanceUntilIdle()

        val finalState = viewModel.uiState.value as ChatUiState.Default

        assertNull(finalState.pendingQuestion)
        assertTrue(finalState.chatEntries.isEmpty())
    }

    @Test
    fun `onPause clears the pending question`() = runTest {
        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(1000)
            ChatResult.Success(question)
        }

        viewModel.onSubmit("First Question")
        viewModel.onPause()

        advanceUntilIdle()

        val finalState = viewModel.uiState.value as ChatUiState.Default

        assertFalse(finalState.isLoading)
        assertNull(finalState.pendingQuestion)
        assertTrue(finalState.chatEntries.isEmpty())
    }

    @Test
    fun `Question updated emits no errors or warnings`() = runTest {
        viewModel.onQuestionUpdated("abc", 10, 5)

        val uiState = viewModel.uiState.value as ChatUiState.Default

        assertEquals("abc", uiState.question)
        assertFalse(uiState.isPiiError)
        assertFalse(uiState.displayCharacterWarning)
        assertFalse(uiState.displayCharacterError)
        assertEquals(7, uiState.charactersRemaining)
    }

    @Test
    fun `Question updated emits character warning`() = runTest {
        viewModel.onQuestionUpdated("abcde", 10, 5)

        val uiState = viewModel.uiState.value as ChatUiState.Default

        assertEquals("abcde", uiState.question)
        assertFalse(uiState.isPiiError)
        assertTrue(uiState.displayCharacterWarning)
        assertFalse(uiState.displayCharacterError)
        assertEquals(5, uiState.charactersRemaining)
    }

    @Test
    fun `Question updated emits character error and submit disabled`() = runTest {
        viewModel.onQuestionUpdated("abcdefghjkl", 10, 5)

        val uiState = viewModel.uiState.value as ChatUiState.Default

        assertEquals("abcdefghjkl", uiState.question)
        assertFalse(uiState.isPiiError)
        assertFalse(uiState.displayCharacterWarning)
        assertTrue(uiState.displayCharacterError)
        assertEquals(-1, uiState.charactersRemaining)
    }

    @Test
    fun `Question updated emits submit disabled when question is blank`() = runTest {
        viewModel.onQuestionUpdated(" ", 5, 3)

        val uiState = viewModel.uiState.value as ChatUiState.Default

        assertEquals(" ", uiState.question)
        assertFalse(uiState.isPiiError)
        assertFalse(uiState.displayCharacterWarning)
        assertFalse(uiState.displayCharacterError)
        assertEquals(4, uiState.charactersRemaining)
    }

    @Test
    fun `Question with spaces gets trimmed`() = runTest {
        viewModel.onSubmit("  one two three  ", isSuggestedPrompt = false)

        coVerify { chatRepo.askQuestion("one two three") }
    }

    @Test
    fun `Question with new lines gets trimmed`() = runTest {
        viewModel.onSubmit("\n\none two three\n\n", isSuggestedPrompt = false)

        coVerify { chatRepo.askQuestion("one two three") }
    }

    @Test
    fun `Question with spaces and new lines gets trimmed`() = runTest {
        viewModel.onSubmit("\n\n  one two three\n\n  ", isSuggestedPrompt = false)

        coVerify { chatRepo.askQuestion("one two three") }
    }

    @Test
    fun `Given a page view, then log analytics`() {
        val screenClass = "screenClass"
        val screenName = "screenName"
        val title = "title"

        viewModel.onPageView(
            screenClass = screenClass,
            screenName = screenName,
            title = title
        )

        verify {
            analyticsClient.screenView(
                screenClass = screenClass,
                screenName = screenName,
                title = title
            )
        }
    }

    @Test
    fun `When the user clicks an action menu item, then log analytics`() {
        val text = "text"
        val section = "section"
        val action = "action"

        viewModel.onFunctionActionItemClicked(
            text = text,
            section = section,
            action = action
        )

        verify {
            analyticsClient.buttonFunction(
                text = text,
                section = section,
                action = action
            )
        }
    }

    @Test
    fun `When the user clicks a navigation action item, then log analytics`() {
        val buttonText = "buttonText"
        val url = "url"

        viewModel.onNavigationActionItemClicked(buttonText, url)

        verify {
            analyticsClient.buttonClick(
                text = buttonText,
                url = url,
                external = true
            )
        }
    }

    @Test
    fun `When the user enters a question and submits it, then log analytics`() {
        viewModel.onQuestionSubmit()

        verify {
            analyticsClient.chat()
        }
    }

    @Test
    fun `Given example questions are viewed, then log ecommerce analytics`() = runTest {
        val questions = listOf("Question one", "Question two", "Question three")
        every { configRepo.chatExampleQuestions } returns questions
        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        viewModel.onExampleQuestionsViewed()

        verify {
            analyticsClient.viewItemListEvent(
                ecommerceEvent = EcommerceEvent(
                    itemListId = "chat suggestions",
                    itemListName = "chat suggestions",
                    items = questions.map { question ->
                        EcommerceEvent.Item(
                            itemName = question,
                            itemCategory = "chat_suggestion",
                            locationId = ""
                        )
                    },
                    totalItemCount = questions.size
                )
            )
        }
    }

    @Test
    fun `Given no example questions, when the viewed event fires, then do not log ecommerce analytics`() = runTest {
        every { configRepo.chatExampleQuestions } returns emptyList()
        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        viewModel.onExampleQuestionsViewed()

        verify(exactly = 0) { analyticsClient.viewItemListEvent(any()) }
    }

    @Test
    fun `When the user selects an example question, then log chat and select item analytics`() = runTest {
        val questions = listOf("Question one", "Question two", "Question three")
        every { configRepo.chatExampleQuestions } returns questions
        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        viewModel.onExampleQuestionSelected("Question two", 1)

        verify {
            analyticsClient.chat(type = "suggestion", section = "chat")
            analyticsClient.selectItemEvent(
                ecommerceEvent = EcommerceEvent(
                    itemListId = "chat suggestions",
                    itemListName = "chat suggestions",
                    items = listOf(
                        EcommerceEvent.Item(
                            itemName = "Question two",
                            itemCategory = "chat_suggestion",
                            locationId = ""
                        )
                    ),
                    totalItemCount = 3
                ),
                selectedItemIndex = 2
            )
        }
    }

    @Test
    fun `Given a markdown link click, then log analytics`() {
        val text = "text"
        val url = "url"

        viewModel.onMarkdownLinkClicked(
            text = text,
            url = url
        )

        verify {
            analyticsClient.chatMarkdownLinkClick(
                text = text,
                url = url
            )
        }
    }

    @Test
    fun `Given the sources are expanded, then log analytics`() {
        viewModel.onSourcesExpanded()

        verify {
            analyticsClient.buttonFunction(
                text = Analytics.RESPONSE_SOURCE_LINKS_OPENED,
                section = Analytics.RESPONSE,
                action = Analytics.RESPONSE_SOURCE_LINKS_OPENED
            )
        }
    }

    @Test
    fun `Given a question is copied, then log analytics`() {
        viewModel.onQuestionCopied()

        verify {
            analyticsClient.menuItemFunction(
                text = Analytics.COPY_TO_CLIPBOARD,
                section = Analytics.QUESTION,
                action = Analytics.COPY
            )
        }
    }

    @Test
    fun `Given an answer is copied, then log analytics`() {
        viewModel.onAnswerCopied()

        verify {
            analyticsClient.menuItemFunction(
                text = Analytics.COPY_TO_CLIPBOARD,
                section = Analytics.RESPONSE,
                action = Analytics.COPY
            )
        }
    }

    @Test
    fun `Given a privacy notice click, then log analytics`() {
        val text = "text"
        val url = "url"

        viewModel.onPrivacyPolicyView(
            text = text,
            url = url
        )

        verify {
            analyticsClient.buttonClick(
                text = text,
                url = url,
                external = true
            )
        }
    }

    @Test
    fun `onResume loads conversation`() = runTest {
        coEvery { chatRepo.getConversation() } returns null

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()

        viewModel.onResume()
        advanceUntilIdle()

        coVerify(exactly = 2) { chatRepo.getConversation() }
    }

    @Test
    fun `onPause cancels loadJob`() = runTest {
        coEvery { chatRepo.getConversation() } coAnswers {
            delay(1000)
            ChatResult.Success(conversation)
        }

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        viewModel.onPause()
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertFalse(uiState.isLoading)
        assertTrue(uiState.chatEntries.isEmpty())
    }

    @Test
    fun `onPause cancels askQuestionJob`() = runTest {
        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(1000)
            ChatResult.Success(question)
        }

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()

        viewModel.onSubmit("Test Question", isSuggestedPrompt = false)
        viewModel.onPause()

        advanceUntilIdle()

        coVerify(exactly = 1) { chatRepo.askQuestion("Test Question") }
        coVerify(exactly = 0) { chatRepo.getAnswer(any(), any(), any()) }
    }

    @Test
    fun `loadConversation does not run concurrently if already loading`() = runTest {
        coEvery { chatRepo.getConversation() } coAnswers {
            delay(1000)
            null
        }

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        viewModel.loadConversation()

        advanceUntilIdle()

        coVerify(exactly = 1) { chatRepo.getConversation() }
    }

    @Test
    fun `Given a feedback click, then log analytics`() {
        val text = "text"
        val action = "action"
        val questionId = "questionId"

        viewModel.onFeedbackClick(text = text, action = action, questionId = questionId)

        verify {
            analyticsClient.chatFeedback(text = text, action = action, questionId = questionId)
        }
    }

    @Test
    fun `Init emits analytics enabled state`() = runTest {
        coEvery { chatRepo.getConversation() } returns null
        every { analyticsClient.isAnalyticsEnabled() } returns true

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        assertTrue(viewModel.isAnalyticsEnabled.value)
    }

    @Test
    fun `Init emits analytics disabled state`() = runTest {
        coEvery { chatRepo.getConversation() } returns null
        every { analyticsClient.isAnalyticsEnabled() } returns false

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        assertFalse(viewModel.isAnalyticsEnabled.value)
    }

    @Test
    fun `onResume refreshes the analytics state`() = runTest {
        coEvery { chatRepo.getConversation() } returns null
        every { analyticsClient.isAnalyticsEnabled() } returns false

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()
        assertFalse(viewModel.isAnalyticsEnabled.value)

        every { analyticsClient.isAnalyticsEnabled() } returns true
        viewModel.onResume()
        advanceUntilIdle()
        assertTrue(viewModel.isAnalyticsEnabled.value)
    }

    @Test
    fun `onSubmit does not submit a second question while one is already in flight`() = runTest {
        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(1000)
            ChatResult.Success(question)
        }

        viewModel.onSubmit("First Question", isSuggestedPrompt = false)
        viewModel.onSubmit("Second Question", isSuggestedPrompt = false)

        advanceUntilIdle()

        coVerify(exactly = 1) { chatRepo.askQuestion("First Question") }
        coVerify(exactly = 0) { chatRepo.askQuestion("Second Question") }
    }

    @Test
    fun `When an example question is selected, then submit it and log analytics`() = runTest {
        coEvery { chatRepo.askQuestion(any(), any()) } returns ChatResult.Success(
            AnsweredQuestion("abc", Answer("", "", null, null, "", "", null), "", "", "Question")
        )

        viewModel.onExampleQuestionSelected("Question", 0)

        coVerify(exactly = 1) { chatRepo.askQuestion("Question", isSuggestedPrompt = true) }
        verify(exactly = 1) { analyticsClient.chat(type = "suggestion", section = "chat") }
        verify(exactly = 1) { analyticsClient.selectItemEvent(any(), any()) }
    }

    @Test
    fun `When the same example question is tapped multiple times, then only submit and log it once`() = runTest {
        coEvery { chatRepo.askQuestion(any(), any()) } coAnswers {
            delay(1000)
            val questionArg = firstArg<String>()
            ChatResult.Success(AnsweredQuestion("abc", Answer("", "", null, null, "", "", null), "", "", questionArg))
        }

        viewModel.onExampleQuestionSelected("Question", 0)
        viewModel.onExampleQuestionSelected("Question", 0)
        viewModel.onExampleQuestionSelected("Question", 0)

        advanceUntilIdle()

        coVerify(exactly = 1) { chatRepo.askQuestion("Question", isSuggestedPrompt = true) }
        verify(exactly = 1) { analyticsClient.chat(type = "suggestion", section = "chat") }
        verify(exactly = 1) { analyticsClient.selectItemEvent(any(), any()) }
    }

    @Test
    fun `When different example questions are tapped rapidly, then only submit the first`() = runTest {
        coEvery { chatRepo.askQuestion(any(), any()) } coAnswers {
            delay(1000)
            val questionArg = firstArg<String>()
            ChatResult.Success(AnsweredQuestion("abc", Answer("", "", null, null, "", "", null), "", "", questionArg))
        }

        viewModel.onExampleQuestionSelected("Question one", 0)
        viewModel.onExampleQuestionSelected("Question two", 1)

        advanceUntilIdle()

        coVerify(exactly = 1) { chatRepo.askQuestion("Question one", isSuggestedPrompt = true) }
        coVerify(exactly = 0) { chatRepo.askQuestion("Question two", any()) }
        verify(exactly = 1) { analyticsClient.selectItemEvent(any(), any()) }
    }

    @Test
    fun `When an example question contains PII, then do not log select item analytics`() = runTest {
        viewModel.onExampleQuestionSelected("test@email.com", 0)

        coVerify(exactly = 0) { chatRepo.askQuestion(any(), any()) }
        verify(exactly = 0) { analyticsClient.chat(type = "suggestion", section = "chat") }
        verify(exactly = 0) { analyticsClient.selectItemEvent(any(), any()) }
    }

    @Test
    fun `onSubmit allows a new question once the previous one has completed`() = runTest {
        val firstQuestion = AnsweredQuestion(
            "abc",
            Answer("", "", null, null, "", "", null),
            "",
            "",
            "First Question"
        )
        val secondQuestion = AnsweredQuestion(
            "def",
            Answer("", "", null, null, "", "", null),
            "",
            "",
            "Second Question"
        )

        coEvery { chatRepo.askQuestion("First Question") } returns ChatResult.Success(firstQuestion)
        coEvery { chatRepo.askQuestion("Second Question") } returns ChatResult.Success(secondQuestion)
        coEvery { chatRepo.getAnswer(any(), any()) } returns ChatResult.Success(Answer("", "", null, null, "", "", null))

        viewModel.onSubmit("First Question", isSuggestedPrompt = false)
        advanceUntilIdle()

        viewModel.onSubmit("Second Question", isSuggestedPrompt = false)
        advanceUntilIdle()

        coVerify(exactly = 1) { chatRepo.askQuestion("First Question") }
        coVerify(exactly = 1) { chatRepo.askQuestion("Second Question") }
    }

    @Test
    fun `When feedback is given, call repo and clear loading state on success`() = runTest {
        coEvery { chatRepo.giveFeedback(any(), any(), any()) } returns ChatResult.Success(Unit)

        viewModel.onFeedbackGiven("123", "abc", "positive")
        advanceUntilIdle()

        coVerify(exactly = 1) {
            chatRepo.giveFeedback(
                conversationId = "123",
                answerId = "abc",
                reaction = "positive"
            )
        }

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertFalse(uiState.isLoading)
    }

    @Test
    fun `Feedback given emits error`() = runTest {
        coEvery { chatRepo.giveFeedback(any(), any(), any()) } returns ChatResult.Error()

        viewModel.onFeedbackGiven("123", "abc", "negative")
        advanceUntilIdle()

        assertEquals(ChatUiState.Error(canRetry = false), viewModel.uiState.value)
    }

    @Test
    fun `Feedback given emits auth error`() = runTest {
        coEvery { chatRepo.giveFeedback(any(), any(), any()) } returns ChatResult.AuthError()

        val authErrors = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.authError.toList(authErrors)
        }

        viewModel.onFeedbackGiven("123", "abc", "negative")
        advanceUntilIdle()

        coVerify { authRepo.clear() }
        assertEquals(1, authErrors.size)
    }

    @Test
    fun `Load conversation emits the feedback reaction returned with an answer`() = runTest {
        coEvery { chatRepo.getConversation() } returns ChatResult.Success(
            conversationWithAnswer(
                feedback = Feedback(reaction = "negative", createdAt = "")
            )
        )

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertEquals("negative", uiState.chatEntries["questionId"]?.feedbackReaction)
    }

    @Test
    fun `Load conversation emits no feedback reaction if no feedback returned with an answer`() = runTest {
        coEvery { chatRepo.getConversation() } returns ChatResult.Success(
            conversationWithAnswer(feedback = null)
        )

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertNull(uiState.chatEntries["questionId"]?.feedbackReaction)
    }

    @Test
    fun `When feedback is given successfully, the reaction is set on the matching chat entry`() = runTest {
        coEvery { chatRepo.getConversation() } returns ChatResult.Success(
            conversationWithAnswer(feedback = null)
        )
        coEvery { chatRepo.giveFeedback(any(), any(), any()) } returns
            ChatResult.Success(Unit)

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()

        viewModel.onFeedbackGiven("conversationId", "answerId", "positive")
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertEquals("positive", uiState.chatEntries["questionId"]?.feedbackReaction)
    }

    @Test
    fun `When feedback is not given successfully, the reaction is not set`() = runTest {
        coEvery { chatRepo.getConversation() } returns ChatResult.Success(
            conversationWithAnswer(feedback = null)
        )
        coEvery { chatRepo.giveFeedback(any(), any(), any()) } returns
            ChatResult.ValidationError()

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()

        viewModel.onFeedbackGiven("conversationId", "answerId", "positive")
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertNull(uiState.chatEntries["questionId"]?.feedbackReaction)
    }

    private fun conversationWithAnswer(
        feedback: Feedback?
    ) = Conversation(
        id = "conversationId",
        answeredQuestions = listOf(
            AnsweredQuestion(
                id = "questionId",
                answer = Answer(
                    id = "answerId",
                    createdAt = "",
                    feedbackUrl = null,
                    feedback = feedback,
                    message = "Answer",
                    status = "",
                    sources = null
                ),
                conversationId = "conversationId",
                createdAt = "",
                message = "Question"
            )
        ),
        createdAt = "",
        pendingQuestion = null
    )

    @Test
    fun `Init shows the welcome if there is no conversation`() = runTest {
        coEvery { chatRepo.getConversation() } returns null

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertTrue(uiState.isWelcomeVisible)
    }

    @Test
    fun `Init hides the welcome while an existing conversation is loading`() = runTest {
        coEvery { chatRepo.getConversation() } coAnswers {
            delay(100)
            null
        }

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertTrue(uiState.isLoading)
        assertFalse(uiState.isWelcomeVisible)
    }

    @Test
    fun `Load conversation hides the welcome if the conversation has entries`() = runTest {
        coEvery { chatRepo.getConversation() } returns ChatResult.Success(conversationWithAnswer())

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertFalse(uiState.isWelcomeVisible)
    }

    @Test
    fun `Load conversation shows the welcome if the conversation has no entries`() = runTest {
        coEvery { chatRepo.getConversation() } returns ChatResult.Success(
            Conversation(id = "123", answeredQuestions = emptyList(), createdAt = "", pendingQuestion = null)
        )

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertTrue(uiState.isWelcomeVisible)
    }

    @Test
    fun `Submit hides the welcome before the question is answered`() = runTest {
        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(100)
            ChatResult.Success(question)
        }

        viewModel.onSubmit("First Question", isSuggestedPrompt = false)

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertTrue(uiState.chatEntries.isEmpty())
        assertFalse(uiState.isWelcomeVisible)
    }

    @Test
    fun `Submit with personal data keeps the welcome`() = runTest {
        viewModel.onSubmit("test@email.com", isSuggestedPrompt = false)

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertTrue(uiState.isPiiError)
        assertTrue(uiState.isWelcomeVisible)
    }

    @Test
    fun `Submit validation error brings back the welcome if there are no entries`() = runTest {
        coEvery { chatRepo.askQuestion(any()) } returns ChatResult.ValidationError()

        viewModel.onSubmit("First Question", isSuggestedPrompt = false)
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertTrue(uiState.isPiiError)
        assertTrue(uiState.isWelcomeVisible)
    }

    @Test
    fun `onPause brings back the welcome if the first question is cancelled`() = runTest {
        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(1000)
            ChatResult.Success(question)
        }

        viewModel.onSubmit("First Question", isSuggestedPrompt = false)
        assertFalse((viewModel.uiState.value as ChatUiState.Default).isWelcomeVisible)

        viewModel.onPause()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertFalse(uiState.isLoading)
        assertTrue(uiState.isWelcomeVisible)
    }

    @Test
    fun `Clear conversation shows the welcome`() = runTest {
        coEvery { chatRepo.getConversation() } returns ChatResult.Success(conversationWithAnswer())
        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()
        assertFalse((viewModel.uiState.value as ChatUiState.Default).isWelcomeVisible)

        viewModel.clearConversation()
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertTrue(uiState.chatEntries.isEmpty())
        assertTrue(uiState.isWelcomeVisible)
    }

    private fun conversationWithAnswer() = Conversation(
        id = "123",
        answeredQuestions = listOf(
            AnsweredQuestion(
                "abc",
                Answer("", "", null, null, "Answer 1", "", null),
                "",
                "",
                "Question 1"
            )
        ),
        createdAt = "",
        pendingQuestion = null
    )
}
