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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ua.kinoteka.app.data.model.SpecialEpisodeCategory

/**
 * Unified accordion for regular seasons (1..N) and optional themed/special episodes on TV series details screen.
 * Features regular season tabs in the top row and conditional themed/special chips in a separate row BELOW seasons.
 */
@Composable
fun RegularSeasonsAccordion(
    title: String = "Сезони та серії",
    items: List<SpecialDisplayItem>,
    specialItems: List<SpecialDisplayItem> = emptyList(),
    showThemedEpisodes: Boolean = false,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleWatched: (SpecialDisplayItem) -> Unit,
    onToggleSeasonWatched: (seasonNumber: Int, markWatched: Boolean) -> Unit,
    onToggleCategoryWatched: (category: SpecialEpisodeCategory, markWatched: Boolean) -> Unit = { _, _ -> },
    onAddSeasonItem: (item: SpecialDisplayItem, targetList: String?) -> Unit,
    modifier: Modifier = Modifier,
    mediaId: String = "",
    customLists: List<String> = emptyList(),
    addingItemIds: Set<String> = emptySet(),
    addedItemIds: Set<String> = emptySet()
) {
    val haptics = LocalHapticFeedback.current
    val cardShape = RoundedCornerShape(16.dp)

    val seasons = remember(items) { items.map { it.seasonNumber }.distinct().sorted() }
    val specialCategories = remember(specialItems) {
        val present = specialItems.map { it.category }.toSet()
        SpecialEpisodeCategory.entries.filter { cat ->
            cat != SpecialEpisodeCategory.ALL && present.contains(cat)
        }
    }

    var selectedSeason by rememberSaveable(mediaId) { mutableStateOf<Int?>(seasons.firstOrNull()) }
    var selectedCategory by rememberSaveable(mediaId) { mutableStateOf<SpecialEpisodeCategory?>(null) }

    val activeSeason = if (selectedSeason != null && selectedSeason !in seasons && seasons.isNotEmpty()) {
        seasons.first()
    } else {
        selectedSeason
    }
    val activeCategory = if (selectedCategory != null && selectedCategory !in specialCategories && specialCategories.isNotEmpty()) {
        specialCategories.first()
    } else {
        selectedCategory
    }

    val currentSeason = if (activeCategory == null && activeSeason == null) seasons.firstOrNull() else activeSeason
    val currentCategory = if (currentSeason == null && activeCategory == null) specialCategories.firstOrNull() else activeCategory

    val currentEpisodes = remember(items, specialItems, currentSeason, currentCategory) {
        if (currentCategory != null) {
            specialItems.filter { it.category == currentCategory }
        } else {
            val seasonNum = currentSeason ?: seasons.firstOrNull() ?: 1
            items.filter { it.seasonNumber == seasonNum }
        }
    }
    val currentWatchedCount = remember(currentEpisodes) {
        currentEpisodes.count { it.isWatched }
    }
    val allCurrentWatched = currentEpisodes.isNotEmpty() && currentWatchedCount == currentEpisodes.size

    val totalWatched = remember(items, specialItems) {
        items.count { it.isWatched } + specialItems.count { it.isWatched }
    }
    val totalCount = items.size + specialItems.size

    val subtitleText = remember(seasons.size, specialCategories.size, totalWatched, totalCount) {
        if (totalWatched > 0) {
            "Сезонів: ${seasons.size}" + (if (specialCategories.isNotEmpty()) " • Спецвипусків: ${specialItems.size}" else "") + " • Переглянуто $totalWatched з $totalCount"
        } else {
            "Сезонів: ${seasons.size}" + (if (specialCategories.isNotEmpty()) " • Спецвипусків: ${specialItems.size}" else "") + " • Всього серій: $totalCount"
        }
    }

    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "regularSeasonsAccordionArrowRot"
    )
    val cardBorderColor by animateColorAsState(
        targetValue = if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "regularSeasonsCardBorder"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(220, easing = FastOutSlowInEasing)),
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, cardBorderColor),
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
                enter = expandVertically(animationSpec = tween(240, easing = FastOutSlowInEasing)) +
                    fadeIn(animationSpec = tween(200, easing = FastOutSlowInEasing)),
                exit = shrinkVertically(animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                    fadeOut(animationSpec = tween(150, easing = FastOutSlowInEasing))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = tween(220, easing = FastOutSlowInEasing))
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Top Row: Regular season chips
                    if (seasons.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            seasons.forEach { seasonNum ->
                                val isSelected = currentCategory == null && activeSeason == seasonNum
                                val chipBgColor by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                    label = "seasonChipBg"
                                )
                                val chipBorderColor by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                    label = "seasonChipBorder"
                                )
                                val chipTextColor by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                    label = "seasonChipText"
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = chipBgColor,
                                    border = BorderStroke(1.dp, chipBorderColor),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedSeason = seasonNum
                                            selectedCategory = null
                                        }
                                ) {
                                    Text(
                                        text = "Сезон $seasonNum",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = chipTextColor,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Row BELOW seasons: Themed / Special section chips (only when themed episodes are enabled AND non-empty)
                    if (showThemedEpisodes && specialCategories.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            specialCategories.forEach { cat ->
                                val isSelected = currentCategory == cat
                                val chipBgColor by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                    label = "catChipBg"
                                )
                                val chipBorderColor by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                    label = "catChipBorder"
                                )
                                val chipTextColor by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                    label = "catChipText"
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = chipBgColor,
                                    border = BorderStroke(1.dp, chipBorderColor),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedCategory = cat
                                            selectedSeason = null
                                        }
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
                    }

                    AnimatedContent(
                        targetState = (currentCategory to currentSeason),
                        transitionSpec = {
                            ((fadeIn(animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                                slideInVertically(
                                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                                    initialOffsetY = { it / 16 }
                                )) togetherWith fadeOut(animationSpec = tween(130, easing = FastOutSlowInEasing)))
                                .using(
                                    SizeTransform(clip = true) { _, _ ->
                                        tween(220, easing = FastOutSlowInEasing)
                                    }
                                )
                        },
                        label = "seasonOrCategorySwitch"
                    ) { (cat, sNum) ->
                        val sectionTitle = if (cat != null) {
                            "${cat.labelUk} (${currentEpisodes.size} випусків)"
                        } else {
                            "Сезон ${sNum ?: 1} (${currentEpisodes.size} серій)"
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = sectionTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                val bulkEyeBgColor by animateColorAsState(
                                    targetValue = if (allCurrentWatched) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                    label = "bulkEyeBgColor"
                                )
                                val bulkEyeBorderColor by animateColorAsState(
                                    targetValue = if (allCurrentWatched) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                    label = "bulkEyeBorderColor"
                                )
                                val bulkEyeIconTint by animateColorAsState(
                                    targetValue = if (allCurrentWatched) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                    label = "bulkEyeIconTint"
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = bulkEyeBgColor,
                                    border = BorderStroke(1.dp, bulkEyeBorderColor),
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            if (cat != null) {
                                                onToggleCategoryWatched(cat, !allCurrentWatched)
                                            } else {
                                                onToggleSeasonWatched(sNum ?: 1, !allCurrentWatched)
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        AnimatedContent(
                                            targetState = allCurrentWatched,
                                            transitionSpec = {
                                                fadeIn(tween(150)) togetherWith fadeOut(tween(120))
                                            },
                                            label = "bulkEyeIcon"
                                        ) { watched ->
                                            Icon(
                                                imageVector = if (watched) Icons.Rounded.Visibility
                                                else Icons.Rounded.VisibilityOff,
                                                contentDescription = if (watched) "Зняти відмітки" else "Позначити переглянутим",
                                                tint = bulkEyeIconTint,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                            if (currentEpisodes.isEmpty()) {
                                Text(
                                    text = "Епізодів за обраним фільтром не знайдено",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                currentEpisodes.forEachIndexed { idx, item ->
                                    key(item.id) {
                                        if (idx > 0) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        }
                                        val isAdding = addingItemIds.contains(item.id)
                                        val isAdded = addedItemIds.contains(item.id)
                                        val itemShape = RoundedCornerShape(10.dp)
                                        var expandedEpisode by rememberSaveable(item.id) { mutableStateOf(false) }

                                        val episodeTitleColor by animateColorAsState(
                                            targetValue = if (item.isWatched) MaterialTheme.colorScheme.onSurfaceVariant
                                            else MaterialTheme.colorScheme.onSurface,
                                            animationSpec = tween(180, easing = FastOutSlowInEasing),
                                            label = "episodeTitleColor"
                                        )
                                        val eyeBgColor by animateColorAsState(
                                            targetValue = if (item.isWatched) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            animationSpec = tween(180, easing = FastOutSlowInEasing),
                                            label = "episodeEyeBgColor"
                                        )
                                        val eyeBorderColor by animateColorAsState(
                                            targetValue = if (item.isWatched) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                            else MaterialTheme.colorScheme.outlineVariant,
                                            animationSpec = tween(180, easing = FastOutSlowInEasing),
                                            label = "episodeEyeBorderColor"
                                        )
                                        val eyeIconTint by animateColorAsState(
                                            targetValue = if (item.isWatched) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            animationSpec = tween(180, easing = FastOutSlowInEasing),
                                            label = "episodeEyeIconTint"
                                        )

                                        val episodeMarqueeModifier = remember(item.id) {
                                            Modifier
                                                .fillMaxWidth()
                                                .basicMarquee(
                                                    iterations = Int.MAX_VALUE,
                                                    repeatDelayMillis = 2500,
                                                    initialDelayMillis = 1500
                                                )
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(itemShape)
                                                .padding(vertical = 4.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .animateContentSize(animationSpec = tween(220, easing = FastOutSlowInEasing))
                                                    .clickable(
                                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                                        indication = null
                                                    ) { expandedEpisode = !expandedEpisode },
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    color = episodeTitleColor,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Clip,
                                                    modifier = episodeMarqueeModifier
                                                )
                                                if (item.originalTitle.isNotBlank() &&
                                                    !item.originalTitle.equals(item.title, ignoreCase = true)
                                                ) {
                                                    Text(
                                                        text = item.originalTitle,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Clip,
                                                        modifier = episodeMarqueeModifier
                                                    )
                                                }
                                                val episodeMetaText = remember(item.seasonNumber, item.episodeNumber, item.year, item.category) {
                                                    val holidayLabel = item.category.shortHolidayLabel
                                                    listOfNotNull(
                                                        if (item.seasonNumber > 0) "Сезон ${item.seasonNumber} • Серія ${item.episodeNumber}" else "Серія ${item.episodeNumber}",
                                                        item.year?.toString(),
                                                        holidayLabel
                                                    ).joinToString(" • ")
                                                }
                                                Text(
                                                    text = episodeMetaText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (item.overview.isNotBlank()) {
                                                    AnimatedContent(
                                                        targetState = expandedEpisode,
                                                        transitionSpec = {
                                                            (fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                                                                fadeOut(tween(140, easing = FastOutSlowInEasing)))
                                                                .using(
                                                                    SizeTransform(clip = true) { _, _ ->
                                                                        tween(220, easing = FastOutSlowInEasing)
                                                                    }
                                                                )
                                                        },
                                                        label = "episodeOverviewExpand"
                                                    ) { isExpanded ->
                                                        Text(
                                                            text = item.overview,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                                                            overflow = if (isExpanded) TextOverflow.Clip else TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }

                                            Spacer(Modifier.width(8.dp))

                                            // Eye toggle button for watched state
                                            val eyeShape = CircleShape
                                            Surface(
                                                shape = eyeShape,
                                                color = eyeBgColor,
                                                border = BorderStroke(1.dp, eyeBorderColor),
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(eyeShape)
                                                    .clickable { onToggleWatched(item) }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    AnimatedContent(
                                                        targetState = item.isWatched,
                                                        transitionSpec = {
                                                            fadeIn(tween(150)) togetherWith fadeOut(tween(120))
                                                        },
                                                        label = "episodeEyeIcon"
                                                    ) { watched ->
                                                        Icon(
                                                            imageVector = if (watched) Icons.Rounded.Visibility
                                                            else Icons.Rounded.VisibilityOff,
                                                            contentDescription = if (watched) "Переглянуто" else "Позначити переглянутим",
                                                            tint = eyeIconTint,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            Spacer(Modifier.width(6.dp))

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
                                                                    onAddSeasonItem(item, null)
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
                                                                    contentDescription = "Додати серію",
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
                                                                    onAddSeasonItem(item, null)
                                                                }
                                                            )
                                                            customLists.forEach { listName ->
                                                                DropdownMenuItem(
                                                                    text = { Text(listName) },
                                                                    onClick = {
                                                                        showListMenu = false
                                                                        onAddSeasonItem(item, listName)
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
