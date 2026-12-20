package com.example.odumonitor.ui.dashboard.components

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Long-press drag reordering for the dashboard stack.
 *
 * The list order lives in the view model, so every crossing is applied
 * immediately and the cards below animate into their new slots. The dragged
 * card is translated by [dragDelta]; when the order changes, the delta is
 * corrected by the neighbour's height so the card stays under the finger.
 */
@Stable
class CardReorderState(
    private val listState: LazyListState,
    private val scope: CoroutineScope,
    private val spacingPx: Float,
    private val cardKeys: () -> List<String>,
    private val onMove: (String, String) -> Unit
) {
    var draggingKey by mutableStateOf<String?>(null)
        private set
    var dragDelta by mutableFloatStateOf(0f)
        private set

    private var autoScrollJob: Job? = null
    private var lastItemOffset: Int? = null
    private var lastItemIndex: Int? = null

    fun startDrag(key: String) {
        draggingKey = key
        dragDelta = 0f
        val current = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
        lastItemOffset = current?.offset
        lastItemIndex = current?.index
        autoScrollJob?.cancel()
        autoScrollJob = scope.launch {
            while (isActive && draggingKey != null) {
                autoScroll()
                delay(16L)
            }
        }
    }

    fun dragBy(dy: Float) {
        val key = draggingKey ?: return
        val keys = cardKeys()
        val from = keys.indexOf(key)
        if (from < 0) {
            stopDrag()
            return
        }

        val layout = listState.layoutInfo
        val current = layout.visibleItemsInfo.firstOrNull { it.key == key } ?: return

        val prevOffset = lastItemOffset
        val prevIndex = lastItemIndex
        if (prevOffset != null && prevIndex != null && current.index != prevIndex) {
            // Re-anchor dragDelta using LazyColumn's actual laid-out offset change so tall
            // chart cards and scroll-anchor shifts never drift or snap the card under the finger.
            dragDelta += (prevOffset - current.offset)
        }
        lastItemOffset = current.offset
        lastItemIndex = current.index

        dragDelta += dy
        val center = current.offset + current.size / 2f + dragDelta

        val nextKey = keys.getOrNull(from + 1)
        if (nextKey != null) {
            val next = layout.visibleItemsInfo.firstOrNull { it.key == nextKey }
            // Check laid-out index order to skip stale pre-swap layoutInfo frames.
            if (next != null && next.index > current.index && center > next.offset + next.size / 2f) {
                onMove(key, nextKey)
                return
            }
        }

        val prevKey = keys.getOrNull(from - 1)
        if (prevKey != null) {
            val prev = layout.visibleItemsInfo.firstOrNull { it.key == prevKey }
            if (prev != null && prev.index < current.index && center < prev.offset + prev.size / 2f) {
                onMove(key, prevKey)
            }
        }
    }

    private suspend fun autoScroll() {
        val key = draggingKey ?: return
        val layout = listState.layoutInfo
        val current = layout.visibleItemsInfo.firstOrNull { it.key == key } ?: return
        val center = current.offset + current.size / 2f + dragDelta
        val edge = layout.viewportSize.height * 0.18f
        val speed = when {
            center < layout.viewportStartOffset + edge -> -14f
            center > layout.viewportEndOffset - edge -> 14f
            else -> 0f
        }
        if (speed != 0f) listState.scrollBy(speed)
    }

    fun stopDrag() {
        draggingKey = null
        dragDelta = 0f
        lastItemOffset = null
        lastItemIndex = null
        autoScrollJob?.cancel()
        autoScrollJob = null
    }
}

/** Attaches the long-press drag gesture that starts a reorder. */
fun Modifier.cardReorderHandle(
    key: String,
    onStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onStop: () -> Unit
): Modifier = pointerInput(key) {
    detectDragGesturesAfterLongPress(
        onDragStart = { onStart() },
        onDrag = { change, amount ->
            change.consume()
            onDrag(amount.y)
        },
        onDragEnd = { onStop() },
        onDragCancel = { onStop() }
    )
}

@Composable
fun rememberCardReorderState(
    listState: LazyListState,
    cardKeys: List<String>,
    spacingPx: Float,
    onMove: (String, String) -> Unit
): CardReorderState {
    val keys = rememberUpdatedState(cardKeys)
    val move = rememberUpdatedState(onMove)
    val scope = rememberCoroutineScope()
    val state = remember(listState, spacingPx) {
        CardReorderState(
            listState = listState,
            scope = scope,
            spacingPx = spacingPx,
            cardKeys = { keys.value },
            onMove = { from, to -> move.value(from, to) }
        )
    }
    DisposableEffect(state) {
        onDispose { state.stopDrag() }
    }
    return state
}
