package com.kinoteka.tv

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Hands-free CloudStream search automation for Android TV.
 *
 * All lifecycle methods (`onCreate`, `onServiceConnected`, `onAccessibilityEvent`,
 * `onInterrupt`, `onUnbind`, `onDestroy`) are guarded with `try/catch (t: Throwable)`
 * so an unexpected exception can never crash the service process or cause Android TV
 * to flip the Accessibility toggle back OFF.
 */
class CloudStreamAutoSearchService : AccessibilityService() {

    companion object {
        private const val TAG = "KinotekaTvAcc"
        private const val CLOUDSTREAM_PACKAGE = CloudStreamLauncher.CLOUDSTREAM_PACKAGE
        private const val PENDING_TTL_MS = 20_000L

        @Volatile
        private var pendingSearchQuery: String? = null

        @Volatile
        private var pendingSetAtMs: Long = 0L

        @Volatile
        private var hasClickedSearchTab: Boolean = false

        @Volatile
        private var lastSearchClickMs: Long = 0L

        @Volatile
        private var hasInjectedText: Boolean = false

        @Volatile
        private var isServiceConnected: Boolean = false

        @Volatile
        private var activeInstance: CloudStreamAutoSearchService? = null

        fun setPendingSearch(query: String) {
            val clean = query.trim()
            if (clean.isBlank()) return
            pendingSearchQuery = clean
            pendingSetAtMs = System.currentTimeMillis()
            hasClickedSearchTab = false
            lastSearchClickMs = 0L
            hasInjectedText = false
            TvRemoteLogger.info("Автопошук: поставлено в чергу «$clean» (TTL 20 с, connected=$isServiceConnected)")
            runCatching { activeInstance?.scheduleAutomationPasses() }
        }

        fun clearPendingSearch() {
            pendingSearchQuery = null
            hasClickedSearchTab = false
            hasInjectedText = false
        }

        fun isEnabled(context: Context): Boolean {
            if (isServiceConnected) return true
            val enabledFlag = runCatching {
                Settings.Secure.getInt(
                    context.contentResolver,
                    Settings.Secure.ACCESSIBILITY_ENABLED,
                    0
                )
            }.getOrDefault(0)
            if (enabledFlag != 1) return false

            val enabledServices = runCatching {
                Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                )
            }.getOrNull().orEmpty()
            if (enabledServices.isBlank()) return false

            val expected = ComponentName(context, CloudStreamAutoSearchService::class.java)
            val fullFlat = expected.flattenToString()
            val shortFlat = expected.flattenToShortString()
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val item = splitter.next().trim()
                if (item.equals(fullFlat, ignoreCase = true) ||
                    item.equals(shortFlat, ignoreCase = true)
                ) {
                    return true
                }
            }
            return false
        }

        private fun formatStackSnippet(t: Throwable): String {
            val frames = t.stackTrace.take(3).joinToString(" <- ") { "${it.className.substringAfterLast('.')}:${it.lineNumber}" }
            return "${t::class.java.simpleName}: ${t.message ?: "без опису"} [$frames]"
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val retryRunnable = Runnable {
        try {
            processCurrentScreen("retry")
        } catch (t: Throwable) {
            Log.e(TAG, "Error in retryRunnable", t)
            runCatching { TvRemoteLogger.error("Автопошук retry помилка: ${formatStackSnippet(t)}") }
        }
    }

    override fun onCreate() {
        try {
            super.onCreate()
            Log.i(TAG, "CloudStreamAutoSearchService.onCreate")
            runCatching {
                TvRemoteLogger.info("CloudStreamAutoSearchService.onCreate (sdk=${Build.VERSION.SDK_INT})")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "CloudStreamAutoSearchService.onCreate failed", t)
            runCatching { TvRemoteLogger.error("CloudStreamAutoSearchService.onCreate помилка: ${formatStackSnippet(t)}") }
        }
    }

    override fun onServiceConnected() {
        try {
            super.onServiceConnected()
            isServiceConnected = true
            activeInstance = this
            Log.i(TAG, "CloudStreamAutoSearchService.onServiceConnected")
            runCatching {
                TvRemoteLogger.info("CloudStreamAutoSearchService.onServiceConnected (активно)")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "CloudStreamAutoSearchService.onServiceConnected failed", t)
            runCatching { TvRemoteLogger.error("CloudStreamAutoSearchService.onServiceConnected помилка: ${formatStackSnippet(t)}") }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            val query = pendingSearchQuery ?: return
            if (System.currentTimeMillis() - pendingSetAtMs > PENDING_TTL_MS) {
                runCatching { TvRemoteLogger.warn("Автопошук: таймаут (20 с) для «$query» — очищено") }
                clearPendingSearch()
                return
            }
            val pkg = event?.packageName?.toString()
            if (pkg != null && pkg != CLOUDSTREAM_PACKAGE) return
            processCurrentScreen("event:${event?.eventType}")
        } catch (t: Throwable) {
            Log.e(TAG, "CloudStreamAutoSearchService.onAccessibilityEvent failed", t)
            runCatching { TvRemoteLogger.error("CloudStreamAutoSearchService.onAccessibilityEvent помилка: ${formatStackSnippet(t)}") }
        }
    }

    override fun onInterrupt() {
        try {
            Log.w(TAG, "CloudStreamAutoSearchService.onInterrupt")
            runCatching { TvRemoteLogger.warn("CloudStreamAutoSearchService.onInterrupt") }
        } catch (t: Throwable) {
            Log.e(TAG, "CloudStreamAutoSearchService.onInterrupt failed", t)
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        return try {
            mainHandler.removeCallbacksAndMessages(null)
            if (activeInstance === this) activeInstance = null
            isServiceConnected = false
            Log.w(TAG, "CloudStreamAutoSearchService.onUnbind")
            runCatching { TvRemoteLogger.warn("CloudStreamAutoSearchService.onUnbind (відключено системою/користувачем)") }
            super.onUnbind(intent)
        } catch (t: Throwable) {
            Log.e(TAG, "CloudStreamAutoSearchService.onUnbind failed", t)
            runCatching { TvRemoteLogger.error("CloudStreamAutoSearchService.onUnbind помилка: ${formatStackSnippet(t)}") }
            false
        }
    }

    override fun onDestroy() {
        try {
            mainHandler.removeCallbacksAndMessages(null)
            if (activeInstance === this) activeInstance = null
            isServiceConnected = false
            Log.w(TAG, "CloudStreamAutoSearchService.onDestroy")
            runCatching { TvRemoteLogger.warn("CloudStreamAutoSearchService.onDestroy") }
            super.onDestroy()
        } catch (t: Throwable) {
            Log.e(TAG, "CloudStreamAutoSearchService.onDestroy failed", t)
        }
    }

    private fun scheduleAutomationPasses() {
        mainHandler.removeCallbacks(retryRunnable)
        mainHandler.postDelayed(retryRunnable, 550L)
        mainHandler.postDelayed(retryRunnable, 1300L)
        mainHandler.postDelayed(retryRunnable, 2400L)
    }

    private fun processCurrentScreen(trigger: String) {
        val query = pendingSearchQuery ?: return
        if (System.currentTimeMillis() - pendingSetAtMs > PENDING_TTL_MS) {
            TvRemoteLogger.warn("Автопошук: таймаут (20 с) для «$query»")
            clearPendingSearch()
            return
        }

        val root = resolveCloudStreamRoot() ?: return

        // Step 1: Check if an editable Search EditText is already on screen
        val editNode = findSearchEditText(root)
        if (editNode != null && !hasInjectedText) {
            injectAndSubmit(editNode, root, query, trigger)
            return
        }

        // Step 2: Otherwise locate and click the Search navigation tab/icon
        val now = System.currentTimeMillis()
        if (!hasClickedSearchTab || (now - lastSearchClickMs > 1800L && editNode == null)) {
            val searchTab = findSearchNavButton(root)
            if (searchTab != null) {
                val clickTarget = findClickableAncestor(searchTab) ?: searchTab
                val clicked = clickTarget.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                hasClickedSearchTab = true
                lastSearchClickMs = now
                TvRemoteLogger.info(
                    "Автопошук [$trigger]: натиснуто пошук (ok=$clicked, id=${searchTab.viewIdResourceName ?: "—"}, desc=${searchTab.contentDescription ?: searchTab.text ?: "—"})"
                )
                mainHandler.removeCallbacks(retryRunnable)
                mainHandler.postDelayed(retryRunnable, 450L)
                mainHandler.postDelayed(retryRunnable, 1100L)
            }
        }
    }

    private fun injectAndSubmit(
        editNode: AccessibilityNodeInfo,
        root: AccessibilityNodeInfo,
        query: String,
        trigger: String
    ) {
        hasInjectedText = true
        editNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        editNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)

        val setTextArgs = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, query)
        }
        val setTextOk = editNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, setTextArgs)
        var pasteOk = false
        if (!setTextOk) {
            pasteOk = editNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        }

        var imeSubmitOk = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            imeSubmitOk = editNode.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        }
        var goBtnClicked = false
        if (!imeSubmitOk) {
            val submitBtn = findSearchSubmitButton(root)
            if (submitBtn != null) {
                goBtnClicked = (findClickableAncestor(submitBtn) ?: submitBtn)
                    .performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
        }

        TvRemoteLogger.info(
            "Автопошук [$trigger]: введено «$query» (setText=$setTextOk, paste=$pasteOk, imeEnter=$imeSubmitOk, goBtn=$goBtnClicked)"
        )
        clearPendingSearch()
        mainHandler.removeCallbacksAndMessages(null)
    }

    private fun resolveCloudStreamRoot(): AccessibilityNodeInfo? {
        val active = runCatching { rootInActiveWindow }.getOrNull()
        if (active != null && active.packageName?.toString() == CLOUDSTREAM_PACKAGE) {
            return active
        }
        val allWindows = runCatching { windows }.getOrNull().orEmpty()
        for (win in allWindows) {
            val root = runCatching { win.root }.getOrNull() ?: continue
            if (root.packageName?.toString() == CLOUDSTREAM_PACKAGE) {
                return root
            }
        }
        return null
    }

    private fun findSearchEditText(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val candidates = mutableListOf<AccessibilityNodeInfo>()
        collectNodes(root) { node ->
            val cls = node.className?.toString().orEmpty()
            val isEdit = node.isEditable || cls.contains("EditText", ignoreCase = true)
            if (isEdit && node.isVisibleToUser) {
                candidates.add(node)
            }
        }
        if (candidates.isEmpty()) return null
        return candidates.firstOrNull { node ->
            val id = node.viewIdResourceName.orEmpty().lowercase()
            val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                node.hintText?.toString().orEmpty().lowercase()
            } else ""
            val desc = node.contentDescription?.toString().orEmpty().lowercase()
            id.contains("search") || hint.contains("search") || hint.contains("пошук") ||
                desc.contains("search") || desc.contains("пошук")
        } ?: candidates.first()
    }

    private fun findSearchNavButton(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val preferred = mutableListOf<AccessibilityNodeInfo>()
        val fallback = mutableListOf<AccessibilityNodeInfo>()
        collectNodes(root) { node ->
            if (!node.isVisibleToUser) return@collectNodes
            val cls = node.className?.toString().orEmpty()
            if (node.isEditable || cls.contains("EditText", ignoreCase = true)) return@collectNodes

            val id = node.viewIdResourceName.orEmpty().lowercase()
            val desc = node.contentDescription?.toString().orEmpty().trim().lowercase()
            val txt = node.text?.toString().orEmpty().trim().lowercase()

            val exactLabel = desc == "search" || desc == "пошук" || txt == "search" || txt == "пошук"
            val idMatch = id.contains("navigation_search") ||
                id.contains("nav_search") ||
                id.contains("search_button") ||
                id.contains("search_mag_icon") ||
                id.endsWith(":id/search") ||
                id.contains("action_search")
            val partialLabel = desc.contains("search") || desc.contains("пошук")

            when {
                idMatch || exactLabel -> preferred.add(node)
                partialLabel && (node.isClickable || findClickableAncestor(node) != null) -> fallback.add(node)
            }
        }
        return preferred.firstOrNull { it.isClickable }
            ?: preferred.firstOrNull()
            ?: fallback.firstOrNull()
    }

    private fun findSearchSubmitButton(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var found: AccessibilityNodeInfo? = null
        collectNodes(root) { node ->
            if (found != null || !node.isVisibleToUser) return@collectNodes
            val id = node.viewIdResourceName.orEmpty().lowercase()
            if (id.contains("search_go_btn") || id.contains("search_submit")) {
                found = node
            }
        }
        return found
    }

    private fun findClickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 5) {
            if (current.isClickable) return current
            current = current.parent
            depth++
        }
        return null
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo,
        depth: Int = 0,
        visitor: (AccessibilityNodeInfo) -> Unit
    ) {
        if (depth > 28) return
        visitor(node)
        val count = node.childCount
        for (i in 0 until count) {
            val child = node.getChild(i) ?: continue
            collectNodes(child, depth + 1, visitor)
        }
    }
}
