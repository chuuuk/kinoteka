package ua.kinoteka.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.kinoteka.app.R
import kotlin.math.pow
import kotlin.math.roundToInt

private val SplashLightBg = Color(0xFFF7F7F3)
private val SplashDarkBg = Color(0xFF101318)
private val SplashLightWordmark = Color(0xFF14181F)
private val SplashDarkWordmark = Color(0xFFF1F4F9)
private val SplashBrandBlue = Color(0xFF1E6BE6)
private val SplashDeepBlue = Color(0xFF1452C2)
private val SplashLightBlue = Color(0xFF5CA9FF)

/**
 * Native Jetpack Compose animated brand splash overlay (~1.85s total):
 *  1. Phase 1 (0–350 ms): Centered "К" emblem scales 0.72f -> 1.0f & fades in.
 *  2. Phase 2 (350–850 ms): "К" glides left as "Кінотека" slides out from behind its right edge
 *     (clipToBounds), settling into a horizontally centered [К  Кінотека] lockup.
 *  3. Phase 3 (850–1250 ms): Brief centered brand hold.
 *  4. Phase 4 (1250–1850 ms): Exponential zoom-through (1f -> 32f) centered on the solid blue
 *     interior of "К" while "Кінотека" slides right & fades out, filling the viewport with
 *     signature brand blue (#1E6BE6), then crossfading out (250 ms) to reveal the main screen.
 *
 * Tap anywhere to skip immediately; caller unmounts overlay once [onFinished] fires.
 */
@Composable
fun AnimatedSplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val bgColor = if (isDark) SplashDarkBg else SplashLightBg
    val wordmarkColor = if (isDark) SplashDarkWordmark else SplashLightWordmark

    val maskBitmap = remember(context) {
        BitmapFactory.decodeResource(context.resources, R.drawable.ic_kinoteka_k_silhouette)
            ?.asImageBitmap()
    }

    val emblemSize = 68.dp
    val lockupGap = 14.dp
    val lockupGapPx = with(density) { lockupGap.toPx() }
    val exitSlidePx = with(density) { 48.dp.toPx() }

    // Measured width of "Кінотека" wordmark so emblem starts dead-center in Phase 1
    // and lockup [К  Кінотека] settles dead-center at the end of Phase 2
    var wordmarkWidthPx by remember { mutableIntStateOf(with(density) { 172.dp.roundToPx() }) }

    // Choreographed animatables
    val emblemScale = remember { Animatable(0.72f) }
    val emblemAlpha = remember { Animatable(0f) }
    val revealProgress = remember { Animatable(0f) } // 0f -> 1f in Phase 2
    val zoomProgress = remember { Animatable(0f) } // 0f -> 1f in Phase 4 zoom
    val wordmarkExitAlpha = remember { Animatable(1f) }
    val wordmarkExitSlide = remember { Animatable(0f) }
    val overlayAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // Phase 1 — Emblem Pop-In (0–350 ms)
        val popAlphaJob = launch {
            emblemAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
            )
        }
        emblemScale.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 350,
                easing = CubicBezierEasing(0.22f, 1.14f, 0.36f, 1f)
            )
        )
        popAlphaJob.join()

        // Phase 2 — Wordmark Reveal (350–850 ms)
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing)
        )

        // Phase 3 — Brand Hold (850–1250 ms)
        delay(400L)

        // Phase 4a — Zoom-Through (1250–1600 ms, 350 ms)
        val wordmarkOutAlphaJob = launch {
            wordmarkExitAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 200, easing = FastOutLinearInEasing)
            )
        }
        val wordmarkOutSlideJob = launch {
            wordmarkExitSlide.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 260, easing = FastOutLinearInEasing)
            )
        }
        zoomProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 350, easing = FastOutLinearInEasing)
        )
        wordmarkOutAlphaJob.join()
        wordmarkOutSlideJob.join()

        // Phase 4b — Crossfade Reveal (1600–1850 ms, 250 ms)
        overlayAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)
        )

        onFinished()
    }

    val z = zoomProgress.value
    // Exponential zoom curve from 1f to 32f during Phase 4
    val zoomScale = if (z <= 0f) 1f else 32f.pow(z)
    val totalEmblemScale = emblemScale.value * zoomScale
    // Smooth brand-blue viewport fill as the zoomed emblem interior overtakes the screen
    val blueViewportFillAlpha = ((z - 0.52f) / 0.42f).coerceIn(0f, 1f)

    // Shift lockup right by half the (wordmark + gap) at reveal=0 so "К" is perfectly centered in Phase 1,
    // then glide left to 0f as reveal -> 1f so [К  Кінотека] settles perfectly centered.
    val lockupShiftX = ((wordmarkWidthPx + lockupGapPx) * 0.5f) * (1f - revealProgress.value)

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.graphicsLayer {
                translationX = lockupShiftX
            }
        ) {
            // Signature two-tone blue "К" emblem (zooms exponentially centered on its solid blue stem)
            Canvas(
                modifier = Modifier
                    .zIndex(2f)
                    .size(emblemSize)
                    .graphicsLayer {
                        alpha = emblemAlpha.value
                        scaleX = totalEmblemScale
                        scaleY = totalEmblemScale
                        transformOrigin = TransformOrigin(pivotFractionX = 0.30f, pivotFractionY = 0.50f)
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
            ) {
                val bmp = maskBitmap ?: return@Canvas
                val dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                drawImage(
                    image = bmp,
                    dstOffset = IntOffset.Zero,
                    dstSize = dstSize
                )
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(SplashDeepBlue, SplashBrandBlue, SplashLightBlue),
                        start = Offset(0f, size.height),
                        end = Offset(size.width, 0f)
                    ),
                    blendMode = BlendMode.SrcIn
                )
            }

            Spacer(Modifier.width(lockupGap))

            // Wordmark anchored right next to "К" with clipToBounds so letters emerge cleanly from behind "К"
            Box(
                modifier = Modifier
                    .zIndex(1f)
                    .clipToBounds()
                    .onSizeChanged { measured ->
                        if (measured.width > 0) {
                            wordmarkWidthPx = measured.width
                        }
                    }
            ) {
                val revealAlpha = (revealProgress.value / 0.32f).coerceIn(0f, 1f)
                val slideInX = -(wordmarkWidthPx + lockupGapPx) * (1f - revealProgress.value)
                val slideOutX = exitSlidePx * wordmarkExitSlide.value
                Text(
                    text = "Кінотека",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.8).sp,
                    color = wordmarkColor,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.graphicsLayer {
                        translationX = slideInX + slideOutX
                        alpha = revealAlpha * wordmarkExitAlpha.value
                    }
                )
            }
        }

        // Seamless solid brand-blue wash completing the zoom-through before crossfading into the app
        if (blueViewportFillAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SplashBrandBlue.copy(alpha = blueViewportFillAlpha))
            )
        }
    }
}
