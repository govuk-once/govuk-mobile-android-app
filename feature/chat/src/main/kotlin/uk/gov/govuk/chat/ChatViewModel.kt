package uk.gov.govuk.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uk.gov.govuk.analytics.AnalyticsClient
import uk.gov.govuk.analytics.data.local.model.EcommerceEvent
import uk.gov.govuk.chat.ChatUiState.Default
import uk.gov.govuk.chat.ChatUiState.Error
import uk.gov.govuk.chat.ChatUiState.Onboarding
import uk.gov.govuk.chat.data.ChatRepo
import uk.gov.govuk.chat.data.remote.ChatResult
import uk.gov.govuk.chat.data.remote.ChatResult.AuthError
import uk.gov.govuk.chat.data.remote.ChatResult.NotFound
import uk.gov.govuk.chat.data.remote.ChatResult.Success
import uk.gov.govuk.chat.data.remote.ChatResult.ValidationError
import uk.gov.govuk.chat.data.remote.model.Answer
import uk.gov.govuk.chat.data.remote.model.AnsweredQuestion
import uk.gov.govuk.chat.domain.Analytics
import uk.gov.govuk.chat.domain.StringCleaner
import uk.gov.govuk.chat.ui.model.ChatEntry
import uk.gov.govuk.config.data.ConfigRepo
import uk.gov.govuk.data.auth.AuthRepo

private const val CHAT_SUGGESTIONS_LIST_ID = "chat suggestions"
private const val CHAT_SUGGESTIONS_LIST_NAME = "chat suggestions"
private const val CHAT_SUGGESTION_ITEM_CATEGORY = "chat_suggestion"

internal sealed class ChatUiState {
    data object Onboarding : ChatUiState()
    data class Error(
        val canRetry: Boolean
    ) : ChatUiState()
    data class Default(
        val question: String = "",
        val chatEntries: LinkedHashMap<String, ChatEntry> = linkedMapOf(),
        val isLoading: Boolean = false,
        val isPiiError: Boolean = false,
        val displayCharacterWarning: Boolean = false,
        val displayCharacterError: Boolean = false,
        val charactersRemaining: Int = 0,
        val earlierQuestionsUrl: String? = null,
        val isLoadingEarlierQuestions: Boolean = false,
        val isEarlierQuestionsError: Boolean = false
    ) : ChatUiState()
}

