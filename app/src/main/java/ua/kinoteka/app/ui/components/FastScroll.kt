package ua.kinoteka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun ListFastScrollBar(
    listState: LazyListState,
    totalItems: Int,
    modifier: Modifier = Modifier
) {
    val visibleCount by remember(listState) {
        derivedStateOf { listState.layoutInfo.visibleItemsInfo.size }
    }
    val canScroll = totalItems > visibleCount && totalItems > 6
    if (!canScroll) return

    val scrollFraction by remember(listState, totalItems) {
        derivedStateOf {
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) return@derivedStateOf 0f
            val avgSize = visible.sumOf { it.size }.toFloat() / visible.size.coerceAtLeast(1)
            val totalEstPx = (avgSize * totalItems - info.viewportSize.height).coerceAtLeast(1f)
            val currentPx = listState.firstVisibleItemIndex * avgSize + listState.firstVisibleItemScrollOffset
            (currentPx / totalEstPx).coerceIn(0f, 1f)
        }
    }

    var isDragging by remember { mutableStateOf(false) }
    var targetFraction by remember { mutableFloatStateOf(0f) }

    // Smooth damped frame-paced scrollBy loop: keeps items composed and prevents blank white flashes
    LaunchedEffect(isDragging, totalItems) {
        if (!isDragging) return@LaunchedEffect
        while (isDragging) {
            withFrameNanos { }
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) continue
            val avgItemPx = (visible.sumOf { it.size }.toFloat() / visible.size)
                .coerceAtLeast(120f)
            val spacingPx = info.mainAxisItemSpacing.toFloat()
            val stridePx = avgItemPx + spacingPx
            val viewportH = info.viewportSize.height.toFloat().coerceAtLeast(1f)
            val maxScrollPx = (stridePx * totalItems - viewportH).coerceAtLeast(1f)
            val currentPx = listState.firstVisibleItemIndex * stridePx + listState.firstVisibleItemScrollOffset
            val desiredPx = targetFraction * maxScrollPx
            val diff = desiredPx - currentPx

            if (abs(diff) > 2f) {
                // Damped step capped to ~65% viewport per frame so items smoothly glide across screen
                val maxStep = viewportH * 0.65f
                val step = (diff * 0.24f).coerceIn(-maxStep, maxStep)
                listState.scrollBy(step)
            }
        }
    }

    FastScrollTrack(
        scrollFraction = scrollFraction,
        isScrolling = listState.isScrollInProgress,
        isDragging = isDragging,
        dragFraction = targetFraction,
        onDragStateChanged = { dragging -> isDragging = dragging },
        onTargetFractionChanged = { fraction -> targetFraction = fraction },
        modifier = modifier
    )
}

