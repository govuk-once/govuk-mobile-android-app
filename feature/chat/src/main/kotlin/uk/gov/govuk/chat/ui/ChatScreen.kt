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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import uk.gov.govuk.chat.ChatUiState
import uk.gov.govuk.chat.ChatViewModel
import uk.gov.govuk.chat.R
import uk.gov.govuk.chat.domain.Analytics
import uk.gov.govuk.chat.ui.component.ChatEntry
import uk.gov.govuk.chat.ui.component.ChatInput
import uk.gov.govuk.chat.ui.component.IntroMessages
import uk.gov.govuk.chat.ui.model.ChatEntry as ChatEntryModel
import uk.gov.govuk.config.data.remote.model.ChatUrls
import uk.gov.govuk.design.R as DesignR
import uk.gov.govuk.design.ui.component.BodyRegularLabel
import uk.gov.govuk.design.ui.component.ConfirmAlert
import uk.gov.govuk.design.ui.component.InfoAlert
import uk.gov.govuk.design.ui.component.RunOnceLaunchedEffect
import uk.gov.govuk.design.ui.component.SmallHorizontalSpacer
import uk.gov.govuk.design.ui.component.Title2BoldLabel
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.govkit.accessibility.isTalkBackEnabled

internal class AnalyticsEvents(
    val onPageView: (String, String, String) -> Unit,
    val onNavigationActionItemClicked: (String, String) -> Unit,
    val onFunctionActionItemClicked: (String, String, String) -> Unit,
    val onQuestionSubmit: () -> Unit,
    val onMarkdownLinkClicked: (String, String) -> Unit,
    val onSourcesExpanded: () -> Unit,
    val onExampleQuestionsViewed: () -> Unit,
    val onExampleQuestionSelected: (String, Int) -> Unit
)

internal class UiEvents(
    val onQuestionUpdated: (String) -> Unit,
    val onSubmit: (question: String, isSuggestedPrompt: Boolean) -> Unit,
    val onClear: () -> Unit,
    val onFeedbackGiven: (String, String, String) -> Unit,
    val onFeedbackClick: (String, String, String) -> Unit,
    val onLoadEarlierQuestions: () -> Unit = {},
    val onEarlierQuestionsRetry: () -> Unit = {},
    val onEarlierQuestionsErrorDismissed: () -> Unit = {}
)

private const val CHAT_ENTRY_CONTENT_TYPE = "chat_entry"
private const val EARLIER_QUESTIONS_LOADING_KEY = "earlier_questions_loading"

/**
 * Tracks the first chat entry and the first visible chat entry so the scroll position can be
 * restored when earlier questions are prepended. Deliberately not snapshot state, it is only
 * read when the entries change and should not trigger recomposition as the list scrolls.
 */
private class PrependScrollAnchor {
    var firstEntryKey: String? = null
    var visibleEntryKey: String? = null
    var visibleEntryOffset: Int = 0
}

