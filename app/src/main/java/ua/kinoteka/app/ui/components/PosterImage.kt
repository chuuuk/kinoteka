package ua.kinoteka.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import ua.kinoteka.app.ui.theme.ImdbGold

@Composable
fun PosterImage(
    posterUrl: String?,
    title: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    desaturated: Boolean = false
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val context = LocalContext.current
    val colorFilter = remember(desaturated) {
        if (desaturated) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
        } else null
    }
    val imageRequest = remember(context, posterUrl) {
        if (posterUrl.isNullOrBlank()) null
        else {
            ImageRequest.Builder(context)
                .data(posterUrl)
                .crossfade(250)
                .build()
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(2f / 3f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        contentAlignment = Alignment.Center
    ) {
        if (imageRequest == null) {
            MinimalistPosterFallback(title = title)
        } else {
            SubcomposeAsyncImage(
                model = imageRequest,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize(),
                loading = { MinimalistPosterFallback(title = title) },
                error = { MinimalistPosterFallback(title = title) }
            )
        }
    }
}

@Composable
private fun MinimalistPosterFallback(title: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title.ifBlank { "Кінотека" },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GenreTagChip(
    genre: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(6.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Text(
            text = genre,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun ImdbRatingInline(
    ratingText: String,
    labelSuffix: String = "IMDb",
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "★",
            style = MaterialTheme.typography.labelLarge,
            color = ImdbGold,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = if (labelSuffix.isNotEmpty()) "$ratingText $labelSuffix" else ratingText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Inverted Eye Icon Logic (v0.0.5):
 * - Not Watched (Подивитись): open eye (Icons.Rounded.Visibility)
 * - Watched (Переглянуті): crossed-out eye (Icons.Rounded.VisibilityOff)
 */
@Composable
fun EyeToggleButton(
    isWatched: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    overlayStyle: Boolean = false,
    buttonSize: Dp = 36.dp
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "eyePressScale"
    )
    val colorSpec = remember { tween<Color>(durationMillis = 200, easing = FastOutSlowInEasing) }

    val containerColor by animateColorAsState(
        targetValue = when {
            overlayStyle && isWatched -> MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
            overlayStyle -> Color.Black.copy(alpha = 0.56f)
            isWatched -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = colorSpec,
        label = "eyeBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            overlayStyle && isWatched -> MaterialTheme.colorScheme.onPrimary
            overlayStyle -> Color.White
            isWatched -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = colorSpec,
        label = "eyeTint"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isWatched) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = colorSpec,
        label = "eyeBorder"
    )

    Box(
        modifier = modifier
            .size(buttonSize)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(containerColor)
            .then(
                if (!overlayStyle) {
                    Modifier.border(1.dp, borderColor, CircleShape)
                } else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggle()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isWatched) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
            contentDescription = if (isWatched) "Переглянуто" else "Подивитись",
            tint = contentColor,
            modifier = Modifier.size(if (buttonSize >= 38.dp) 20.dp else 18.dp)
        )
    }
}

val FavoriteFlameAccent = Color(0xFFF97316)

/**
 * «Бажане» (Favorite / Flame) circular toggle button matching [EyeToggleButton]'s flat Material 3 style.
 */
@Composable
fun FavoriteFlameButton(
    isFavorite: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    overlayStyle: Boolean = false,
    buttonSize: Dp = 36.dp
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "flamePressScale"
    )
    val colorSpec = remember { tween<Color>(durationMillis = 200, easing = FastOutSlowInEasing) }

    val containerColor by animateColorAsState(
        targetValue = when {
            overlayStyle && isFavorite -> Color(0xD81C1917)
            overlayStyle -> Color.Black.copy(alpha = 0.56f)
            isFavorite -> FavoriteFlameAccent.copy(alpha = 0.16f)
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = colorSpec,
        label = "flameBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            isFavorite -> FavoriteFlameAccent
            overlayStyle -> Color.White.copy(alpha = 0.72f)
            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        },
        animationSpec = colorSpec,
        label = "flameTint"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            overlayStyle && isFavorite -> FavoriteFlameAccent.copy(alpha = 0.65f)
            isFavorite -> FavoriteFlameAccent.copy(alpha = 0.42f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = colorSpec,
        label = "flameBorder"
    )

    Box(
        modifier = modifier
            .size(buttonSize)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(containerColor)
            .then(
                if (!overlayStyle || isFavorite) {
                    Modifier.border(1.dp, borderColor, CircleShape)
                } else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggle()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.LocalFireDepartment,
            contentDescription = if (isFavorite) "У бажаному" else "Додати до бажаного",
            tint = contentColor,
            modifier = Modifier.size(if (buttonSize >= 38.dp) 20.dp else 18.dp)
        )
    }
}
