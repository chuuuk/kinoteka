package ua.kinoteka.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ua.kinoteka.app.data.model.SpecialEpisodeCategory

/**
 * Plain spoiler/accordion component for «Спеціальні епізоди» on series details screen.
 * Matches the clean design of «Схожі» (title, subtitle count/progress, expand chevron — no poster stack or shadow).
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SpecialEpisodesAccordion(
    title: String = "Спеціальні епізоди",
    items: List<SpecialDisplayItem>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleWatched: (SpecialDisplayItem) -> Unit,
    onAddSpecial: (item: SpecialDisplayItem, targetList: String?) -> Unit,
    modifier: Modifier = Modifier,
    customLists: List<String> = emptyList(),
    addingItemIds: Set<String> = emptySet(),
    addedItemIds: Set<String> = emptySet()
) {
    val cardShape = RoundedCornerShape(16.dp)
    val watchedCount by remember(items) { derivedStateOf { items.count { it.isWatched } } }
    val subtitleText = remember(items.size, watchedCount) {
        if (watchedCount > 0) {
            "Спецвипусків: ${items.size} • Переглянуто $watchedCount з ${items.size}"
        } else {
            "Знайдено спецвипусків: ${items.size}"
        }
    }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220),
        label = "specialAccordionArrowRot"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Згорнути" else "Розгорнути",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(arrowRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = tween(220, easing = FastOutSlowInEasing))
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val shortClipsCount = remember(items) {
                        items.count { it.seasonNumber == 0 && it.isShortClip }
                    }
                    var showShortClips by remember { mutableStateOf(false) }

                    val categoriesPresent = remember(items) {
                        val present = items.map { it.category }.toSet()
                        SpecialEpisodeCategory.entries.filter { cat ->
                            cat == SpecialEpisodeCategory.ALL || present.contains(cat)
                        }
                    }
                    var selectedCategory by remember { mutableStateOf(SpecialEpisodeCategory.ALL) }

                    if (categoriesPresent.size > 1 || shortClipsCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (categoriesPresent.size > 1) {
                                categoriesPresent.forEach { cat ->
                                    val isSelected = selectedCategory == cat
                                    val chipBgColor by animateColorAsState(
                                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                                        label = "catChipBgColor"
                                    )
                                    val chipTextColor by animateColorAsState(
                                        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                                        label = "catChipTextColor"
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = chipBgColor,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { selectedCategory = cat }
                                    ) {
                                        Text(
                                            text = cat.labelUk,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = chipTextColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            if (shortClipsCount > 0) {
                                val clipBgColor by animateColorAsState(
                                    targetValue = if (showShortClips) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                    label = "clipChipBgColor"
                                )
                                val clipBorderColor by animateColorAsState(
                                    targetValue = if (showShortClips) MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                    label = "clipChipBorderColor"
                                )
                                val clipTextColor by animateColorAsState(
                                    targetValue = if (showShortClips) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                    label = "clipChipTextColor"
                                )
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = clipBgColor,
                                    border = BorderStroke(1.dp, clipBorderColor),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { showShortClips = !showShortClips }
                                ) {
                                    Text(
                                        text = if (showShortClips) "Приховати короткі ($shortClipsCount)" else "Короткі ролики ($shortClipsCount)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = clipTextColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = selectedCategory to showShortClips,
                        transitionSpec = {
                            val forward = targetState.first.ordinal > initialState.first.ordinal ||
                                (targetState.first == initialState.first && targetState.second)
                            val direction = if (forward) 1 else -1
                            (slideInHorizontally(animationSpec = tween(200)) { width -> direction * (width / 10) } + fadeIn(tween(200)))
                                .togetherWith(
                                    slideOutHorizontally(animationSpec = tween(150)) { width -> -direction * (width / 10) } + fadeOut(tween(150))
                                )
                                .using(SizeTransform(clip = false))
                        },
                        label = "specialEpisodesListAnimation"
                    ) { (cat, shortClips) ->
                        val currentFiltered = remember(items, cat, shortClips) {
                            items.filter { item ->
                                val matchesCat = cat == SpecialEpisodeCategory.ALL || item.category == cat
                                val matchesShort = shortClips || !(item.seasonNumber == 0 && item.isShortClip)
                                matchesCat && matchesShort
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (currentFiltered.isEmpty()) {
                                Text(
                                    text = "Епізодів за обраним фільтром не знайдено",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                currentFiltered.forEachIndexed { idx, item ->
                                    key(item.id) {
                                        if (idx > 0) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        }
                                        val isAdding = addingItemIds.contains(item.id)
                                        val isAdded = addedItemIds.contains(item.id)
                                        val itemShape = RoundedCornerShape(10.dp)
                                        var expandedEpisode by rememberSaveable(item.id) { mutableStateOf(false) }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(itemShape)
                                                .padding(vertical = 4.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable { expandedEpisode = !expandedEpisode },
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    color = if (item.isWatched) MaterialTheme.colorScheme.onSurfaceVariant
                                                    else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (item.originalTitle.isNotBlank() &&
                                                    !item.originalTitle.equals(item.title, ignoreCase = true)
                                                ) {
                                                    Text(
                                                        text = item.originalTitle,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Text(
                                                    text = item.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (item.overview.isNotBlank()) {
                                                    Box {
                                                        Text(
                                                            text = item.overview,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = if (expandedEpisode) Modifier.semantics { invisibleToUser() } else Modifier
                                                        )
                                                        Column(modifier = Modifier.fillMaxWidth()) {
                                                            AnimatedVisibility(
                                                                visible = expandedEpisode,
                                                                enter = expandVertically(
                                                                    animationSpec = tween(240, easing = FastOutSlowInEasing)
                                                                ) + fadeIn(animationSpec = tween(240)),
                                                                exit = shrinkVertically(
                                                                    animationSpec = tween(240, easing = FastOutSlowInEasing)
                                                                ) + fadeOut(animationSpec = tween(240))
                                                            ) {
                                                                Text(
                                                                    text = item.overview,
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    maxLines = Int.MAX_VALUE,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            Spacer(Modifier.width(8.dp))

                                            // Eye toggle button for watched state
                                            val eyeShape = CircleShape
                                            Surface(
                                                shape = eyeShape,
                                                color = if (item.isWatched) MaterialTheme.colorScheme.primaryContainer
                                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (item.isWatched) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                                    else MaterialTheme.colorScheme.outlineVariant
                                                ),
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(eyeShape)
                                                    .clickable { onToggleWatched(item) }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = if (item.isWatched) Icons.Rounded.Visibility
                                                        else Icons.Rounded.VisibilityOff,
                                                        contentDescription = if (item.isWatched) "Переглянуто" else "Позначити переглянутим",
                                                        tint = if (item.isWatched) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }

                                            Spacer(Modifier.width(6.dp))

                                            // Add button for adding individual special to Watchlist / custom collections
                                            if (isAdded) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Додано",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            } else {
                                                var showListMenu by remember { mutableStateOf(false) }
                                                Box {
                                                    val addBtnShape = RoundedCornerShape(8.dp)
                                                    Surface(
                                                        shape = addBtnShape,
                                                        color = MaterialTheme.colorScheme.primaryContainer,
                                                        modifier = Modifier
                                                            .size(32.dp)
                                                            .clip(addBtnShape)
                                                            .clickable(enabled = !isAdding) {
                                                                if (customLists.isNotEmpty()) {
                                                                    showListMenu = true
                                                                } else {
                                                                    onAddSpecial(item, null)
                                                                }
                                                            }
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            if (isAdding) {
                                                                CircularProgressIndicator(
                                                                    modifier = Modifier.size(14.dp),
                                                                    strokeWidth = 2.dp
                                                                )
                                                            } else {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.Add,
                                                                    contentDescription = "Додати спецвипуск",
                                                                    tint = MaterialTheme.colorScheme.primary,
                                                                    modifier = Modifier.size(18.dp)
                                                                )
                                                            }
                                                        }
                                                    }

                                                    if (showListMenu && customLists.isNotEmpty()) {
                                                        DropdownMenu(
                                                            expanded = showListMenu,
                                                            onDismissRequest = { showListMenu = false }
                                                        ) {
                                                            DropdownMenuItem(
                                                                text = { Text("В «Подивитись» (Watchlist)") },
                                                                onClick = {
                                                                    showListMenu = false
                                                                    onAddSpecial(item, null)
                                                                }
                                                            )
                                                            customLists.forEach { listName ->
                                                                DropdownMenuItem(
                                                                    text = { Text(listName) },
                                                                    onClick = {
                                                                        showListMenu = false
                                                                        onAddSpecial(item, listName)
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
                        }
                    }
                }
            }
        }
    }
}
