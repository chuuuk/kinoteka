package ua.kinoteka.app.ui.util

import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.SoftwareKeyboardController

class ImeDismissal(
    private val focusManager: FocusManager,
    private val keyboardController: SoftwareKeyboardController?,
    private val view: View
) {
    fun dismiss() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        val imm = view.context.getSystemService(InputMethodManager::class.java)
        if (imm != null && view.isAttachedToWindow) {
            imm.hideSoftInputFromWindow(view.windowToken, 0)
        }
    }
}

@Composable
fun rememberImeDismissal(): ImeDismissal {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val view = LocalView.current
    return remember(focusManager, keyboardController, view) { ImeDismissal(focusManager, keyboardController, view) }
}