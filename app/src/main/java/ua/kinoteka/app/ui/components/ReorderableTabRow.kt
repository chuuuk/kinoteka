package ua.kinoteka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ua.kinoteka.app.ui.viewmodel.LibraryTab
import kotlin.math.abs

/**
 * Horizontal tabs row with conflict-free Telegram-style long-press reordering & tab actions:
 * - Tap selects the tab; normal horizontal swipes scroll the LazyRow smoothly.
 * - Long-pressing ANY tab chip immediately locks LazyRow scrolling (`userScrollEnabled = draggedTabId == null`)
 *   and initiates smooth horizontal drag-and-drop reordering across all tabs (built-in + custom/shared).
 * - Releasing a long-press without horizontal movement opens the tab actions DropdownMenu
 *   («Зробити головною», «Перейменувати», «Спільний доступ», «Видалити вкладку») — NEVER triggers
 *   movie multi-select mode.
 * - While dragging near left/right boundaries (accounting for the pinned '+' and AI buttons),
 *   a smooth frame loop auto-scrolls the LazyRow and compensates `dragOffsetX` so the dragged chip
 *   stays locked under the user's finger without jumping or snapping back.
 */
@Composable
fun ReorderableTabRow(
    tabs: List<LibraryTab>,
    selectedTabId: String,
    headerSurfaceColor: Color,
    onTabSelected: (String) -> Unit,
    onMoveTab: (fromIndex: Int, toIndex: Int) -> Unit,
    onTabDragStart: () -> Unit,
    onTabDragEnd: (draggedTabId: String, finalIndex: Int, didReorder: Boolean) -> Unit,
    onTabDragCancel: (didReorder: Boolean) -> Unit,
    onSetMainTab: (LibraryTab) -> Unit,
    onEditTab: (LibraryTab) -> Unit,
    onRenameTab: (LibraryTab) -> Unit,
    onShareCustomTab: (LibraryTab) -> Unit,
    onDeleteTab: (LibraryTab) -> Unit,
    onAddTabClick: () -> Unit,
    showGeminiButton: Boolean = false,
    onGeminiFillClick: () -> Unit = {},
    onGeminiAutoSortClick: () -> Unit = {},
    onGeminiRecommendationsClick: () -> Unit = {},
    rowState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var menuOpenTabId by remember { mutableStateOf<String?>(null) }
    var draggedTabId by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var didReorderCurrentDrag by remember { mutableStateOf(false) }

    val latestTabs by rememberUpdatedState(tabs)
    val latestOnMoveTab by rememberUpdatedState(onMoveTab)
    val latestOnDragStart by rememberUpdatedState(onTabDragStart)
    val latestOnDragEnd by rememberUpdatedState(onTabDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onTabDragCancel)

    val tabShape = RoundedCornerShape(10.dp)
    val colorSpec = remember { tween<Color>(durationMillis = 180, easing = FastOutSlowInEasing) }
    val itemPlacementSpec = remember { tween<IntOffset>(durationMillis = 220, easing = FastOutSlowInEasing) }
    val itemSpacingPx = with(density) { 8.dp.toPx() }
    val trailingReserveDp = if (showGeminiButton) 120.dp else 74.dp
    val pinnedRightReservePx = with(density) { trailingReserveDp.toPx() }
    val edgeAutoScrollZonePx = with(density) { 36.dp.toPx() }

    fun trySwapDraggedTab(activeId: String) {
        val currentList = latestTabs
        val curIdx = currentList.indexOfFirst { it.id == activeId }
        if (curIdx < 0) return

        val layoutInfo = rowState.layoutInfo
        val curInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == activeId } ?: return
        val draggedCenter = curInfo.offset + curInfo.size / 2f + dragOffsetX

        // Swap with right neighbor when crossing its midpoint
        if (curIdx < currentList.lastIndex) {
            val rightTab = currentList[curIdx + 1]
            val rightInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == rightTab.id }
            if (rightInfo != null && draggedCenter > rightInfo.offset + rightInfo.size / 2f) {
                latestOnMoveTab(curIdx, curIdx + 1)
                dragOffsetX -= (rightInfo.size + itemSpacingPx)
                didReorderCurrentDrag = true
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                return
            }
        }

        // Swap with left neighbor when crossing its midpoint
        if (curIdx > 0) {
            val leftTab = currentList[curIdx - 1]
            val leftInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == leftTab.id }
            if (leftInfo != null && draggedCenter < leftInfo.offset + leftInfo.size / 2f) {
                latestOnMoveTab(curIdx, curIdx - 1)
                dragOffsetX += (leftInfo.size + itemSpacingPx)
                didReorderCurrentDrag = true
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    // Smooth continuous edge auto-scroll while dragging near left or right boundary
    // (accounting for the trailing '+' and AI buttons so the dragged tab never gets blocked or resets)
    LaunchedEffect(draggedTabId, pinnedRightReservePx) {
        val activeId = draggedTabId ?: return@LaunchedEffect
        while (isActive && draggedTabId == activeId) {
            val layoutInfo = rowState.layoutInfo
            val curInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == activeId }
            if (curInfo != null) {
                val safeLeft = layoutInfo.viewportStartOffset + edgeAutoScrollZonePx
                val safeRight = layoutInfo.viewportEndOffset - pinnedRightReservePx - edgeAutoScrollZonePx
                val draggedLeft = curInfo.offset + dragOffsetX
                val draggedRight = curInfo.offset + curInfo.size + dragOffsetX

                val scrollDelta = when {
                    draggedRight > safeRight && rowState.canScrollForward -> {
                        val overshoot = (draggedRight - safeRight).coerceIn(0f, 120f)
                        6f + (overshoot / 120f) * 14f
                    }
                    draggedLeft < safeLeft && rowState.canScrollBackward -> {
                        val overshoot = (safeLeft - draggedLeft).coerceIn(0f, 120f)
                        -(6f + (overshoot / 120f) * 14f)
                    }
                    else -> 0f
                }

                if (scrollDelta != 0f) {
                    val consumed = rowState.scrollBy(scrollDelta)
                    if (consumed != 0f) {
                        // Keep the dragged chip locked under the user's finger as items scroll underneath
                        dragOffsetX += consumed
                        trySwapDraggedTab(activeId)
                    }
                }
            }
            delay(16L)
        }
    }

    suspend fun scrollTabComfortablyIntoView(targetIndex: Int, centerIt: Boolean = false) {
        if (targetIndex < 0) return
        val layoutInfo = rowState.layoutInfo
        val effectiveViewportEnd = (layoutInfo.viewportEndOffset - pinnedRightReservePx).toInt()
        val effectiveViewportWidth = (effectiveViewportEnd - layoutInfo.viewportStartOffset).coerceAtLeast(1)
        val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }

        if (centerIt) {
            val itemWidth = visibleItem?.size ?: with(density) { 110.dp.roundToPx() }
            val centerOffset = ((effectiveViewportWidth - itemWidth) / 2).coerceAtLeast(0)
            rowState.animateScrollToItem(
                index = targetIndex,
                scrollOffset = if (targetIndex == 0) 0 else -centerOffset
            )
            return
        }

        val comfortableLeftMarginPx = with(density) { 40.dp.toPx().toInt() }
        val needsScroll = visibleItem == null ||
            visibleItem.offset < layoutInfo.viewportStartOffset + 12 ||
            (visibleItem.offset + visibleItem.size) > effectiveViewportEnd

        if (needsScroll) {
            rowState.animateScrollToItem(
                index = targetIndex,
                scrollOffset = if (targetIndex == 0) 0 else -comfortableLeftMarginPx
            )
        }
    }

    // Only auto-scroll the horizontal tab bar when the active selectedTabId actually changes
    // (never reset scroll position when opening/closing tab menus, dialogs, or renaming/sharing tabs)
    var lastScrolledTabId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedTabId) {
        if (draggedTabId != null) return@LaunchedEffect
        if (lastScrolledTabId == null) {
            lastScrolledTabId = selectedTabId
            return@LaunchedEffect
        }
        if (lastScrolledTabId == selectedTabId) return@LaunchedEffect
        lastScrolledTabId = selectedTabId
        val targetIndex = latestTabs.indexOfFirst { it.id == selectedTabId }
        if (targetIndex >= 0) {
            scrollTabComfortablyIntoView(targetIndex, centerIt = false)
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            state = rowState,
            userScrollEnabled = draggedTabId == null,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = trailingReserveDp, top = 6.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(tabs, key = { it.id }) { tab ->
                val selected = tab.id == selectedTabId
                val isDragging = draggedTabId == tab.id

                val interactionSource = remember(tab.id) { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val targetScale = when {
                    isDragging -> 1.04f
                    isPressed -> 0.96f
                    else -> 1f
                }
                val visualScale by animateFloatAsState(
                    targetValue = targetScale,
                    animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
                    label = "tabScale_${tab.id}"
                )
                val dragElevation by animateDpAsState(
                    targetValue = if (isDragging) 6.dp else 0.dp,
                    animationSpec = tween(150, easing = FastOutSlowInEasing),
                    label = "tabElev_${tab.id}"
                )

                val containerColor by animateColorAsState(
                    targetValue = when {
                        selected -> MaterialTheme.colorScheme.primary
                        isDragging -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    animationSpec = colorSpec,
                    label = "tabBg"
                )
                val borderColor by animateColorAsState(
                    targetValue = when {
                        selected || isDragging -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },
                    animationSpec = colorSpec,
                    label = "tabBorder"
                )
                val titleColor by animateColorAsState(
                    targetValue = when {
                        selected -> MaterialTheme.colorScheme.onPrimary
                        isDragging -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    animationSpec = colorSpec,
                    label = "tabTitle"
                )
                val sharedIconColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.primary,
                    animationSpec = colorSpec,
                    label = "tabSharedIcon"
                )
                val countColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = colorSpec,
                    label = "tabCount"
                )

                Box(
                    modifier = Modifier
                        .zIndex(if (isDragging) 1f else 0f)
                        .animateItem(
                            fadeInSpec = null,
                            fadeOutSpec = null,
                            placementSpec = if (isDragging) null else itemPlacementSpec
                        )
                ) {
                    Surface(
                        shape = tabShape,
                        color = containerColor,
                        border = BorderStroke(
                            width = if (isDragging) 1.5.dp else 1.dp,
                            color = borderColor
                        ),
                        shadowElevation = dragElevation,
                        modifier = Modifier
                            .graphicsLayer {
                                translationX = if (isDragging) dragOffsetX else 0f
                                scaleX = visualScale
                                scaleY = visualScale
                            }
                            .clip(tabShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = LocalIndication.current,
                                onClick = {
                                    if (draggedTabId == null) {
                                        onTabSelected(tab.id)
                                    }
                                }
                            )
                            .pointerInput(tab.id) {
                                val tapSlopPx = viewConfiguration.touchSlop
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val longPress = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture

                                    // Long-press confirmed: lock LazyRow scroll and begin tab drag-and-drop
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    menuOpenTabId = null
                                    draggedTabId = tab.id
                                    dragOffsetX = 0f
                                    didReorderCurrentDrag = false
                                    latestOnDragStart()

                                    var totalMovedPx = 0f
                                    var activePointerId = longPress.id
                                    var completedNormally = false

                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == activePointerId }
                                                ?: event.changes.firstOrNull()
                                            if (change == null) {
                                                completedNormally = true
                                                break
                                            }
                                            activePointerId = change.id
                                            if (!change.pressed) {
                                                change.consume()
                                                completedNormally = true
                                                break
                                            }

                                            val dx = change.positionChange().x
                                            if (dx != 0f) {
                                                change.consume()
                                                totalMovedPx += abs(dx)
                                                dragOffsetX += dx
                                                trySwapDraggedTab(tab.id)
                                            }
                                        }
                                    } finally {
                                        val didReorder = didReorderCurrentDrag
                                        val finalIdx = latestTabs.indexOfFirst { it.id == tab.id }
                                        draggedTabId = null
                                        dragOffsetX = 0f
                                        didReorderCurrentDrag = false

                                        if (completedNormally) {
                                            if (!didReorder && totalMovedPx < tapSlopPx) {
                                                // Stationary long-press without dragging -> open tab actions menu
                                                latestOnDragCancel(false)
                                                menuOpenTabId = tab.id
                                            } else {
                                                latestOnDragEnd(tab.id, finalIdx, didReorder)
                                                if (didReorder && finalIdx >= 0) {
                                                    scope.launch {
                                                        scrollTabComfortablyIntoView(finalIdx, centerIt = true)
                                                    }
                                                }
                                            }
                                        } else {
                                            latestOnDragCancel(didReorder)
                                        }
                                    }
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (tab.isMain) {
                                Icon(
                                    imageVector = Icons.Rounded.Home,
                                    contentDescription = "Головна вкладка",
                                    tint = sharedIconColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                            }

                            if (tab.isShared) {
                                Icon(
                                    imageVector = Icons.Rounded.Group,
                                    contentDescription = "Спільний список",
                                    tint = sharedIconColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                            }

                            Text(
                                text = tab.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = titleColor
                            )
                            if (tab.count > 0) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = tab.count.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = countColor
                                )
                            }
                        }
                    }

                    // Anchored rounded popup bubble (20dp corners) on stationary long-press
                    DropdownMenu(
                        expanded = menuOpenTabId == tab.id,
                        onDismissRequest = { menuOpenTabId = null },
                        shape = RoundedCornerShape(20.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shadowElevation = 6.dp
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Редагувати",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            onClick = {
                                menuOpenTabId = null
                                onEditTab(tab)
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (tab.isMain) "Головна вкладка" else "Зробити головною",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (tab.isMain) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            enabled = !tab.isMain,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Home,
                                    contentDescription = null,
                                    tint = if (tab.isMain) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            onClick = {
                                menuOpenTabId = null
                                onSetMainTab(tab)
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Перейменувати",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            onClick = {
                                menuOpenTabId = null
                                onRenameTab(tab)
                            }
                        )
                        if (!tab.isBuiltIn) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Спільний доступ",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = null,
                                        tint = if (tab.isShared) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                onClick = {
                                    menuOpenTabId = null
                                    onShareCustomTab(tab)
                                }
                            )
                        }
                        if (tabs.size > 1) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Видалити вкладку",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                onClick = {
                                    menuOpenTabId = null
                                    onDeleteTab(tab)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Pinned right-edge '+' and optional '✨' Gemini button with smooth horizontal gradient fade
        val addInteractionSource = remember { MutableInteractionSource() }
        val addPressed by addInteractionSource.collectIsPressedAsState()
        val addScale by animateFloatAsState(
            targetValue = if (addPressed) 0.96f else 1f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "addTabScale"
        )
        val geminiInteractionSource = remember { MutableInteractionSource() }
        val geminiPressed by geminiInteractionSource.collectIsPressedAsState()
        val geminiScale by animateFloatAsState(
            targetValue = if (geminiPressed) 0.96f else 1f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "geminiTabScale"
        )
        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(26.dp)
                    .height(42.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, headerSurfaceColor)
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .background(headerSurfaceColor)
                    .padding(end = 14.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = tabShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = addScale
                            scaleY = addScale
                        }
                        .clip(tabShape)
                        .clickable(
                            interactionSource = addInteractionSource,
                            indication = LocalIndication.current,
                            onClick = onAddTabClick
                        )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Створити список",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showGeminiButton,
                    enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.8f, animationSpec = tween(200, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(160, easing = FastOutSlowInEasing)) +
                        scaleOut(targetScale = 0.8f, animationSpec = tween(160, easing = FastOutSlowInEasing))
                ) {
                    var geminiMenuExpanded by remember { mutableStateOf(false) }
                    Box {
                        Surface(
                            shape = tabShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = geminiScale
                                    scaleY = geminiScale
                                }
                                .clip(tabShape)
                                .clickable(
                                    interactionSource = geminiInteractionSource,
                                    indication = LocalIndication.current,
                                    onClick = { geminiMenuExpanded = true }
                                )
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Помічник Gemini",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = geminiMenuExpanded,
                            onDismissRequest = { geminiMenuExpanded = false },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Наповнити",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                onClick = {
                                    geminiMenuExpanded = false
                                    onGeminiFillClick()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Автосортування",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoFixHigh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                onClick = {
                                    geminiMenuExpanded = false
                                    onGeminiAutoSortClick()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Рекомендації",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                onClick = {
                                    geminiMenuExpanded = false
                                    onGeminiRecommendationsClick()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
