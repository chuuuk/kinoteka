package ua.kinoteka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ua.kinoteka.app.data.model.MediaCategory
import ua.kinoteka.app.data.model.SortDirection
import ua.kinoteka.app.data.model.SortField
import ua.kinoteka.app.ui.viewmodel.FilterState
import ua.kinoteka.app.ui.viewmodel.LibraryFacets

@Composable
fun InlineFilterPanel(
    visible: Boolean,
    filterState: FilterState,
    facets: LibraryFacets,
    onSortSelected: (SortField) -> Unit,
    onToggleOnlyFavorites: () -> Unit,
    onToggleOnlyLiked: () -> Unit,
    onCategoryToggle: (MediaCategory) -> Unit,
    onGenreSelected: (String?) -> Unit,
    onToggleExcludedGenre: (String) -> Unit,
    onCountrySelected: (String?) -> Unit,
    onToggleExcludedCountry: (String) -> Unit,
    onYearSelected: (Int?) -> Unit,
    onToggleExcludedYear: (Int) -> Unit,
    onMinImdbSelected: (Double?) -> Unit,
    onToggleNotInLibrary: () -> Unit,
    onResetFilters: () -> Unit,
    onAnyDropdownOpenChanged: (Boolean) -> Unit = {},
    onFilterInteraction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var openDropdownCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(openDropdownCount, visible) {
        onAnyDropdownOpenChanged(visible && openDropdownCount > 0)
    }
    DisposableEffect(Unit) {
        onDispose { onAnyDropdownOpenChanged(false) }
    }

    fun trackDropdown(isOpen: Boolean) {
        openDropdownCount = (openDropdownCount + if (isOpen) 1 else -1).coerceAtLeast(0)
        if (isOpen) onFilterInteraction()
    }

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
        exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(160)),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Dedicated header row so «Скинути» NEVER overlaps the horizontal sort chips row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Сортування та фільтри",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    AnimatedVisibility(
                        visible = filterState.hasActiveFilters,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        val resetShape = RoundedCornerShape(8.dp)
                        Surface(
                            shape = resetShape,
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .clip(resetShape)
                                .clickable {
                                    onFilterInteraction()
                                    onResetFilters()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "Скинути фільтри",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Скинути",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                // Row 1: Sort Chips (full width, unobstructed)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SortField.entries.forEach { field ->
                        val selected = filterState.sortField == field
                        val arrow = if (filterState.sortDirection == SortDirection.DESC) " ↓" else " ↑"
                        FlatFilterChip(
                            label = if (selected) "${field.labelUk}$arrow" else field.labelUk,
                            selected = selected,
                            onClick = {
                                onFilterInteraction()
                                onSortSelected(field)
                            }
                        )
                    }
                }

                // Row 2: «Бажане» Flame Filter + Media Category Multi-select (Фільми, Серіали, Мультфільми)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FavoriteFilterChip(
                        selected = filterState.onlyFavorites,
                        onClick = {
                            onFilterInteraction()
                            onToggleOnlyFavorites()
                        }
                    )
                    LikedFilterChip(
                        selected = filterState.onlyLiked,
                        onClick = {
                            onFilterInteraction()
                            onToggleOnlyLiked()
                        }
                    )
                    MediaCategory.entries.forEach { cat ->
                        val selected = filterState.selectedCategories.contains(cat)
                        FlatFilterChip(
                            label = cat.labelUk,
                            selected = selected,
                            onClick = {
                                onFilterInteraction()
                                onCategoryToggle(cat)
                            }
                        )
                    }
                }

                // Row 3: Detail Filter Pills (Жанр ⌄, Країна ⌄, Рік ⌄, IMDb ⌄) with Exclude support
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DropdownFilterPill(
                        baseLabel = "Жанр",
                        selectedOptions = filterState.selectedGenres,
                        multiSelect = true,
                        excludedOptions = filterState.excludedGenres,
                        options = facets.genres,
                        onSelect = {
                            onFilterInteraction()
                            onGenreSelected(it)
                        },
                        onToggleExclude = {
                            onFilterInteraction()
                            onToggleExcludedGenre(it)
                        },
                        onExpandedChanged = ::trackDropdown
                    )

                    DropdownFilterPill(
                        baseLabel = "Країна",
                        selectedLabel = filterState.selectedCountry,
                        excludedOptions = filterState.excludedCountries,
                        options = facets.countries,
                        onSelect = {
                            onFilterInteraction()
                            onCountrySelected(it)
                        },
                        onToggleExclude = {
                            onFilterInteraction()
                            onToggleExcludedCountry(it)
                        },
                        onExpandedChanged = ::trackDropdown
                    )

                    DropdownFilterPill(
                        baseLabel = "Рік",
                        selectedOptions = filterState.selectedYears.map { it.toString() }.toSet(),
                        multiSelect = true,
                        excludedOptions = filterState.excludedYears.map { it.toString() }.toSet(),
                        options = facets.years.map { it.toString() },
                        onSelect = { selected ->
                            onFilterInteraction()
                            onYearSelected(selected?.toIntOrNull())
                        },
                        onToggleExclude = { opt ->
                            onFilterInteraction()
                            opt.toIntOrNull()?.let(onToggleExcludedYear)
                        },
                        onExpandedChanged = ::trackDropdown
                    )

                    val imdbThresholds = listOf("5.0+", "6.0+", "6.5+", "7.0+", "7.5+", "8.0+", "8.5+")
                    DropdownFilterPill(
                        baseLabel = "IMDb",
                        selectedLabel = filterState.minImdb?.let {
                            "IMDb ${String.format(java.util.Locale.US, "%.1f", it)}+"
                        },
                        options = imdbThresholds,
                        onSelect = { selected ->
                            onFilterInteraction()
                            onMinImdbSelected(selected?.removeSuffix("+")?.toDoubleOrNull())
                        },
                        onExpandedChanged = ::trackDropdown
                    )
                }

                // Row 4: «Не в бібліотеці» TMDB Discover Mode toggle
                val discoverBg by animateColorAsState(
                    targetValue = if (filterState.notInLibraryMode) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                    label = "discoverToggleBg"
                )
                val discoverBorder by animateColorAsState(
                    targetValue = if (filterState.notInLibraryMode) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                    label = "discoverToggleBorder"
                )
                val discoverShape = RoundedCornerShape(10.dp)
                Surface(
                    shape = discoverShape,
                    color = discoverBg,
                    border = BorderStroke(1.dp, discoverBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(discoverShape)
                        .clickable {
                            onFilterInteraction()
                            onToggleNotInLibrary()
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Explore,
                                contentDescription = null,
                                tint = if (filterState.notInLibraryMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Не в бібліотеці",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Пошук нових фільмів і серіалів у IMDb за фільтрами",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = filterState.notInLibraryMode,
                            onCheckedChange = {
                                onFilterInteraction()
                                onToggleNotInLibrary()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteFilterChip(
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    val colorSpec = remember { tween<Color>(durationMillis = 200, easing = FastOutSlowInEasing) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "favChipScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) FavoriteFlameAccent.copy(alpha = 0.16f)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = colorSpec,
        label = "favChipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) FavoriteFlameAccent.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = colorSpec,
        label = "favChipBorder"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) FavoriteFlameAccent
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = colorSpec,
        label = "favChipContent"
    )

    Surface(
        shape = shape,
        color = bgColor,
        border = BorderStroke(width = 1.dp, color = borderColor),
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Бажане",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor
            )
        }
    }
}

@Composable
private fun LikedFilterChip(
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    val colorSpec = remember { tween<Color>(durationMillis = 200, easing = FastOutSlowInEasing) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "likedChipScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = colorSpec,
        label = "likedChipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = colorSpec,
        label = "likedChipBorder"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = colorSpec,
        label = "likedChipContent"
    )

    Surface(
        shape = shape,
        color = bgColor,
        border = BorderStroke(width = 1.dp, color = borderColor),
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbUpOffAlt,
                contentDescription = "Сподобалось",
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun FlatFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    val colorSpec = remember { tween<Color>(durationMillis = 200, easing = FastOutSlowInEasing) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chipScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = colorSpec,
        label = "chipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = colorSpec,
        label = "chipBorder"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = colorSpec,
        label = "chipText"
    )

    Surface(
        shape = shape,
        color = bgColor,
        border = BorderStroke(width = 1.dp, color = borderColor),
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun DropdownFilterPill(
    baseLabel: String,
    selectedLabel: String? = null,
    selectedOptions: Set<String> = emptySet(),
    multiSelect: Boolean = false,
    options: List<String>,
    onSelect: (String?) -> Unit,
    excludedOptions: Set<String> = emptySet(),
    onToggleExclude: ((String) -> Unit)? = null,
    onExpandedChanged: (Boolean) -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }

    fun setExpanded(next: Boolean) {
        if (expanded != next) {
            expanded = next
            onExpandedChanged(next)
        }
    }

    val effectiveSelectedSet = if (multiSelect) selectedOptions else setOfNotNull(selectedLabel)
    val hasInclude = effectiveSelectedSet.isNotEmpty()
    val excludedCount = excludedOptions.size
    val hasExclude = excludedCount > 0
    val colorSpec = remember { tween<Color>(durationMillis = 200, easing = FastOutSlowInEasing) }

    val bgColor by animateColorAsState(
        targetValue = when {
            hasInclude -> MaterialTheme.colorScheme.primaryContainer
            hasExclude -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = colorSpec,
        label = "pillBg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            hasExclude && !hasInclude -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
            hasInclude && hasExclude -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
            hasInclude -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = colorSpec,
        label = "pillBorder"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            hasInclude -> MaterialTheme.colorScheme.onPrimaryContainer
            hasExclude -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = colorSpec,
        label = "pillContent"
    )

    val includeLabel = when {
        !hasInclude -> null
        multiSelect && effectiveSelectedSet.size > 1 -> "$baseLabel • ${effectiveSelectedSet.size}"
        multiSelect -> effectiveSelectedSet.first()
        else -> selectedLabel
    }

    val chipLabel = when {
        includeLabel != null && hasExclude -> "$includeLabel · −$excludedCount"
        includeLabel != null -> includeLabel
        hasExclude -> "$baseLabel −$excludedCount"
        else -> baseLabel
    }

    val pillShape = RoundedCornerShape(8.dp)
    Box {
        Surface(
            shape = pillShape,
            color = bgColor,
            border = BorderStroke(width = 1.dp, color = borderColor),
            modifier = Modifier
                .clip(pillShape)
                .clickable { setExpanded(true) }
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = chipLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Constrained height so dropdown always opens as a compact scrollable menu directly below its pill
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { setExpanded(false) },
            modifier = Modifier
                .widthIn(min = 204.dp)
                .heightIn(max = 320.dp),
            shape = RoundedCornerShape(12.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Усі ($baseLabel)",
                        fontWeight = if (!hasInclude && !hasExclude) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (!hasInclude && !hasExclude) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                },
                onClick = {
                    onSelect(null)
                    setExpanded(false)
                }
            )
            if (options.isEmpty()) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Немає даних у бібліотеці",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    enabled = false,
                    onClick = {}
                )
            } else {
                options.forEach { option ->
                    val isExcluded = excludedOptions.any { it.equals(option, ignoreCase = true) }
                    val isSelected = effectiveSelectedSet.any { it.equals(option, ignoreCase = true) }
                    val rowBg = when {
                        isExcluded -> MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
                        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        else -> Color.Transparent
                    }
                    val rowTextColor = when {
                        isExcluded -> MaterialTheme.colorScheme.error
                        isSelected -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(rowBg)
                            .clickable {
                                onSelect(option)
                                if (!multiSelect) {
                                    setExpanded(false)
                                }
                            }
                            .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (multiSelect) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isExcluded || isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = rowTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (onToggleExclude != null) {
                            Spacer(Modifier.width(8.dp))
                            val excludeShape = RoundedCornerShape(7.dp)
                            Surface(
                                shape = excludeShape,
                                color = if (isExcluded) {
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                                } else {
                                    Color.Transparent
                                },
                                modifier = Modifier
                                    .clip(excludeShape)
                                    .clickable { onToggleExclude(option) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Block,
                                        contentDescription = if (isExcluded) "Скасувати виключення" else "Виключити",
                                        tint = if (isExcluded) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f)
                                        },
                                        modifier = Modifier.size(15.dp)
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
