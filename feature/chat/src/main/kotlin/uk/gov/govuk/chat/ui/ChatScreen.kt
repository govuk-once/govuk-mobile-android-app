package uk.gov.govuk.chat.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uk.gov.govuk.chat.ChatUiState
import uk.gov.govuk.chat.ChatViewModel
import uk.gov.govuk.chat.EarlierQuestions
import uk.gov.govuk.chat.R
import uk.gov.govuk.chat.domain.Analytics
import uk.gov.govuk.chat.ui.component.ChatEntry
import uk.gov.govuk.chat.ui.component.ChatInput
import uk.gov.govuk.chat.ui.component.EarlierQuestionsAnnouncer
import uk.gov.govuk.chat.ui.component.EarlierQuestionsStatus
import uk.gov.govuk.chat.ui.component.IntroMessages
import uk.gov.govuk.chat.ui.component.LargeFontPreviews
import uk.gov.govuk.chat.ui.component.rememberWidthAwareLazyListState
import uk.gov.govuk.chat.ui.model.ChatEntry as ChatEntryModel
import uk.gov.govuk.config.data.remote.model.ChatUrls
import uk.gov.govuk.design.ui.component.BodyRegularLabel
import uk.gov.govuk.design.ui.component.InfoAlert
import uk.gov.govuk.design.ui.component.RunOnceLaunchedEffect
import uk.gov.govuk.design.ui.component.SmallHorizontalSpacer
import uk.gov.govuk.design.ui.component.Title2BoldLabel
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.govkit.accessibility.isTalkBackEnabled

@Suppress("LongParameterList") // A holder for the screen's analytics callbacks
internal class AnalyticsEvents(
    val onPageView: (String, String, String) -> Unit,
    val onNavigationActionItemClicked: (String, String) -> Unit,
    val onFunctionActionItemClicked: (String, String, String) -> Unit,
    val onQuestionSubmit: () -> Unit,
    val onMarkdownLinkClicked: (String, String) -> Unit,
    val onSourcesExpanded: () -> Unit,
    val onExampleQuestionsViewed: () -> Unit,
    val onPrivacyNoticeClicked: (String, String) -> Unit,
    val onQuestionCopied: () -> Unit,
    val onAnswerCopied: () -> Unit
)

internal class UiEvents(
    val onQuestionUpdated: (String) -> Unit,
    val onSubmit: (question: String, isSuggestedPrompt: Boolean) -> Unit,
    val onClear: () -> Unit,
    val onFeedbackGiven: (String, String, String) -> Unit,
    val onFeedbackClick: (String, String, String) -> Unit,
    val onExampleQuestionSelected: (String, Int) -> Unit,
    val onLoadEarlierQuestions: () -> Unit = { }
)

