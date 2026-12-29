package ua.kinoteka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ua.kinoteka.app.data.model.BuiltInTabs
import ua.kinoteka.app.ui.viewmodel.LibraryTab
import kotlin.math.abs

/**
 * Horizontal tabs row holding ONLY tabs + pinned '+' button (Gemini ✨ moved inside search capsule).
 * - Long-pressing any tab locks LazyRow scrolling and initiates smooth drag-and-drop with:
 *   - 55% neighbor width crossing threshold + `dragOffsetX` compensation (prevents chain-reaction swaps)
 *   - Immediate `rowState.requestScrollToItem` anchor lock on swap (prevents sideways jump)
 *   - Elevated visual feedback (`zIndex = 1f`, `scale = 1.04f`, `1.5.dp` `primary` border)
 * - Stationary long-press opens a custom `Popup` context menu anchored below the tab with guaranteed
 *   `16.dp` safe horizontal screen-edge margins and smooth `MutableTransitionState` scale+fade animations,
 *   including tab-specific Gemini actions (`✨ Наповнити` + `✨ Автосортувати` on `Подивитись`,
 *   `✨ Наповнити` on custom tabs).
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
    onConfigureTab: (LibraryTab) -> Unit,
    onShareCustomTab: (LibraryTab) -> Unit,
    onDeleteTab: (LibraryTab) -> Unit,
    onAddTabClick: () -> Unit,
    showGeminiActionsInMenu: Boolean = true,
    onGeminiFillTab: (LibraryTab) -> Unit = {},
    onGeminiAutoSortWatchlist: () -> Unit = {},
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
    val trailingReserveDp = 74.dp
    val pinnedRightReservePx = with(density) { trailingReserveDp.toPx() }
    val edgeAutoScrollZonePx = with(density) { 36.dp.toPx() }
    val popupEdgeMarginPx = with(density) { 16.dp.roundToPx() }
    val popupVerticalGapPx = with(density) { 6.dp.roundToPx() }

    fun trySwapDraggedTab(activeId: String) {
        val currentList = latestTabs
        val curIdx = currentList.indexOfFirst { it.id == activeId }
        if (curIdx < 0) return

        val layoutInfo = rowState.layoutInfo
        val curInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == activeId } ?: return
        val draggedCenter = curInfo.offset + curInfo.size / 2f + dragOffsetX

        // Swap with right neighbor only after crossing >= 55% of neighbor's width (prevents chain-reaction swaps)
        if (curIdx < currentList.lastIndex && dragOffsetX > 0f) {
            val rightTab = currentList[curIdx + 1]
            val rightInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == rightTab.id }
            if (rightInfo != null && draggedCenter >= rightInfo.offset + rightInfo.size * 0.55f) {
                val anchorIndex = rowState.firstVisibleItemIndex
                val anchorOffset = rowState.firstVisibleItemScrollOffset
                latestOnMoveTab(curIdx, curIdx + 1)
                rowState.requestScrollToItem(anchorIndex, anchorOffset)
                dragOffsetX -= (rightInfo.size + itemSpacingPx)
                didReorderCurrentDrag = true
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                return
            }
        }

        // Swap with left neighbor only after crossing >= 55% of neighbor's width from right edge (<= 45% mark)
        if (curIdx > 0 && dragOffsetX < 0f) {
            val leftTab = currentList[curIdx - 1]
            val leftInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == leftTab.id }
            if (leftInfo != null && draggedCenter <= leftInfo.offset + leftInfo.size * 0.45f) {
                val anchorIndex = rowState.firstVisibleItemIndex
                val anchorOffset = rowState.firstVisibleItemScrollOffset
                latestOnMoveTab(curIdx, curIdx - 1)
                rowState.requestScrollToItem(anchorIndex, anchorOffset)
                dragOffsetX += (leftInfo.size + itemSpacingPx)
                didReorderCurrentDrag = true
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    // Smooth continuous edge auto-scroll while dragging near left or right boundary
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

    // Only auto-scroll horizontal tab bar when active selectedTabId actually changes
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

                val menuTransitionState = remember(tab.id) { MutableTransitionState(false) }
                LaunchedEffect(menuOpenTabId == tab.id) {
                    menuTransitionState.targetState = (menuOpenTabId == tab.id)
                }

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

                    // Custom Popup context menu with guaranteed 16.dp horizontal screen-edge margins & smooth scale+fade animation
                    if (menuTransitionState.currentState || menuTransitionState.targetState) {
                        val positionProvider = remember(popupEdgeMarginPx, popupVerticalGapPx) {
                            SafeEdgeTabMenuPositionProvider(
                                edgeMarginPx = popupEdgeMarginPx,
                                verticalGapPx = popupVerticalGapPx
                            )
                        }
                        Popup(
                            popupPositionProvider = positionProvider,
                            onDismissRequest = { menuOpenTabId = null },
                            properties = PopupProperties(focusable = true)
                        ) {
                            AnimatedVisibility(
                                visibleState = menuTransitionState,
                                enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) + scaleIn(
                                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                                    initialScale = 0.92f,
                                    transformOrigin = TransformOrigin(0.2f, 0f)
                                ),
                                exit = fadeOut(tween(140, easing = FastOutSlowInEasing)) + scaleOut(
                                    animationSpec = tween(140, easing = FastOutSlowInEasing),
                                    targetScale = 0.92f,
                                    transformOrigin = TransformOrigin(0.2f, 0f)
                                )
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    tonalElevation = 0.dp,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.widthIn(min = 244.dp, max = 286.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    ) {
                                        val isWatchlist = tab.id == BuiltInTabs.WATCHLIST_ID
                                        val showFill = showGeminiActionsInMenu && (isWatchlist || !tab.isBuiltIn)
                                        val showAutoSort = showGeminiActionsInMenu && isWatchlist
                                        val neutralIconTint = MaterialTheme.colorScheme.onSurfaceVariant

                                        // Group 1 — «ШІ»
                                        if (showFill || showAutoSort) {
                                            TabContextMenuSectionHeader(title = "ШІ")
                                            if (showFill) {
                                                TabContextMenuRow(
                                                    label = "Наповнити",
                                                    subtitle = "Додати фільми за темою",
                                                    icon = Icons.Rounded.AutoAwesome,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    emphasized = true,
                                                    onClick = {
                                                        menuOpenTabId = null
                                                        onGeminiFillTab(tab)
                                                    }
                                                )
                                            }
                                            if (showAutoSort) {
                                                TabContextMenuRow(
                                                    label = "Автосортувати",
                                                    subtitle = "Розкласти фільми за настроєм і жанром",
                                                    icon = Icons.Rounded.AutoFixHigh,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    emphasized = true,
                                                    onClick = {
                                                        menuOpenTabId = null
                                                        onGeminiAutoSortWatchlist()
                                                    }
                                                )
                                            }
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }

                                         // Group 2 — «Підбірка» (uniform monochrome grey onSurfaceVariant icons)
                                         TabContextMenuSectionHeader(title = "Підбірка")
                                         TabContextMenuRow(
                                             label = "Налаштувати",
                                             subtitle = "Назва, вміст",
                                             icon = Icons.Rounded.Tune,
                                             tint = neutralIconTint,
                                             onClick = {
                                                 menuOpenTabId = null
                                                 onConfigureTab(tab)
                                             }
                                         )
                                        if (tab.isMain) {
                                            TabContextMenuRow(
                                                label = "Головна",
                                                icon = Icons.Rounded.Check,
                                                tint = neutralIconTint.copy(alpha = 0.6f),
                                                textColor = neutralIconTint.copy(alpha = 0.72f),
                                                enabled = false,
                                                onClick = {}
                                            )
                                        } else {
                                            TabContextMenuRow(
                                                label = "Зробити головною",
                                                icon = Icons.Rounded.Home,
                                                tint = neutralIconTint,
                                                onClick = {
                                                    menuOpenTabId = null
                                                    onSetMainTab(tab)
                                                }
                                            )
                                        }
                                        if (!tab.isBuiltIn) {
                                            TabContextMenuRow(
                                                label = "Поділитися",
                                                icon = Icons.Rounded.Share,
                                                tint = neutralIconTint,
                                                onClick = {
                                                    menuOpenTabId = null
                                                    onShareCustomTab(tab)
                                                }
                                            )
                                        }

                                        // Group 3 — Dangerous Action (extra vertical spacing + subtle divider)
                                        if (tabs.size > 1) {
                                            Spacer(Modifier.height(4.dp))
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                             TabContextMenuRow(
                                                 label = "Видалити підбірку",
                                                 icon = Icons.Rounded.DeleteOutline,
                                                 tint = MaterialTheme.colorScheme.error,
                                                 textColor = MaterialTheme.colorScheme.error,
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
                    }
                }
            }
        }

        // Pinned right-edge '+' button ONLY (Gemini ✨ lives inside search bar capsule)
        val addInteractionSource = remember { MutableInteractionSource() }
        val addPressed by addInteractionSource.collectIsPressedAsState()
        val addScale by animateFloatAsState(
            targetValue = if (addPressed) 0.96f else 1f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "addTabScale"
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
            Box(
                modifier = Modifier
                    .background(headerSurfaceColor)
                    .padding(end = 14.dp, top = 2.dp, bottom = 2.dp),
                contentAlignment = Alignment.Center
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
            }
        }
    }
}

private class SafeEdgeTabMenuPositionProvider(
    private val edgeMarginPx: Int,
    private val verticalGapPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        val x = anchorBounds.left.coerceIn(edgeMarginPx, maxX)
        val belowY = anchorBounds.bottom + verticalGapPx
        val maxY = (windowSize.height - popupContentSize.height - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        val y = if (belowY <= maxY) {
            belowY
        } else {
            (anchorBounds.top - popupContentSize.height - verticalGapPx).coerceAtLeast(edgeMarginPx)
        }
        return IntOffset(x, y)
    }
}

@Composable
private fun TabContextMenuSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
    )
}

@Composable
private fun TabContextMenuRow(
    label: String,
    icon: ImageVector,
    tint: Color,
    subtitle: String? = null,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    val rowShape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(rowShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = if (subtitle != null) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Medium,
                color = textColor
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
