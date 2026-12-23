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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uk.gov.govuk.analytics.AnalyticsClient
import uk.gov.govuk.analytics.data.local.model.EcommerceEvent
import uk.gov.govuk.chat.ChatUiState.Default
import uk.gov.govuk.chat.ChatUiState.Error
import uk.gov.govuk.chat.data.ChatRepo
import uk.gov.govuk.chat.data.remote.ChatResult
import uk.gov.govuk.chat.data.remote.ChatResult.AuthError
import uk.gov.govuk.chat.data.remote.ChatResult.NotFound
import uk.gov.govuk.chat.data.remote.ChatResult.Success
import uk.gov.govuk.chat.data.remote.ChatResult.ValidationError
import uk.gov.govuk.chat.data.remote.model.Answer
import uk.gov.govuk.chat.data.remote.model.ConversationQuestions
import uk.gov.govuk.chat.domain.Analytics
import uk.gov.govuk.chat.domain.StringCleaner
import uk.gov.govuk.chat.ui.model.ChatEntry
import uk.gov.govuk.config.data.ConfigRepo
import uk.gov.govuk.data.auth.AuthRepo

private const val CHAT_SUGGESTIONS_LIST_ID = "chat suggestions"
private const val CHAT_SUGGESTIONS_LIST_NAME = "chat suggestions"
private const val CHAT_SUGGESTION_ITEM_CATEGORY = "chat_suggestion"

internal sealed class ChatUiState {
    data class Error(
        val canRetry: Boolean
    ) : ChatUiState()
    data class Default(
        val question: String = "",
        val chatEntries: LinkedHashMap<String, ChatEntry> = linkedMapOf(),
        val pendingQuestion: String? = null,
        val isLoading: Boolean = false,
        val isPiiError: Boolean = false,
        val displayCharacterWarning: Boolean = false,
        val displayCharacterError: Boolean = false,
        val charactersRemaining: Int = 0,
        val isWelcomeVisible: Boolean = true,
        // Separate from isLoading, so the user can still send a question or clear the chat
        val earlierQuestions: EarlierQuestions = EarlierQuestions.None
    ) : ChatUiState()
}

