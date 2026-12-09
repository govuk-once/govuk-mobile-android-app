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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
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
import uk.gov.govuk.chat.data.remote.model.ConversationQuestions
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
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
        coEvery { chatRepo.getConversation() } returns null

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        clearAllMocks()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `Init emits onboarding if not seen`() = runTest {
        every { chatRepo.isChatIntroSeen } returns flowOf(false)

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        assertEquals(ChatUiState.Onboarding, viewModel.uiState.value)
    }

    @Test
    fun `Init does not emit conversation if there is no conversation`() = runTest {
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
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
        every { chatRepo.isChatIntroSeen } returns flowOf(true)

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
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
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
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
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
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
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

        every { chatRepo.isChatIntroSeen } returns flowOf(true)

        val uiStates = mutableListOf<ChatUiState?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.toList(uiStates)
        }

        viewModel.onSubmit("First Question", isSuggestedPrompt = false)

        advanceUntilIdle()

        val loadingState = uiStates[1] as ChatUiState.Default

        assertTrue(loadingState.isLoading)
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
    fun `setChatIntroSeen calls repo and updates uiState`() = runTest {
        val uiStates = mutableListOf<ChatUiState?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.toList(uiStates)
        }

        viewModel.setChatIntroSeen()
        advanceUntilIdle()

        coVerify(exactly = 1) { chatRepo.saveChatIntroSeen() }

        assertEquals(ChatUiState.Default(), viewModel.uiState.value)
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
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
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
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
        every { configRepo.chatExampleQuestions } returns emptyList()
        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        viewModel.onExampleQuestionsViewed()

        verify(exactly = 0) { analyticsClient.viewItemListEvent(any()) }
    }

    @Test
    fun `When the user selects an example question, then log chat and select item analytics`() = runTest {
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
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
    fun `Given an onboarding screen button click, then log analytics`() {
        val text = "text"
        val section = "section"

        viewModel.onButtonClicked(
            text = text,
            section = section
        )

        verify {
            analyticsClient.buttonClick(
                text = text,
                section = section
            )
        }
    }

    @Test
    fun `Given an onboarding screen markdown link click, then log analytics`() {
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
    fun `Given an onboarding screen privacy policy click, then log analytics`() {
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
    fun `Given an onboarding screen terms click, then log analytics`() {
        val text = "text"
        val url = "url"

        viewModel.onTermsView(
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
    fun `onResume loads conversation if chat intro seen`() = runTest {
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
        coEvery { chatRepo.getConversation() } returns null

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()

        viewModel.onResume()
        advanceUntilIdle()

        coVerify(exactly = 2) { chatRepo.getConversation() }
    }

    @Test
    fun `onResume does not load conversation if chat intro not seen`() = runTest {
        every { chatRepo.isChatIntroSeen } returns flowOf(false)
        coEvery { chatRepo.getConversation() } returns null

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()

        viewModel.onResume()
        advanceUntilIdle()

        coVerify(exactly = 0) { chatRepo.getConversation() }
    }

    @Test
    fun `onPause cancels loadJob`() = runTest {
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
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
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
        coEvery { chatRepo.askQuestion(any()) } coAnswers {
            delay(1000)
            ChatResult.Success(question)
        }

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        viewModel.setChatIntroSeen()
        advanceUntilIdle()

        viewModel.onSubmit("Test Question", isSuggestedPrompt = false)
        viewModel.onPause()

        advanceUntilIdle()

        coVerify(exactly = 1) { chatRepo.askQuestion("Test Question") }
        coVerify(exactly = 0) { chatRepo.getAnswer(any(), any(), any()) }
    }

    @Test
    fun `loadConversation does not run concurrently if already loading`() = runTest {
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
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
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
        coEvery { chatRepo.getConversation() } returns null
        every { analyticsClient.isAnalyticsEnabled() } returns true

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        assertTrue(viewModel.isAnalyticsEnabled.value)
    }

    @Test
    fun `Init emits analytics disabled state`() = runTest {
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
        coEvery { chatRepo.getConversation() } returns null
        every { analyticsClient.isAnalyticsEnabled() } returns false

        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)

        assertFalse(viewModel.isAnalyticsEnabled.value)
    }

    @Test
    fun `onResume refreshes the analytics state`() = runTest {
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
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
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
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
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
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
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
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
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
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
    fun `Load conversation stores the earlier questions url`() = runTest {
        givenConversation(latestQuestions = listOf(answeredQuestion("q3")), earlierQuestionsUrl = EARLIER_URL)

        val uiState = viewModel.uiState.value as ChatUiState.Default

        assertEquals(EARLIER_URL, uiState.earlierQuestionsUrl)
        assertEquals(listOf("q3"), uiState.chatEntries.keys.toList())
    }

    @Test
    fun `Load earlier questions prepends entries and stores the next url`() = runTest {
        givenConversation(
            latestQuestions = listOf(answeredQuestion("q3"), answeredQuestion("q4")),
            earlierQuestionsUrl = EARLIER_URL
        )
        coEvery { chatRepo.getEarlierQuestions(EARLIER_URL) } returns ChatResult.Success(
            ConversationQuestions(
                questions = listOf(answeredQuestion("q1"), answeredQuestion("q2")),
                earlierQuestionsUrl = OLDER_URL
            )
        )

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertEquals(listOf("q1", "q2", "q3", "q4"), uiState.chatEntries.keys.toList())
        assertEquals("Answer q1", uiState.chatEntries["q1"]?.answer)
        assertEquals("conversation-id", uiState.chatEntries["q1"]?.conversationId)
        assertFalse(uiState.chatEntries["q1"]!!.shouldAnimate)
        assertEquals(OLDER_URL, uiState.earlierQuestionsUrl)
        assertFalse(uiState.isLoadingEarlierQuestions)
        assertFalse(uiState.isEarlierQuestionsError)
    }

    @Test
    fun `Load earlier questions logs analytics event on success`() = runTest {
        givenConversation(latestQuestions = listOf(answeredQuestion("q2")), earlierQuestionsUrl = EARLIER_URL)
        coEvery { chatRepo.getEarlierQuestions(any()) } returns ChatResult.Success(
            ConversationQuestions(questions = listOf(answeredQuestion("q1")))
        )

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        verify(exactly = 1) { analyticsClient.chatEarlierQuestionsLoadedEvent() }
    }

    @Test
    fun `Load earlier questions sets url to null when start of conversation reached`() = runTest {
        givenConversation(latestQuestions = listOf(answeredQuestion("q2")), earlierQuestionsUrl = EARLIER_URL)
        coEvery { chatRepo.getEarlierQuestions(any()) } returns ChatResult.Success(
            ConversationQuestions(questions = listOf(answeredQuestion("q1")), earlierQuestionsUrl = null)
        )

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        assertNull((viewModel.uiState.value as ChatUiState.Default).earlierQuestionsUrl)
    }

    @Test
    fun `Load earlier questions ignores duplicate and unanswered questions`() = runTest {
        givenConversation(
            latestQuestions = listOf(answeredQuestion("q2"), answeredQuestion("q3")),
            earlierQuestionsUrl = EARLIER_URL
        )
        coEvery { chatRepo.getEarlierQuestions(any()) } returns ChatResult.Success(
            ConversationQuestions(
                questions = listOf(
                    answeredQuestion("q0", hasAnswer = false),
                    answeredQuestion("q1"),
                    answeredQuestion("q2", answerMessage = "Stale answer")
                )
            )
        )

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertEquals(listOf("q1", "q2", "q3"), uiState.chatEntries.keys.toList())
        assertEquals("Answer q2", uiState.chatEntries["q2"]?.answer)
    }

    @Test
    fun `Load earlier questions does nothing when there are no earlier questions`() = runTest {
        givenConversation(latestQuestions = listOf(answeredQuestion("q1")), earlierQuestionsUrl = null)

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        coVerify(exactly = 0) { chatRepo.getEarlierQuestions(any()) }
    }

    @Test
    fun `Load earlier questions shows loading and does not run concurrently`() = runTest {
        givenConversation(latestQuestions = listOf(answeredQuestion("q2")), earlierQuestionsUrl = EARLIER_URL)
        coEvery { chatRepo.getEarlierQuestions(any()) } coAnswers {
            delay(1000)
            ChatResult.Success(ConversationQuestions(questions = listOf(answeredQuestion("q1"))))
        }

        viewModel.loadEarlierQuestions()
        assertTrue((viewModel.uiState.value as ChatUiState.Default).isLoadingEarlierQuestions)

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        coVerify(exactly = 1) { chatRepo.getEarlierQuestions(any()) }
        assertFalse((viewModel.uiState.value as ChatUiState.Default).isLoadingEarlierQuestions)
    }

    @Test
    fun `Load earlier questions error shows dialog and keeps the conversation`() = runTest {
        givenConversation(latestQuestions = listOf(answeredQuestion("q2")), earlierQuestionsUrl = EARLIER_URL)
        coEvery { chatRepo.getEarlierQuestions(any()) } returns ChatResult.DeviceOffline()

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertTrue(uiState.isEarlierQuestionsError)
        assertFalse(uiState.isLoadingEarlierQuestions)
        assertEquals(listOf("q2"), uiState.chatEntries.keys.toList())
        assertEquals(EARLIER_URL, uiState.earlierQuestionsUrl)
        verify(exactly = 0) { analyticsClient.chatEarlierQuestionsLoadedEvent() }
    }

    @Test
    fun `Load earlier questions does not retry automatically while the error is shown`() = runTest {
        givenConversation(latestQuestions = listOf(answeredQuestion("q2")), earlierQuestionsUrl = EARLIER_URL)
        coEvery { chatRepo.getEarlierQuestions(any()) } returns ChatResult.Error()

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()
        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        coVerify(exactly = 1) { chatRepo.getEarlierQuestions(any()) }
    }

    @Test
    fun `Load earlier questions not found treats it as the start of the conversation`() = runTest {
        givenConversation(latestQuestions = listOf(answeredQuestion("q2")), earlierQuestionsUrl = EARLIER_URL)
        coEvery { chatRepo.getEarlierQuestions(any()) } returns ChatResult.NotFound()

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertNull(uiState.earlierQuestionsUrl)
        assertFalse(uiState.isEarlierQuestionsError)
        assertFalse(uiState.isLoadingEarlierQuestions)
        assertEquals(listOf("q2"), uiState.chatEntries.keys.toList())
    }

    @Test
    fun `Load earlier questions auth error clears auth and emits auth error`() = runTest {
        givenConversation(latestQuestions = listOf(answeredQuestion("q2")), earlierQuestionsUrl = EARLIER_URL)
        coEvery { chatRepo.getEarlierQuestions(any()) } returns ChatResult.AuthError()

        val authErrors = mutableListOf<Unit>()
        val job = launch(dispatcher) { viewModel.authError.toList(authErrors) }

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        coVerify { authRepo.clear() }
        assertEquals(1, authErrors.size)
        assertFalse((viewModel.uiState.value as ChatUiState.Default).isLoadingEarlierQuestions)
        job.cancel()
    }

    @Test
    fun `Earlier questions retry clears the error and loads again`() = runTest {
        givenConversation(latestQuestions = listOf(answeredQuestion("q2")), earlierQuestionsUrl = EARLIER_URL)
        coEvery { chatRepo.getEarlierQuestions(any()) } returns ChatResult.Error() andThen
            ChatResult.Success(ConversationQuestions(questions = listOf(answeredQuestion("q1"))))

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()
        viewModel.onEarlierQuestionsRetry()
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertFalse(uiState.isEarlierQuestionsError)
        assertEquals(listOf("q1", "q2"), uiState.chatEntries.keys.toList())
        coVerify(exactly = 2) { chatRepo.getEarlierQuestions(EARLIER_URL) }
    }

    @Test
    fun `Earlier questions error dismissed clears the error without loading`() = runTest {
        givenConversation(latestQuestions = listOf(answeredQuestion("q2")), earlierQuestionsUrl = EARLIER_URL)
        coEvery { chatRepo.getEarlierQuestions(any()) } returns ChatResult.Error()

        viewModel.loadEarlierQuestions()
        advanceUntilIdle()
        viewModel.onEarlierQuestionsErrorDismissed()
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertFalse(uiState.isEarlierQuestionsError)
        assertEquals(EARLIER_URL, uiState.earlierQuestionsUrl)
        coVerify(exactly = 1) { chatRepo.getEarlierQuestions(any()) }
    }

    @Test
    fun `onPause cancels loading earlier questions`() = runTest {
        givenConversation(latestQuestions = listOf(answeredQuestion("q2")), earlierQuestionsUrl = EARLIER_URL)
        coEvery { chatRepo.getEarlierQuestions(any()) } coAnswers {
            delay(1000)
            ChatResult.Success(ConversationQuestions(questions = listOf(answeredQuestion("q1"))))
        }

        viewModel.loadEarlierQuestions()
        viewModel.onPause()
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertFalse(uiState.isLoadingEarlierQuestions)
        assertEquals(listOf("q2"), uiState.chatEntries.keys.toList())
    }

    @Test
    fun `Reloading the conversation keeps earlier questions already loaded`() = runTest {
        givenConversation(
            latestQuestions = listOf(answeredQuestion("q3"), answeredQuestion("q4")),
            earlierQuestionsUrl = EARLIER_URL
        )
        coEvery { chatRepo.getEarlierQuestions(EARLIER_URL) } returns ChatResult.Success(
            ConversationQuestions(
                questions = listOf(answeredQuestion("q1"), answeredQuestion("q2")),
                earlierQuestionsUrl = OLDER_URL
            )
        )
        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        // A new question has been answered since, so the latest page has moved on by one
        coEvery { chatRepo.getConversation() } returns ChatResult.Success(
            conversation(
                latestQuestions = listOf(
                    answeredQuestion("q4", answerMessage = "Updated answer"),
                    answeredQuestion("q5")
                ),
                earlierQuestionsUrl = "/api/v1/conversation/conversation-id/questions?before=q4"
            )
        )
        viewModel.onResume()
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertEquals(listOf("q1", "q2", "q3", "q4", "q5"), uiState.chatEntries.keys.toList())
        assertEquals("Updated answer", uiState.chatEntries["q4"]?.answer)
        assertEquals(OLDER_URL, uiState.earlierQuestionsUrl)
    }

    @Test
    fun `Reloading the conversation drops earlier questions if the latest page does not overlap`() = runTest {
        givenConversation(latestQuestions = listOf(answeredQuestion("q2")), earlierQuestionsUrl = EARLIER_URL)
        coEvery { chatRepo.getEarlierQuestions(EARLIER_URL) } returns ChatResult.Success(
            ConversationQuestions(questions = listOf(answeredQuestion("q1")), earlierQuestionsUrl = OLDER_URL)
        )
        viewModel.loadEarlierQuestions()
        advanceUntilIdle()

        val newUrl = "/api/v1/conversation/conversation-id/questions?before=q8"
        coEvery { chatRepo.getConversation() } returns ChatResult.Success(
            conversation(latestQuestions = listOf(answeredQuestion("q8")), earlierQuestionsUrl = newUrl)
        )
        viewModel.onResume()
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertEquals(listOf("q8"), uiState.chatEntries.keys.toList())
        assertEquals(newUrl, uiState.earlierQuestionsUrl)
    }

    @Test
    fun `Clear conversation resets earlier questions`() = runTest {
        givenConversation(latestQuestions = listOf(answeredQuestion("q2")), earlierQuestionsUrl = EARLIER_URL)

        viewModel.clearConversation()
        advanceUntilIdle()

        val uiState = viewModel.uiState.value as ChatUiState.Default
        assertNull(uiState.earlierQuestionsUrl)
        assertTrue(uiState.chatEntries.isEmpty())
    }

    private fun TestScope.givenConversation(
        latestQuestions: List<AnsweredQuestion>,
        earlierQuestionsUrl: String?
    ) {
        every { chatRepo.isChatIntroSeen } returns flowOf(true)
        coEvery { chatRepo.getConversation() } returns ChatResult.Success(
            conversation(latestQuestions, earlierQuestionsUrl)
        )
        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
        advanceUntilIdle()
    }

    private fun conversation(
        latestQuestions: List<AnsweredQuestion>,
        earlierQuestionsUrl: String?
    ) = Conversation(
        id = "conversation-id",
        answeredQuestions = latestQuestions,
        createdAt = "",
        pendingQuestion = null,
        earlierQuestionsUrl = earlierQuestionsUrl
    )

    private fun answeredQuestion(
        id: String,
        hasAnswer: Boolean = true,
        answerMessage: String = "Answer $id"
    ) = AnsweredQuestion(
        id = id,
        answer = if (hasAnswer) {
            Answer(
                id = "answer-$id",
                createdAt = "",
                feedbackUrl = null,
                feedback = null,
                message = answerMessage,
                status = "",
                sources = null
            )
        } else {
            null
        },
        conversationId = "conversation-id",
        createdAt = "",
        message = "Question $id"
    )

    private companion object {
        const val EARLIER_URL = "/api/v1/conversation/conversation-id/questions?before=q3"
        const val OLDER_URL = "/api/v1/conversation/conversation-id/questions?before=q1"
    }
}
