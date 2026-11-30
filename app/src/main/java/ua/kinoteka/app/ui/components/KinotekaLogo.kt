package ua.kinoteka.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import ua.kinoteka.app.R
import kotlin.math.roundToInt

/**
 * Renders the exact Kinoteka "K" silhouette mask filled with a smooth diagonal linear gradient
 * derived dynamically from the active Material 3 theme's primary color.
 */
@Composable
fun KinotekaDynamicLogo(
    modifier: Modifier = Modifier,
    size: Dp = 26.dp
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val deepPrimary = lerp(primary, Color.Black, 0.14f)
    val lightPrimary = lerp(primary, Color.White, 0.42f)

    val maskBitmap = remember(context) {
        BitmapFactory.decodeResource(context.resources, R.drawable.ic_kinoteka_k_silhouette)
            ?.asImageBitmap()
    }

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    ) {
        val bmp = maskBitmap ?: return@Canvas
        val dstSize = IntSize(this.size.width.roundToInt(), this.size.height.roundToInt())
        drawImage(
            image = bmp,
            dstOffset = IntOffset.Zero,
            dstSize = dstSize
        )
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(deepPrimary, primary, lightPrimary),
                start = Offset(0f, this.size.height),
                end = Offset(this.size.width, 0f)
            ),
            blendMode = BlendMode.SrcIn
        )
    }
}
