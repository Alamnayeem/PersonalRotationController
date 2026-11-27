package com.personal.rotationcontroller

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** All settings are stored locally in SharedPreferences. Nothing leaves the device. */
class Prefs private constructor(context: Context) {

    private val sp = context.applicationContext
        .getSharedPreferences("prc_prefs", Context.MODE_PRIVATE)

    companion object {
        @Volatile private var instance: Prefs? = null
        fun get(context: Context): Prefs =
            instance ?: synchronized(this) {
                instance ?: Prefs(context).also { instance = it }
            }
    }

    var masterEnabled: Boolean
        get() = sp.getBoolean("master", false)
        set(v) { sp.edit().putBoolean("master", v).apply() }

    var toastOnLock: Boolean
        get() = sp.getBoolean("toast_on_lock", true)
        set(v) { sp.edit().putBoolean("toast_on_lock", v).apply() }

    var lastServiceStart: Long
        get() = sp.getLong("service_start", 0L)
        set(v) { sp.edit().putLong("service_start", v).apply() }

    // ---- per-app rules -------------------------------------------------------------------

    fun loadRules(): Map<String, AppRule> {
        val out = LinkedHashMap<String, AppRule>()
        try {
            val arr = JSONArray(sp.getString("rules", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val pkg = o.getString("p")
                out[pkg] = AppRule(pkg, OrientationMode.fromId(o.optString("m")), o.optBoolean("e", true))
            }
        } catch (e: Exception) {
            // Corrupt data: start with whatever was parsed so far.
        }
        return out
    }

    fun saveRules(rules: Collection<AppRule>) {
        val arr = JSONArray()
        for (r in rules) {
            arr.put(JSONObject().put("p", r.packageName).put("m", r.mode.id).put("e", r.enabled))
        }
        sp.edit().putString("rules", arr.toString()).apply()
    }

    // ---- last result per app ---------------------------------------------------------------

    fun loadStatuses(): Map<String, RuleStatus> {
        val out = HashMap<String, RuleStatus>()
        try {
            val o = JSONObject(sp.getString("status", "{}"))
            for (k in o.keys()) {
                val s = runCatching { RuleStatus.valueOf(o.getString(k)) }.getOrNull()
                if (s != null) out[k] = s
            }
        } catch (e: Exception) {
            // Ignore corrupt data.
        }
        return out
    }

    fun setStatus(pkg: String, status: RuleStatus) {
        val o = try { JSONObject(sp.getString("status", "{}")) } catch (e: Exception) { JSONObject() }
        o.put(pkg, status.name)
        sp.edit().putString("status", o.toString()).apply()
    }

    // ---- rotation engine state (survives process death and reboot) -------------------------

    /**
     * [active]: this app currently has an override applied.
     * base*: the user's own rotation settings before we touched them.
     * applied*: what we wrote (appliedUser == null means we did not touch USER_ROTATION).
     */
    data class EngineState(
        val active: Boolean,
        val baseAccel: Int,
        val baseUser: Int,
        val appliedAccel: Int,
        val appliedUser: Int?
    )

    fun engineState(): EngineState {
        val au = sp.getInt("applied_user", -1)
        return EngineState(
            sp.getBoolean("eng_active", false),
            sp.getInt("base_accel", 1),
            sp.getInt("base_user", 0),
            sp.getInt("applied_accel", 1),
            if (au < 0) null else au
        )
    }

    fun saveEngineState(s: EngineState) {
        sp.edit()
            .putBoolean("eng_active", s.active)
            .putInt("base_accel", s.baseAccel)
            .putInt("base_user", s.baseUser)
            .putInt("applied_accel", s.appliedAccel)
            .putInt("applied_user", s.appliedUser ?: -1)
            .commit()
    }

    fun clearActive() {
        sp.edit().putBoolean("eng_active", false).commit()
    }
}
