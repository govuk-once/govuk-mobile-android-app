package uk.gov.govuk.chat.ui.component

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlin.math.roundToInt

/**
 * A [LazyListState] that keeps the same content in view when the list's width changes (e.g. on rotation).
 *
 * The standard list state keeps the first visible item's pixel offset, but tall items reflow to a
 * different height at a new width, so the same pixel offset shows different content. Instead, the offset
 * is tracked as a fraction of the item's height and restored when the width changes.
 *
 * - If the user was at the bottom of the list it stays at the bottom, as the items reflowing can
 *   otherwise leave the end of the list just out of view.
 * - The anchor is only updated when the user scrolls, so returning to the original width restores the
 *   exact original offset.
 * - The anchor is saveable so it survives the activity being recreated.
 * - The restore is re-applied if the height changes while the layout settles (e.g. insets being applied),
 *   as a briefly taller viewport can clamp the restored offset.
 *
 * If [itemIndex] is given (the index of the item with a key, or null if there isn't one), the anchor is
 * the first visible item's key rather than its index, so it still finds the same item if items have been
 * added before it (e.g. earlier questions loaded just after a rotation). If the item no longer exists (e.g.
 * after the process was recreated with fewer items) the list is restored to the end. This is also checked
 * when the screen is recreated without a width change, once [itemIndex] is given. Pass null for [itemIndex]
 * until the list's items are known.
 */
@Composable
internal fun rememberWidthAwareLazyListState(
    itemIndex: ((key: Any) -> Int?)? = null
): LazyListState {
    val listState = rememberLazyListState()
    val currentItemIndex by rememberUpdatedState(itemIndex)

    // False when first created and true once recreated (e.g. after a rotation or the process being recreated),
    // read before it's set so the first composition knows which
    var hasBeenCreated by rememberSaveable { mutableStateOf(false) }
    val isRecreated = remember { hasBeenCreated }
    SideEffect { hasBeenCreated = true }
    var isRecreationChecked by remember { mutableStateOf(!isRecreated) }

    var lastWidth by rememberSaveable { mutableIntStateOf(0) }
    var anchor by rememberSaveable(stateSaver = ScrollAnchorSaver) { mutableStateOf(ScrollAnchor()) }
    var isRestored by rememberSaveable { mutableStateOf(false) }
    var restoredHeight by remember { mutableIntStateOf(0) }

    // A user scroll ends the restored position, the restore's own scrollToItem
    // starts and ends without suspending, so isn't seen here
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .collect { isScrolling ->
                if (isScrolling) isRestored = false
            }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo to currentItemIndex }
            .collect { (layoutInfo, itemIndex) ->
                val width = layoutInfo.viewportSize.width
                val height = layoutInfo.viewportSize.height
                if (width == 0) return@collect

                // The saved anchor's item may have moved or gone, so check it once the items are known
                val isRecreationCheck = !isRecreationChecked && itemIndex != null && anchor.key != null
                if (itemIndex != null) isRecreationChecked = true

                val isWidthChange = lastWidth != 0 && width != lastWidth
                // Deliberately re-applied on any height change until the user scrolls (e.g. the keyboard
                // opening), which keeps the same content in view
                val isSettling = isRestored && !listState.isScrollInProgress && height != restoredHeight
                lastWidth = width
                // Nothing to restore to in an empty list, and the end of the list would be index -1
                if (isRestoreNeeded(isWidthChange, isSettling, isRecreationCheck, layoutInfo.totalItemsCount)) {
                    val target = listState.restoreTarget(layoutInfo, anchor, width, itemIndex)
                    if (target != null) {
                        listState.scrollToItem(target.first, target.second)
                        isRestored = true
                        restoredHeight = height
                        return@collect
                    }
                    // Otherwise the anchor item still isn't in view (e.g. the list has shrunk),
                    // so fall through and take a new anchor from the current position
                    isRestored = false
                }

                // Keep the anchor from the user's last scroll until they scroll again,
                // the restored position can be clamped (e.g. near the end of the list) and isn't exact
                if (isRestored) return@collect

                listState.currentAnchor(width)?.let { anchor = it }
            }
    }

    return listState
}

private data class ScrollAnchor(
    val width: Int = 0,
    val index: Int = 0,
    val offset: Int = 0,
    val fraction: Float = 0f,
    val isAtEnd: Boolean = false,
    // Only set if the item's key is a String, so it can be saved
    val key: String? = null
)

private val ScrollAnchorSaver = listSaver<ScrollAnchor, Any>(
    save = { listOf(it.width, it.index, it.offset, it.fraction, it.isAtEnd, it.key ?: "") },
    restore = {
        ScrollAnchor(
            width = it[0] as Int,
            index = it[1] as Int,
            offset = it[2] as Int,
            fraction = it[3] as Float,
            isAtEnd = it[4] as Boolean,
            key = (it[5] as String).ifEmpty { null }
        )
    }
)

/**
 * The index and offset to scroll to so the [anchor] is back in view at the given [width],
 * or null if the anchor item can't be brought into view.
 */
private suspend fun LazyListState.restoreTarget(
    layoutInfo: LazyListLayoutInfo,
    anchor: ScrollAnchor,
    width: Int,
    itemIndex: ((key: Any) -> Int?)?
): Pair<Int, Int>? {
    // Scrolling to the top of the last item is clamped to the end of the list
    val end = layoutInfo.totalItemsCount - 1 to 0
    val index = if (itemIndex != null && anchor.key != null) {
        // The anchor's item no longer exists, so there's nothing to restore to
        itemIndex(anchor.key) ?: return end
    } else {
        anchor.index
    }
    return when {
        anchor.isAtEnd -> end
        width == anchor.width -> index to anchor.offset
        else -> anchorItemInView(layoutInfo, index)?.let {
            index to (anchor.fraction * it.size).roundToInt()
        }
    }
}

/**
 * The layout of the item at [index], scrolling it into view first if needed, or null if it still isn't in view.
 *
 * The list restores the same pixel offset, which can be past the end of the anchor item
 * once it's shorter at the new width. Its height is only known once it's in view, so bring
 * it into view first, scrollToItem remeasures so the layout info is up to date when it returns
 */
private suspend fun LazyListState.anchorItemInView(
    layoutInfo: LazyListLayoutInfo,
    index: Int
): LazyListItemInfo? = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    ?: run {
        scrollToItem(index)
        this.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    }

/**
 * An anchor for the current scroll position at the given [width], or null if the first visible item
 * isn't laid out.
 */
private fun LazyListState.currentAnchor(
    width: Int
): ScrollAnchor? {
    val index = firstVisibleItemIndex
    val offset = firstVisibleItemScrollOffset
    // The list may have just scrolled to bring the anchor into view, so use its current layout
    return layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.let { firstItem ->
        ScrollAnchor(
            width = width,
            index = index,
            offset = offset,
            fraction = if (firstItem.size > 0) offset.toFloat() / firstItem.size else 0f,
            // Not if the whole list fits on screen, it's shown from the top
            isAtEnd = !canScrollForward && canScrollBackward,
            key = firstItem.key as? String
        )
    }
}

// Whether to restore the anchor on this layout
private fun isRestoreNeeded(
    isWidthChange: Boolean,
    isSettling: Boolean,
    isRecreationCheck: Boolean,
    itemCount: Int
): Boolean = (isWidthChange || isSettling || isRecreationCheck) && itemCount > 0
