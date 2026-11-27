package com.personal.rotationcontroller

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import android.widget.Toast

/**
 * Detects foreground app changes (window-state events only, no screen content is read) and asks
 * [RotationEngine] to apply or restore the rotation policy. Work happens only when the foreground
 * package changes, so battery use is negligible.
 */
class RotationAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastPackage: String? = null
    private var verifyTask: Runnable? = null
    private val notifiedThisSession = HashSet<String>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        lastPackage = null
        Prefs.get(this).lastServiceStart = System.currentTimeMillis()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == lastPackage) return
        if (shouldIgnore(pkg)) return
        lastPackage = pkg
        onForegroundChanged(pkg)
    }

    /** Called by Android when it wants feedback to stop. We give no feedback, so nothing to do. */
    override fun onInterrupt() {
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        cancelVerify()
        RotationEngine.restoreBaseline(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cancelVerify()
        RotationEngine.restoreBaseline(this)
        super.onDestroy()
    }

    /**
     * Ignore windows that are not "real" foreground apps (status bar, keyboards, permission
     * dialogs...). Otherwise opening the keyboard or a dialog would flip the rotation back.
     */
    private fun shouldIgnore(pkg: String): Boolean {
        if (pkg == "com.android.systemui" || pkg == "android") return true
        if (isInputMethod(pkg)) return true
        return packageManager.getLaunchIntentForPackage(pkg) == null
    }

    private fun isInputMethod(pkg: String): Boolean = try {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.enabledInputMethodList.any { it.packageName == pkg }
    } catch (e: Exception) {
        false
    }

    private fun onForegroundChanged(pkg: String) {
        cancelVerify()
        val prefs = Prefs.get(this)
        val rule = if (prefs.masterEnabled) prefs.loadRules()[pkg] else null

        if (rule == null || !rule.enabled || rule.mode == OrientationMode.SYSTEM_DEFAULT) {
            RotationEngine.restoreBaseline(this)
            return
        }

        when (RotationEngine.applyMode(this, rule.mode)) {
            RotationEngine.ApplyResult.NO_PERMISSION -> {
                prefs.setStatus(pkg, RuleStatus.NO_PERMISSION)
                notifyOnce("perm", "Rotation Controller: allow \"Modify system settings\" in the app.")
            }
            RotationEngine.ApplyResult.ERROR -> prefs.setStatus(pkg, RuleStatus.ERROR)
            RotationEngine.ApplyResult.APPLIED -> scheduleVerify(pkg, rule.mode)
        }
    }

    private fun scheduleVerify(pkg: String, mode: OrientationMode) {
        val task = Runnable { verify(pkg, mode) }
        verifyTask = task
        handler.postDelayed(task, VERIFY_DELAY_MS)
    }

    private fun cancelVerify() {
        verifyTask?.let { handler.removeCallbacks(it) }
        verifyTask = null
    }

    /** Checks whether the screen really ended up in the requested rotation. */
    private fun verify(pkg: String, mode: OrientationMode) {
        if (lastPackage != pkg) return
        val prefs = Prefs.get(this)
        val expected = mode.rotation
        if (expected == null) {
            prefs.setStatus(pkg, RuleStatus.AUTO_SET)
            return
        }
        val dm = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val actual = dm.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: return
        if (actual == expected) {
            prefs.setStatus(pkg, RuleStatus.OK)
        } else {
            prefs.setStatus(pkg, RuleStatus.NOT_HONORED)
            if (prefs.toastOnLock) {
                val reverseNote = if (mode == OrientationMode.REVERSE_PORTRAIT)
                    " Many phones disable upside-down portrait." else ""
                notifyOnce(
                    pkg,
                    "${labelOf(pkg)} did not rotate to ${mode.label}. " +
                        "It probably locks its own orientation.$reverseNote"
                )
            }
        }
    }

    private fun labelOf(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        pkg
    }

    /** Shows a toast at most once per key per service session, to avoid nagging. */
    private fun notifyOnce(key: String, message: String) {
        if (notifiedThisSession.add(key)) {
            Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val VERIFY_DELAY_MS = 1000L
    }
}
