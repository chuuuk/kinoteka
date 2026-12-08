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

// Exact original Kinoteka "К" silhouette paths (0..100 normalized viewport, matching ic_splash_logo.xml pixel-for-pixel)
private const val KINOTEKA_K_LEFT_BODY_PATH =
    "M13.92,0.00 C15.58,-0.18 17.45,0.00 19.22,0.00 C20.98,0.00 22.79,-0.07 24.51,0.00 C26.23,0.07 27.93,0.17 29.53,0.44 C31.12,0.71 32.68,1.02 34.08,1.61 C35.47,2.20 36.81,3.00 37.90,3.99 C39.00,4.98 40.03,6.18 40.64,7.57 C41.26,8.95 41.36,10.67 41.59,12.29 C41.83,13.91 42.04,15.64 42.04,17.31 C42.04,18.98 41.81,20.70 41.59,22.32 C41.37,23.95 41.21,25.62 40.71,27.06 C40.21,28.51 39.42,29.76 38.58,31.00 C37.74,32.25 36.80,33.56 35.66,34.51 C34.52,35.46 33.14,36.12 31.75,36.71 C30.35,37.30 28.82,37.68 27.28,38.05 C25.75,38.42 24.08,38.57 22.54,38.94 C21.01,39.31 19.55,39.79 18.08,40.27 C16.61,40.74 15.11,41.17 13.72,41.78 C12.33,42.39 10.91,42.99 9.75,43.92 C8.60,44.85 7.46,46.00 6.79,47.35 C6.12,48.70 5.64,50.54 5.75,52.02 C5.86,53.50 6.60,55.02 7.44,56.23 C8.29,57.44 9.60,58.42 10.81,59.29 C12.02,60.17 13.33,60.90 14.72,61.49 C16.12,62.08 17.70,62.39 19.18,62.83 C20.67,63.28 22.11,63.79 23.65,64.16 C25.18,64.53 26.87,64.64 28.39,65.04 C29.90,65.45 31.43,65.85 32.74,66.56 C34.06,67.28 35.19,68.30 36.29,69.31 C37.39,70.33 38.55,71.42 39.36,72.68 C40.17,73.93 40.70,75.37 41.15,76.86 C41.60,78.35 41.89,79.93 42.04,81.60 C42.18,83.27 42.26,85.27 42.04,86.89 C41.81,88.52 41.30,89.96 40.71,91.36 C40.12,92.75 39.46,94.16 38.51,95.27 C37.55,96.38 36.27,97.31 34.96,98.02 C33.64,98.73 32.18,99.23 30.62,99.56 C29.06,99.89 27.32,99.93 25.60,100.00 C23.88,100.07 22.07,100.00 20.31,100.00 C18.54,100.00 16.69,100.15 15.02,100.00 C13.34,99.85 11.75,99.59 10.28,99.12 C8.81,98.64 7.39,98.04 6.20,97.15 C5.00,96.27 3.91,95.05 3.10,93.80 C2.29,92.54 1.77,91.10 1.33,89.61 C0.88,88.12 0.59,86.54 0.44,84.87 C0.29,83.20 0.44,81.34 0.44,79.57 C0.44,77.81 0.44,76.05 0.44,74.28 C0.44,72.52 0.44,70.75 0.44,68.99 C0.44,67.22 0.44,65.46 0.44,63.70 C0.44,61.93 0.44,60.17 0.44,58.40 C0.44,56.64 0.44,54.87 0.44,53.11 C0.44,51.34 0.44,49.58 0.44,47.82 C0.44,46.05 0.44,44.29 0.44,42.52 C0.44,40.76 0.44,38.99 0.44,37.23 C0.44,35.47 0.44,33.70 0.44,31.94 C0.44,30.17 0.44,28.41 0.44,26.64 C0.44,24.88 0.44,23.11 0.44,21.35 C0.44,19.59 0.37,17.78 0.44,16.06 C0.52,14.34 0.57,12.61 0.88,11.04 C1.20,9.47 1.62,7.95 2.36,6.65 C3.10,5.34 4.17,4.15 5.32,3.22 C6.48,2.29 7.86,1.61 9.29,1.08 C10.73,0.54 12.27,0.18 13.92,0.00 Z"

