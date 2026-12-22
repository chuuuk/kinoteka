package ua.kinoteka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.ListDensity
import ua.kinoteka.app.data.model.TmdbCollectionDetails
import ua.kinoteka.app.data.model.TmdbCollectionSearchResult
import ua.kinoteka.app.data.model.TmdbSearchResult
import ua.kinoteka.app.ui.theme.ImdbGold
import ua.kinoteka.app.ui.viewmodel.LibraryDisplayItem
import ua.kinoteka.app.util.Formatters

/**
 * List-mode Franchise Stack card: shows 1-2 subtle stacked layers peeking underneath when collapsed,
 * with a compact expand/collapse arrow button that smoothly reveals all chronological parts inline.
 */
@Composable
fun LibraryListStackCard(
    stack: LibraryDisplayItem.Stack,
    density: ListDensity,
    isCustomTab: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onFilmClick: (flatIndex: Int) -> Unit,
    onFilmLongClick: (film: FilmEntity) -> Unit,
    onToggleWatched: (film: FilmEntity) -> Unit,
    onGenreClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onToggleFavorite: (film: FilmEntity) -> Unit = {},
    isEditMode: Boolean = false,
    selectedFilmIds: Set<String> = emptySet(),
    onToggleSelectFilm: (FilmEntity) -> Unit = {},
    isFilmShared: (FilmEntity) -> Boolean = { false }
) {
    val leadFilm = stack.films.first()
    val years = stack.films.mapNotNull { it.year }
    val yearSpan = when {
        years.isEmpty() -> null
        years.first() == years.last() -> years.first().toString()
        else -> "${years.first()}–${years.last()}"
    }
    val watchedCount = stack.films.count { it.isWatched }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "stackArrowRot"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(240, easing = FastOutSlowInEasing))
    ) {
        // Header stack card with 2 subtle peeking layers underneath when collapsed
        Box(modifier = Modifier.fillMaxWidth()) {
            if (!expanded) {
                // Layer 2 (deepest peeking card)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(top = 10.dp)
                        .height(82.dp)
                        .align(Alignment.BottomCenter)
                ) {}
                // Layer 1 (middle peeking card)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.78f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 7.dp)
                        .padding(top = 5.dp, bottom = 4.dp)
                        .height(82.dp)
                        .align(Alignment.BottomCenter)
                ) {}
            }

            val cardShape = RoundedCornerShape(12.dp)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (expanded) 0.dp else 8.dp)
                    .clip(cardShape)
                    .clickable(onClick = onToggleExpand),
                shape = cardShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PosterImage(
                        posterUrl = leadFilm.posterUrl,
                        title = stack.collectionName,
                        cornerRadius = 10.dp,
                        modifier = Modifier.width(56.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val isSpecialsStack = stack.collectionId < 0 || stack.films.any { it.id.startsWith("special_") }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSpecialsStack) Icons.Rounded.AutoAwesome else Icons.Rounded.Layers,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = if (isSpecialsStack) "Спецвипуски · ${stack.films.size}" else "Серія · ${stack.films.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            if (yearSpan != null) {
                                Text(
                                    text = yearSpan,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stack.collectionName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (watchedCount > 0) {
                                "Переглянуто $watchedCount з ${stack.films.size} · ${stack.films.joinToString(", ") { it.titleUk }}"
                            } else {
                                stack.films.joinToString(", ") { it.titleUk }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    val btnShape = CircleShape
                    Surface(
                        shape = btnShape,
                        color = if (expanded) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .size(34.dp)
                            .clip(btnShape)
                            .clickable(onClick = onToggleExpand)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = if (expanded) "Згорнути серію" else "Розгорнути серію",
                                tint = if (expanded) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(arrowRotation)
                            )
                        }
                    }
                }
            }
        }

        // Inline expanded individual film cards
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(240, easing = FastOutSlowInEasing)) +
                fadeIn(tween(200, easing = FastOutSlowInEasing)),
            exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing)) +
                fadeOut(tween(150, easing = FastOutSlowInEasing))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                stack.films.forEachIndexed { idx, film ->
                    val flatIdx = stack.flatIndices.getOrElse(idx) { 0 }
                    FilmListCard(
                        film = film,
                        density = density,
                        muted = isCustomTab && film.isWatched,
                        isEditMode = isEditMode,
                        isSelected = selectedFilmIds.contains(film.id),
                        isSharedFilm = isFilmShared(film),
                        onClick = {
                            if (isEditMode) onToggleSelectFilm(film) else onFilmClick(flatIdx)
                        },
                        onLongClick = { onFilmLongClick(film) },
                        onToggleWatched = { onToggleWatched(film) },
                        onToggleFavorite = { onToggleFavorite(film) },
                        onGenreClick = onGenreClick
                    )
                }
            }
        }
    }
}

