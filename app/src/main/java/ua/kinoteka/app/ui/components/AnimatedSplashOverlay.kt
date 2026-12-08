package ua.kinoteka.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.kinoteka.app.data.model.ColorPalette
import ua.kinoteka.app.data.model.ThemeMode
import kotlin.math.pow

// Pure vector "К" paths matching res/drawable/ic_splash_logo.xml pixel-for-pixel (24x24 viewport)
private const val KINOTEKA_K_LEFT_STEM_PATH =
    "M6,4.5C6,3.67 6.67,3 7.5,3H9.5C10.33,3 11,3.67 11,4.5V9.2C11,9.9 10.2,10.5 9.2,10.7C8.1,10.9 7.4,11.4 7.4,12C7.4,12.6 8.1,13.1 9.2,13.3C10.2,13.5 11,14.1 11,14.8V19.5C11,20.33 10.33,21 9.5,21H7.5C6.67,21 6,20.33 6,19.5V4.5Z"

private const val KINOTEKA_K_RIGHT_ARM_PATH =
    "M18.2,4.4C18.8,5.1 18.8,6.3 18.2,7.2C17.1,8.8 15.3,10.1 13.6,10.9C13.1,11.15 13.1,12.85 13.6,13.1C15.3,13.9 17.1,15.2 18.2,16.8C18.8,17.7 18.8,18.9 18.2,19.6C17.5,20.4 16.2,20.9 15.1,20.8C14.1,20.7 13.4,19.8 13.2,18.5C12.9,16.5 11.8,14.7 9.5,13.4C8.4,12.8 8.4,11.2 9.5,10.6C11.8,9.3 12.9,7.5 13.2,5.5C13.4,4.2 14.1,3.3 15.1,3.2C16.2,3.1 17.5,3.6 18.2,4.4Z"

private val DarkSurfaceSplashBg = Color(0xFF101318)

/**
 * Native Jetpack Compose animated brand splash overlay fully adapted to all 9 Kinoteka theme
 * & palette modes (Блакитна, Синя, Лавандова, Смарагдова, Бургунді, Темна, AMOLED, Як у системи,
 * Власний колір):
 *  - Seamless cold-start handoff at `scale = 1.0f, alpha = 1.0f` (zero shrink jump or white fringe).
 *  - Slides pure vector "К" left while revealing "Кінотека" from behind its right edge (`clipToBounds`).
 *  - Holds briefly, zooms centered on the solid left body of "К" while crossfading (`0f -> 1f`
 *    over the final `220 ms`) a solid `colorScheme.primary` fill layer, then fades out (`220 ms`)
 *    to reveal the home screen underneath.
 *  - Tap anywhere to skip immediately; unmounts completely once finished.
 */
@Composable
fun AnimatedSplashOverlay(
    themeMode: ThemeMode,
    colorPalette: ColorPalette,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val isAmoled = themeMode == ThemeMode.AMOLED

    val colorScheme = MaterialTheme.colorScheme
    val accentPrimary = colorScheme.primary
    val wordmarkColor = colorScheme.onBackground

    // Background matched across all 9 modes:
    // - AMOLED -> pure #000000
    // - Dark (standard palettes) -> #101318 (exact match with values-night/themes.xml)
    // - Light palettes & Custom Color -> resolved palette's soft tinted colorScheme.background
    val bgColor = when {
        isAmoled -> Color.Black
        isDark && colorPalette != ColorPalette.CUSTOM -> DarkSurfaceSplashBg
        else -> colorScheme.background
    }

    // Two-tone accent gradient for pure vector "К" derived directly from active colorScheme.primary
    val stemStartColor = if (isDark) {
        lerp(accentPrimary, Color.Black, 0.10f)
    } else {
        lerp(accentPrimary, Color.Black, 0.18f)
    }
    val armEndColor = if (isDark) {
        lerp(accentPrimary, Color.White, 0.30f)
    } else {
        lerp(accentPrimary, Color.White, 0.36f)
    }

    val leftStemPath = remember { PathParser().parsePathString(KINOTEKA_K_LEFT_STEM_PATH).toPath() }
    val rightArmPath = remember { PathParser().parsePathString(KINOTEKA_K_RIGHT_ARM_PATH).toPath() }

    val emblemSize = 66.dp
    val lockupGap = 14.dp
    val lockupGapPx = with(density) { lockupGap.toPx() }
    val exitSlidePx = with(density) { 44.dp.toPx() }

    var wordmarkWidthPx by remember { mutableIntStateOf(with(density) { 172.dp.roundToPx() }) }

    // Start seamlessly at scale = 1.0f and alpha = 1.0f (zero shrink jump from OS splash handoff)
    val revealProgress = remember { Animatable(0f) }
    val zoomProgress = remember { Animatable(0f) }
    val accentFillAlpha = remember { Animatable(0f) }
    val wordmarkExitAlpha = remember { Animatable(1f) }
    val wordmarkExitSlide = remember { Animatable(0f) }
    val overlayAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // Brief handoff hold at dead-center scale=1.0f, alpha=1.0f
        delay(120L)

        // Phase 1 — Wordmark Reveal: "К" glides left as "Кінотека" slides out from behind its right edge
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
        )

        // Phase 2 — Centered Brand Hold
        delay(380L)

        // Phase 3 — Zoom-Through centered on the solid left body of "К" + solid accent crossfade (final 220 ms)
        val wordmarkOutAlphaJob = launch {
            wordmarkExitAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing)
            )
        }
        val wordmarkOutSlideJob = launch {
            wordmarkExitSlide.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 240, easing = FastOutLinearInEasing)
            )
        }
        val accentWashJob = launch {
            delay(140L)
            accentFillAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
        }
        zoomProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 360, easing = FastOutLinearInEasing)
        )
        wordmarkOutAlphaJob.join()
        wordmarkOutSlideJob.join()
        accentWashJob.join()

        // Phase 4 — Smooth Crossfade Out (220 ms) revealing the main screen underneath
        overlayAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
        )

        onFinished()
    }

    val z = zoomProgress.value
    val zoomScale = if (z <= 0f) 1f else 32f.pow(z)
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
            // Pure vector two-tone "К" emblem — crisp at any zoom scale, zero white fringe on dark/AMOLED
            Canvas(
                modifier = Modifier
                    .zIndex(2f)
                    .size(emblemSize)
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        // Centered directly inside the solid left vertical body of "К"
                        transformOrigin = TransformOrigin(pivotFractionX = 0.30f, pivotFractionY = 0.50f)
                    }
            ) {
                val sx = size.width / 24f
                val sy = size.height / 24f
                scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero) {
                    drawPath(
                        path = leftStemPath,
                        brush = Brush.linearGradient(
                            colors = listOf(stemStartColor, accentPrimary),
                            start = Offset(6f, 21f),
                            end = Offset(11f, 3f)
                        )
                    )
                    drawPath(
                        path = rightArmPath,
                        brush = Brush.linearGradient(
                            colors = listOf(accentPrimary, armEndColor),
                            start = Offset(8.5f, 21f),
                            end = Offset(19f, 3f)
                        )
                    )
                }
            }

            Spacer(Modifier.width(lockupGap))

            // Wordmark clipped to the right edge of "К" so letters emerge cleanly from behind it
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

        // Solid active accent fill layer crossfading smoothly over the final 220 ms of zoom
        if (accentFillAlpha.value > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(accentPrimary.copy(alpha = accentFillAlpha.value))
            )
        }
    }
}