private const val KINOTEKA_K_RIGHT_ARM_PATH =
    "M71.45,0.00 C73.09,-0.22 75.01,0.00 76.79,0.00 C78.57,0.00 80.40,-0.07 82.13,0.00 C83.86,0.07 85.55,0.21 87.20,0.44 C88.84,0.67 90.58,0.76 91.97,1.38 C93.37,2.00 94.53,3.08 95.57,4.16 C96.62,5.24 97.57,6.48 98.23,7.84 C98.89,9.21 99.34,10.71 99.56,12.36 C99.78,14.00 99.71,16.01 99.56,17.70 C99.40,19.38 99.08,20.98 98.64,22.48 C98.20,23.98 97.56,25.36 96.90,26.72 C96.24,28.09 95.56,29.45 94.69,30.68 C93.82,31.91 92.70,33.00 91.66,34.11 C90.63,35.22 89.62,36.33 88.50,37.33 C87.38,38.33 86.19,39.27 84.95,40.13 C83.70,40.99 82.38,41.78 81.05,42.51 C79.73,43.24 78.40,43.91 76.99,44.51 C75.58,45.11 74.09,45.63 72.60,46.10 C71.11,46.57 69.57,46.92 68.06,47.35 C66.55,47.77 64.77,47.94 63.55,48.67 C62.33,49.41 60.59,50.84 60.77,51.76 C60.94,52.68 63.19,53.60 64.60,54.19 C66.01,54.78 67.71,54.90 69.24,55.31 C70.76,55.72 72.29,56.13 73.75,56.65 C75.21,57.16 76.62,57.75 77.99,58.41 C79.35,59.06 80.63,59.86 81.95,60.59 C83.27,61.32 84.68,61.93 85.91,62.79 C87.15,63.66 88.28,64.75 89.39,65.78 C90.50,66.81 91.57,67.86 92.56,68.99 C93.56,70.13 94.52,71.31 95.35,72.57 C96.19,73.83 96.94,75.15 97.55,76.55 C98.15,77.95 98.62,79.41 98.96,80.98 C99.30,82.55 99.60,84.34 99.56,85.97 C99.52,87.60 99.23,89.31 98.72,90.77 C98.22,92.23 97.43,93.57 96.53,94.74 C95.62,95.91 94.52,96.98 93.28,97.79 C92.03,98.59 90.59,99.19 89.04,99.56 C87.49,99.93 85.71,99.93 83.97,100.00 C82.24,100.07 80.41,100.00 78.63,100.00 C76.85,100.00 74.98,100.15 73.29,100.00 C71.60,99.85 70.00,99.56 68.50,99.12 C67.00,98.67 65.50,98.16 64.27,97.32 C63.03,96.49 61.91,95.36 61.08,94.12 C60.24,92.89 59.70,91.40 59.25,89.90 C58.81,88.39 58.70,86.70 58.41,85.10 C58.12,83.50 57.89,81.86 57.52,80.31 C57.15,78.76 56.78,77.21 56.18,75.80 C55.59,74.39 54.80,73.11 53.98,71.84 C53.15,70.57 52.28,69.29 51.25,68.18 C50.22,67.07 49.01,66.09 47.78,65.19 C46.55,64.29 45.22,63.53 43.89,62.80 C42.57,62.07 41.23,61.39 39.82,60.81 C38.41,60.22 36.90,59.76 35.42,59.29 C33.93,58.82 32.45,58.37 30.90,58.00 C29.35,57.63 27.66,57.45 26.11,57.08 C24.57,56.70 23.00,56.37 21.60,55.75 C20.20,55.14 18.23,54.51 17.71,53.40 C17.18,52.29 17.67,50.19 18.45,49.10 C19.24,48.02 21.00,47.49 22.41,46.90 C23.83,46.31 25.38,45.94 26.93,45.58 C28.48,45.21 30.16,45.06 31.72,44.69 C33.27,44.32 34.77,43.88 36.23,43.36 C37.69,42.85 39.06,42.20 40.46,41.59 C41.87,40.99 43.35,40.46 44.67,39.73 C45.99,38.99 47.20,38.13 48.39,37.17 C49.57,36.21 50.74,35.11 51.75,33.96 C52.76,32.81 53.61,31.56 54.43,30.28 C55.24,29.01 56.08,27.76 56.64,26.32 C57.19,24.89 57.46,23.28 57.75,21.68 C58.05,20.09 58.30,18.46 58.41,16.74 C58.52,15.03 58.11,13.00 58.41,11.40 C58.70,9.81 59.42,8.47 60.18,7.17 C60.94,5.86 61.85,4.52 62.97,3.55 C64.10,2.58 65.52,1.92 66.93,1.33 C68.35,0.74 69.80,0.22 71.45,0.00 Z"

