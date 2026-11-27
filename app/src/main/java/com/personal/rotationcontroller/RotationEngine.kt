package com.personal.rotationcontroller

import android.content.Context
import android.provider.Settings

/**
 * The rotation engine.
 *
 * What it really does: it writes two GLOBAL system settings (needs the "Modify system settings"
 * special access):
 *   - Settings.System.ACCELEROMETER_ROTATION  (1 = auto-rotate on, 0 = rotation locked)
 *   - Settings.System.USER_ROTATION           (0 / 1 / 2 / 3 = the locked rotation)
 *
 * What it can NOT do: it cannot change another app's own requestedOrientation. If an app declares
 * a fixed orientation, Android ignores these settings for that app. The service reports this
 * when the display does not end up in the requested rotation.
 *
 * Safety rules:
 *  - We only write on a foreground-app change, never in a loop.
 *  - Before the first override we remember the user's own values (baseline).
 *  - We only restore the baseline if the current values are still the ones WE wrote. If the user
 *    changed rotation by hand in the meantime, their choice wins and is never overwritten.
 */
object RotationEngine {

    data class Snapshot(val accel: Int, val user: Int)

    enum class ApplyResult { APPLIED, NO_PERMISSION, ERROR }

    fun canWrite(ctx: Context): Boolean = Settings.System.canWrite(ctx)

    fun readCurrent(ctx: Context): Snapshot {
        val cr = ctx.contentResolver
        return Snapshot(
            Settings.System.getInt(cr, Settings.System.ACCELEROMETER_ROTATION, 1),
            Settings.System.getInt(cr, Settings.System.USER_ROTATION, 0)
        )
    }

    fun applyMode(ctx: Context, mode: OrientationMode): ApplyResult {
        if (mode == OrientationMode.SYSTEM_DEFAULT) {
            restoreBaseline(ctx)
            return ApplyResult.APPLIED
        }
        if (!canWrite(ctx)) return ApplyResult.NO_PERMISSION
        return try {
            val prefs = Prefs.get(ctx)
            val cur = readCurrent(ctx)
            val st = prefs.engineState()

            // Keep the old baseline only while our override is still untouched by the user.
            val baseAccel: Int
            val baseUser: Int
            if (st.active && matchesApplied(st, cur)) {
                baseAccel = st.baseAccel
                baseUser = st.baseUser
            } else {
                baseAccel = cur.accel
                baseUser = cur.user
            }

            val targetAccel = if (mode == OrientationMode.AUTO_ROTATE) 1 else 0
            val targetUser: Int? = mode.rotation

            // Persist first, so an interruption mid-way can still be restored later.
            prefs.saveEngineState(Prefs.EngineState(true, baseAccel, baseUser, targetAccel, targetUser))
            write(ctx, cur, targetAccel, targetUser)
            ApplyResult.APPLIED
        } catch (e: Exception) {
            ApplyResult.ERROR
        }
    }

    /** Puts the user's own rotation settings back, if (and only if) we changed them. */
    fun restoreBaseline(ctx: Context) {
        val prefs = Prefs.get(ctx)
        val st = prefs.engineState()
        if (!st.active) return
        try {
            if (canWrite(ctx)) {
                val cur = readCurrent(ctx)
                if (matchesApplied(st, cur)) {
                    write(ctx, cur, st.baseAccel, st.baseUser)
                }
            }
        } catch (e: Exception) {
            // Nothing more we can do; fall through and forget the override.
        }
        prefs.clearActive()
    }

    private fun matchesApplied(st: Prefs.EngineState, cur: Snapshot): Boolean =
        cur.accel == st.appliedAccel && (st.appliedUser == null || cur.user == st.appliedUser)

    /** Writes only values that actually differ, in an order that avoids a visible flicker. */
    private fun write(ctx: Context, cur: Snapshot, accel: Int, user: Int?) {
        val cr = ctx.contentResolver
        if (accel == 0) {
            if (user != null && user != cur.user) {
                Settings.System.putInt(cr, Settings.System.USER_ROTATION, user)
            }
            if (cur.accel != 0) {
                Settings.System.putInt(cr, Settings.System.ACCELEROMETER_ROTATION, 0)
            }
        } else {
            if (cur.accel != 1) {
                Settings.System.putInt(cr, Settings.System.ACCELEROMETER_ROTATION, 1)
            }
            if (user != null && user != cur.user) {
                Settings.System.putInt(cr, Settings.System.USER_ROTATION, user)
            }
        }
    }
}