@Composable
internal fun ChatRoute(
    launchBrowser: (url: String) -> Unit,
    onAuthError: () -> Unit,
    onChatOpened: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: ChatViewModel = hiltViewModel()

    // Opening chat (from the tab bar or a deep link) hides the home chat banner
    LaunchedEffect(Unit) {
        onChatOpened()
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isAnalyticsEnabled by viewModel.isAnalyticsEnabled.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onResume()
                Lifecycle.Event.ON_PAUSE -> viewModel.onPause()
                else -> { /* ignore other lifecycle events */ }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Remembered, so the chat entries' callbacks are the same on every recomposition (e.g. each keystroke)
    // and the entries aren't recomposed
    val currentLaunchBrowser by rememberUpdatedState(launchBrowser)
    val stableLaunchBrowser: (String) -> Unit = remember { { url -> currentLaunchBrowser(url) } }

    val onPageView: (String, String, String) -> Unit = remember(viewModel) {
        { klass, name, title ->
            viewModel.onPageView(
                screenClass = klass,
                screenName = name,
                title = title
            )
        }
    }

    val analyticsEvents = remember(viewModel) {
        AnalyticsEvents(
            onPageView = onPageView,
            onNavigationActionItemClicked = { text, url ->
                viewModel.onNavigationActionItemClicked(text, url)
            },
            onFunctionActionItemClicked = { text, section, action ->
                viewModel.onFunctionActionItemClicked(text, section, action)
            },
            onQuestionSubmit = { viewModel.onQuestionSubmit() },
            onMarkdownLinkClicked = { text, url -> viewModel.onMarkdownLinkClicked(text, url) },
            onSourcesExpanded = { viewModel.onSourcesExpanded() },
            onExampleQuestionsViewed = { viewModel.onExampleQuestionsViewed() },
            onPrivacyNoticeClicked = { text, url ->
                viewModel.onPrivacyPolicyView(text = text, url = url)
            },
            onQuestionCopied = { viewModel.onQuestionCopied() },
            onAnswerCopied = { viewModel.onAnswerCopied() }
        )
    }

    val uiEvents = remember(viewModel) {
        UiEvents(
            onQuestionUpdated = { question ->
                viewModel.onQuestionUpdated(question)
            },
            onSubmit = { question, isSuggestedPrompt ->
                viewModel.onSubmit(question = question, isSuggestedPrompt = isSuggestedPrompt)
            },
            onClear = {
                viewModel.clearConversation()
            },
            onFeedbackGiven = { conversationId, answerId, reaction ->
                viewModel.onFeedbackGiven(conversationId, answerId, reaction)
            },
            onFeedbackClick = { text, action, questionId ->
                viewModel.onFeedbackClick(text, action, questionId)
            },
            onExampleQuestionSelected = { question, index ->
                viewModel.onExampleQuestionSelected(question, index)
            },
            onLoadEarlierQuestions = { viewModel.loadEarlierQuestions() }
        )
    }

    uiState?.let {
        when (it) {
            is ChatUiState.Error -> {
                ErrorScreen(
                    canRetry = it.canRetry,
                    onPageView = onPageView,
                    onRetry = { viewModel.clearConversation() },
                    launchBrowser = stableLaunchBrowser,
                    modifier = modifier
                )
            }
            is ChatUiState.Default -> {
                ChatScreen(
                    uiState = it,
                    analyticsEvents = analyticsEvents,
                    launchBrowser = stableLaunchBrowser,
                    hasConversation = it.chatEntries.isNotEmpty() || it.pendingQuestion != null,
                    uiEvents = uiEvents,
                    chatUrls = viewModel.chatUrls,
                    chatExampleQuestions = viewModel.chatExampleQuestions,
                    isAnalyticsEnabled = isAnalyticsEnabled,
                    modifier = modifier
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.authError.collect {
            onAuthError()
        }
    }
}

@Suppress("MagicNumber")
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatScreen(
    uiState: ChatUiState.Default,
    launchBrowser: (String) -> Unit,
    hasConversation: Boolean,
    uiEvents: UiEvents,
    analyticsEvents: AnalyticsEvents,
    chatUrls: ChatUrls,
    chatExampleQuestions: List<String>?,
    modifier: Modifier = Modifier,
    isAnalyticsEnabled: Boolean = false,
    isTalkBackActive: Boolean = isTalkBackEnabled(),
    isImeVisible: Boolean = WindowInsets.isImeVisible
) {
    // A submitted question the api hasn't accepted yet, shown immediately so the user can see
    // it's in flight. It has no server id until the api responds, so it's displayed under a
    // local key and never shown feedback, as feedback would send that key to analytics and the
    // api. Once the api responds it's replaced by the real entry in chatEntries.
    val pendingChatEntry = remember(uiState.pendingQuestion) {
        uiState.pendingQuestion?.let { question ->
            PENDING_QUESTION_KEY to ChatEntryModel(
                id = PENDING_QUESTION_KEY,
                question = question,
                answer = "",
                sources = emptyList(),
                conversationId = "",
                answerId = ""
            )
        }
    }
    // Only rebuilt when the entries change, not on every recomposition (e.g. each keystroke)
    val chatEntries = remember(uiState.chatEntries, pendingChatEntry) {
        uiState.chatEntries.toList() + listOfNotNull(pendingChatEntry)
    }
    val itemIndexByKey = remember(chatEntries) { itemIndexByKey(chatEntries) }
    // The items aren't known until an existing conversation has loaded
    val isListReady = !uiState.isLoading || chatEntries.isNotEmpty()
    val itemIndex = remember(itemIndexByKey, isListReady) { itemIndexLookup(itemIndexByKey, isListReady) }
    val listState = rememberWidthAwareLazyListState(itemIndex)
    // Read when scrolling, rather than captured when the scroll was started, as entries may be added before
    // the scroll happens (e.g. earlier questions loaded during an auto scroll's delay)
    val lastChatEntryIndex by rememberUpdatedState(lastChatEntryIndex(chatEntries.size))
    val animationDelay = 500
    val coroutineScope = rememberCoroutineScope()
    var showPiiErrorDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val questionClipLabel = stringResource(R.string.clipboard_label_question)
    val answerClipLabel = stringResource(R.string.clipboard_label_answer)
    val headerFocusRequester = remember { FocusRequester() }
    var isInputFocused by remember { mutableStateOf(false) }

    val entryKeys = remember(chatEntries) { chatEntries.map { it.first } }
    val prepend = keepReadingPositionOnPrepend(
        listState = listState,
        entryKeys = entryKeys
    )
    val prependFocusTarget = rememberPrependFocusTarget(
        listState = listState,
        prepend = prepend,
        canMoveFocus = isTalkBackActive && !isInputFocused
    )

    LoadEarlierQuestionsEffect(
        listState = listState,
        earlierQuestions = uiState.earlierQuestions,
        itemCount = lastChatEntryIndex + 2,
        hasEntries = uiState.chatEntries.isNotEmpty(),
        onLoadEarlierQuestions = uiEvents.onLoadEarlierQuestions
    )

    val earlierQuestionsAnnouncement = rememberEarlierQuestionsAnnouncement(uiState.earlierQuestions)

    LaunchedEffect(uiState.isPiiError) {
        if (uiState.isPiiError) {
            showPiiErrorDialog = true
        }
    }

    RunOnceLaunchedEffect {
        analyticsEvents.onPageView(
            Analytics.CHAT_SCREEN_CLASS,
            Analytics.CHAT_SCREEN_NAME,
            Analytics.CHAT_SCREEN_TITLE
        )
    }

    Box(
        modifier.fillMaxSize()
            .background(GovUkTheme.colourScheme.surfaces.chatBackground)
            .padding(top = GovUkTheme.spacing.medium)
    ) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = GovUkTheme.spacing.medium)
            ) {
                item(key = HEADER_KEY) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Title2BoldLabel(
                            text = stringResource(R.string.bot_header_text),
                            modifier = Modifier
                                .padding(vertical = GovUkTheme.spacing.medium)
                                .weight(1f)
                                .focusRequester(headerFocusRequester)
                                .focusable()
                                .semantics { heading() },
                            textAlign = TextAlign.Center
                        )
                    }
                }

                item(key = EARLIER_QUESTIONS_STATUS_KEY) {
                    EarlierQuestionsStatus(earlierQuestions = uiState.earlierQuestions)
                }

                item(key = INTRO_KEY) {
                    val privacyNoticeLinkText = stringResource(R.string.privacy_notice_footer_link_text)
                    IntroMessages(
                        isWelcomeVisible = uiState.isWelcomeVisible && chatEntries.isEmpty(),
                        isPromptVisible = uiState.question.isEmpty() && !isImeVisible && !uiState.isLoading,
                        onExampleQuestionsViewed = analyticsEvents.onExampleQuestionsViewed,
                        onExampleQuestionClicked = uiEvents.onExampleQuestionSelected,
                        chatExampleQuestions = chatExampleQuestions,
                        onPrivacyNoticeClicked = {
                            launchBrowser(chatUrls.privacyNotice)
                            analyticsEvents.onPrivacyNoticeClicked(
                                privacyNoticeLinkText,
                                chatUrls.privacyNotice
                            )
                        }
                    )
                }

                items(
                    items = chatEntries,
                    key = { item -> item.first },
                    contentType = { CHAT_ENTRY_CONTENT_TYPE }
                ) { item ->
                    ChatEntry(
                        chatEntry = item.second,
                        onMarkdownLinkClicked = { text, url ->
                            launchBrowser(url)
                            analyticsEvents.onMarkdownLinkClicked(text, url)
                        },
                        animationDelay = animationDelay,
                        onSourcesExpanded = {
                            analyticsEvents.onSourcesExpanded()
                            coroutineScope.launch {
                                delay(150)
                                listState.animateScrollBy(128f)
                            }
                        },
                        onCopyQuestion = { text ->
                            text.copyToClipboard(context, questionClipLabel, hapticFeedback)
                            analyticsEvents.onQuestionCopied()
                        },
                        onCopyAnswer = { text ->
                            text.copyToClipboard(context, answerClipLabel, hapticFeedback)
                            analyticsEvents.onAnswerCopied()
                        },
                        questionFocusRequester = prependFocusTarget.focusRequesterFor(item.first)
                    )

                    // Feedback is part of the last answer - it scrolls when the answer scrolls
                    if (item == chatEntries.last() && item.first != PENDING_QUESTION_KEY) {
                        AnimatedFeedback(
                            chatEntry = item.second,
                            animationDelay = animationDelay,
                            isAnalyticsEnabled = isAnalyticsEnabled,
                            onFeedbackClick = { text, action, questionId ->
                                uiEvents.onFeedbackClick(text, action, questionId)
                            },
                            onFeedbackIconClick = { conversationId, answerId, reaction ->
                                uiEvents.onFeedbackGiven(conversationId, answerId, reaction)
                            },
                            onThankYouShown = {
                                coroutineScope.launch {
                                    delay(100)
                                    listState.animateScrollToItem(lastChatEntryIndex)
                                }
                            }
                        )
                    }
                }

                item(key = BOTTOM_SPACER_KEY) {
                    Spacer(Modifier.height(20.dp))
                }
            }

            // Focus is never moved away from the input, e.g. when earlier questions are loaded
            Column(Modifier.onFocusChanged { isInputFocused = it.hasFocus }) {
                ChatInput(
                    uiState,
                    hasConversation = hasConversation,
                    onNavigationActionItemClicked = { text, url ->
                        launchBrowser(url)
                        analyticsEvents.onNavigationActionItemClicked(text, url)
                    },
                    onFunctionActionItemClicked = { text, section, action ->
                        analyticsEvents.onFunctionActionItemClicked(text, section, action)
                    },
                    onClear = uiEvents.onClear,
                    onQuestionUpdated = uiEvents.onQuestionUpdated,
                    onSubmit = { question ->
                        uiEvents.onSubmit(question, false)
                        analyticsEvents.onQuestionSubmit()
                    },
                    chatUrls = chatUrls,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = GovUkTheme.spacing.medium)
                        .padding(
                            top = GovUkTheme.spacing.small,
                            bottom = GovUkTheme.spacing.medium
                        ),
                    isTalkBackActive = isTalkBackActive
                )
            }
        }

        // Overlaid, so it doesn't take up any space in the chat
        EarlierQuestionsAnnouncer(
            announcement = earlierQuestionsAnnouncement.announcement,
            onAnnounced = earlierQuestionsAnnouncement.onAnnounced,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    LaunchedEffect(Unit) {
        // Move focus to the header on screen load.
        // Header is a lazy item, to wait for it to be rendered before focusing
        delay(100)
        headerFocusRequester.requestFocus()
    }

    if (showPiiErrorDialog) {
        InfoAlert(
            title = R.string.pii_error_title,
            message = R.string.pii_error_message,
            buttonText = R.string.pii_error_ok_button,
            onDismiss = { showPiiErrorDialog = false }
        )
    }

    // Saveable so the auto scroll isn't repeated when the screen is recreated (e.g. on rotation).
    // TODO revisit when answers are streamed (AG-UI/SSE), the key won't change after the first chunk
    // so later chunks won't auto scroll
    var autoScrolledFor by rememberSaveable { mutableStateOf<String?>(null) }

    if (chatEntries.isNotEmpty()) {
        val (lastId, lastEntry) = chatEntries.last()
        val answer = lastEntry.answer
        LaunchedEffect(answer) {
            val autoScrollKey = "$lastId:${answer.isEmpty()}"
            if (autoScrollKey == autoScrolledFor) return@LaunchedEffect

            if (answer.isEmpty()) {
                // If the updated entry is the user's question then immediately scroll to the bottom
                // wait for the loading text to fade in and then scroll to the bottom again if required
                listState.animateScrollToItem(lastChatEntryIndex)
                delay(animationDelay.toLong() + 100)
                listState.animateScrollToItem(lastChatEntryIndex)
            } else {
                // Scroll after the answer fades in, then again after the feedback icons appear
                delay(animationDelay.toLong() + 100)
                listState.animateScrollToItem(lastChatEntryIndex)
                delay(ANIMATION_DURATION.toLong() * 2)
                listState.animateScrollToItem(lastChatEntryIndex)
            }
            autoScrolledFor = autoScrollKey
        }
    }
}