@Composable
internal fun ChatRoute(
    onShowOnboarding: () -> Unit,
    launchBrowser: (url: String) -> Unit,
    onAuthError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: ChatViewModel = hiltViewModel()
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

    val onPageView: (String, String, String) -> Unit = { klass, name, title ->
        viewModel.onPageView(
            screenClass = klass,
            screenName = name,
            title = title
        )
    }

    uiState?.let {
        when (it) {
            ChatUiState.Onboarding -> onShowOnboarding()
            is ChatUiState.Error -> {
                ErrorScreen(
                    canRetry = it.canRetry,
                    onPageView = onPageView,
                    onRetry = { viewModel.clearConversation() },
                    launchBrowser = launchBrowser,
                    modifier = modifier
                )
            }
            is ChatUiState.Default -> {
                ChatScreen(
                    uiState = it,
                    analyticsEvents = AnalyticsEvents(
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
                        onExampleQuestionSelected = { question, index ->
                            viewModel.onExampleQuestionSelected(question, index)
                        }
                    ),
                    launchBrowser = launchBrowser,
                    hasConversation = it.chatEntries.isNotEmpty(),
                    uiEvents = UiEvents(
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
                        onLoadEarlierQuestions = { viewModel.loadEarlierQuestions() },
                        onEarlierQuestionsRetry = { viewModel.onEarlierQuestionsRetry() },
                        onEarlierQuestionsErrorDismissed = {
                            viewModel.onEarlierQuestionsErrorDismissed()
                        }
                    ),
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
    val listState = rememberLazyListState()
    val chatEntries = uiState.chatEntries.toList()
    val animationDelay = 500

    // The welcome message belongs at the start of the conversation, so only show it once there
    // is no earlier history left to load
    val showIntroMessages = uiState.earlierQuestionsUrl == null
    // Header, optional loading indicator and optional intro messages precede the chat entries
    val entriesStartIndex = 1 +
        (if (uiState.isLoadingEarlierQuestions) 1 else 0) +
        (if (showIntroMessages) 1 else 0)
    val lastEntryIndex by rememberUpdatedState(entriesStartIndex + chatEntries.size - 1)

    // Earlier questions must not be requested until the list has scrolled to the latest entry,
    // the list starts at the top so would otherwise immediately request the previous page
    var isInitialScrollComplete by remember { mutableStateOf(false) }

    PreserveScrollPositionOnPrepend(
        listState = listState,
        entryKeys = chatEntries.map { it.first },
        entriesStartIndex = entriesStartIndex
    )

    LoadEarlierQuestionsOnScrollToTop(
        listState = listState,
        earlierQuestionsUrl = uiState.earlierQuestionsUrl,
        isEnabled = isInitialScrollComplete,
        onLoadEarlierQuestions = uiEvents.onLoadEarlierQuestions
    )

    val coroutineScope = rememberCoroutineScope()
    var showPiiErrorDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val headerFocusRequester = remember { FocusRequester() }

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
                item {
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

                if (uiState.isLoadingEarlierQuestions) {
                    item(key = EARLIER_QUESTIONS_LOADING_KEY) {
                        EarlierQuestionsLoadingIndicator()
                    }
                }

                if (showIntroMessages) {
                    item {
                        IntroMessages(
                            hasConversation = hasConversation,
                            question = uiState.question,
                            isImeVisible = isImeVisible,
                            isLoading = uiState.isLoading,
                            onExampleQuestionsViewed = analyticsEvents.onExampleQuestionsViewed,
                            onExampleQuestionClicked = { question, index ->
                                uiEvents.onSubmit(question, true)
                                analyticsEvents.onExampleQuestionSelected(question, index)
                            },
                            chatExampleQuestions = chatExampleQuestions
                        )
                    }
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
                        onCopyText = { text ->
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("Markdown content", text)
                            clipboard.setPrimaryClip(clip)
                        }
                    )

                    // Feedback is part of the last answer - it scrolls when the answer scrolls
                    if (item == chatEntries.last()) {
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
                                    listState.animateScrollToItem(lastEntryIndex)
                                }
                            }
                        )
                    }
                }

                item {
                    Spacer(Modifier.height(20.dp))
                }
            }

            Column {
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

    if (uiState.isEarlierQuestionsError) {
        ConfirmAlert(
            title = R.string.earlier_questions_error_title,
            message = R.string.earlier_questions_error_message,
            confirmButtonText = DesignR.string.try_again,
            dismissButtonText = DesignR.string.cancel,
            onConfirm = uiEvents.onEarlierQuestionsRetry,
            onDismiss = uiEvents.onEarlierQuestionsErrorDismissed
        )
    }

    if (chatEntries.isNotEmpty()) {
        val answer = chatEntries.last().second.answer
        LaunchedEffect(answer) {
            try {
                if (answer.isEmpty()) {
                    // If the updated entry is the user's question then immediately scroll to the bottom
                    // wait for the loading text to fade in and then scroll to the bottom again if required
                    listState.animateScrollToItem(lastEntryIndex)
                    delay(animationDelay.toLong() + 100)
                    listState.animateScrollToItem(lastEntryIndex)
                } else {
                    // Scroll after the answer fades in, then again after the feedback icons appear
                    delay(animationDelay.toLong() + 100)
                    listState.animateScrollToItem(lastEntryIndex)
                    delay(ANIMATION_DURATION.toLong() * 2)
                    listState.animateScrollToItem(lastEntryIndex)
                }
            } finally {
                // Also set if the scroll is interrupted, e.g. by the user scrolling
                isInitialScrollComplete = true
            }
        }
    }
}

private enum class FeedbackSelection { Icons, Positive, Negative, ThankYou }

private const val THANK_YOU_DELAY_MILLIS = 500L
private const val ANIMATION_DURATION = 200

/**
 * When entries are added before the current first entry, keeps the entry the user was looking at
 * in the same place rather than jumping to the newly loaded entries.
 */
@Composable
private fun PreserveScrollPositionOnPrepend(
    listState: LazyListState,
    entryKeys: List<String>,
    entriesStartIndex: Int
) {
    val anchor = remember { PrependScrollAnchor() }

    val firstEntryKey = entryKeys.firstOrNull()
    if (firstEntryKey != anchor.firstEntryKey) {
        val previousFirstEntryIndex = entryKeys.indexOf(anchor.firstEntryKey)
        val visibleEntryIndex = entryKeys.indexOf(anchor.visibleEntryKey)
        anchor.firstEntryKey = firstEntryKey

        if (previousFirstEntryIndex > 0 && visibleEntryIndex >= 0) {
            // Called during composition so the position is applied in the same layout pass as the
            // new entries, avoiding a visible jump
            listState.requestScrollToItem(
                index = entriesStartIndex + visibleEntryIndex,
                scrollOffset = -anchor.visibleEntryOffset
            )
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.contentType == CHAT_ENTRY_CONTENT_TYPE }
                ?.let { it.key as String to it.offset }
        }.collect { visibleEntry ->
            anchor.visibleEntryKey = visibleEntry?.first
            anchor.visibleEntryOffset = visibleEntry?.second ?: 0
        }
    }
}