@HiltViewModel
internal class ChatViewModel @Inject constructor(
    private val chatRepo: ChatRepo,
    private val authRepo: AuthRepo,
    private val analyticsClient: AnalyticsClient,
    configRepo: ConfigRepo
) : ViewModel() {

    private val _uiState: MutableStateFlow<ChatUiState?> = MutableStateFlow(null)
    val uiState = _uiState.asStateFlow()

    private val _isAnalyticsEnabled = MutableStateFlow(analyticsClient.isAnalyticsEnabled())
    val isAnalyticsEnabled = _isAnalyticsEnabled.asStateFlow()

    private val _authError = MutableSharedFlow<Unit>()
    val authError: SharedFlow<Unit> = _authError

    val chatUrls = configRepo.chatUrls
    val chatExampleQuestions = configRepo.chatExampleQuestions

    private var loadConversationJob: Job? = null
    private var askQuestionJob: Job? = null
    private var loadEarlierQuestionsJob: Job? = null

    init {
        viewModelScope.launch {
            if (chatRepo.isChatIntroSeen.first()) {
                loadConversation()
            } else {
                _uiState.value = Onboarding
            }
        }
    }

    fun onResume() {
        // In case the user changes their consent setting while away from Chat
        _isAnalyticsEnabled.value = analyticsClient.isAnalyticsEnabled()
        viewModelScope.launch {
            if (chatRepo.isChatIntroSeen.first()) {
                loadConversation()
            }
        }
    }

    fun onPause() {
        loadConversationJob?.cancel()
        askQuestionJob?.cancel()
        loadEarlierQuestionsJob?.cancel()
        val currentState = _uiState.value
        if (currentState is Default) {
            _uiState.value = currentState.copy(
                isLoading = false,
                isLoadingEarlierQuestions = false
            )
        }
    }

    fun loadConversation() {
        if (loadConversationJob?.isActive == true) return

        _uiState.value = when (val currentState = _uiState.value) {
            is Default -> currentState.copy(isLoading = true)
            else -> Default(isLoading = true)
        }

        loadConversationJob = viewModelScope.launch {
            chatRepo.getConversation()?.let { result ->
                handleChatResult(result) { conversation ->
                    val currentState = _uiState.value as? Default
                    val latestEntries = conversation.answeredQuestions.toChatEntries(conversation.id)
                    val olderEntries = currentState?.olderEntriesThan(latestEntries).orEmpty()

                    _uiState.value = Default(
                        question = currentState?.question ?: "",
                        chatEntries = LinkedHashMap<String, ChatEntry>().apply {
                            putAll(olderEntries)
                            putAll(latestEntries)
                        },
                        // If earlier pages have already been loaded keep paging from the oldest
                        earlierQuestionsUrl = if (olderEntries.isNotEmpty()) {
                            currentState?.earlierQuestionsUrl
                        } else {
                            conversation.earlierQuestionsUrl
                        }
                    )

                    conversation.pendingQuestion?.let { pendingQuestion ->
                        _uiState.updateDefault { it.copy(isLoading = true) }

                        addChatEntry(
                            questionId = pendingQuestion.id,
                            question = pendingQuestion.message,
                            conversationId = conversation.id,
                            answerId = ""
                        )
                        getAnswer(
                            conversationId = conversation.id,
                            questionId = pendingQuestion.id
                        )
                    }
                }
            } ?: run {
                val currentQuestion = (_uiState.value as? Default)?.question ?: ""
                _uiState.value = Default(question = currentQuestion)
            }
        }
    }

    fun loadEarlierQuestions() {
        val earlierQuestionsUrl = earlierQuestionsUrlToLoad() ?: return

        _uiState.updateDefault { it.copy(isLoadingEarlierQuestions = true) }

        loadEarlierQuestionsJob = viewModelScope.launch {
            when (val result = chatRepo.getEarlierQuestions(earlierQuestionsUrl)) {
                is Success -> {
                    val page = result.value
                    _uiState.updateDefault { state ->
                        val earlierEntries = page.questions
                            .toChatEntries()
                            .filterKeys { it !in state.chatEntries }
                        state.copy(
                            chatEntries = LinkedHashMap<String, ChatEntry>().apply {
                                putAll(earlierEntries)
                                putAll(state.chatEntries)
                            },
                            earlierQuestionsUrl = page.earlierQuestionsUrl,
                            isLoadingEarlierQuestions = false
                        )
                    }
                    analyticsClient.chatEarlierQuestionsLoadedEvent()
                }
                // The earlier questions no longer exist (e.g. they have expired), so treat this as
                // the start of the conversation rather than offering a retry that cannot succeed
                is NotFound -> _uiState.updateDefault {
                    it.copy(earlierQuestionsUrl = null, isLoadingEarlierQuestions = false)
                }
                is AuthError -> {
                    _uiState.updateDefault { it.copy(isLoadingEarlierQuestions = false) }
                    authRepo.clear()
                    _authError.emit(Unit)
                }
                else -> _uiState.updateDefault {
                    it.copy(isLoadingEarlierQuestions = false, isEarlierQuestionsError = true)
                }
            }
        }
    }

    private fun earlierQuestionsUrlToLoad(): String? {
        val currentState = _uiState.value as? Default
        val canLoad = currentState?.isEarlierQuestionsError == false &&
            loadEarlierQuestionsJob?.isActive != true &&
            loadConversationJob?.isActive != true
        return currentState?.earlierQuestionsUrl?.takeIf { canLoad }
    }

    fun onEarlierQuestionsRetry() {
        _uiState.updateDefault { it.copy(isEarlierQuestionsError = false) }
        loadEarlierQuestions()
    }

    fun onEarlierQuestionsErrorDismissed() {
        _uiState.updateDefault { it.copy(isEarlierQuestionsError = false) }
    }

    fun clearConversation() {
        viewModelScope.launch {
            _uiState.value = Default(isLoading = true)
            chatRepo.clearConversation()
            _uiState.updateDefault { it.copy(isLoading = false) }
        }
    }

    fun setChatIntroSeen() {
        viewModelScope.launch {
            chatRepo.saveChatIntroSeen()
            _uiState.value = Default()
        }
    }

    fun onSubmit(
        question: String,
        isSuggestedPrompt: Boolean
    ) {
        if (askQuestionJob?.isActive == true) return

        val isPiiError = StringCleaner.includesPII(question)
        _uiState.updateDefault { it.copy(isPiiError = isPiiError) }

        if (!isPiiError) {
            askQuestionJob = viewModelScope.launch {
                _uiState.updateDefault { it.copy(isLoading = true) }

                val result = chatRepo.askQuestion(
                    question = question.trim(),
                    isSuggestedPrompt = isSuggestedPrompt
                )
                handleChatResult(result) { answeredQuestion ->
                    addChatEntry(
                        questionId = answeredQuestion.id,
                        question = answeredQuestion.message,
                        conversationId = answeredQuestion.conversationId,
                        answerId = ""
                    )
                    onQuestionUpdated("")
                    getAnswer(
                        conversationId = answeredQuestion.conversationId,
                        questionId = answeredQuestion.id
                    )
                }
            }
        }
    }

    fun onQuestionUpdated(
        question: String,
        characterLimit: Int = 300,
        characterWarningThreshold: Int = 50
    ) {
        val remainingCharacters = characterLimit - question.length
        val displayCharacterError = remainingCharacters < 0

        _uiState.updateDefault {
            it.copy(
                question = question,
                isPiiError = false,
                displayCharacterWarning = remainingCharacters in 0..characterWarningThreshold,
                displayCharacterError = displayCharacterError,
                charactersRemaining = characterLimit - question.length
            )
        }
    }

    fun onFeedbackGiven(
        conversationId: String,
        answerId: String,
        reaction: String
    ) {
        viewModelScope.launch {
            handleChatResult(
                chatRepo.giveFeedback(
                    conversationId = conversationId,
                    answerId = answerId,
                    reaction = reaction
                )
            ) {
                updateFeedbackReaction(answerId, reaction)
            }
        }
    }

    fun onPageView(
        screenClass: String,
        screenName: String,
        title: String
    ) {
        analyticsClient.screenView(
            screenClass = screenClass,
            screenName = screenName,
            title = title
        )
    }

    fun onNavigationActionItemClicked(
        text: String,
        url: String
    ) {
        onExternalButtonClick(text, url)
    }

    fun onFunctionActionItemClicked(
        text: String,
        section: String,
        action: String
    ) {
        analyticsClient.buttonFunction(
            text = text,
            section = section,
            action = action
        )
    }

    fun onQuestionSubmit() {
        analyticsClient.chat()
    }

    fun onExampleQuestionsViewed() {
        val questions = chatExampleQuestions
        if (!questions.isNullOrEmpty()) {
            analyticsClient.viewItemListEvent(
                ecommerceEvent = EcommerceEvent(
                    itemListId = CHAT_SUGGESTIONS_LIST_ID,
                    itemListName = CHAT_SUGGESTIONS_LIST_NAME,
                    items = questions.map { question -> chatSuggestionItem(question) },
                    totalItemCount = questions.size
                )
            )
        }
    }

    fun onExampleQuestionSelected(
        question: String,
        index: Int
    ) {
        analyticsClient.chat(type = "suggestion", section = "chat")

        analyticsClient.selectItemEvent(
            ecommerceEvent = EcommerceEvent(
                itemListId = CHAT_SUGGESTIONS_LIST_ID,
                itemListName = CHAT_SUGGESTIONS_LIST_NAME,
                items = listOf(chatSuggestionItem(question)),
                totalItemCount = chatExampleQuestions?.size ?: 0
            ),
            selectedItemIndex = index + 1 // not zero indexed
        )
    }

    private fun chatSuggestionItem(
        question: String
    ) = EcommerceEvent.Item(
        itemName = question,
        itemCategory = CHAT_SUGGESTION_ITEM_CATEGORY,
        locationId = ""
    )

    fun onButtonClicked(
        text: String,
        section: String
    ) {
        analyticsClient.buttonClick(
            text = text,
            section = section
        )
    }

    fun onMarkdownLinkClicked(
        text: String,
        url: String
    ) {
        analyticsClient.chatMarkdownLinkClick(text = text, url = url)
    }

    fun onSourcesExpanded() {
        analyticsClient.buttonFunction(
            text = Analytics.RESPONSE_SOURCE_LINKS_OPENED,
            section = Analytics.RESPONSE,
            action = Analytics.RESPONSE_SOURCE_LINKS_OPENED
        )
    }

    fun onPrivacyPolicyView(
        text: String,
        url: String
    ) {
        onExternalButtonClick(text, url)
    }

    fun onTermsView(
        text: String,
        url: String
    ) {
        onExternalButtonClick(text, url)
    }

    private fun onExternalButtonClick(
        text: String,
        url: String
    ) {
        analyticsClient.buttonClick(
            text = text,
            url = url,
            external = true
        )
    }

    fun onFeedbackClick(
        text: String,
        action: String,
        questionId: String
    ) {
        analyticsClient.chatFeedback(text = text, action = action, questionId = questionId)
    }

    private suspend fun getAnswer(
        conversationId: String,
        questionId: String
    ) {
        handleChatResult(
            chatRepo.getAnswer(
                conversationId = conversationId,
                questionId = questionId
            )
        ) { answer ->
            updateChatEntry(questionId, answer)
            _uiState.updateDefault { it.copy(isLoading = false) }
            analyticsClient.chatQuestionAnswerReturnedEvent()
        }
    }

    private suspend fun <T> handleChatResult(
        chatResult: ChatResult<T>,
        onSuccess: suspend (T) -> Unit
    ) {
        when (chatResult) {
            is Success -> onSuccess(chatResult.value)
            is ValidationError -> _uiState.updateDefault {
                it.copy(isLoading = false, isPiiError = true)
            }
            is NotFound -> _uiState.value = Error(canRetry = true)
            is AuthError -> {
                authRepo.clear()
                _authError.emit(Unit)
            }
            else -> _uiState.value = Error(canRetry = false)
        }
    }

    private fun addChatEntry(
        questionId: String,
        question: String,
        conversationId: String,
        answerId: String
    ) {
        _uiState.updateDefault {
            it.copy(
                chatEntries = LinkedHashMap(it.chatEntries).apply {
                    put(
                        questionId,
                        ChatEntry(
                            id = questionId,
                            question = question,
                            answer = "",
                            sources = emptyList(),
                            conversationId = conversationId,
                            answerId = answerId
                        )
                    )
                }
            )
        }
    }

    private fun updateChatEntry(
        questionId: String,
        answer: Answer?
    ) {
        if (answer != null) {
            (_uiState.value as Default).chatEntries[questionId]?.let { chatEntry ->
                chatEntry.answer = answer.message
                chatEntry.sources = answer.sources?.map { source ->
                    "[${source.title}](${source.url})"
                }
                chatEntry.answerId = answer.id
            }
        }
    }

    private fun updateFeedbackReaction(
        answerId: String,
        reaction: String
    ) {
        _uiState.updateDefault { state ->
            val entry = state.chatEntries.entries.firstOrNull { it.value.answerId == answerId }
                ?: return@updateDefault state
            state.copy(
                chatEntries = LinkedHashMap(state.chatEntries).apply {
                    put(entry.key, entry.value.copy(feedbackReaction = reaction))
                }
            )
        }
    }

    private fun List<AnsweredQuestion>.toChatEntries(
        conversationId: String? = null
    ): LinkedHashMap<String, ChatEntry> =
        mapNotNull { question ->
            question.answer?.let { answer ->
                question.id to ChatEntry(
                    id = question.id,
                    question = question.message,
                    answer = answer.message,
                    sources = answer.sources?.map { source ->
                        "[${source.title}](${source.url})"
                    },
                    shouldAnimate = false,
                    conversationId = conversationId ?: question.conversationId,
                    answerId = answer.id,
                    feedbackReaction = answer.feedback?.reaction
                )
            }
        }.toMap(LinkedHashMap())

    /**
     * Returns the entries already displayed that precede [latestEntries], i.e. those loaded from
     * earlier pages. Reloading the conversation only returns the latest page, so without this any
     * earlier history the user has scrolled back through would be lost (e.g. on resume).
     *
     * Entries are only retained if the latest page overlaps with what is displayed, otherwise
     * there is no way to tell if they are contiguous.
     */
    private fun Default.olderEntriesThan(
        latestEntries: Map<String, ChatEntry>
    ): Map<String, ChatEntry> {
        val firstLatestId = latestEntries.keys.firstOrNull()
        return if (firstLatestId == null || firstLatestId !in chatEntries) {
            emptyMap()
        } else {
            chatEntries.entries
                .takeWhile { it.key != firstLatestId }
                .associateTo(LinkedHashMap()) { it.key to it.value }
        }
    }

    private inline fun MutableStateFlow<ChatUiState?>.updateDefault(
        transform: (Default) -> Default
    ) {
        update { state ->
            if (state is Default) transform(state) else state
        }
    }
}
