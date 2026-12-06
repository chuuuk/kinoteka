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
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Intent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbDownOffAlt
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import ua.kinoteka.app.data.model.AppUser
import ua.kinoteka.app.data.model.TasteEvaluationResult
import ua.kinoteka.app.data.model.TasteVerdict
import ua.kinoteka.app.ui.screens.buildShareMovieText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.ListDensity
import ua.kinoteka.app.util.Formatters

@Composable
fun SelectionCircleBadge(
    selected: Boolean,
    modifier: Modifier = Modifier,
    onDarkBackdrop: Boolean = false
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primary
            onDarkBackdrop -> Color.Black.copy(alpha = 0.45f)
            else -> Color.Transparent
        },
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "selCircleBg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primary
            onDarkBackdrop -> Color.White.copy(alpha = 0.88f)
            else -> MaterialTheme.colorScheme.outline
        },
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "selCircleBorder"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.4f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "selCheckScale"
    )

    Box(
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(width = 1.75.dp, color = borderColor, shape = CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Вибрано",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .size(15.dp)
                    .graphicsLayer {
                        scaleX = checkScale
                        scaleY = checkScale
                    }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun FilmListCard(
    film: FilmEntity,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleWatched: () -> Unit,
    onGenreClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onToggleFavorite: () -> Unit = {},
    density: ListDensity = ListDensity.NORMAL,
    muted: Boolean = false,
    isEditMode: Boolean = false,
    isSelected: Boolean = false,
    isSharedFilm: Boolean = false
) {
    val haptics = LocalHapticFeedback.current
    val isMini = density == ListDensity.MINI
    val isCompact = density == ListDensity.COMPACT

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "listCardPressScale"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (muted && !isEditMode) 0.56f else 1f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "listCardAlpha"
    )
    val selectionSlotWidth by animateDpAsState(
        targetValue = if (isEditMode) 38.dp else 0.dp,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "listSelectionSlotWidth"
    )
    val eyeSlotWidth by animateDpAsState(
        targetValue = if (isEditMode) 0.dp else 80.dp,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "listEyeSlotWidth"
    )
    val cardBg by animateColorAsState(
        targetValue = if (isEditMode && isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "listCardBg"
    )
    val cardBorder by animateColorAsState(
        targetValue = if (isEditMode && isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "listCardBorder"
    )

    val cardShape = RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .alpha(cardAlpha)
            .clip(cardShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                    if (isEditMode) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                },
                onLongClick = if (!isEditMode) {
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            ),
        shape = cardShape,
        color = cardBg,
        border = BorderStroke(if (isEditMode && isSelected) 1.5.dp else 1.dp, cardBorder),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(density.cardPaddingDp.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Smooth 0.dp -> 38.dp leading selection slot (keeps total card height fixed -> zero vertical jumps)
            Box(
                modifier = Modifier.width(selectionSlotWidth),
                contentAlignment = Alignment.CenterStart
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = isEditMode,
                    enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.72f, animationSpec = tween(220, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                        scaleOut(targetScale = 0.72f, animationSpec = tween(180, easing = FastOutSlowInEasing))
                ) {
                    SelectionCircleBadge(
                        selected = isSelected,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.Top
            ) {
            Box(modifier = Modifier.width(density.posterWidthDp.dp)) {
                PosterImage(
                    posterUrl = film.posterUrl,
                    title = film.titleUk,
                    cornerRadius = if (isMini) 8.dp else 12.dp,
                    desaturated = muted && !isEditMode,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isSharedFilm) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 5.dp, bottom = 5.dp)
                            .size(if (isMini) 20.dp else 26.dp)
                            .background(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.58f),
                                        Color.Black.copy(alpha = 0.25f),
                                        Color.Transparent
                                    )
                                ),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Group,
                            contentDescription = "Спільний список",
                            tint = Color.White,
                            modifier = Modifier.size(if (isMini) 15.dp else 20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.width(if (isMini) 10.dp else 12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = film.titleUk,
                            style = if (isMini) MaterialTheme.typography.titleSmall
                            else MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Start,
                            maxLines = if (isMini) 1 else 2,
                            softWrap = !isMini,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (isMini) {
                                Modifier.basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                    repeatDelayMillis = 3000,
                                    initialDelayMillis = 2000
                                )
                            } else {
                                Modifier
                            }
                        )

                        if (!isMini &&
                            film.originalTitle.isNotBlank() &&
                            !film.originalTitle.equals(film.titleUk, ignoreCase = true)
                        ) {
                            Text(
                                text = film.originalTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                    repeatDelayMillis = 3000,
                                    initialDelayMillis = 2000
                                )
                            )
                        }
                    }

                    Box(
                        modifier = Modifier.width(eyeSlotWidth),
                        contentAlignment = Alignment.TopEnd
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !isEditMode,
                            enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.8f, animationSpec = tween(200)),
                            exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.8f, animationSpec = tween(160))
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FavoriteFlameButton(
                                    isFavorite = film.isFavorite,
                                    onToggle = onToggleFavorite,
                                    buttonSize = 36.dp
                                )
                                EyeToggleButton(
                                    isWatched = film.isWatched,
                                    onToggle = onToggleWatched,
                                    buttonSize = 36.dp
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(if (isMini) 2.dp else 4.dp))

                val ratingStr = Formatters.formatImdbRating(film.displayRating)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (ratingStr != null) {
                        ImdbRatingInline(ratingText = ratingStr, labelSuffix = "IMDb")
                    }
                    if (ratingStr != null && film.year != null) {
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (film.year != null) {
                        Text(
                            text = film.year.toString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isMini && film.genres.isNotEmpty()) {
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = film.genres.first(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (!isEditMode) {
                                Modifier.clickable { onGenreClick(film.genres.first()) }
                            } else Modifier
                        )
                    }
                }

                if (!isMini && film.genres.isNotEmpty()) {
                    Spacer(Modifier.height(if (isCompact) 4.dp else 6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        film.genres.take(density.maxGenreTags).forEach { genre ->
                            GenreTagChip(
                                genre = genre,
                                enabled = !isEditMode,
                                onClick = { onGenreClick(genre) }
                            )
                        }
                    }
                }

                val hasUkOverview = Formatters.hasUkrainianOverview(film.overview)
                Spacer(Modifier.height(if (isMini) 3.dp else if (isCompact) 4.dp else 6.dp))
                Text(
                    text = Formatters.displayOverviewOrPlaceholder(film.overview),
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = if (hasUkOverview) FontStyle.Normal else FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = density.descriptionMaxLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FilmShelfCard(
    film: FilmEntity,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleWatched: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleFavorite: () -> Unit = {},
    muted: Boolean = false,
    isEditMode: Boolean = false,
    isSelected: Boolean = false
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val targetScale = when {
        isEditMode && isSelected -> 0.97f
        isPressed -> 0.96f
        else -> 1f
    }
    val cardScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "shelfCardPressScale"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (muted && !isEditMode) 0.56f else 1f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "shelfCardAlpha"
    )
    val selectedBorderColor by animateColorAsState(
        targetValue = if (isEditMode && isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "shelfSelectedBorder"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .alpha(cardAlpha)
            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                    if (isEditMode) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                },
                onLongClick = if (!isEditMode) {
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            )
            .padding(bottom = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(
                    width = if (isEditMode && isSelected) 2.5.dp else 0.dp,
                    color = selectedBorderColor,
                    shape = RoundedCornerShape(12.dp)
                )
        ) {
            PosterImage(
                posterUrl = film.posterUrl,
                title = film.titleUk,
                cornerRadius = 12.dp,
                desaturated = muted && !isEditMode,
                modifier = Modifier.fillMaxWidth()
            )

            androidx.compose.animation.AnimatedVisibility(
                visible = !isEditMode,
                enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.78f, animationSpec = tween(200)),
                exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.78f, animationSpec = tween(160)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            ) {
                EyeToggleButton(
                    isWatched = film.isWatched,
                    onToggle = onToggleWatched,
                    overlayStyle = true
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = !isEditMode,
                enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.78f, animationSpec = tween(200)),
                exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.78f, animationSpec = tween(160)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            ) {
                FavoriteFlameButton(
                    isFavorite = film.isFavorite,
                    onToggle = onToggleFavorite,
                    overlayStyle = true
                )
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

        Spacer(Modifier.height(6.dp))

        Text(
            text = film.titleUk,
            style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.basicMarquee(
                iterations = Int.MAX_VALUE,
                repeatDelayMillis = 3000,
                initialDelayMillis = 2000
            )
        )

        val ratingStr = Formatters.formatImdbRating(film.displayRating)
        if (ratingStr != null || film.year != null) {
            Row(
                modifier = Modifier.padding(top = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (ratingStr != null) {
                    ImdbRatingInline(ratingText = ratingStr, labelSuffix = "")
                }
                if (ratingStr != null && film.year != null) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (film.year != null) {
                    Text(
                        text = film.year.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Unified shared-item detector used across list cards, quick preview, and full details:
 * returns true whenever the film belongs to any shared list (`shared_lists`), is viewed inside
 * a shared tab, is non-personal, or was added by an external user (`addedByUid` / `addedBy`).
 */
fun isFilmShared(
    film: FilmEntity,
    sharedListNames: Set<String>,
    currentUid: String,
    currentDisplayName: String,
    currentEmail: String = "",
    inSharedTab: Boolean = false
): Boolean {
    if (inSharedTab || !film.isPersonal) return true
    if (film.customLists.any { listName ->
            sharedListNames.any { it.trim().equals(listName.trim(), ignoreCase = true) }
        }
    ) return true
    val uid = currentUid.trim()
    if (film.addedByUid.isNotBlank() && uid.isNotBlank() && film.addedByUid != uid) {
        return true
    }
    val author = film.addedBy.trim()
    if (author.isNotBlank() && !author.equals("Користувач", ignoreCase = true)) {
        val selfNames = buildSet {
            if (currentDisplayName.isNotBlank()) add(currentDisplayName.trim().lowercase())
            val emailPrefix = currentEmail.trim().substringBefore("@").lowercase()
            if (emailPrefix.isNotBlank()) add(emailPrefix)
        }
        if (selfNames.isNotEmpty() && author.lowercase() !in selfNames) {
            return true
        }
    }
    return false
}

@Composable
fun SharedBadgeChip(
    label: String = "Спільне",
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val pillShape = RoundedCornerShape(50)
    Surface(
        modifier = modifier
            .clip(pillShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = pillShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Group,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilmQuickPreviewSheet(
    film: FilmEntity,
    customLists: List<String>,
    onDismiss: () -> Unit,
    onToggleWatched: () -> Unit,
    onToggleCustomList: (String) -> Unit,
    onGenreClick: (String) -> Unit,
    onOpenFullCard: () -> Unit,
    otherUsers: List<AppUser> = emptyList(),
    onSendInAppRecommendation: ((AppUser) -> Unit)? = null,
    onWhereToWatch: (() -> Unit)? = null,
    onOpenOnTv: (suspend () -> Unit)? = null,
    onEvaluateTaste: (suspend () -> Result<TasteEvaluationResult>)? = null,
    onDeleteFromLibrary: (() -> Unit)? = null,
    isSharedFilm: Boolean = false,
    warnOnSharedListDelete: Boolean = false
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val swipeUpThresholdPx = with(LocalDensity.current) { 40.dp.toPx() }
    var isClosingForNavigation by remember { mutableStateOf(false) }
    var isSendingToTv by remember(film.id) { mutableStateOf(false) }
    var showSharedDeleteConfirm by remember(film.id) { mutableStateOf(false) }
    var showShareMenu by remember { mutableStateOf(false) }
    var showUserPickerDialog by remember { mutableStateOf(false) }
    var showFullscreenPoster by remember { mutableStateOf(false) }
    var showTasteDialog by remember(film.id) { mutableStateOf(false) }

    // Smoothly hide sheet completely before launching destination screen -> zero overlap or scrim ghosting
    fun dismissAndThen(afterDismiss: () -> Unit) {
        if (isClosingForNavigation) return
        isClosingForNavigation = true
        scope.launch {
            try {
                sheetState.hide()
            } finally {
                onDismiss()
                afterDismiss()
            }
        }
    }

    val swipeUpModifier = Modifier.pointerInput(film.id) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var totalVerticalDrag = 0f
            var opened = false
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull() ?: break
                if (!change.pressed) break
                val dy = change.positionChange().y
                totalVerticalDrag += dy
                if (!opened && totalVerticalDrag <= -swipeUpThresholdPx) {
                    opened = true
                    change.consume()
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    dismissAndThen(onOpenFullCard)
                    break
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (!isClosingForNavigation) onDismiss()
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        dragHandle = {
            // Unified clean drag handle supporting both swipe-down (dismiss) and swipe-up (open full card)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(swipeUpModifier),
                contentAlignment = Alignment.Center
            ) {
                BottomSheetDefaults.DragHandle()
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(swipeUpModifier)
                .padding(start = 18.dp, end = 18.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                PosterImage(
                    posterUrl = film.posterUrl,
                    title = film.titleUk,
                    cornerRadius = 12.dp,
                    modifier = Modifier
                        .width(84.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !film.posterUrl.isNullOrBlank()) {
                            showFullscreenPoster = true
                        }
                )
                Spacer(Modifier.width(14.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = film.titleUk,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Start,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (film.originalTitle.isNotBlank() &&
                                !film.originalTitle.equals(film.titleUk, ignoreCase = true)
                            ) {
                                Text(
                                    text = film.originalTitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.basicMarquee(
                                        iterations = Int.MAX_VALUE,
                                        repeatDelayMillis = 3000,
                                        initialDelayMillis = 2000
                                    )
                                )
                            }
                        }

                        // Compact accent-colored Quick Share icon button (Icons.Rounded.IosShare)
                        Box {
                            val shareBtnShape = RoundedCornerShape(10.dp)
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(shareBtnShape)
                                    .clickable {
                                        if (onSendInAppRecommendation != null) {
                                            showShareMenu = true
                                        } else {
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, buildShareMovieText(film))
                                            }
                                            runCatching {
                                                context.startActivity(Intent.createChooser(sendIntent, "Поділитися"))
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.IosShare,
                                    contentDescription = "Поділитися",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showShareMenu,
                                onDismissRequest = { showShareMenu = false },
                                shape = RoundedCornerShape(20.dp),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shadowElevation = 6.dp
                            ) {
                                if (onSendInAppRecommendation != null) {
                                    DropdownMenuItem(
                                        text = { Text("Поділитися в Кінотеці") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                        onClick = {
                                            showShareMenu = false
                                            showUserPickerDialog = true
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Поділитися зовні") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                    onClick = {
                                        showShareMenu = false
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, buildShareMovieText(film))
                                        }
                                        runCatching {
                                            context.startActivity(Intent.createChooser(sendIntent, "Поділитися"))
                                        }
                                    }
                                )
                            }
                        }
                    }
                    val ratingStr = Formatters.formatImdbRating(film.displayRating)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (ratingStr != null) {
                            ImdbRatingInline(ratingText = ratingStr, labelSuffix = "IMDb")
                        }
                        if (film.year != null) {
                            if (ratingStr != null) {
                                Text("·", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = film.year.toString(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSharedFilm) {
                            SharedBadgeChip(label = "Спільний")
                        }
                    }

                    // Clickable Genre Chips -> closes sheet and opens GenreScreen
                    if (film.genres.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            film.genres.take(4).forEach { genre ->
                                GenreTagChip(
                                    genre = genre,
                                    onClick = { dismissAndThen { onGenreClick(genre) } }
                                )
                            }
                        }
                    }
                }
            }

            val hasUkOverview = Formatters.hasUkrainianOverview(film.overview)
            Text(
                text = Formatters.displayOverviewOrPlaceholder(film.overview),
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = if (hasUkOverview) FontStyle.Normal else FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )

            // Quick custom list toggles
            if (customLists.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Добірки",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        customLists.forEach { listName ->
                            val inList = film.customLists.any {
                                it.trim().equals(listName.trim(), ignoreCase = true)
                            }
                            val listChipShape = RoundedCornerShape(8.dp)
                            val chipBg by animateColorAsState(
                                targetValue = if (inList) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                animationSpec = tween(200, easing = FastOutSlowInEasing),
                                label = "quickChipBg"
                            )
                            val chipBorder by animateColorAsState(
                                targetValue = if (inList) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                animationSpec = tween(200, easing = FastOutSlowInEasing),
                                label = "quickChipBorder"
                            )
                            val chipText by animateColorAsState(
                                targetValue = if (inList) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                animationSpec = tween(200, easing = FastOutSlowInEasing),
                                label = "quickChipText"
                            )
                            Surface(
                                shape = listChipShape,
                                color = chipBg,
                                border = BorderStroke(if (inList) 1.25.dp else 1.dp, chipBorder),
                                modifier = Modifier
                                    .clip(listChipShape)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onToggleCustomList(listName)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (inList) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = listName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (inList) FontWeight.SemiBold else FontWeight.Normal,
                                        color = chipText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick Action Row: Watched toggle + Open Full Card
            val watchedBorderColor by animateColorAsState(
                targetValue = if (film.isWatched) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                animationSpec = tween(200, easing = FastOutSlowInEasing),
                label = "quickWatchedBorder"
            )
            val detailsInteraction = remember { MutableInteractionSource() }
            val detailsPressed by detailsInteraction.collectIsPressedAsState()
            val detailsScale by animateFloatAsState(
                targetValue = if (detailsPressed) 0.96f else 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "detailsBtnScale"
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleWatched()
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, watchedBorderColor),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (film.isWatched) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (film.isWatched) "Подивитись" else "Переглянутий",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = { dismissAndThen(onOpenFullCard) },
                    interactionSource = detailsInteraction,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            scaleX = detailsScale
                            scaleY = detailsScale
                        }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Детальніше",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onWhereToWatch != null && onOpenOnTv != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { dismissAndThen(onWhereToWatch) },
                        enabled = !isSendingToTv,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TravelExplore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Де подивитись?",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (isSendingToTv) return@OutlinedButton
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            isSendingToTv = true
                            scope.launch {
                                try {
                                    onOpenOnTv()
                                } finally {
                                    isSendingToTv = false
                                }
                                dismissAndThen {}
                            }
                        },
                        enabled = !isSendingToTv,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isSendingToTv) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Tv,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isSendingToTv) "Пошук посилання..." else "Відкрити на TV",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else if (onWhereToWatch != null) {
                OutlinedButton(
                    onClick = { dismissAndThen(onWhereToWatch) },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TravelExplore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Де подивитись?",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else if (onOpenOnTv != null) {
                OutlinedButton(
                    onClick = {
                        if (isSendingToTv) return@OutlinedButton
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        isSendingToTv = true
                        scope.launch {
                            try {
                                onOpenOnTv()
                            } finally {
                                isSendingToTv = false
                            }
                            dismissAndThen {}
                        }
                    },
                    enabled = !isSendingToTv,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isSendingToTv) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Tv,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isSendingToTv) "Пошук посилання..." else "Відкрити на TV",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (onEvaluateTaste != null) {
                TasteCheckCapsuleButton(
                    onClick = { showTasteDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (onDeleteFromLibrary != null) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    modifier = Modifier.padding(top = 4.dp)
                )
                TextButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (warnOnSharedListDelete) {
                            showSharedDeleteConfirm = true
                        } else {
                            dismissAndThen(onDeleteFromLibrary)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Видалити з бібліотеки",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }

    if (showSharedDeleteConfirm && onDeleteFromLibrary != null) {
        AlertDialog(
            onDismissRequest = { showSharedDeleteConfirm = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Увага: це спільний список") },
            text = {
                Text("Фільм «${film.titleUk}» знаходиться у спільному списку. Видалення прибере його для всіх учасників.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSharedDeleteConfirm = false
                        dismissAndThen(onDeleteFromLibrary)
                    }
                ) {
                    Text("Видалити", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSharedDeleteConfirm = false }) {
                    Text("Скасувати")
                }
            }
        )
    }

    if (showFullscreenPoster && !film.posterUrl.isNullOrBlank()) {
        FullscreenPosterViewer(
            previewPosterUrl = film.posterUrl,
            title = film.titleUk,
            onDismiss = { showFullscreenPoster = false }
        )
    }

    if (showTasteDialog && onEvaluateTaste != null) {
        TasteEvaluationDialog(
            filmId = film.id,
            onEvaluateTaste = onEvaluateTaste,
            onDismiss = { showTasteDialog = false }
        )
    }

    if (showUserPickerDialog && onSendInAppRecommendation != null) {
        Dialog(onDismissRequest = { showUserPickerDialog = false }) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Поділитися в Кінотеці",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (otherUsers.isEmpty()) {
                        Text(
                            text = "Інших користувачів у цьому Firebase-проєкті поки не знайдено.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            otherUsers.forEach { user ->
                                val rowShape = RoundedCornerShape(12.dp)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .clickable {
                                            showUserPickerDialog = false
                                            onSendInAppRecommendation(user)
                                        },
                                    shape = rowShape,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = user.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            if (user.email.isNotBlank()) {
                                                Text(
                                                    text = user.email,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = "Надіслати",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showUserPickerDialog = false }) {
                            Text("Закрити")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TasteCheckCapsuleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tasteShape = RoundedCornerShape(12.dp)
    Surface(
        shape = tasteShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .clip(tasteShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Чи підійде мені?",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun TasteEvaluationDialog(
    filmId: String,
    onEvaluateTaste: suspend () -> Result<TasteEvaluationResult>,
    onDismiss: () -> Unit
) {
    var isLoading by remember(filmId) { mutableStateOf(true) }
    var result by remember(filmId) { mutableStateOf<TasteEvaluationResult?>(null) }
    var error by remember(filmId) { mutableStateOf<String?>(null) }

    LaunchedEffect(filmId) {
        isLoading = true
        error = null
        onEvaluateTaste().fold(
            onSuccess = { eval ->
                result = eval
                isLoading = false
            },
            onFailure = { err ->
                error = err.message ?: "Не вдалося отримати аналіз Gemini"
                isLoading = false
            }
        )
    }

    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Чи підійде мені?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                when {
                    isLoading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Gemini аналізує ваш смак…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    !error.isNullOrBlank() -> {
                        Text(
                            text = error!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    result != null -> {
                        val eval = result!!
                        val (pillBg, pillBorder, pillContent, pillIcon) = when (eval.verdict) {
                            TasteVerdict.RECOMMEND -> {
                                if (isDarkTheme) {
                                    TastePillColors(
                                        bg = Color(0xFF133322),
                                        border = Color(0xFF4ADE80).copy(alpha = 0.38f),
                                        content = Color(0xFF6EE7B7),
                                        icon = Icons.Rounded.CheckCircle
                                    )
                                } else {
                                    TastePillColors(
                                        bg = Color(0xFFD8F3E5),
                                        border = Color(0xFF2E8B57).copy(alpha = 0.35f),
                                        content = Color(0xFF145A32),
                                        icon = Icons.Rounded.CheckCircle
                                    )
                                }
                            }

                            TasteVerdict.MIXED -> {
                                if (isDarkTheme) {
                                    TastePillColors(
                                        bg = Color(0xFF3A2A0B),
                                        border = Color(0xFFFBBF24).copy(alpha = 0.38f),
                                        content = Color(0xFFFCD34D),
                                        icon = Icons.Rounded.AutoAwesome
                                    )
                                } else {
                                    TastePillColors(
                                        bg = Color(0xFFFEF3C7),
                                        border = Color(0xFFD97706).copy(alpha = 0.35f),
                                        content = Color(0xFF92400E),
                                        icon = Icons.Rounded.AutoAwesome
                                    )
                                }
                            }

                            TasteVerdict.NOT_RECOMMEND -> TastePillColors(
                                bg = MaterialTheme.colorScheme.errorContainer,
                                border = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
                                content = MaterialTheme.colorScheme.error,
                                icon = Icons.Rounded.ThumbDownOffAlt
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = pillBg,
                            border = BorderStroke(1.dp, pillBorder),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = pillIcon,
                                    contentDescription = null,
                                    tint = pillContent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = eval.verdictLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pillContent
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            eval.reasons.forEach { reason ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = pillContent
                                    )
                                    Text(
                                        text = reason,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Закрити")
                    }
                }
            }
        }
    }
}

private data class TastePillColors(
    val bg: Color,
    val border: Color,
    val content: Color,
    val icon: ImageVector
)
