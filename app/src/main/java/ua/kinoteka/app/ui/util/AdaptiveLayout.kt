package ua.kinoteka.app.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Responsive Material 3 width breakpoints supporting phones, foldables, tablets, and landscape mode:
 * - COMPACT:  < 600.dp (standard phone portrait)
 * - MEDIUM:   600.dp .. 839.dp (landscape phones, small tablets, unfolded foldables)
 * - EXPANDED: >= 840.dp (tablets & wide landscape screens)
 */
enum class AdaptiveWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED;

    val isAtLeastMedium: Boolean get() = this != COMPACT
    val isExpanded: Boolean get() = this == EXPANDED
}

data class AdaptiveWindowInfo(
    val widthClass: AdaptiveWidthClass,
    val screenWidthDp: Dp,
    val screenHeightDp: Dp,
    val isLandscape: Boolean
) {
    val useNavigationRail: Boolean
        get() = widthClass.isExpanded && isLandscape

    val useTwoPaneDetail: Boolean
        get() = widthClass.isExpanded
}

@Composable
fun rememberAdaptiveWindowInfo(): AdaptiveWindowInfo {
    val config = LocalConfiguration.current
    val widthDp = config.screenWidthDp.dp
    val heightDp = config.screenHeightDp.dp
    val widthClass = when {
        widthDp >= 840.dp -> AdaptiveWidthClass.EXPANDED
        widthDp >= 600.dp -> AdaptiveWidthClass.MEDIUM
        else -> AdaptiveWidthClass.COMPACT
    }
    return AdaptiveWindowInfo(
        widthClass = widthClass,
        screenWidthDp = widthDp,
        screenHeightDp = heightDp,
        isLandscape = widthDp > heightDp
    )
}