private val DarkSurfaceSplashBg = Color(0xFF101318)

/**
 * Native Jetpack Compose animated brand splash overlay using the exact original Kinoteka "К"
 * silhouette geometry and two-tone gradient styling, fully adapted to all 9 theme & palette modes
 * (Блакитна, Синя, Лавандова, Смарагдова, Бургунді, Темна, AMOLED, Як у системи, Власний колір).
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

    val bgColor = when {
        isAmoled -> Color.Black
        isDark && colorPalette != ColorPalette.CUSTOM -> DarkSurfaceSplashBg
        else -> colorScheme.background
    }

    // Original two-tone contrast styling (deeper saturated left body + luminous right arm) derived from active theme primary
    val leftBodyStart = if (isDark) {
        lerp(accentPrimary, Color.Black, 0.24f)
    } else {
        lerp(accentPrimary, Color.Black, 0.20f)
    }
    val leftBodyEnd = if (isDark) {
        lerp(accentPrimary, Color.Black, 0.08f)
    } else {
        accentPrimary
    }
    val rightArmStart = accentPrimary
    val rightArmEnd = if (isDark) {
        lerp(accentPrimary, Color.White, 0.34f)
    } else {
        lerp(accentPrimary, Color.White, 0.44f)
    }

    val leftBodyPath = remember { PathParser().parsePathString(KINOTEKA_K_LEFT_BODY_PATH).toPath() }
    val rightArmPath = remember { PathParser().parsePathString(KINOTEKA_K_RIGHT_ARM_PATH).toPath() }

    val emblemSize = 66.dp
    val lockupGap = 14.dp
    val lockupGapPx = with(density) { lockupGap.toPx() }
    val exitSlidePx = with(density) { 44.dp.toPx() }

    var wordmarkWidthPx by remember { mutableIntStateOf(with(density) { 172.dp.roundToPx() }) }

    // Start seamlessly at scale = 1.0f and alpha = 1.0f (zero shrink jump on handoff from OS splash)
    val revealProgress = remember { Animatable(0f) }
    val zoomProgress = remember { Animatable(0f) }
    val accentFillAlpha = remember { Animatable(0f) }
    val wordmarkExitAlpha = remember { Animatable(1f) }
    val wordmarkExitSlide = remember { Animatable(0f) }
    val overlayAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // Brief handoff hold at dead-center scale = 1.0f, alpha = 1.0f
        delay(120L)

        // Phase 1 — Wordmark Reveal: "К" glides left as "Кінотека" slides out from behind its right edge
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
        )

        // Phase 2 — Centered Brand Hold
        delay(380L)

        // Phase 3 — Zoom-Through centered inside the solid left lobe of "К" + solid accent crossfade (final 220 ms)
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

        // Phase 4 — Smooth Crossfade Out (220 ms) revealing the home screen underneath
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
            // Exact original two-tone "К" vector emblem — zero white fringe on dark/AMOLED, razor-sharp at 32x zoom
            Canvas(
                modifier = Modifier
                    .zIndex(2f)
                    .size(emblemSize)
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        // Centered squarely inside the solid upper-left lobe of "К" (x=21%, y=20%) so zoom has zero cutout gap
                        transformOrigin = TransformOrigin(pivotFractionX = 0.21f, pivotFractionY = 0.20f)
                    }
            ) {
                val sx = size.width / 100f
                val sy = size.height / 100f
                scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero) {
                    drawPath(
                        path = leftBodyPath,
                        brush = Brush.linearGradient(
                            colors = listOf(leftBodyStart, leftBodyEnd),
                            start = Offset(0f, 100f),
                            end = Offset(42f, 0f)
                        )
                    )
                    drawPath(
                        path = rightArmPath,
                        brush = Brush.linearGradient(
                            colors = listOf(rightArmStart, rightArmEnd),
                            start = Offset(18f, 98f),
                            end = Offset(98f, 2f)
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