/**
 * Grid-mode («Полиця») Franchise Stack card: subtle stacked-deck layers behind the top poster + ×N badge.
 */
@Composable
fun LibraryGridStackCard(
    stack: LibraryDisplayItem.Stack,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEditMode: Boolean = false,
    isSelected: Boolean = false
) {
    val firstMovie = remember(stack.films) {
        stack.films.minWithOrNull(
            compareBy<FilmEntity> { it.year ?: Int.MAX_VALUE }
                .thenBy { it.addedAt }
        ) ?: stack.films.first()
    }
    val leadFilm = firstMovie

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = when {
            isEditMode && isSelected -> 0.97f
            isPressed -> 0.96f
            else -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "gridStackScale"
    )
    val selectedBorderColor by animateColorAsState(
        targetValue = if (isEditMode && isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "gridStackSelBorder"
    )

    val cardShape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(cardShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(bottom = 3.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle stacked deck layer peeking at the top-back
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
                    .height(14.dp)
                    .align(Alignment.TopCenter)
            ) {}

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 5.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(
                        width = if (isEditMode && isSelected) 2.5.dp else 0.dp,
                        color = selectedBorderColor,
                        shape = RoundedCornerShape(12.dp)
                    )
            ) {
                PosterImage(
                    posterUrl = leadFilm.posterUrl,
                    title = stack.collectionName,
                    cornerRadius = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                )

                // Compact ×N badge in top-right corner (hidden in edit mode in favor of selection circle)
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isEditMode,
                    enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.8f, animationSpec = tween(200)),
                    exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.8f, animationSpec = tween(160)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = "×${stack.films.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = isEditMode,
                    enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.72f, animationSpec = tween(220, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(170, easing = FastOutSlowInEasing)) +
                        scaleOut(targetScale = 0.72f, animationSpec = tween(170, easing = FastOutSlowInEasing)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                ) {
                    SelectionCircleBadge(
                        selected = isSelected,
                        onDarkBackdrop = true
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = stack.collectionName,
            style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val ratingStr = Formatters.formatImdbRating(firstMovie.displayRating)
        if (ratingStr != null || firstMovie.year != null) {
            Row(
                modifier = Modifier.padding(top = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (ratingStr != null) {
                    ImdbRatingInline(ratingText = ratingStr, labelSuffix = "")
                }
                if (ratingStr != null && firstMovie.year != null) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (firstMovie.year != null) {
                    Text(
                        text = firstMovie.year.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Clean ModalBottomSheet listing all chronological parts of a Grid-mode Franchise Stack.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryStackBottomSheet(
    stack: LibraryDisplayItem.Stack,
    isCustomTab: Boolean,
    onDismiss: () -> Unit,
    onFilmClick: (flatIndex: Int) -> Unit,
    onToggleWatched: (film: FilmEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val watchedCount = stack.films.count { it.isWatched }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp
    ) {
        SyncDialogWindowSystemBars()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column {
                val isSpecialsStack = stack.collectionId < 0 || stack.films.any { it.id.startsWith("special_") }
                Text(
                    text = stack.collectionName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isSpecialsStack) {
                        "Спецвипуски · переглянуто $watchedCount з ${stack.films.size}"
                    } else {
                        "Частини серії · переглянуто $watchedCount з ${stack.films.size}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                stack.films.forEachIndexed { idx, film ->
                    val flatIdx = stack.flatIndices.getOrElse(idx) { 0 }
                    val rowShape = RoundedCornerShape(12.dp)
                    Surface(
                        shape = rowShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .clickable {
                                onDismiss()
                                onFilmClick(flatIdx)
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PosterImage(
                                posterUrl = film.posterUrl,
                                title = film.titleUk,
                                cornerRadius = 8.dp,
                                desaturated = isCustomTab && film.isWatched,
                                modifier = Modifier.width(46.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = film.titleUk,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    film.year?.let {
                                        Text(
                                            text = it.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Formatters.formatImdbRating(film.displayRating)?.let { r ->
                                        ImdbRatingInline(ratingText = r, labelSuffix = "")
                                    }
                                }
                            }
                            EyeToggleButton(
                                isWatched = film.isWatched,
                                onToggle = { onToggleWatched(film) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Expandable Franchise Collection card inside «Знайдено в IMDb»: lazily loads `/collection/{id}`
 * on expand and lets the user preview/add individual parts or add the entire series in 1 tap.
 */
@Composable
fun InlineImdbCollectionCard(
    collection: TmdbCollectionSearchResult,
    details: TmdbCollectionDetails?,
    isLoadingDetails: Boolean,
    isAddingWhole: Boolean,
    expanded: Boolean,
    libraryIds: Set<String>,
    addingItemIds: Set<String>,
    onToggleExpand: () -> Unit,
    onPartClick: (TmdbSearchResult) -> Unit,
    onAddPart: (TmdbSearchResult) -> Unit,
    onAddWholeCollection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(12.dp)
    val dashColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.78f)
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "imdbColArrow"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(240, easing = FastOutSlowInEasing))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (!expanded) {
                Surface(
                    shape = cardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, dashColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .height(68.dp)
                        .align(Alignment.BottomCenter)
                ) {}
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (expanded) 0.dp else 5.dp)
                    .drawBehind {
                        val strokeWidth = 1.dp.toPx()
                        val radiusPx = 12.dp.toPx()
                        drawRoundRect(
                            color = dashColor,
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = Stroke(
                                width = strokeWidth,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 9f), 0f)
                            )
                        )
                    }
                    .clip(cardShape)
                    .clickable(onClick = onToggleExpand),
                shape = cardShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.94f),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PosterImage(
                        posterUrl = collection.posterUrl,
                        title = collection.name,
                        cornerRadius = 10.dp,
                        modifier = Modifier.width(50.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ImdbGold.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, ImdbGold.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "IMDb Серія",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            if (details != null) {
                                Text(
                                    text = "${details.parts.size} ч.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = collection.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Розгорнути серію",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(arrowRotation)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(240, easing = FastOutSlowInEasing)) +
                fadeIn(tween(200, easing = FastOutSlowInEasing)),
            exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing)) +
                fadeOut(tween(150, easing = FastOutSlowInEasing))
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, start = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isLoadingDetails && details == null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Завантаження частин серії...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (details != null) {
                        val missingCount = details.parts.count { !libraryIds.contains(it.compositeId) }
                        if (missingCount > 1) {
                            OutlinedButton(
                                onClick = onAddWholeCollection,
                                enabled = !isAddingWhole,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isAddingWhole) {
                                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Додавання серії...", style = MaterialTheme.typography.labelMedium)
                                } else {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Додати всю серію ($missingCount)", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        details.parts.forEachIndexed { idx, part ->
                            if (idx > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            }
                            val inLib = libraryIds.contains(part.compositeId)
                            val isAddingPart = addingItemIds.contains(part.compositeId)
                            val partShape = RoundedCornerShape(10.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(partShape)
                                    .clickable { onPartClick(part) }
                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PosterImage(
                                    posterUrl = part.posterUrl,
                                    title = part.title,
                                    cornerRadius = 8.dp,
                                    modifier = Modifier.width(40.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = part.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        part.year?.let {
                                            Text(
                                                text = it.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Formatters.formatImdbRating(part.voteAverage)?.let { r ->
                                            ImdbRatingInline(ratingText = r, labelSuffix = "")
                                        }
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                                if (inLib) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Вже в бібліотеці",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    val addShape = RoundedCornerShape(8.dp)
                                    Surface(
                                        shape = addShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(addShape)
                                            .clickable(enabled = !isAddingPart && !isAddingWhole) {
                                                onAddPart(part)
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (isAddingPart) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "Додати",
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
                }
            }
        }
    }
}

/**
 * Unified display item wrapper for TV / animated series specials and themed episodes.
 */
sealed class SpecialDisplayItem {
    abstract val id: String
    abstract val title: String
    abstract val originalTitle: String
    abstract val subtitle: String
    abstract val overview: String
    abstract val isWatched: Boolean
    abstract val tvTmdbId: Int
    abstract val year: Int?
    abstract val seasonNumber: Int
    abstract val episodeNumber: Int
    abstract val category: ua.kinoteka.app.data.model.SpecialEpisodeCategory
    abstract val isShortClip: Boolean

    data class Special(
        val episode: ua.kinoteka.app.data.model.SpecialEpisodeItem,
        override val isWatched: Boolean
    ) : SpecialDisplayItem() {
        override val id: String get() = episode.stableKey
        override val title: String get() = episode.title
        override val originalTitle: String get() = episode.originalTitle
        override val subtitle: String get() = episode.formatSubtitle("uk")
        override val overview: String get() = episode.overview
        override val tvTmdbId: Int get() = episode.tvTmdbId
        override val year: Int? get() = episode.airDate?.take(4)?.toIntOrNull()
        override val seasonNumber: Int get() = episode.seasonNumber
        override val episodeNumber: Int get() = episode.episodeNumber
        override val category: ua.kinoteka.app.data.model.SpecialEpisodeCategory get() = episode.category
        override val isShortClip: Boolean get() = episode.isShortClip
    }

    data class Themed(
        val episode: ua.kinoteka.app.data.model.ThemedEpisodeItem,
        val seriesTmdbId: Int = 0
    ) : SpecialDisplayItem() {
        override val id: String get() = episode.stableKey
        override val title: String get() = episode.titleUk
        override val originalTitle: String get() = episode.originalTitle
        override val subtitle: String get() = buildString {
            append("Сезон ${episode.seasonNumber} • Серія ${episode.episodeNumber}")
            episode.year?.let { append(" · $it") }
        }
        override val overview: String get() = episode.reasonUk
        override val isWatched: Boolean get() = episode.isWatched
        override val tvTmdbId: Int get() = seriesTmdbId
        override val year: Int? get() = episode.year
        override val seasonNumber: Int get() = episode.seasonNumber
        override val episodeNumber: Int get() = episode.episodeNumber
        override val category: ua.kinoteka.app.data.model.SpecialEpisodeCategory get() = ua.kinoteka.app.data.model.SpecialEpisodeCategory.SPECIALS
        override val isShortClip: Boolean get() = false
    }
}

/**
 * Reusable Material Design 3 stacked-bar UI component for displaying TV series / animated series specials
 * and themed episodes. Uses a physical peeking card deck behind the main header card when collapsed,
 * and reveals individual specials with watched toggle and 1-tap/custom list add actions when expanded.
 */
@Composable
fun SpecialsStackedBarCard(
    title: String,
    subtitle: String? = null,
    posterUrl: String? = null,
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
    val cardShape = RoundedCornerShape(12.dp)
    val watchedCount = items.count { it.isWatched }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "specialsStackArrow"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(240, easing = FastOutSlowInEasing))
    ) {
        // Stacked deck peeking layers underneath when collapsed
        Box(modifier = Modifier.fillMaxWidth()) {
            if (!expanded) {
                // Layer 2 (deepest peeking layer)
                Surface(
                    shape = cardShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(top = 10.dp)
                        .height(72.dp)
                        .align(Alignment.BottomCenter)
                ) {}
                // Layer 1 (middle peeking layer)
                Surface(
                    shape = cardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.78f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 7.dp)
                        .padding(top = 5.dp, bottom = 4.dp)
                        .height(72.dp)
                        .align(Alignment.BottomCenter)
                ) {}
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (expanded) 0.dp else 8.dp)
                    .clip(cardShape)
                    .clickable(onClick = onToggleExpand),
                shape = cardShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (posterUrl != null) {
                        PosterImage(
                            posterUrl = posterUrl,
                            title = title,
                            cornerRadius = 10.dp,
                            modifier = Modifier.width(50.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = androidx.compose.material.icons.Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Спецвипуски · ${items.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            if (subtitle != null) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (watchedCount > 0) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Переглянуто $watchedCount з ${items.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    Surface(
                        shape = CircleShape,
                        color = if (expanded) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleExpand)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = if (expanded) "Згорнути" else "Розгорнути",
                                tint = if (expanded) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(arrowRotation)
                            )
                        }
                    }
                }
            }
        }

        // Expanded list of individual special items
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(240, easing = FastOutSlowInEasing)) +
                fadeIn(tween(200, easing = FastOutSlowInEasing)),
            exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing)) +
                fadeOut(tween(150, easing = FastOutSlowInEasing))
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, start = 8.dp, bottom = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val shortClipsCount = remember(items) {
                        items.count { it.seasonNumber == 0 && it.isShortClip }
                    }
                    var showShortClips by remember { mutableStateOf(false) }

                    val categoriesPresent = remember(items) {
                        val present = items.map { it.category }.toSet()
                        ua.kinoteka.app.data.model.SpecialEpisodeCategory.entries.filter { cat ->
                            cat == ua.kinoteka.app.data.model.SpecialEpisodeCategory.ALL || present.contains(cat)
                        }
                    }
                    var selectedCategory by remember { mutableStateOf(ua.kinoteka.app.data.model.SpecialEpisodeCategory.ALL) }

                    val filteredItems = remember(items, selectedCategory, showShortClips) {
                        items.filter { item ->
                            val matchesCat = selectedCategory == ua.kinoteka.app.data.model.SpecialEpisodeCategory.ALL || item.category == selectedCategory
                            val matchesShort = showShortClips || !(item.seasonNumber == 0 && item.isShortClip)
                            matchesCat && matchesShort
                        }
                    }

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
                                     Surface(
                                         shape = RoundedCornerShape(10.dp),
                                         color = if (isSelected) MaterialTheme.colorScheme.primary
                                         else MaterialTheme.colorScheme.surfaceContainerHigh,
                                         modifier = Modifier
                                             .clip(RoundedCornerShape(10.dp))
                                             .clickable { selectedCategory = cat }
                                     ) {
                                        Text(
                                            text = cat.labelUk,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            if (shortClipsCount > 0) {
                                 Surface(
                                     shape = RoundedCornerShape(10.dp),
                                     color = if (showShortClips) MaterialTheme.colorScheme.secondaryContainer
                                     else MaterialTheme.colorScheme.surfaceContainerHigh,
                                     border = BorderStroke(
                                         1.dp,
                                         if (showShortClips) MaterialTheme.colorScheme.secondary
                                         else MaterialTheme.colorScheme.outlineVariant
                                     ),
                                     modifier = Modifier
                                         .clip(RoundedCornerShape(10.dp))
                                         .clickable { showShortClips = !showShortClips }
                                 ) {
                                    Text(
                                        text = if (showShortClips) "Приховати короткі ($shortClipsCount)" else "Короткі ролики ($shortClipsCount)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (showShortClips) MaterialTheme.colorScheme.onSecondaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (filteredItems.isEmpty()) {
                        Text(
                            text = "Епізодів за обраним фільтром не знайдено",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        filteredItems.forEachIndexed { idx, item ->
                            key(item.id) {
                                if (idx > 0) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                }
                                val isAdding = addingItemIds.contains(item.id)
                                val isAdded = addedItemIds.contains(item.id)
                                val itemShape = RoundedCornerShape(10.dp)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(itemShape)
                                        .padding(vertical = 4.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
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
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (item.overview.isNotBlank()) {
                                            Text(
                                                text = item.overview,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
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
                                                imageVector = if (item.isWatched) androidx.compose.material.icons.Icons.Rounded.Visibility
                                                else androidx.compose.material.icons.Icons.Rounded.VisibilityOff,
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
                                        var showListMenu by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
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
                                                androidx.compose.material3.DropdownMenu(
                                                    expanded = showListMenu,
                                                    onDismissRequest = { showListMenu = false }
                                                ) {
                                                    androidx.compose.material3.DropdownMenuItem(
                                                        text = { Text("В «Подивитись» (Watchlist)") },
                                                        onClick = {
                                                            showListMenu = false
                                                            onAddSpecial(item, null)
                                                        }
                                                    )
                                                    customLists.forEach { listName ->
                                                        androidx.compose.material3.DropdownMenuItem(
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