private enum class FeedbackSelection { Icons, Positive, Negative, ThankYou }

private const val THANK_YOU_DELAY_MILLIS = 500L
private const val ANIMATION_DURATION = 200
private const val PENDING_QUESTION_KEY = "pending_question"
private const val HEADER_KEY = "header"
private const val EARLIER_QUESTIONS_STATUS_KEY = "earlier_questions_status"
private const val INTRO_KEY = "intro"
private const val BOTTOM_SPACER_KEY = "bottom_spacer"
internal const val CHAT_ENTRY_CONTENT_TYPE = "chat_entry"

/**
 * The index of the first chat entry in the list, after the header, the earlier questions status and the intro
 * messages. These are always in the list (even if empty) so the entries are always at the same indices.
 */
internal const val FIRST_CHAT_ENTRY_INDEX = 3

/**
 * The index of the last chat entry in the list, the item scrolled to for the latest answer.
 */
internal fun lastChatEntryIndex(
    chatEntryCount: Int
) = FIRST_CHAT_ENTRY_INDEX + chatEntryCount - 1

private fun itemIndexLookup(
    itemIndexByKey: Map<Any, Int>,
    isListReady: Boolean
): ((Any) -> Int?)? = if (isListReady) { key -> itemIndexByKey[key] } else null

