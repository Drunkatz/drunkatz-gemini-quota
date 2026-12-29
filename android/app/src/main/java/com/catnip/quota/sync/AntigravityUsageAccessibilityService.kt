package com.catnip.quota.sync

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.catnip.quota.CatnipQuotaApp

/**
 * Strictly opt-in, non-root, on-device AccessibilityService that reads visible quota text
 * ONLY when the user opens a Usage screen (e.g., Antigravity Mobile -> Settings > Usage,
 * Gemini App -> Usage, or NotebookLM -> การใช้งานและขีดจำกัดของ AI).
 * Zero data leaves the device.
 */
class AntigravityUsageAccessibilityService : AccessibilityService() {

    private var lastScanAtMs = 0L
    private var lastHash = 0

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString()?.lowercase().orEmpty()
        if (pkg.isEmpty() || pkg == packageName.lowercase()) return

        // Only inspect Google / Antigravity / Browser apps to stay light and private
        val isRelevantApp = pkg.contains("antigravity") ||
            pkg.contains("google") ||
            pkg.contains("bard") ||
            pkg.contains("gemini") ||
            pkg.contains("notebook") ||
            pkg.contains("chrome") ||
            pkg.contains("browser") ||
            pkg.contains("edge")
        if (!isRelevantApp) return

        val now = System.currentTimeMillis()
        if (now - lastScanAtMs < 2000L) return
        val root = rootInActiveWindow ?: return

        val sb = StringBuilder(2048)
        collectVisibleText(root, sb, 0)
        val screenText = sb.toString().trim()
        if (screenText.length < 24) return

        // Quick keyword gate: only parse when a real Usage/Limit screen is visible
        val low = screenText.lowercase()
        val looksLikeQuotaScreen = (
            (low.contains("weekly limit") || low.contains("5h limit") || low.contains("gemini models") ||
                low.contains("claude models") || low.contains("resets in") ||
                low.contains("การใช้งานและขีดจำกัด") || low.contains("ai credits")) &&
                (low.contains("%") || low.contains("left") || low.contains("remaining") || low.contains("รีเซ็ต"))
            )
        if (!looksLikeQuotaScreen) return

        val hash = screenText.hashCode()
        if (hash == lastHash) return
        lastHash = hash
        lastScanAtMs = now

        val repo = (applicationContext as? CatnipQuotaApp)?.repository ?: return
        val sourceUrl = when {
            pkg.contains("antigravity") || low.contains("gemini models") || low.contains("claude models") ->
                "app://antigravity-mobile"
            low.contains("notebook") -> "https://notebooklm.google.com/"
            else -> "https://gemini.google.com/usage"
        }
        repo.importUsageText(
            rawInput = screenText.take(12_000),
            sourceUrl = sourceUrl,
            sourceLabelTh = "🟢 LIVE • อ่านหน้าจอมือถือ (On-Device)"
        )
    }

    private fun collectVisibleText(node: AccessibilityNodeInfo?, out: StringBuilder, depth: Int) {
        if (node == null || depth > 18 || out.length > 10_000) return
        val txt = node.text?.toString()?.trim()
        if (!txt.isNullOrEmpty()) {
            out.append(txt).append('\n')
        } else {
            val desc = node.contentDescription?.toString()?.trim()
            if (!desc.isNullOrEmpty() && (desc.contains('%') || desc.contains("limit", true) || desc.contains("reset", true))) {
                out.append(desc).append('\n')
            }
        }
        for (i in 0 until node.childCount) {
            collectVisibleText(node.getChild(i), out, depth + 1)
        }
    }

    override fun onInterrupt() {
        // No persistent state to clean up
    }
}
