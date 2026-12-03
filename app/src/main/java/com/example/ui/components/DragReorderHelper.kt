package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ui.theme.LocalSonoraTokens
import com.example.ui.theme.MixaHaptics

/**
 * Shared state for tactile vertical drag-to-reorder lists (playlists, queue sheets, Up Next).
 * Avoids scroll conflicts with LazyColumn by initiating vertical drags directly from the drag handle.
 */
@Stable
class DragReorderState {
    var draggingKey by mutableStateOf<Any?>(null)
        internal set

    var draggingIndex by mutableIntStateOf(-1)
        internal set

    var dragOffsetY by mutableFloatStateOf(0f)
        internal set

    var itemHeightPx by mutableFloatStateOf(168f)
        internal set

    fun isDragging(key: Any): Boolean = draggingKey == key

    fun reset() {
        draggingKey = null
        draggingIndex = -1
        dragOffsetY = 0f
    }
}

@Composable
fun rememberDragReorderState(): DragReorderState = remember { DragReorderState() }

/**
 * Applies live drag elevation, vertical translation, and height tracking to a reorderable row.
 */
fun Modifier.dragReorderItem(
    key: Any,
    state: DragReorderState
): Modifier = this
    .onSizeChanged { size ->
        if (size.height > 20) {
            state.itemHeightPx = size.height.toFloat()
        }
    }
    .zIndex(if (state.isDragging(key)) 8f else 0f)
    .graphicsLayer {
        val dragging = state.isDragging(key)
        translationY = if (dragging) state.dragOffsetY else 0f
        scaleX = if (dragging) 1.02f else 1f
        scaleY = if (dragging) 1.02f else 1f
        shadowElevation = if (dragging) 18f else 0f
    }

/**
 * Attaches vertical drag-to-reorder gesture handling directly onto a row's drag handle.
 */
fun Modifier.dragReorderHandle(
    key: Any,
    index: Int,
    itemCount: Int,
    state: DragReorderState,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit
): Modifier = composed {
    val view = LocalView.current
    val latestIndex by rememberUpdatedState(index)
    val latestCount by rememberUpdatedState(itemCount)
    val latestOnMove by rememberUpdatedState(onMove)

    pointerInput(key) {
        detectDragGestures(
            onDragStart = {
                state.draggingKey = key
                state.draggingIndex = latestIndex
                state.dragOffsetY = 0f
                MixaHaptics.gestureStart(view)
            },
            onDragEnd = {
                state.reset()
                MixaHaptics.gestureEnd(view)
            },
            onDragCancel = {
                state.reset()
            },
            onDrag = { change, dragAmount ->
                change.consume()
                if (state.draggingKey != key) return@detectDragGestures
                state.dragOffsetY += dragAmount.y
                val stepPx = (state.itemHeightPx * 0.72f).coerceAtLeast(72f)
                val currentIdx = state.draggingIndex
                if (state.dragOffsetY > stepPx && currentIdx in 0 until (latestCount - 1)) {
                    val nextIdx = currentIdx + 1
                    latestOnMove(currentIdx, nextIdx)
                    state.draggingIndex = nextIdx
                    state.dragOffsetY -= stepPx
                    MixaHaptics.tick(view)
                } else if (state.dragOffsetY < -stepPx && currentIdx > 0) {
                    val prevIdx = currentIdx - 1
                    latestOnMove(currentIdx, prevIdx)
                    state.draggingIndex = prevIdx
                    state.dragOffsetY += stepPx
                    MixaHaptics.tick(view)
                }
            }
        )
    }
}

/**
 * Standard 48dp accessible tactile drag handle replacing legacy up/down arrow buttons.
 */
@Composable
fun DragReorderHandleBadge(
    key: Any,
    index: Int,
    itemCount: Int,
    state: DragReorderState,
    onMove: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    tag: String = "drag_reorder_handle_$index"
) {
    val tokens = LocalSonoraTokens.current
    val isDragging = state.isDragging(key)
    val effectiveTint = tint ?: if (isDragging) {
        MaterialTheme.colorScheme.primary
    } else if (tokens.glassmorphismEnabled && tokens.isDark) {
        Color.White.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val containerBg = if (isDragging) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
    } else if (tokens.glassmorphismEnabled && tokens.isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(width = 40.dp, height = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(containerBg)
            .dragReorderHandle(
                key = key,
                index = index,
                itemCount = itemCount,
                state = state,
                onMove = onMove
            )
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.DragHandle,
            contentDescription = "Drag to reorder track",
            tint = effectiveTint,
            modifier = Modifier.size(22.dp)
        )
    }
}