private fun itemIndexByKey(
    chatEntries: List<Pair<String, ChatEntryModel>>
): Map<Any, Int> = HashMap<Any, Int>(chatEntries.size + FIRST_CHAT_ENTRY_INDEX + 1).apply {
    put(HEADER_KEY, 0)
    put(EARLIER_QUESTIONS_STATUS_KEY, 1)
    put(INTRO_KEY, 2)
    chatEntries.forEachIndexed { index, (key, _) -> put(key, FIRST_CHAT_ENTRY_INDEX + index) }
    put(BOTTOM_SPACER_KEY, FIRST_CHAT_ENTRY_INDEX + chatEntries.size)
}

@Suppress("CyclomaticComplexMethod")
@Composable
private fun AnimatedFeedback(
    chatEntry: ChatEntryModel,
    animationDelay: Int,
    isAnalyticsEnabled: Boolean,
    onFeedbackClick: (String, String, String) -> Unit,
    onFeedbackIconClick: (String, String, String) -> Unit,
    onThankYouShown: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()

    // Start visible if the answer is already present
    var showFeedback by rememberSaveable(chatEntry.id) {
        mutableStateOf(chatEntry.answer.isNotBlank())
    }

    // Set when the survey is tapped
    var surveyLinkClicked by rememberSaveable(chatEntry.id) {
        mutableStateOf(chatEntry.feedbackReaction != null)
    }

    val positiveReaction = stringResource(R.string.chat_feedback_api_post_reaction_positive)
    val negativeReaction = stringResource(R.string.chat_feedback_api_post_reaction_negative)

    // The feedback reaction comes back with the answer response, or is set
    // when the feedback API call succeeds
    val feedbackSelection = when {
        chatEntry.feedbackReaction == null -> FeedbackSelection.Icons
        surveyLinkClicked || !isAnalyticsEnabled -> FeedbackSelection.ThankYou
        chatEntry.feedbackReaction == positiveReaction -> FeedbackSelection.Positive
        else -> FeedbackSelection.Negative
    }

    // Stop double taps on icons - guards on clicks below
    var iconClickProcessed by rememberSaveable(chatEntry.id) {
        mutableStateOf(false)
    }

    // Stop double taps on links - guards on clicks below
    var linkClickProcessed by rememberSaveable(chatEntry.id) {
        mutableStateOf(false)
    }

    // Move TalkBack focus to the link or Thank you text that replaces the icons.
    // Only set on an icon or link tap, so focus isn't moved when state is restored.
    val feedbackFocusRequester = remember { FocusRequester() }
    var moveFocusToFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(feedbackSelection) {
        if (moveFocusToFeedback) {
            moveFocusToFeedback = false
            feedbackFocusRequester.requestFocus()
        }
    }

    LaunchedEffect(chatEntry.answer) {
        if (chatEntry.answer.isBlank()) {
            showFeedback = false
        } else if (!showFeedback) {
            // Add the feedback links after the answer is rendered
            if (chatEntry.shouldAnimate) delay(animationDelay.toLong() + ANIMATION_DURATION.toLong())
            showFeedback = true
        }
    }

    // Scroll to the Thank you text when returning from the survey
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(feedbackSelection, lifecycleOwner) {
        if (feedbackSelection != FeedbackSelection.ThankYou) return@DisposableEffect onDispose { }

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onThankYouShown()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val positiveLinkText = stringResource(R.string.chat_feedback_positive_link_text)
    val negativeLinkText = stringResource(R.string.chat_feedback_negative_link_text)

    val positiveIconText = stringResource(R.string.chat_feedback_positive_icon_analytics_text)
    val negativeIconText = stringResource(R.string.chat_feedback_negative_icon_analytics_text)

    AnimatedVisibility(
        visible = showFeedback,
        enter =
        fadeIn(
            animationSpec = tween(durationMillis = ANIMATION_DURATION),
            initialAlpha = 0f
        ) + slideInVertically(
            animationSpec = tween(durationMillis = ANIMATION_DURATION),
            initialOffsetY = { 16 }
        ),
        exit =
        fadeOut(
            animationSpec = tween(durationMillis = ANIMATION_DURATION)
        ) + slideOutVertically(
            animationSpec = tween(durationMillis = ANIMATION_DURATION)
        ),
        modifier = modifier
    ) {
        when (feedbackSelection) {
            FeedbackSelection.Icons -> FeedbackIcons(
                onPositiveIconClick = {
                    if (!iconClickProcessed) {
                        iconClickProcessed = true
                        onFeedbackClick(positiveIconText, "icon", chatEntry.id)
                        onFeedbackIconClick(
                            chatEntry.conversationId,
                            chatEntry.answerId,
                            positiveReaction
                        )
                        moveFocusToFeedback = true
                    }
                },
                onNegativeIconClick = {
                    if (!iconClickProcessed) {
                        iconClickProcessed = true
                        onFeedbackClick(negativeIconText, "icon", chatEntry.id)
                        onFeedbackIconClick(
                            chatEntry.conversationId,
                            chatEntry.answerId,
                            negativeReaction
                        )
                        moveFocusToFeedback = true
                    }
                }
            )

            FeedbackSelection.Positive -> FeedbackLink(
                linkText = positiveLinkText,
                contentDescription = stringResource(R.string.chat_feedback_positive_selected_icon_text),
                icon = R.drawable.baseline_thumb_up_24,
                focusRequester = feedbackFocusRequester,
                onClick = {
                    if (!linkClickProcessed) {
                        linkClickProcessed = true
                        onFeedbackClick(positiveLinkText, "link", chatEntry.id)
                        moveFocusToFeedback = true
                        coroutineScope.launch {
                            delay(THANK_YOU_DELAY_MILLIS)
                            surveyLinkClicked = true
                        }
                    }
                }
            )

            FeedbackSelection.Negative -> FeedbackLink(
                linkText = negativeLinkText,
                contentDescription = stringResource(R.string.chat_feedback_negative_selected_icon_text),
                icon = R.drawable.baseline_thumb_down_24,
                focusRequester = feedbackFocusRequester,
                onClick = {
                    if (!linkClickProcessed) {
                        linkClickProcessed = true
                        onFeedbackClick(negativeLinkText, "link", chatEntry.id)
                        moveFocusToFeedback = true
                        coroutineScope.launch {
                            delay(THANK_YOU_DELAY_MILLIS)
                            surveyLinkClicked = true
                        }
                    }
                }
            )

            FeedbackSelection.ThankYou -> FeedbackThankYou(
                focusRequester = feedbackFocusRequester
            )
        }
    }
}

@Composable
private fun FeedbackIcons(
    onPositiveIconClick: () -> Unit,
    onNegativeIconClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconPrefixText = stringResource(R.string.chat_feedback_icon_prefix_text)

    Row(
        modifier = modifier
            .padding(start = GovUkTheme.spacing.small)
            .semantics(mergeDescendants = true) {
                contentDescription = iconPrefixText
            }
    ) {
        IconButton(
            onClick = { onPositiveIconClick() },
            modifier = Modifier.size(48.dp)
                .padding(GovUkTheme.spacing.small)
        ) {
            Icon(
                painter = painterResource(R.drawable.outline_thumb_up_24),
                contentDescription = stringResource(R.string.chat_feedback_positive_icon_text),
                tint = GovUkTheme.colourScheme.textAndIcons.secondary
            )
        }

        SmallHorizontalSpacer()

        IconButton(
            onClick = { onNegativeIconClick() },
            modifier = Modifier.size(48.dp)
                .padding(GovUkTheme.spacing.small)
        ) {
            Icon(
                painter = painterResource(R.drawable.outline_thumb_down_24),
                contentDescription = stringResource(R.string.chat_feedback_negative_icon_text),
                tint = GovUkTheme.colourScheme.textAndIcons.secondary
            )
        }
    }
}

@Composable
private fun FeedbackLink(
    linkText: String,
    contentDescription: String,
    @DrawableRes icon: Int,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.padding(start = GovUkTheme.spacing.small)
            .height(48.dp)
            .padding(GovUkTheme.spacing.small)
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            tint = GovUkTheme.colourScheme.textAndIcons.secondary
        )

        SmallHorizontalSpacer()

        BodyRegularLabel(
            text = linkText,
            color = GovUkTheme.colourScheme.textAndIcons.linkSecondary,
            modifier = Modifier
                .focusRequester(focusRequester)
                .focusable()
                .clickable(
                    enabled = true,
                    onClick = { onClick() }
                )
        )
    }
}