@Composable
private fun LoadEarlierQuestionsOnScrollToTop(
    listState: LazyListState,
    earlierQuestionsUrl: String?,
    isEnabled: Boolean,
    onLoadEarlierQuestions: () -> Unit
) {
    val onLoad by rememberUpdatedState(onLoadEarlierQuestions)

    LaunchedEffect(listState, earlierQuestionsUrl, isEnabled) {
        if (earlierQuestionsUrl != null && isEnabled) {
            // Restarted for each new page, so if the top of the list is still visible after a
            // page is loaded (i.e. it was too short to fill the screen) the next page is requested
            snapshotFlow { listState.firstVisibleItemIndex == 0 }
                .distinctUntilChanged()
                .filter { isAtTop -> isAtTop }
                .collect { onLoad() }
        }
    }
}

@Composable
private fun EarlierQuestionsLoadingIndicator(
    modifier: Modifier = Modifier
) {
    val description = stringResource(R.string.earlier_questions_loading)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = GovUkTheme.spacing.medium),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier
                .size(36.dp)
                .semantics { contentDescription = description },
            color = GovUkTheme.colourScheme.surfaces.primary
        )
    }
}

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

private fun analyticsEvents() = AnalyticsEvents(
    onPageView = { _, _, _ -> },
    onFunctionActionItemClicked = { _, _, _ -> },
    onNavigationActionItemClicked = { _, _ -> },
    onQuestionSubmit = { },
    onMarkdownLinkClicked = { _, _ -> },
    onSourcesExpanded = { },
    onExampleQuestionsViewed = { },
    onExampleQuestionSelected = { _, _ -> }
)

private fun clickEvents() = UiEvents(
    onQuestionUpdated = { _ -> },
    onSubmit = { _, _ -> },
    onClear = { },
    onFeedbackGiven = { _, _, _ -> },
    onFeedbackClick = { _, _, _ -> }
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
