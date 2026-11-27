@file:OptIn(ExperimentalMaterial3Api::class)

package com.personal.rotationcontroller

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme = if (Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else {
        if (dark) darkColorScheme() else lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun MainScreen(vm: MainViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        topBar = { TopAppBar(title = { Text("Personal Rotation Controller") }) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text("Apps") }
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("Settings & help") }
                )
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (tab == 0) AppsTab(vm) else SettingsTab(vm)
        }
    }
}

// ================================================================================================
// Apps tab
// ================================================================================================

@Composable
fun AppsTab(vm: MainViewModel) {
    val filtered = remember(vm.apps, vm.query, vm.onlyWithRules, vm.rules) {
        val q = vm.query.trim().lowercase()
        vm.apps.filter { a ->
            val matches = q.isEmpty() ||
                a.label.lowercase().contains(q) ||
                a.packageName.lowercase().contains(q)
            matches && (!vm.onlyWithRules || vm.rules.containsKey(a.packageName))
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { MasterCard(vm) }
        item { PermissionCard(vm) }
        item {
            OutlinedTextField(
                value = vm.query,
                onValueChange = { vm.query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Search apps or package names") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
            )
        }
        item {
            FilterChip(
                selected = vm.onlyWithRules,
                onClick = { vm.onlyWithRules = !vm.onlyWithRules },
                label = { Text("Only apps with a rule") }
            )
        }
        if (vm.loading) {
            item { CircularProgressIndicator(Modifier.padding(24.dp)) }
        } else if (filtered.isEmpty()) {
            item { Text("No apps match.", modifier = Modifier.padding(16.dp)) }
        }
        items(filtered, key = { it.packageName }) { app ->
            AppRow(app, vm.rules[app.packageName], vm.statuses[app.packageName], vm)
        }
    }
}

@Composable
fun MasterCard(vm: MainViewModel) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Apply my rotation rules", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (vm.masterEnabled) "On: rules are applied when you open an app."
                        else "Off: nothing is changed on your phone.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(checked = vm.masterEnabled, onCheckedChange = { vm.setMaster(it) })
            }
            if (vm.masterEnabled && !(vm.accessibilityOn && vm.canWrite)) {
                Spacer(Modifier.size(8.dp))
                Text(
                    "Rules will not work until both permissions below are granted.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
fun PermissionCard(vm: MainViewModel) {
    val ctx = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Permissions", style = MaterialTheme.typography.titleMedium)
            StatusRow(
                "Accessibility service (detects the foreground app)",
                vm.accessibilityOn,
                "Enable"
            ) { Permissions.openAccessibilitySettings(ctx) }
            StatusRow(
                "Modify system settings (changes screen rotation)",
                vm.canWrite,
                "Allow"
            ) { Permissions.openWriteSettings(ctx) }
        }
    }
}

@Composable
fun StatusRow(text: String, ok: Boolean, actionLabel: String, onAction: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (ok) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = if (ok) "Granted" else "Missing",
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
        )
        Spacer(Modifier.width(8.dp))
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        if (!ok) TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

@Composable
fun AppRow(app: AppInfo, rule: AppRule?, status: RuleStatus?, vm: MainViewModel) {
    val ctx = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, app.packageName) {
        value = IconCache.get(ctx.packageManager, app.packageName)
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val bmp = icon
                if (bmp != null) {
                    Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(44.dp))
                } else {
                    Spacer(Modifier.size(44.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        app.label,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.size(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OrientationPicker(
                    current = rule?.mode ?: OrientationMode.SYSTEM_DEFAULT,
                    onSelect = { vm.setMode(app.packageName, it) },
                    modifier = Modifier.weight(1f)
                )
                if (rule != null) {
                    Text("Rule on", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = rule.enabled,
                        onCheckedChange = { vm.setEnabled(app.packageName, it) }
                    )
                }
            }
            if (rule != null) StatusLine(rule, status)
        }
    }
}

@Composable
fun OrientationPicker(current: OrientationMode, onSelect: (OrientationMode) -> Unit, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { open = true }) { Text(current.label) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            OrientationMode.values().forEach { m ->
                DropdownMenuItem(
                    text = { Text(m.label) },
                    onClick = {
                        open = false
                        onSelect(m)
                    }
                )
            }
        }
    }
}

