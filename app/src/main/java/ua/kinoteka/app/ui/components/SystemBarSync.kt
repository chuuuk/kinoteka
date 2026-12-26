package ua.kinoteka.app.ui.components

import android.app.Activity
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/**
 * Synchronizes system status bar and navigation bar icon contrast inside Compose Dialogs and
 * Material 3 ModalBottomSheets (which host their own DialogWindow) so Light Theme always renders
 * dark status bar icons even when the device OS is in Dark Mode.
 */
@Composable
fun SyncDialogWindowSystemBars() {
    val view = LocalView.current
    if (view.isInEditMode) return
    val isLightSurface = MaterialTheme.colorScheme.background.luminance() >= 0.5f
    val activityWindow = (LocalContext.current as? Activity)?.window
    SideEffect {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        val targetWindow = dialogWindow ?: activityWindow ?: return@SideEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            targetWindow.isNavigationBarContrastEnforced = false
        }
        targetWindow.navigationBarColor = android.graphics.Color.TRANSPARENT
        val controller = WindowCompat.getInsetsController(targetWindow, view)
        controller.isAppearanceLightStatusBars = isLightSurface
        controller.isAppearanceLightNavigationBars = isLightSurface
    }
}
