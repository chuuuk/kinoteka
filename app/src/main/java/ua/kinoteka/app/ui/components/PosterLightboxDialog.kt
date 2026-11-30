package ua.kinoteka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Upgrades TMDB compressed thumbnail URLs (e.g. `/t/p/w500/...`) to full `original` resolution.
 */
fun resolveOriginalPosterUrl(posterUrl: String?): String? {
    val raw = posterUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return raw.replace(Regex("/t/p/w\\d+/"), "/t/p/original/")
}

/**
 * Fullscreen lightbox Dialog displaying the movie/series poster in original high resolution,
 * with smooth fade+scale entry/exit, crossfade from cached preview, pinch-to-zoom (1f..4f),
 * smooth panning when zoomed, double-tap zoom (1f <-> 2.2f), and backdrop/back/close dismissal.
 */
@Composable
fun FullscreenPosterViewer(
    previewPosterUrl: String?,
    title: String,
    onDismiss: () -> Unit
) {
    if (previewPosterUrl.isNullOrBlank()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val originalUrl = remember(previewPosterUrl) { resolveOriginalPosterUrl(previewPosterUrl) ?: previewPosterUrl }

    var visible by remember { mutableStateOf(false) }
    var isDismissing by remember { mutableStateOf(false) }

    fun triggerDismiss() {
        if (isDismissing) return
        isDismissing = true
        visible = false
        scope.launch {
            delay(200L)
            onDismiss()
        }
    }

    LaunchedEffect(Unit) {
        visible = true
    }

    val backdropAlpha by animateFloatAsState(
        targetValue = if (visible) 0.90f else 0f,
        animationSpec = tween(durationMillis = 230, easing = FastOutSlowInEasing),
        label = "posterBackdropAlpha"
    )

    // Zoom & pan state
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var targetScale by remember { mutableFloatStateOf(1f) }
    var targetOffset by remember { mutableStateOf(Offset.Zero) }
    var isPinchOrPanning by remember { mutableStateOf(false) }

    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = if (isPinchOrPanning) 0 else 250, easing = FastOutSlowInEasing),
        label = "posterZoomScale"
    )
    val animatedOffsetX by animateFloatAsState(
        targetValue = targetOffset.x,
        animationSpec = tween(durationMillis = if (isPinchOrPanning) 0 else 250, easing = FastOutSlowInEasing),
        label = "posterPanX"
    )
    val animatedOffsetY by animateFloatAsState(
        targetValue = targetOffset.y,
        animationSpec = tween(durationMillis = if (isPinchOrPanning) 0 else 250, easing = FastOutSlowInEasing),
        label = "posterPanY"
    )

    fun clampOffset(raw: Offset, scale: Float): Offset {
        if (scale <= 1f || containerSize.width == 0 || containerSize.height == 0) return Offset.Zero
        val maxX = (containerSize.width * (scale - 1f)) / 2f
        val maxY = (containerSize.height * (scale - 1f)) / 2f
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY)
        )
    }

    Dialog(
        onDismissRequest = { triggerDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = backdropAlpha))
                .onSizeChanged { containerSize = it }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            if (targetScale <= 1.05f) {
                                triggerDismiss()
                            }
                        },
                        onDoubleTap = { tapOffset ->
                            isPinchOrPanning = false
                            if (targetScale > 1.15f) {
                                targetScale = 1f
                                targetOffset = Offset.Zero
                            } else {
                                val nextScale = 2.2f
                                val centerX = containerSize.width / 2f
                                val centerY = containerSize.height / 2f
                                val desiredOffset = Offset(
                                    x = (centerX - tapOffset.x) * (nextScale - 1f) * 0.65f,
                                    y = (centerY - tapOffset.y) * (nextScale - 1f) * 0.65f
                                )
                                targetScale = nextScale
                                targetOffset = clampOffset(desiredOffset, nextScale)
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var zoomGestureStarted = false
                        do {
                            val event = awaitPointerEvent()
                            val canceled = event.changes.any { it.isConsumed }
                            if (!canceled) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val pointerCount = event.changes.count { it.pressed }

                                if (pointerCount >= 2 || targetScale > 1.02f) {
                                    if (!zoomGestureStarted &&
                                        (pointerCount >= 2 || abs(panChange.x) > 2f || abs(panChange.y) > 2f)
                                    ) {
                                        val centroidSize = event.calculateCentroidSize(useCurrent = false)
                                        if (pointerCount >= 2 || centroidSize >= 0f) {
                                            zoomGestureStarted = true
                                            isPinchOrPanning = true
                                        }
                                    }
                                    if (zoomGestureStarted) {
                                        val nextScale = (targetScale * zoomChange).coerceIn(1f, 4f)
                                        val nextOffset = if (nextScale > 1.01f) {
                                            clampOffset(targetOffset + panChange, nextScale)
                                        } else {
                                            Offset.Zero
                                        }
                                        targetScale = nextScale
                                        targetOffset = nextOffset
                                        event.changes.forEach { change ->
                                            if (change.positionChanged()) change.consume()
                                        }
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        if (zoomGestureStarted) {
                            isPinchOrPanning = false
                            if (targetScale < 1.05f) {
                                targetScale = 1f
                                targetOffset = Offset.Zero
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.9f, animationSpec = tween(240, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(190, easing = FastOutSlowInEasing)) +
                    scaleOut(targetScale = 0.9f, animationSpec = tween(190, easing = FastOutSlowInEasing))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 48.dp)
                        .graphicsLayer {
                            scaleX = animatedScale
                            scaleY = animatedScale
                            translationX = animatedOffsetX
                            translationY = animatedOffsetY
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // Instant cached preview layer underneath -> zero blank flicker while original loads
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(previewPosterUrl)
                            .build(),
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    // High-resolution original TMDB poster seamlessly crossfades on top
                    if (originalUrl != previewPosterUrl) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(originalUrl)
                                .crossfade(280)
                                .build(),
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Subtle top-end close ('✕') button
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(220, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(160, easing = FastOutSlowInEasing)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    contentColor = Color.White,
                    modifier = Modifier.size(40.dp)
                ) {
                    IconButton(onClick = { triggerDismiss() }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Закрити постер",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}
