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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
    onCategoryToggle: (MediaCategory) -> Unit,
    onGenreSelected: (String?) -> Unit,
    onCountrySelected: (String?) -> Unit,
    onYearSelected: (Int?) -> Unit,
    onMinImdbSelected: (Double?) -> Unit,
    onToggleNotInLibrary: () -> Unit,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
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
                                .clickable(onClick = onResetFilters)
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
                            onClick = { onSortSelected(field) }
                        )
                    }
                }

                // Row 2: Media Category Multi-select (Фільми, Серіали, Мультфільми)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MediaCategory.entries.forEach { cat ->
                        val selected = filterState.selectedCategories.contains(cat)
                        FlatFilterChip(
                            label = cat.labelUk,
                            selected = selected,
                            onClick = { onCategoryToggle(cat) }
                        )
                    }
                }

                // Row 3: Detail Filter Pills (Жанр ⌄, Країна ⌄, Рік ⌄, IMDb ⌄)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DropdownFilterPill(
                        baseLabel = "Жанр",
                        selectedLabel = filterState.selectedGenre,
                        options = facets.genres,
                        onSelect = onGenreSelected
                    )

                    DropdownFilterPill(
                        baseLabel = "Країна",
                        selectedLabel = filterState.selectedCountry,
                        options = facets.countries,
                        onSelect = onCountrySelected
                    )

                    DropdownFilterPill(
                        baseLabel = "Рік",
                        selectedLabel = filterState.selectedYear?.toString(),
                        options = facets.years.map { it.toString() },
                        onSelect = { selected -> onYearSelected(selected?.toIntOrNull()) }
                    )

                    val imdbThresholds = listOf("5.0+", "6.0+", "6.5+", "7.0+", "7.5+", "8.0+", "8.5+")
                    DropdownFilterPill(
                        baseLabel = "IMDb",
                        selectedLabel = filterState.minImdb?.let {
                            "IMDb ${String.format(java.util.Locale.US, "%.1f", it)}+"
                        },
                        options = imdbThresholds,
                        onSelect = { selected ->
                            onMinImdbSelected(selected?.removeSuffix("+")?.toDoubleOrNull())
                        }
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
                        .clickable(onClick = onToggleNotInLibrary)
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
                                imageVector = Icons.Outlined.Explore,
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
                            onCheckedChange = { onToggleNotInLibrary() }
                        )
                    }
                }
            }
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
    selectedLabel: String?,
    options: List<String>,
    onSelect: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val isActive = selectedLabel != null
    val colorSpec = remember { tween<Color>(durationMillis = 200, easing = FastOutSlowInEasing) }
    val bgColor by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = colorSpec,
        label = "pillBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = colorSpec,
        label = "pillBorder"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = colorSpec,
        label = "pillContent"
    )

    val pillShape = RoundedCornerShape(8.dp)
    Box {
        Surface(
            shape = pillShape,
            color = bgColor,
            border = BorderStroke(width = 1.dp, color = borderColor),
            modifier = Modifier
                .clip(pillShape)
                .clickable { expanded = true }
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedLabel ?: baseLabel,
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
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 320.dp),
            shape = RoundedCornerShape(12.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            DropdownMenuItem(
                text = { Text("Усі ($baseLabel)") },
                onClick = {
                    onSelect(null)
                    expanded = false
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
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
