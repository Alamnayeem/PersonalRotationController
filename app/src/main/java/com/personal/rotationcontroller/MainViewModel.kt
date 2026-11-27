package com.personal.rotationcontroller

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs.get(app)

    var apps by mutableStateOf<List<AppInfo>>(emptyList()); private set
    var loading by mutableStateOf(true); private set
    var rules by mutableStateOf<Map<String, AppRule>>(prefs.loadRules()); private set
    var statuses by mutableStateOf<Map<String, RuleStatus>>(emptyMap()); private set
    var masterEnabled by mutableStateOf(prefs.masterEnabled); private set
    var toastOnLock by mutableStateOf(prefs.toastOnLock); private set
    var accessibilityOn by mutableStateOf(false); private set
    var canWrite by mutableStateOf(false); private set
    var snapshot by mutableStateOf<RotationEngine.Snapshot?>(null); private set

    var query by mutableStateOf("")
    var onlyWithRules by mutableStateOf(false)

    /** Re-reads permissions, saved data and the app list. Called whenever the screen is shown. */
    fun refresh() {
        val ctx = getApplication<Application>()
        accessibilityOn = Permissions.isAccessibilityEnabled(ctx)
        canWrite = RotationEngine.canWrite(ctx)
        snapshot = RotationEngine.readCurrent(ctx)
        rules = prefs.loadRules()
        statuses = prefs.loadStatuses()
        masterEnabled = prefs.masterEnabled
        toastOnLock = prefs.toastOnLock
        viewModelScope.launch {
            apps = AppRepository.loadApps(ctx)
            loading = false
        }
    }

    fun setMaster(on: Boolean) {
        prefs.masterEnabled = on
        masterEnabled = on
        if (!on) restoreNow()
    }

    fun updateToastOnLock(on: Boolean) {
        prefs.toastOnLock = on
        toastOnLock = on
    }

    fun setMode(pkg: String, mode: OrientationMode) {
        val m = LinkedHashMap(rules)
        if (mode == OrientationMode.SYSTEM_DEFAULT) {
            m.remove(pkg)
        } else {
            m[pkg] = AppRule(pkg, mode, m[pkg]?.enabled ?: true)
        }
        rules = m
        prefs.saveRules(m.values)
    }

    fun setEnabled(pkg: String, enabled: Boolean) {
        val old = rules[pkg] ?: return
        val m = LinkedHashMap(rules)
        m[pkg] = old.copy(enabled = enabled)
        rules = m
        prefs.saveRules(m.values)
    }

    fun restoreNow() {
        val ctx = getApplication<Application>()
        RotationEngine.restoreBaseline(ctx)
        snapshot = RotationEngine.readCurrent(ctx)
    }
}