@Suppress("TooManyFunctions")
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
    private var earlierQuestionsJob: Job? = null

    init {
        loadConversation()
    }

    fun onResume() {
        // In case the user changes their consent setting while away from Chat
        _isAnalyticsEnabled.value = analyticsClient.isAnalyticsEnabled()
        // Let a chat that fits on screen try a failed earlier questions load again
        _uiState.updateDefault { state ->
            val earlierQuestions = state.earlierQuestions
            if (earlierQuestions is EarlierQuestions.Available && earlierQuestions.lastLoadFailed) {
                state.copy(earlierQuestions = earlierQuestions.copy(lastLoadFailed = false))
            } else {
                state
            }
        }
        loadConversation()
    }

    fun onPause() {
        // Deliberately not cancelling an earlier questions load, so it survives rotation
        loadConversationJob?.cancel()
        askQuestionJob?.cancel()
        val currentState = _uiState.value
        if (currentState is Default) {
            // A cancelled first question leaves no entries, so bring the welcome back
            _uiState.value = currentState.copy(
                isLoading = false,
                isWelcomeVisible = currentState.chatEntries.isEmpty()
            )
        }
    }

    fun loadConversation() {
        if (loadConversationJob?.isActive == true) return

        _uiState.value = when (val currentState = _uiState.value) {
            is Default -> currentState.copy(isLoading = true)
            // Hide the welcome until we know whether there is an existing conversation
            else -> Default(isLoading = true, isWelcomeVisible = false)
        }

        loadConversationJob = viewModelScope.launch {
            chatRepo.getConversation()?.let { result ->
                handleChatResult(result) { conversation ->
                    var isContinuation = false
                    _uiState.update { currentState ->
                        val current = currentState as? Default ?: Default()
                        val refreshed = mergeRefreshedPage(
                            chatEntries = current.chatEntries,
                            earlierQuestions = current.earlierQuestions,
                            conversation = conversation
                        )
                        isContinuation = refreshed.isContinuation
                        Default(
                            question = current.question,
                            chatEntries = refreshed.chatEntries,
                            earlierQuestions = refreshed.earlierQuestions,
                            isWelcomeVisible = refreshed.chatEntries.isEmpty() &&
                                conversation.pendingQuestion == null
                        )
                    }
                    // A load still running is for the entries that were replaced
                    if (!isContinuation) earlierQuestionsJob?.cancel()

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
                earlierQuestionsJob?.cancel()
                val currentQuestion = (_uiState.value as? Default)?.question ?: ""
                _uiState.value = Default(question = currentQuestion)
            }
        }
    }

    /**
     * Loads the page of questions before those loaded, if there is one and it isn't already loading.
     */
    fun loadEarlierQuestions() {
        // Only one page is requested at a time, as only Available moves to Loading. This is checked in the
        // same atomic update rather than on the job, which is briefly still active after its page is shown
        var request: EarlierQuestions.Loading? = null
        _uiState.updateDefault { state ->
            val earlierQuestions = state.earlierQuestions
            if (earlierQuestions is EarlierQuestions.Available) {
                val loading = EarlierQuestions.Loading(
                    conversationId = earlierQuestions.conversationId,
                    url = earlierQuestions.url,
                    pagesLoaded = earlierQuestions.pagesLoaded
                )
                request = loading
                state.copy(earlierQuestions = loading)
            } else {
                request = null
                state
            }
        }
        val loading = request ?: return

        earlierQuestionsJob = viewModelScope.launch {
            val result = chatRepo.getEarlierQuestions(
                conversationId = loading.conversationId,
                earlierQuestionsUrl = loading.url
            )
            onEarlierQuestionsResult(loading, result)
        }
    }

    private suspend fun onEarlierQuestionsResult(
        loading: EarlierQuestions.Loading,
        result: ChatResult<ConversationQuestions>
    ) {
        when (result) {
            is Success -> {
                val isApplied = updateEarlierQuestions(loading) { state ->
                    val (chatEntries, earlierQuestions) = prependEarlierPage(
                        chatEntries = state.chatEntries,
                        page = result.value,
                        loading = loading
                    )
                    state.copy(chatEntries = chatEntries, earlierQuestions = earlierQuestions)
                }
                if (isApplied) analyticsClient.chatEarlierQuestionsLoadedEvent()
            }
            // The question before the earlier ones no longer exists (e.g. it's expired), so neither do the
            // earlier ones and asking again can't succeed
            is NotFound -> updateEarlierQuestions(loading) { state ->
                state.copy(
                    earlierQuestions = if (loading.pagesLoaded > 0) {
                        EarlierQuestions.End(loading.pagesLoaded)
                    } else {
                        EarlierQuestions.None
                    }
                )
            }
            is AuthError -> {
                updateEarlierQuestions(loading) { state ->
                    state.copy(earlierQuestions = loading.toAvailable(lastLoadFailed = false))
                }
                onAuthError()
            }
            else -> onEarlierQuestionsFailed(loading)
        }
    }

    private fun onEarlierQuestionsFailed(
        loading: EarlierQuestions.Loading
    ) {
        // TODO GOVUKAPP-4563: AC4 (error message and retry) is on hold until design and content agree it.
        // Until then a failed load shows no error, and scrolling back to the top tries again.
        updateEarlierQuestions(loading) { state ->
            state.copy(earlierQuestions = loading.toAvailable(lastLoadFailed = true))
        }
    }

    /**
     * Applies an earlier questions result, unless the chat has changed since it was requested (e.g. it was
     * cleared or replaced by a different conversation). Returns whether it was applied.
     */
    private inline fun updateEarlierQuestions(
        loading: EarlierQuestions.Loading,
        transform: (Default) -> Default
    ): Boolean {
        var isApplied = false
        _uiState.update { state ->
            if (state is Default && state.earlierQuestions == loading) {
                isApplied = true
                transform(state)
            } else {
                isApplied = false
                state
            }
        }
        return isApplied
    }

    private fun EarlierQuestions.Loading.toAvailable(
        lastLoadFailed: Boolean
    ) = EarlierQuestions.Available(
        conversationId = conversationId,
        url = url,
        pagesLoaded = pagesLoaded,
        lastLoadFailed = lastLoadFailed
    )

    fun clearConversation() {
        earlierQuestionsJob?.cancel()
        viewModelScope.launch {
            _uiState.value = Default(isLoading = true)
            chatRepo.clearConversation()
            _uiState.updateDefault { it.copy(isLoading = false) }
        }
    }

    fun onSubmit(
        question: String,
        isSuggestedPrompt: Boolean
    ): Boolean {
        if (askQuestionJob?.isActive == true) return false

        val isPiiError = StringCleaner.includesPII(question)
        _uiState.updateDefault { it.copy(isPiiError = isPiiError) }

        if (!isPiiError) {
            askQuestionJob = viewModelScope.launch {
                // Show the question immediately so the user can see it's in flight.
                // Held outside chatEntries so it never has an id that could be sent to the api.
                // The welcome clears as soon as a question is sent
                _uiState.updateDefault {
                    it.copy(
                        isLoading = true,
                        isWelcomeVisible = false,
                        pendingQuestion = question.trim()
                    )
                }

                try {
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
                } finally {
                    _uiState.updateDefault { it.copy(pendingQuestion = null) }
                }
            }
        }

        return !isPiiError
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
        // Ignore repeated or rapid taps whilst a question is already being submitted
        if (!onSubmit(question = question, isSuggestedPrompt = true)) return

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

    fun onQuestionCopied() {
        analyticsClient.menuItemFunction(
            text = Analytics.COPY_TO_CLIPBOARD,
            section = Analytics.QUESTION,
            action = Analytics.COPY
        )
    }

    fun onAnswerCopied() {
        analyticsClient.menuItemFunction(
            text = Analytics.COPY_TO_CLIPBOARD,
            section = Analytics.RESPONSE,
            action = Analytics.COPY
        )
    }

    fun onPrivacyPolicyView(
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
                it.copy(
                    isLoading = false,
                    isPiiError = true,
                    isWelcomeVisible = it.chatEntries.isEmpty()
                )
            }
            is NotFound -> _uiState.value = Error(canRetry = true)
            is AuthError -> onAuthError()
            else -> _uiState.value = Error(canRetry = false)
        }
    }

    private suspend fun onAuthError() {
        authRepo.clear()
        _authError.emit(Unit)
    }

    private fun addChatEntry(
        questionId: String,
        question: String,
        conversationId: String,
        answerId: String
    ) {
        _uiState.updateDefault {
            it.copy(
                // Clear in the same update so the chat is never briefly empty
                pendingQuestion = null,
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
        if (answer == null) return
        // Replaced rather than changed in place, so the ui sees the new answer
        _uiState.updateDefault { state ->
            val chatEntry = state.chatEntries[questionId] ?: return@updateDefault state
            state.copy(
                chatEntries = LinkedHashMap(state.chatEntries).apply {
                    put(
                        questionId,
                        chatEntry.copy(
                            answer = answer.message,
                            sources = answer.sources?.map { source ->
                                "[${source.title}](${source.url})"
                            },
                            answerId = answer.id
                        )
                    )
                }
            )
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

    private inline fun MutableStateFlow<ChatUiState?>.updateDefault(
        transform: (Default) -> Default
    ) {
        update { state ->
            if (state is Default) transform(state) else state
        }
    }
}