@Composable
fun StatusLine(rule: AppRule, status: RuleStatus?) {
    val (text, isProblem) = when {
        !rule.enabled -> "Rule is switched off." to false
        status == null -> "Not applied yet. Open the app once." to false
        status == RuleStatus.OK -> "Last time: applied, and the screen did rotate." to false
        status == RuleStatus.AUTO_SET ->
            "Last time: auto-rotate was turned on. The app itself decides whether it rotates." to false
        status == RuleStatus.NOT_HONORED ->
            ("Last time: the screen did NOT rotate. This app most likely locks its own orientation" +
                if (rule.mode == OrientationMode.REVERSE_PORTRAIT)
                    ", or your phone disables upside-down portrait." else ".") to true
        status == RuleStatus.NO_PERMISSION ->
            "Last time: \"Modify system settings\" permission was missing." to true
        else -> "Last time: Android refused the change." to true
    }
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (isProblem) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp)
    )
}

// ================================================================================================
// Settings & help tab
// ================================================================================================

@Composable
fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium)

private fun rotationName(v: Int) = when (v) {
    0 -> "0 (portrait)"
    1 -> "1 (landscape)"
    2 -> "2 (reverse portrait)"
    3 -> "3 (reverse landscape)"
    else -> v.toString()
}

@Composable
fun SettingsTab(vm: MainViewModel) {
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard("Permission status") {
            StatusRow("Accessibility service", vm.accessibilityOn, "Enable") {
                Permissions.openAccessibilitySettings(ctx)
            }
            StatusRow("Modify system settings", vm.canWrite, "Allow") {
                Permissions.openWriteSettings(ctx)
            }
            Body("Notifications: not requested. This app shows no notifications.")
        }

        SectionCard("Why each permission is needed") {
            Body(
                "Accessibility service: Android has no other non-root way to learn which app is " +
                    "open. The service only receives \"a window changed\" events. It cannot read " +
                    "your screen, passwords or messages, and has no internet access."
            )
            Body(
                "Modify system settings: the only non-root way to change the screen rotation " +
                    "(auto-rotate on/off and the locked rotation)."
            )
            Body("You must enable both manually. The app cannot grant them to itself.")
        }

        SectionCard("Behaviour") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Show a message when an app refuses the requested orientation",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(checked = vm.toastOnLock, onCheckedChange = { vm.updateToastOnLock(it) })
            }
            Body(
                "Your own rotation settings are saved before the first change and put back when " +
                    "you open an app without a rule, turn the master switch off, disable the " +
                    "service, or restart the phone. If you change rotation yourself while a rule " +
                    "is active, your choice is kept and never overwritten."
            )
            Button(onClick = { vm.restoreNow() }, modifier = Modifier.fillMaxWidth()) {
                Text("Restore my original rotation now")
            }
        }

        SectionCard("Current system rotation values") {
            val s = vm.snapshot
            if (s != null) {
                Body("Auto-rotate: " + if (s.accel == 1) "ON" else "OFF (locked)")
                Body("Locked rotation value: " + rotationName(s.user))
            }
            Body("Values refresh each time you open this screen.")
        }

        SectionCard("Honest limitations") {
            Body(
                "This app changes the GLOBAL rotation setting of the phone. It cannot change an " +
                    "app's own requested orientation. If an app locks itself to portrait or " +
                    "landscape, the screen will not rotate, whatever you choose here. The app " +
                    "checks the screen about one second after applying a rule and tells you when " +
                    "that happened."
            )
            Body(
                "Reverse portrait (upside-down) is disabled system-wide on many phones. " +
                    "Landscape/portrait mapping assumes a phone whose natural orientation is " +
                    "portrait; tablets may be rotated by 90 degrees."
            )
            Body(
                "The change happens after the app opens, so you may see a short rotation " +
                    "animation."
            )
        }

        SectionCard("Troubleshooting") {
            Body(
                "Accessibility switch is greyed out or says \"Restricted setting\" (Android 13 and " +
                    "newer, app installed from an APK): open App info, tap the three dots at the " +
                    "top right, choose \"Allow restricted settings\", then try again."
            )
            OutlinedButton(onClick = { Permissions.openAppDetails(ctx) }, modifier = Modifier.fillMaxWidth()) {
                Text("Open App info")
            }
            Body(
                "Rules stop working after a while: some phone brands kill background services. " +
                    "Set this app's battery use to \"Unrestricted\" / allow auto-start, and keep it " +
                    "out of any \"clean up\" list."
            )
            OutlinedButton(onClick = { Permissions.openBatterySettings(ctx) }, modifier = Modifier.fillMaxWidth()) {
                Text("Open battery optimization settings")
            }
            Body(
                "If you turn the accessibility service off and on again, or Android stops it, the " +
                    "service restores your original rotation settings first."
            )
        }
    }
}