@Composable
fun GridFastScrollBar(
    gridState: LazyGridState,
    totalItems: Int,
    columns: Int,
    modifier: Modifier = Modifier
) {
    val visibleCount by remember(gridState) {
        derivedStateOf { gridState.layoutInfo.visibleItemsInfo.size }
    }
    val canScroll = totalItems > visibleCount && totalItems > (columns * 3)
    if (!canScroll) return

    val safeCols = columns.coerceAtLeast(1)
    val totalRows = ceil(totalItems.toFloat() / safeCols.toFloat()).toInt().coerceAtLeast(1)

    val scrollFraction by remember(gridState, totalItems, safeCols) {
        derivedStateOf {
            val info = gridState.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) return@derivedStateOf 0f
            val avgRowH = visible.sumOf { it.size.height }.toFloat() / visible.size.coerceAtLeast(1)
            val stridePx = avgRowH + info.mainAxisItemSpacing.toFloat()
            val viewportH = info.viewportSize.height.toFloat().coerceAtLeast(1f)
            val maxScrollPx = (stridePx * totalRows - viewportH).coerceAtLeast(1f)
            val currentRow = gridState.firstVisibleItemIndex / safeCols
            val currentPx = currentRow * stridePx + gridState.firstVisibleItemScrollOffset
            (currentPx / maxScrollPx).coerceIn(0f, 1f)
        }
    }

    var isDragging by remember { mutableStateOf(false) }
    var targetFraction by remember { mutableFloatStateOf(0f) }

    // Smooth damped frame-paced scrollBy loop for grid: avoids white flashes while dragging thumb
    LaunchedEffect(isDragging, totalItems, safeCols) {
        if (!isDragging) return@LaunchedEffect
        while (isDragging) {
            withFrameNanos { }
            val info = gridState.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) continue
            val avgRowH = (visible.sumOf { it.size.height }.toFloat() / visible.size)
                .coerceAtLeast(160f)
            val stridePx = avgRowH + info.mainAxisItemSpacing.toFloat()
            val viewportH = info.viewportSize.height.toFloat().coerceAtLeast(1f)
            val maxScrollPx = (stridePx * totalRows - viewportH).coerceAtLeast(1f)
            val currentRow = gridState.firstVisibleItemIndex / safeCols
            val currentPx = currentRow * stridePx + gridState.firstVisibleItemScrollOffset
            val desiredPx = targetFraction * maxScrollPx
            val diff = desiredPx - currentPx

            if (abs(diff) > 2f) {
                val maxStep = viewportH * 0.6f
                val step = (diff * 0.22f).coerceIn(-maxStep, maxStep)
                gridState.scrollBy(step)
            }
        }
    }

    FastScrollTrack(
        scrollFraction = scrollFraction,
        isScrolling = gridState.isScrollInProgress,
        isDragging = isDragging,
        dragFraction = targetFraction,
        onDragStateChanged = { dragging -> isDragging = dragging },
        onTargetFractionChanged = { fraction -> targetFraction = fraction },
        modifier = modifier
    )
}

@Composable
private fun FastScrollTrack(
    scrollFraction: Float,
    isScrolling: Boolean,
    isDragging: Boolean,
    dragFraction: Float,
    onDragStateChanged: (Boolean) -> Unit,
    onTargetFractionChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var trackHeightPx by remember { mutableIntStateOf(1) }

    val thumbHeightDp = 48.dp
    val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
    val activeFraction = if (isDragging) dragFraction else scrollFraction
    val barAlpha by animateFloatAsState(
        targetValue = if (isDragging || isScrolling) 0.92f else 0.32f,
        label = "fastScrollAlpha"
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(24.dp)
            .padding(vertical = 12.dp)
            .onSizeChanged { trackHeightPx = it.height.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        val maxTravel = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
                        val frac = ((offset.y - thumbHeightPx / 2f) / maxTravel).coerceIn(0f, 1f)
                        onTargetFractionChanged(frac)
                        onDragStateChanged(true)
                    },
                    onDragEnd = { onDragStateChanged(false) },
                    onDragCancel = { onDragStateChanged(false) },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        val maxTravel = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
                        val frac = ((change.position.y - thumbHeightPx / 2f) / maxTravel).coerceIn(0f, 1f)
                        onTargetFractionChanged(frac)
                    }
                )
            }
    ) {
        val maxOffsetPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(0f)

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 3.dp)
                .offset { IntOffset(0, (activeFraction * maxOffsetPx).roundToInt()) }
                .width(if (isDragging) 7.dp else 5.dp)
                .height(thumbHeightDp)
                .alpha(barAlpha)
                .clip(RoundedCornerShape(4.dp))
                .background(
                    if (isDragging) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
        )
    }
}

@Composable
fun ScrollToTopButton(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.85f),
        exit = fadeOut() + scaleOut(targetScale = 0.85f),
        modifier = modifier
    ) {
        val btnShape = RoundedCornerShape(12.dp)
        Surface(
            shape = btnShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .clip(btnShape)
                .clickable(onClick = onClick)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "Догори",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Догори",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