@Composable
private fun FeedbackThankYou(
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .focusRequester(focusRequester)
            .focusable()
            .semantics(mergeDescendants = true) { }
            .padding(start = GovUkTheme.spacing.small)
            .height(48.dp)
            .padding(GovUkTheme.spacing.small)
    ) {
        Icon(
            painter = painterResource(R.drawable.outline_check_24),
            contentDescription = null,
            tint = GovUkTheme.colourScheme.textAndIcons.secondary
        )

        SmallHorizontalSpacer()

        BodyRegularLabel(
            text = stringResource(R.string.chat_feedback_thank_you_text),
            color = GovUkTheme.colourScheme.textAndIcons.secondary
        )
    }
}

private fun String.copyToClipboard(
    context: Context,
    label: String,
    hapticFeedback: HapticFeedback
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText(label, this)
    clipboard.setPrimaryClip(clip)

    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
}

private fun analyticsEvents() = AnalyticsEvents(
    onPageView = { _, _, _ -> },
    onFunctionActionItemClicked = { _, _, _ -> },
    onNavigationActionItemClicked = { _, _ -> },
    onQuestionSubmit = { },
    onMarkdownLinkClicked = { _, _ -> },
    onSourcesExpanded = { },
    onExampleQuestionsViewed = { },
    onPrivacyNoticeClicked = { _, _ -> },
    onQuestionCopied = { },
    onAnswerCopied = { }
)

