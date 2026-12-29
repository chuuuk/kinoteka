package ua.kinoteka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import kotlin.math.abs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SentimentNeutral
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.SentimentNeutral
import androidx.compose.material.icons.outlined.ThumbDownOffAlt
import androidx.compose.material.icons.outlined.ThumbUpOffAlt
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ua.kinoteka.app.data.local.FilmEntity

sealed class ActionBannerModel(val id: Long = System.nanoTime()) {
    class Watched(
        val previousFilm: FilmEntity,
        val updatedFilm: FilmEntity
    ) : ActionBannerModel()

    class Unwatched(
        val previousFilm: FilmEntity,
        val updatedFilm: FilmEntity
    ) : ActionBannerModel()

    class AddedFromImdb(
        val addedFilm: FilmEntity,
        val folderName: String? = null
    ) : ActionBannerModel()

    class Deleted(
        val deletedFilms: List<FilmEntity>
    ) : ActionBannerModel()

    class Info(
        val message: String
    ) : ActionBannerModel()
}

/**
 * Unified flat Material 3 SnackbarHost matching Kinoteka's theme palette (`surfaceContainerHigh`,
 * `1.dp` `outlineVariant` border, `0.dp` shadow/tonal elevation, `onSurface` text, `primary` action).
 */
@Composable
fun KinotekaSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val swipeThresholdPx = with(LocalDensity.current) { 80.dp.toPx() }
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) { snackbarData ->
        var dragOffsetX by remember(snackbarData) { mutableFloatStateOf(0f) }
        val animatedX by animateFloatAsState(
            targetValue = dragOffsetX,
            animationSpec = tween(120, easing = FastOutSlowInEasing),
            label = "snackbarDragX"
        )
        val swipeAlpha = (1f - (abs(animatedX) / (swipeThresholdPx * 2.2f))).coerceIn(0.25f, 1f)

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f)
            ),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = animatedX
                    alpha = swipeAlpha
                }
                .pointerInput(snackbarData) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, dragAmount ->
                            dragOffsetX += dragAmount
                        },
                        onDragEnd = {
                            if (abs(dragOffsetX) >= swipeThresholdPx) {
                                snackbarData.dismiss()
                            } else {
                                dragOffsetX = 0f
                            }
                        },
                        onDragCancel = {
                            dragOffsetX = 0f
                        }
                    )
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = snackbarData.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val actionLabel = snackbarData.visuals.actionLabel
                if (!actionLabel.isNullOrBlank()) {
                    TextButton(
                        onClick = { snackbarData.performAction() },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    IconButton(
                        onClick = { snackbarData.dismiss() },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Закрити",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Custom branded flat Material 3 bottom action banner replacing dark Material Snackbars.
 * Supports smooth bottom slide-in/out, 4.5s auto-dismiss, and swipe-down dismissal.
 */
@Composable
fun KinotekaActionBannerHost(
    banner: ActionBannerModel?,
    onDismiss: () -> Unit,
    onUndoWatched: (previousFilm: FilmEntity) -> Unit = {},
    onAddToRewatch: (updatedFilm: FilmEntity) -> Unit = {},
    onUndoAdded: (addedFilm: FilmEntity) -> Unit = {},
    onOpenListsForAdded: (addedFilm: FilmEntity) -> Unit = {},
    onToggleFavoriteForAdded: (addedFilm: FilmEntity) -> Unit = {},
    onUndoDeleted: (deletedFilms: List<FilmEntity>) -> Unit = {},
    onSetTasteRating: (filmId: String, rating: Int?) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    // Keep last non-null banner content during exit animation so it slides out smoothly
    var renderedBanner by remember { mutableStateOf<ActionBannerModel?>(null) }
    if (banner != null) {
        renderedBanner = banner
    }

    var dragOffsetX by remember(banner?.id) { mutableFloatStateOf(0f) }
    var dragOffsetY by remember(banner?.id) { mutableFloatStateOf(0f) }
    var dismissTimerVersion by remember(banner?.id) { mutableIntStateOf(0) }
    val animatedOffsetX by animateFloatAsState(
        targetValue = dragOffsetX,
        animationSpec = tween(120, easing = FastOutSlowInEasing),
        label = "bannerDragX"
    )
    val animatedOffsetY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = tween(140, easing = FastOutSlowInEasing),
        label = "bannerDragY"
    )
    val dismissThresholdYPx = with(LocalDensity.current) { 36.dp.toPx() }
    val dismissThresholdXPx = with(LocalDensity.current) { 80.dp.toPx() }
    val horizontalAlpha = (1f - (abs(animatedOffsetX) / (dismissThresholdXPx * 2.2f))).coerceIn(0.25f, 1f)

    LaunchedEffect(banner?.id, dismissTimerVersion) {
        if (banner != null) {
            delay(4500L)
            onDismiss()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = banner != null,
            enter = slideInVertically(
                initialOffsetY = { it + 48 },
                animationSpec = tween(240, easing = FastOutSlowInEasing)
            ) + fadeIn(tween(200, easing = FastOutSlowInEasing)),
            exit = slideOutVertically(
                targetOffsetY = { it + 48 },
                animationSpec = tween(200, easing = FastOutSlowInEasing)
            ) + fadeOut(tween(170, easing = FastOutSlowInEasing))
        ) {
            val active = renderedBanner ?: return@AnimatedVisibility
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f)
                ),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationX = animatedOffsetX
                        translationY = animatedOffsetY.coerceAtLeast(0f)
                        alpha = horizontalAlpha
                    }
                    .pointerInput(active.id) {
                        detectDragGestures(
                            onDrag = { _, dragAmount ->
                                dragOffsetX += dragAmount.x
                                dragOffsetY = (dragOffsetY + dragAmount.y).coerceAtLeast(0f)
                            },
                            onDragEnd = {
                                if (abs(dragOffsetX) >= dismissThresholdXPx || dragOffsetY >= dismissThresholdYPx) {
                                    onDismiss()
                                } else {
                                    dragOffsetX = 0f
                                    dragOffsetY = 0f
                                }
                            },
                            onDragCancel = {
                                dragOffsetX = 0f
                                dragOffsetY = 0f
                            }
                        )
                    }
            ) {
                when (active) {
                    is ActionBannerModel.Watched -> {
                        val haptics = LocalHapticFeedback.current
                        var currentTasteRating by remember(active.id) { mutableStateOf(active.updatedFilm.tasteRating) }
                        val initialTasteRating = remember(active.id) { active.updatedFilm.tasteRating }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "«${active.updatedFilm.titleUk}» відмічено як переглянутий",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Закрити",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            val category = active.updatedFilm.mediaCategory
                            val labelTerm = category.labelUkSingular.takeIf { it.isNotBlank() } ?: "елемент"
                            val dynamicLabel = "Оцінити ${labelTerm.lowercase()}:"

                            val capsuleShape = RoundedCornerShape(12.dp)
                            Surface(
                                shape = capsuleShape,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = dynamicLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val isLiked = currentTasteRating == 1
                                        IconButton(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                val next = if (isLiked) null else 1
                                                currentTasteRating = next
                                                onSetTasteRating(active.updatedFilm.id, next)
                                                dismissTimerVersion++
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUpOffAlt,
                                                contentDescription = "Сподобалось",
                                                tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        val isNeutral = currentTasteRating == 0
                                        IconButton(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                val next = if (isNeutral) null else 0
                                                currentTasteRating = next
                                                onSetTasteRating(active.updatedFilm.id, next)
                                                dismissTimerVersion++
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isNeutral) Icons.Filled.SentimentNeutral else Icons.Outlined.SentimentNeutral,
                                                contentDescription = "Нейтрально",
                                                tint = if (isNeutral) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        val isDisliked = currentTasteRating == -1
                                        IconButton(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                val next = if (isDisliked) null else -1
                                                currentTasteRating = next
                                                onSetTasteRating(active.updatedFilm.id, next)
                                                dismissTimerVersion++
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isDisliked) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDownOffAlt,
                                                contentDescription = "Не сподобалось",
                                                tint = if (isDisliked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (currentTasteRating != initialTasteRating) {
                                            onSetTasteRating(active.updatedFilm.id, initialTasteRating)
                                        }
                                        onDismiss()
                                        onUndoWatched(active.previousFilm)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "Скасувати",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = {
                                        onDismiss()
                                        onAddToRewatch(active.updatedFilm)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Replay,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Переглянути ще раз",
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    is ActionBannerModel.Unwatched -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "«${active.updatedFilm.titleUk}» повернуто у Подивитись",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onUndoWatched(active.previousFilm)
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Скасувати",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    is ActionBannerModel.AddedFromImdb -> {
                        val destLabel = active.folderName?.takeIf { it.isNotBlank() } ?: "Подивитись"
                        var isAddedFav by remember(active.id) { mutableStateOf(active.addedFilm.isFavorite) }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "«${active.addedFilm.titleUk}» додано у $destLabel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Закрити",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onUndoAdded(active.addedFilm)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "Скасувати",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Button(
                                    onClick = {
                                        onDismiss()
                                        onOpenListsForAdded(active.addedFilm)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BookmarkAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "У список",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                FavoriteFlameButton(
                                    isFavorite = isAddedFav,
                                    onToggle = {
                                        isAddedFav = !isAddedFav
                                        dismissTimerVersion++
                                        onToggleFavoriteForAdded(active.addedFilm)
                                    }
                                )
                            }
                        }
                    }

                    is ActionBannerModel.Deleted -> {
                        val label = if (active.deletedFilms.size == 1) {
                            "«${active.deletedFilms.first().titleUk}» видалено з бібліотеки"
                        } else {
                            "Видалено фільмів: ${active.deletedFilms.size}"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onUndoDeleted(active.deletedFilms)
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Скасувати",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    is ActionBannerModel.Info -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = active.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Закрити",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Keyboard-safe «Списки та добірки» ModalBottomSheet with `Modifier.imePadding()`
 * so «Новий список...» and `+` stay clearly visible above the soft keyboard.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilmListsBottomSheet(
    film: FilmEntity,
    availableCustomLists: List<String>,
    onDismiss: () -> Unit,
    onSaveLists: (lists: List<String>, inWatchlist: Boolean) -> Unit,
    onCreateList: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draftLists by remember(film.id, film.customLists) { mutableStateOf(film.customLists.toSet()) }
    var draftInWatchlist by remember(film.id, film.inWatchlist) { mutableStateOf(film.inWatchlist) }
    var newListInput by remember(film.id) { mutableStateOf("") }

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
                .imePadding()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Списки та добірки",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = film.titleUk,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Built-in Watchlist checkbox
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { draftInWatchlist = !draftInWatchlist }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = draftInWatchlist,
                        onCheckedChange = { draftInWatchlist = it }
                    )
                    Text(
                        text = "В «Подивитись» (Watchlist)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                val allOptions = (availableCustomLists + draftLists).distinct()
                if (allOptions.isEmpty()) {
                    Text(
                        text = "Створіть свій перший список нижче",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                } else {
                    allOptions.forEach { listName ->
                        val checked = draftLists.contains(listName)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    draftLists = if (checked) draftLists - listName else draftLists + listName
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    draftLists = if (isChecked) draftLists + listName else draftLists - listName
                                }
                            )
                            Text(
                                text = listName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newListInput,
                    onValueChange = { newListInput = it },
                    placeholder = { Text("Новий список...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val trimmed = newListInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onCreateList(trimmed)
                            draftLists = draftLists + trimmed
                            newListInput = ""
                        }
                    },
                    enabled = newListInput.isNotBlank()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Додати список"
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Скасувати")
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        onSaveLists(draftLists.toList(), draftInWatchlist)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Зберегти")
                }
            }
        }
    }
}
