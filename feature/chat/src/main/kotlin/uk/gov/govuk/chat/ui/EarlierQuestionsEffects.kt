package uk.gov.govuk.chat.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import uk.gov.govuk.chat.EarlierQuestions
import uk.gov.govuk.chat.ui.component.EarlierQuestionsAnnouncement

/**
 * Loads earlier questions when the user scrolls to the top of the chat, or straight away if the whole chat
 * fits on screen (so can't be scrolled).
 *
 * The list is shown from the top before it scrolls to the latest answer, and is recreated wherever the user
 * was (e.g. on rotation), so earlier questions are only loaded when the list moves to the top, never just
 * because it starts there. Scrolling away from the top and back again tries again after a failed load.
 *
 * A failed load in a chat that fits on screen isn't tried again until the next resume, as the user can't
 * scroll away and back, and trying straight away would repeat the request endlessly.
 */
@Composable
internal fun LoadEarlierQuestionsEffect(
    listState: LazyListState,
    earlierQuestions: EarlierQuestions,
    itemCount: Int,
    hasEntries: Boolean,
    onLoadEarlierQuestions: () -> Unit
) {
    val currentOnLoad by rememberUpdatedState(onLoadEarlierQuestions)
    val currentEarlierQuestions by rememberUpdatedState(earlierQuestions)
    val currentItemCount by rememberUpdatedState(itemCount)
    val currentHasEntries by rememberUpdatedState(hasEntries)

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex < FIRST_CHAT_ENTRY_INDEX }
            .distinctUntilChanged()
            .drop(1) // Where the list starts
            .filter { isAtTop -> isAtTop }
            .collect {
                if (currentEarlierQuestions is EarlierQuestions.Available) currentOnLoad()
            }
    }

    LaunchedEffect(listState) {
        snapshotFlow {
            val earlier = currentEarlierQuestions
            // Only once the layout includes the entries, otherwise a list that hasn't been laid out with them
            // yet would look like it fits on screen
            val isLaidOut = listState.layoutInfo.totalItemsCount == currentItemCount
            val fitsOnScreen = !listState.canScrollBackward && !listState.canScrollForward
            isLaidOut &&
                fitsOnScreen &&
                currentHasEntries &&
                earlier is EarlierQuestions.Available &&
                !earlier.lastLoadFailed
        }
            .distinctUntilChanged()
            .filter { canLoad -> canLoad }
            .collect { currentOnLoad() }
    }
}

/**
 * Where the user is reading, so it can be kept in place when earlier entries are added above it.
 *
 * Deliberately not snapshot state, it's only read when the entries change and shouldn't cause a recomposition
 * as the list scrolls.
 */
private class ReadingPosition {
    var firstEntryKey: String? = null
    var visibleEntryKey: String? = null
    var visibleEntryOffset: Int = 0
    var lastPrepend: Prepend? = null
}

/**
 * Entries were added before the entry with [previousFirstEntryKey]. A new instance for each time this happens,
 * so it can key an effect.
 */
internal class Prepend(
    val previousFirstEntryKey: String
)

/**
 * Keeps the entry the user is reading in the same place when earlier entries are added before it. The header
 * is the first visible item at the top of the chat, so the list keeping its first visible item in place
 * wouldn't keep the entries still.
 *
 * Returns the most recent time entries were added before the first entry, or null if they haven't been.
 */
@Composable
internal fun keepReadingPositionOnPrepend(
    listState: LazyListState,
    entryKeys: List<String>
): Prepend? {
    val position = remember { ReadingPosition() }

    LaunchedEffect(listState) {
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.contentType == CHAT_ENTRY_CONTENT_TYPE }
                ?.let { it.key as String to it.offset }
        }.collect { visibleEntry ->
            position.visibleEntryKey = visibleEntry?.first
            position.visibleEntryOffset = visibleEntry?.second ?: 0
        }
    }

    val firstEntryKey = entryKeys.firstOrNull()
    if (firstEntryKey == position.firstEntryKey) return position.lastPrepend

    val previousFirstEntryKey = position.firstEntryKey
    position.firstEntryKey = firstEntryKey

    val previousFirstEntryIndex = previousFirstEntryKey?.let { entryKeys.indexOf(it) } ?: -1
    val visibleEntryIndex = position.visibleEntryKey?.let { entryKeys.indexOf(it) } ?: -1

    // Only when entries were added before the previous first entry, not when the chat was cleared or replaced
    if (previousFirstEntryKey != null && previousFirstEntryIndex > 0 && visibleEntryIndex >= 0) {
        // Requested during composition so it's applied in the same layout as the new entries, with no jump.
        // A negative offset places the entry below the top of the list, where it was
        listState.requestScrollToItem(
            index = FIRST_CHAT_ENTRY_INDEX + visibleEntryIndex,
            scrollOffset = -position.visibleEntryOffset
        )
        position.lastPrepend = Prepend(previousFirstEntryKey)
    }
    return position.lastPrepend
}

