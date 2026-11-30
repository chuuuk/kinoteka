package ua.kinoteka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import ua.kinoteka.app.ui.viewmodel.LibraryTab

/**
 * Horizontal tabs row with strictly separated gesture modes:
 * - Normal mode (`isEditMode == false`):
 *   - Tap selects a tab; long-press solely opens an anchored Material 3 DropdownMenu (zero drag conflicts).
 *   - Built-in tabs show «Редагувати»; custom/shared tabs show «Редагувати», «Перейменувати», «Спільний доступ», «Видалити список».
 * - Edit mode (`isEditMode == true`):
 *   - Long-press menus are disabled; menu is force-dismissed immediately on entry.
 *   - Built-in tabs stay pinned at the start.
 *   - Custom/shared tabs smoothly reveal a leading `DragIndicator` handle and support immediate horizontal
 *     drag-and-drop (`detectHorizontalDragGestures`, no second long-press required) with `tween(220)` neighbor shifts.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReorderableTabRow(
    tabs: List<LibraryTab>,
    selectedTabId: String,
    isEditMode: Boolean,
    headerSurfaceColor: Color,
    onTabSelected: (String) -> Unit,
    onEditTab: (LibraryTab) -> Unit,
    onMoveTab: (fromIndex: Int, toIndex: Int) -> Unit,
    onTabDragStart: () -> Unit,
    onTabDragEnd: (draggedTabId: String, finalIndex: Int, didReorder: Boolean) -> Unit,
    onSetMainTab: (LibraryTab) -> Unit,
    onRenameCustomTab: (LibraryTab) -> Unit,
    onShareCustomTab: (LibraryTab) -> Unit,
    onDeleteTab: (LibraryTab) -> Unit,
    onAddTabClick: () -> Unit,
    showGeminiButton: Boolean = false,
    onGeminiClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val rowState = rememberLazyListState()

    var menuOpenTabId by remember { mutableStateOf<String?>(null) }
    var draggingTabId by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }

    val latestTabs by rememberUpdatedState(tabs)
    val latestOnMoveTab by rememberUpdatedState(onMoveTab)
    val latestOnDragStart by rememberUpdatedState(onTabDragStart)
    val latestOnDragEnd by rememberUpdatedState(onTabDragEnd)

    // Ensure no context menu ever lingers once edit mode is active
    LaunchedEffect(isEditMode) {
        if (isEditMode) {
            menuOpenTabId = null
        } else {
            draggingTabId = null
            dragOffsetX = 0f
        }
    }

    val tabShape = RoundedCornerShape(10.dp)
    val colorSpec = remember { tween<Color>(durationMillis = 180, easing = FastOutSlowInEasing) }
    val itemPlacementSpec = remember { tween<IntOffset>(durationMillis = 220, easing = FastOutSlowInEasing) }
    val itemSpacingPx = with(density) { 8.dp.toPx() }
    val trailingReserveDp = if (showGeminiButton) 120.dp else 74.dp
    val pinnedRightReservePx = with(density) { trailingReserveDp.toPx() }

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

    // Smoothly keep active folder pill comfortably visible when swiping or switching folders
    LaunchedEffect(selectedTabId, tabs, draggingTabId) {
        if (draggingTabId != null) return@LaunchedEffect
        val targetIndex = tabs.indexOfFirst { it.id == selectedTabId }
        if (targetIndex >= 0) {
            scrollTabComfortablyIntoView(targetIndex, centerIt = false)
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            state = rowState,
            userScrollEnabled = draggingTabId == null,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = trailingReserveDp, top = 6.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(tabs, key = { it.id }) { tab ->
                val selected = tab.id == selectedTabId
                val isDragging = draggingTabId == tab.id
                val canDragInEditMode = isEditMode

                val interactionSource = remember(tab.id) { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val targetScale = when {
                    isDragging -> 1.04f
                    isPressed -> 0.96f
                    else -> 1f
                }
                val visualScale by animateFloatAsState(
                    targetValue = targetScale,
                    animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                    label = "tabScale_${tab.id}"
                )
                val dragElevation by animateDpAsState(
                    targetValue = if (isDragging) 6.dp else 0.dp,
                    animationSpec = tween(160, easing = FastOutSlowInEasing),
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
                        canDragInEditMode -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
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
                val handleColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    animationSpec = colorSpec,
                    label = "tabHandleColor"
                )
                val countColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = colorSpec,
                    label = "tabCount"
                )

                val gestureModifier = if (canDragInEditMode) {
                    // Edit mode on custom/shared tabs: immediate horizontal drag-and-drop (no long-press required)
                    Modifier
                        .clickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            onClick = {
                                if (draggingTabId == null) onTabSelected(tab.id)
                            }
                        )
                        .pointerInput(tab.id, isEditMode) {
                            var didSwap = false
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    menuOpenTabId = null
                                    draggingTabId = tab.id
                                    dragOffsetX = 0f
                                    didSwap = false
                                    latestOnDragStart()
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    val currentList = latestTabs
                                    val curIdx = currentList.indexOfFirst { it.id == tab.id }

                                    dragOffsetX += dragAmount
                                    if (curIdx == 0 && dragOffsetX < 0f) {
                                        dragOffsetX = dragOffsetX.coerceAtLeast(-12f)
                                    }

                                    if (curIdx >= 0) {
                                        val layoutInfo = rowState.layoutInfo
                                        val curInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == tab.id }
                                        if (curInfo != null) {
                                            val draggedCenter = curInfo.offset + curInfo.size / 2f + dragOffsetX

                                            // Swap with ANY right neighbor (built-in or custom/shared)
                                            if (curIdx < currentList.lastIndex) {
                                                val rightTab = currentList[curIdx + 1]
                                                val rightInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == rightTab.id }
                                                if (rightInfo != null &&
                                                    draggedCenter > rightInfo.offset + rightInfo.size / 2f
                                                ) {
                                                    latestOnMoveTab(curIdx, curIdx + 1)
                                                    dragOffsetX -= (rightInfo.size + itemSpacingPx)
                                                    didSwap = true
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                            // Swap with ANY left neighbor (built-in or custom/shared)
                                            if (curIdx > 0) {
                                                val leftTab = currentList[curIdx - 1]
                                                val leftInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == leftTab.id }
                                                if (leftInfo != null &&
                                                    draggedCenter < leftInfo.offset + leftInfo.size / 2f
                                                ) {
                                                    latestOnMoveTab(curIdx, curIdx - 1)
                                                    dragOffsetX += (leftInfo.size + itemSpacingPx)
                                                    didSwap = true
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }

                                            // Edge auto-scroll during horizontal drag
                                            val effectiveEnd = layoutInfo.viewportEndOffset - pinnedRightReservePx
                                            val draggedRight = curInfo.offset + curInfo.size + dragOffsetX
                                            val draggedLeft = curInfo.offset + dragOffsetX
                                            if (draggedRight > effectiveEnd && dragAmount > 0f) {
                                                scope.launch { rowState.scrollBy(18f) }
                                            } else if (draggedLeft < layoutInfo.viewportStartOffset + 24f && dragAmount < 0f) {
                                                scope.launch { rowState.scrollBy(-18f) }
                                            }
                                        }
                                    }
                                },
                                onDragEnd = {
                                    val finalIdx = latestTabs.indexOfFirst { it.id == tab.id }
                                    draggingTabId = null
                                    dragOffsetX = 0f
                                    latestOnDragEnd(tab.id, finalIdx, didSwap)
                                    if (didSwap && finalIdx >= 0) {
                                        scope.launch {
                                            scrollTabComfortablyIntoView(finalIdx, centerIt = true)
                                        }
                                    }
                                },
                                onDragCancel = {
                                    val finalIdx = latestTabs.indexOfFirst { it.id == tab.id }
                                    draggingTabId = null
                                    dragOffsetX = 0f
                                    latestOnDragEnd(tab.id, finalIdx, didSwap)
                                }
                            )
                        }
                } else {
                    // Normal mode (all tabs) or pinned built-in tabs during edit mode:
                    // Clean combinedClickable with zero drag conflict; long-press disabled during edit mode
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = {
                            if (draggingTabId == null) onTabSelected(tab.id)
                        },
                        onLongClick = if (!isEditMode) {
                            {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuOpenTabId = tab.id
                            }
                        } else null
                    )
                }

                Box(
                    modifier = Modifier
                        .zIndex(if (isDragging) 10f else 0f)
                        .then(
                            if (isDragging) Modifier else Modifier.animateItem(
                                placementSpec = itemPlacementSpec
                            )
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
                            .then(gestureModifier)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AnimatedVisibility(
                                visible = canDragInEditMode,
                                enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                                    expandHorizontally(tween(220, easing = FastOutSlowInEasing)),
                                exit = fadeOut(tween(160, easing = FastOutSlowInEasing)) +
                                    shrinkHorizontally(tween(200, easing = FastOutSlowInEasing))
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.DragIndicator,
                                        contentDescription = "Перетягнути вкладку",
                                        tint = handleColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                }
                            }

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

                    // Anchored rounded popup bubble (20dp corners) on long-pressing a tab in normal mode
                    if (!isEditMode) {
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
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckBox,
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
                            if (!tab.isBuiltIn) {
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
                                        onRenameCustomTab(tab)
                                    }
                                )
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
                                onClick = onGeminiClick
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
                }
            }
        }
    }
}