private fun clickEvents() = UiEvents(
    onQuestionUpdated = { _ -> },
    onSubmit = { _, _ -> },
    onClear = { },
    onFeedbackGiven = { _, _, _ -> },
    onFeedbackClick = { _, _, _ -> },
    onExampleQuestionSelected = { _, _ -> }
)

@PreviewLightDark
@Composable
internal fun ChatScreenPreview() {
    GovUkTheme {
        ChatScreen(
            uiState = ChatUiState.Default(isLoading = false),
            analyticsEvents = analyticsEvents(),
            launchBrowser = { _ -> },
            hasConversation = false,
            chatUrls = ChatUrls("", "", ""),
            chatExampleQuestions = emptyList(),
            uiEvents = clickEvents()
        )
    }
}

private const val PREVIEW_ENTRY_COUNT = 3

private fun previewEntries() = (1..PREVIEW_ENTRY_COUNT).associateTo(LinkedHashMap()) { number ->
    "question$number" to ChatEntryModel(
        id = "question$number",
        question = "How do I renew my driving licence?",
        answer = "You can renew your driving licence online for £14. You must be a resident of Great Britain.",
        sources = null,
        shouldAnimate = false,
        conversationId = "conversation",
        answerId = "answer$number"
    )
}

@Composable
private fun ChatScreenEarlierQuestionsPreview(
    earlierQuestions: EarlierQuestions
) {
    GovUkTheme {
        ChatScreen(
            uiState = ChatUiState.Default(
                chatEntries = previewEntries(),
                isWelcomeVisible = false,
                earlierQuestions = earlierQuestions
            ),
            analyticsEvents = analyticsEvents(),
            launchBrowser = { _ -> },
            hasConversation = true,
            chatUrls = ChatUrls("", "", ""),
            chatExampleQuestions = emptyList(),
            uiEvents = clickEvents(),
            isTalkBackActive = false,
            isImeVisible = false
        )
    }
}

@PreviewLightDark
@LargeFontPreviews
@Composable
internal fun ChatScreenLoadingEarlierQuestionsPreview() {
    ChatScreenEarlierQuestionsPreview(
        EarlierQuestions.Loading(conversationId = "conversation", url = "", pagesLoaded = 1)
    )
}

@PreviewLightDark
@LargeFontPreviews
@Composable
internal fun ChatScreenEndOfEarlierQuestionsPreview() {
    ChatScreenEarlierQuestionsPreview(EarlierQuestions.End(pagesLoaded = 1))
}