/**
 * Keeps TalkBack focus on the question that was at the top of the chat when earlier entries are added above
 * it, so swiping backwards reads the earlier entries in order.
 */
@Stable
internal class PrependFocusTarget(
    private val focusRequester: FocusRequester
) {
    var key by mutableStateOf<String?>(null)

    fun focusRequesterFor(
        entryKey: String
    ): FocusRequester? = focusRequester.takeIf { entryKey == key }
}

/**
 * Moves focus to the question that was first after each [prepend], if [canMoveFocus] (TalkBack is on and the
 * input doesn't have focus).
 */
@Composable
internal fun rememberPrependFocusTarget(
    listState: LazyListState,
    prepend: Prepend?,
    canMoveFocus: Boolean
): PrependFocusTarget {
    val focusRequester = remember { FocusRequester() }
    val target = remember { PrependFocusTarget(focusRequester) }
    val currentCanMoveFocus by rememberUpdatedState(canMoveFocus)

    LaunchedEffect(prepend) {
        val prependedFrom = prepend?.previousFirstEntryKey
        if (prependedFrom == null || !currentCanMoveFocus) return@LaunchedEffect

        target.key = prependedFrom
        // Wait for the entry to be recomposed with the focus requester and laid out
        withFrameNanos { }
        withFrameNanos { }
        val isInView = listState.layoutInfo.visibleItemsInfo.any { it.key == prependedFrom }
        if (isInView && currentCanMoveFocus) {
            // Kept as the target until the next time, as the question has to stay focusable to keep focus
            focusRequester.requestFocus()
        } else {
            target.key = null
        }
    }

    return target
}

/**
 * What the earlier questions status should announce, and a callback for once it has.
 */
internal class EarlierQuestionsAnnouncementState(
    val announcement: EarlierQuestionsAnnouncement?,
    val onAnnounced: () -> Unit
)

/**
 * Works out what's announced to TalkBack as earlier questions load. Each is announced once, and the record of
 * what's been announced is saved, so it isn't announced again on rotation or when scrolling back past it.
 * Anything already showing when the screen is first created isn't announced.
 */
@Composable
internal fun rememberEarlierQuestionsAnnouncement(
    earlierQuestions: EarlierQuestions
): EarlierQuestionsAnnouncementState {
    val pagesLoaded = earlierQuestions.pagesLoaded()
    var isLoadingAnnounced by rememberSaveable { mutableStateOf(earlierQuestions is EarlierQuestions.Loading) }
    var announcedPagesLoaded by rememberSaveable { mutableIntStateOf(pagesLoaded) }
    var isEndAnnounced by rememberSaveable { mutableStateOf(earlierQuestions is EarlierQuestions.End) }

    LaunchedEffect(earlierQuestions) {
        // Ready for the next load, or for a new conversation after the chat is cleared
        if (earlierQuestions !is EarlierQuestions.Loading) isLoadingAnnounced = false
        if (earlierQuestions !is EarlierQuestions.End) isEndAnnounced = false
        if (pagesLoaded < announcedPagesLoaded) announcedPagesLoaded = pagesLoaded
    }

    val announcement = announcementFor(
        earlierQuestions = earlierQuestions,
        isLoadingAnnounced = isLoadingAnnounced,
        isNewPage = pagesLoaded > announcedPagesLoaded,
        isEndAnnounced = isEndAnnounced
    )

    return EarlierQuestionsAnnouncementState(
        announcement = announcement,
        onAnnounced = {
            when (announcement) {
                EarlierQuestionsAnnouncement.Loading -> isLoadingAnnounced = true
                EarlierQuestionsAnnouncement.Loaded -> announcedPagesLoaded = pagesLoaded
                EarlierQuestionsAnnouncement.End,
                EarlierQuestionsAnnouncement.LoadedAndEnd -> {
                    isEndAnnounced = true
                    announcedPagesLoaded = pagesLoaded
                }
                null -> { /* nothing announced */ }
            }
        }
    )
}

private fun EarlierQuestions.pagesLoaded(): Int = when (this) {
    is EarlierQuestions.Available -> pagesLoaded
    is EarlierQuestions.Loading -> pagesLoaded
    is EarlierQuestions.End -> pagesLoaded
    EarlierQuestions.None -> 0
}

private fun announcementFor(
    earlierQuestions: EarlierQuestions,
    isLoadingAnnounced: Boolean,
    isNewPage: Boolean,
    isEndAnnounced: Boolean
): EarlierQuestionsAnnouncement? = when (earlierQuestions) {
    is EarlierQuestions.Loading -> EarlierQuestionsAnnouncement.Loading.takeIf { !isLoadingAnnounced }
    is EarlierQuestions.Available -> EarlierQuestionsAnnouncement.Loaded.takeIf {
        isNewPage && !earlierQuestions.lastLoadFailed
    }
    is EarlierQuestions.End -> when {
        isEndAnnounced -> null
        isNewPage -> EarlierQuestionsAnnouncement.LoadedAndEnd
        else -> EarlierQuestionsAnnouncement.End
    }
    EarlierQuestions.None -> null
}
