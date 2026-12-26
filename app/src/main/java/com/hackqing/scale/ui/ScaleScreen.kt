package com.hackqing.scale.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import com.hackqing.scale.R
import com.hackqing.scale.backup.backupName
import com.hackqing.scale.ble.ScaleGattClient
import com.hackqing.scale.data.ExportCodec
import com.hackqing.scale.data.UiState
import com.hackqing.scale.model.ScaleMeasurement
import com.hackqing.scale.model.UserProfile
import com.hackqing.scale.ui.theme.AppearanceSettings
import com.hackqing.scale.ui.theme.SettingsAction
import com.hackqing.scale.ui.theme.SettingsSection
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private val CardBg: Color
    @Composable get() = MaterialTheme.colorScheme.surfaceContainerLow
private val Accent: Color
    @Composable get() = MaterialTheme.colorScheme.primary
private val Dim: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

@Composable
fun ScaleScreen(vm: ScaleViewModel) {
    val ui by vm.ui.collectAsState()
    val context = LocalContext.current
    var showWebDav by remember { mutableStateOf(false) }
    var selectedTabIndex by rememberSaveable { mutableStateOf(ScaleTab.Measure.ordinal) }
    var diagnosticsOpen by rememberSaveable { mutableStateOf(false) }
    val selectedTab = ScaleTab.entries[selectedTabIndex]
    val tabState = rememberSaveableStateHolder()
    val closeDiagnostics = { diagnosticsOpen = false }
    BackHandler(enabled = diagnosticsOpen, onBack = closeDiagnostics)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    if (showWebDav) {
        WebDavDialog(onDismiss = { showWebDav = false }, upload = { client ->
            val history = vm.ui.value.history
            if (history.isEmpty()) {
                context.getString(R.string.webdav_no_data)
            } else {
                val data = ExportCodec.toJson(history).toByteArray(Charsets.UTF_8)
                val name = backupName("hackqing", "json")
                client.upload(name, "application/json", data.size.toLong()) { it.write(data) }
                context.getString(R.string.webdav_uploaded, name)
            }
        })
    }

    // 导出 JSON
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) vm.exportJson(uri) { ok ->
            scope.launch { snackbar.showSnackbar(if (ok) context.getString(R.string.scale_export_success) else context.getString(R.string.scale_export_failure)) }
        }
    }

    // Health Connect 权限（授权成功后自动补同步）。syncingIds 用于行内进度反馈，
    // 点击后立即进入「同步中」状态，避免出现按钮无反应的观感。
    var pendingHc by remember { mutableStateOf<ScaleMeasurement?>(null) }
    var syncingIds by remember { mutableStateOf(emptySet<Long>()) }
    val hcLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        val target = pendingHc
        pendingHc = null
        if (target != null) {
            if (granted.isNotEmpty()) {
                vm.syncToHealthConnect(target) { msg ->
                    syncingIds = syncingIds - target.id
                    scope.launch { snackbar.showSnackbar(msg) }
                }
            } else {
                syncingIds = syncingIds - target.id
                scope.launch { snackbar.showSnackbar(context.getString(R.string.scale_hc_permission_denied)) }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            val title = if (diagnosticsOpen) R.string.scale_nav_debug else selectedTab.label
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)
                    .heightIn(min = 48.dp)
                    .padding(start = if (diagnosticsOpen) 4.dp else 16.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (diagnosticsOpen) {
                    IconButton(onClick = closeDiagnostics) {
                        Icon(painterResource(R.drawable.symbol_arrow_back), stringResource(R.string.scale_back))
                    }
                }
                Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (!diagnosticsOpen) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    ScaleTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTabIndex = tab.ordinal },
                            icon = { Icon(painterResource(tab.icon), null, Modifier.size(24.dp)) },
                            label = { Text(stringResource(tab.label), style = MaterialTheme.typography.labelMedium) },
                            alwaysShowLabel = true,
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            if (diagnosticsOpen) {
                DebugTab(ui, vm)
            } else {
                tabState.SaveableStateProvider(selectedTabIndex) {
                    when (selectedTab) {
                        ScaleTab.Measure -> MeasureTab(ui, vm)
                        ScaleTab.Trends -> com.hackqing.scale.ui.trends.TrendsTab(ui.history)
                        ScaleTab.History -> HistoryTab(
                            ui, vm, snackbar, syncingIds,
                            onSyncHc = { measurement ->
                                pendingHc = measurement
                                syncingIds = syncingIds + measurement.id
                                hcLauncher.launch(vm.healthConnect.permissions)
                            },
                            onExport = { exportLauncher.launch("hackqing-weight.json") },
                        )
                        ScaleTab.Settings -> ScaleSettings(
                            ui, vm, snackbar,
                            onWebDav = { showWebDav = true },
                            onDiagnostics = { diagnosticsOpen = true },
                        )
                    }
                }
            }
        }
    }
}

private enum class ScaleTab(val label: Int, val icon: Int) {
    Measure(R.string.scale_nav_measure, R.drawable.symbol_monitor_weight),
    Trends(R.string.scale_nav_trends, R.drawable.symbol_show_chart),
    History(R.string.scale_nav_history, R.drawable.symbol_history),
    Settings(R.string.scale_nav_settings, R.drawable.symbol_settings),
}

@Composable
private fun MeasureTab(ui: UiState, vm: ScaleViewModel) {
    val number = remember {
        NumberFormat.getNumberInstance().apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
    }
    val finalMeasurement = ui.history.firstOrNull { it.id == ui.lastSessionMeasurementId }
    val timestamp = remember { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.scale_live_weight), style = MaterialTheme.typography.titleMedium)
                Text(
                    ui.liveWeightKg?.let { stringResource(R.string.scale_weight_kg, number.format(it)) }
                        ?: "—",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 40.sp, lineHeight = 44.sp, fontFeatureSettings = "tnum",
                    ),
                )
                if (ui.liveWeightKg == null && ui.state == ScaleGattClient.State.READY) {
                    Text(stringResource(R.string.scale_no_reading), style = MaterialTheme.typography.bodyMedium, color = Dim)
                }
                Text(
                    stringResource(when (ui.state) {
                        ScaleGattClient.State.READY -> R.string.scale_ready
                        ScaleGattClient.State.CONNECTING, ScaleGattClient.State.DISCOVERING -> R.string.scale_connecting
                        ScaleGattClient.State.SCANNING -> R.string.scale_scanning
                        ScaleGattClient.State.DISCONNECTED -> R.string.scale_disconnected
                        ScaleGattClient.State.IDLE -> R.string.scale_disconnected
                    }),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Dim,
                )
                finalMeasurement?.let {
                    Text(
                        stringResource(R.string.scale_reading_saved, timestamp.format(Date(it.timeMillis))),
                        style = MaterialTheme.typography.bodySmall,
                        color = Accent,
                    )
                }
                ui.statusText?.let { status ->
                    Text(status, style = MaterialTheme.typography.bodySmall, color = Dim)
                }
                ui.connectedAddress?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Dim) }
                if (ui.measuringHeartRate) {
                    Text(stringResource(R.string.scale_measuring_hr), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (ui.state == ScaleGattClient.State.SCANNING) {
                OutlinedButton(onClick = { vm.stopScan() }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.scale_stop_scan)) }
            } else {
                Button(onClick = { vm.startScan() }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.scale_scan)) }
            }
            if (ui.connectedAddress != null) {
                OutlinedButton(onClick = { vm.disconnect() }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.scale_disconnect)) }
            }
        }

        finalMeasurement?.let { measurement ->
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.scale_composition), style = MaterialTheme.typography.titleMedium)
            val fat = measurement.composition?.fatPercent ?: measurement.bodyFatPercent
            val muscle = measurement.composition?.musclePercent
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (fat != null) Text(stringResource(R.string.scale_fat_reading, number.format(fat)))
                if (muscle != null) Text(stringResource(R.string.scale_muscle_reading, number.format(muscle)))
                measurement.heartRate?.let { Text(stringResource(R.string.scale_pulse_reading, it)) }
                if (fat == null && muscle == null && measurement.heartRate == null) {
                    Text(stringResource(R.string.scale_composition_unavailable), style = MaterialTheme.typography.bodySmall, color = Dim)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.scale_devices), color = Dim, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        if (ui.devices.isEmpty()) {
            Text(
                stringResource(if (ui.state == ScaleGattClient.State.SCANNING) R.string.scale_scanning else R.string.scale_empty_devices),
                color = Dim, fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        ui.devices.forEach { d ->
            Card(colors = CardDefaults.cardColors(containerColor = CardBg), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            d.name.ifBlank { stringResource(R.string.scale_device_unnamed) } + if (vm.isLikelyScale(d)) stringResource(R.string.scale_device_yunmai_suffix) else "",
                            color = if (vm.isLikelyScale(d)) Accent else MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                        )
                        Text("${d.device.address}   RSSI ${d.rssi}", color = Dim, fontSize = 11.sp)
                    }
                    Button(onClick = { vm.connect(d.device) }) { Text(stringResource(R.string.scale_connect)) }
                }
            }
        }

    }
}

@Composable
private fun ScaleSettings(
    ui: UiState,
    vm: ScaleViewModel,
    snackbar: SnackbarHostState,
    onWebDav: () -> Unit,
    onDiagnostics: () -> Unit,
) {
    var profileOpen by rememberSaveable { mutableStateOf(false) }
    var background by remember { mutableStateOf(vm.backgroundEnabled) }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        SettingsSection(stringResource(R.string.scale_settings_measurement)) {
            Row(
                Modifier.fillMaxWidth().toggleable(background, role = Role.Switch) { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    background = enabled
                    vm.setBackground(enabled)
                }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.scale_settings_background), style = MaterialTheme.typography.bodyLarge)
                }
                Switch(checked = background, onCheckedChange = null)
            }
        }
        SettingsSection(stringResource(R.string.scale_settings_profile)) {
            SettingsAction(stringResource(R.string.scale_settings_profile)) { profileOpen = true }
        }
        SettingsSection(stringResource(R.string.scale_tools)) {
            SettingsAction(stringResource(R.string.webdav_title), action = onWebDav)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsAction(stringResource(R.string.scale_nav_debug), action = onDiagnostics)
        }
        SettingsSection(stringResource(R.string.appearance_section)) { AppearanceSettings() }
    }
    if (profileOpen) {
        AlertDialog(
            onDismissRequest = { profileOpen = false },
            title = { Text(stringResource(R.string.scale_settings_profile)) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { ProfileEditor(ui, vm, snackbar) } },
            confirmButton = {
                TextButton(onClick = { profileOpen = false }) { Text(stringResource(android.R.string.ok)) }
            },
        )
    }

}

@Composable
private fun ProfileEditor(ui: UiState, vm: ScaleViewModel, snackbar: SnackbarHostState) {
    val scope = rememberCoroutineScope()
    val profileSaved = stringResource(R.string.scale_profile_saved)
    val profileSent = stringResource(R.string.scale_profile_sent)
    val saved = ui.profile
    var editing by remember { mutableStateOf(false) }
    // 编辑中或已保存档案变化时，草稿重置为已保存值，未保存的改动不会外泄
    var draft by remember(saved, editing) { mutableStateOf(saved) }

    Column {
        if (editing) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(stringResource(R.string.scale_profile_height_cm), draft.heightCm.toString(), Modifier.weight(1f)) {
                    draft = draft.copy(heightCm = it.toIntOrNull() ?: draft.heightCm)
                }
                NumField(stringResource(R.string.scale_profile_age), draft.age.toString(), Modifier.weight(1f)) {
                    draft = draft.copy(age = it.toIntOrNull() ?: draft.age)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(stringResource(R.string.scale_profile_sex_input), draft.sex.toString(), Modifier.weight(1f)) {
                    draft = draft.copy(sex = (it.toIntOrNull() ?: draft.sex).coerceIn(1, 2))
                }
                NumField(stringResource(R.string.scale_profile_unit_input), draft.unit.toString(), Modifier.weight(1f)) {
                    draft = draft.copy(unit = (it.toIntOrNull() ?: draft.unit).coerceIn(1, 3))
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { editing = false }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(android.R.string.cancel))
                }
                Button(
                    onClick = {
                        vm.updateProfile(draft)
                        editing = false
                        scope.launch { snackbar.showSnackbar(profileSaved) }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.scale_profile_save)) }
            }
        } else {
            ProfileSummary(saved)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        vm.resendUserInfo()
                        scope.launch { snackbar.showSnackbar(profileSent) }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.scale_profile_send)) }
                Button(onClick = { editing = true }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.scale_profile_edit))
                }
            }
        }
    }
}

@Composable
private fun ProfileSummary(p: UserProfile) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ProfileValueRow(stringResource(R.string.scale_profile_height), "${p.heightCm} cm")
        ProfileValueRow(stringResource(R.string.scale_profile_age), stringResource(R.string.scale_profile_years, p.age))
        ProfileValueRow(
            stringResource(R.string.scale_profile_sex),
            stringResource(if (p.sex == 2) R.string.scale_profile_female else R.string.scale_profile_male),
        )
        ProfileValueRow(
            stringResource(R.string.scale_profile_unit),
            when (p.unit) { 2 -> "lb"; 3 -> "斤"; else -> "kg" },
        )
    }
}

@Composable
private fun ProfileValueRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = Dim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
    }
}

@Composable
private fun NumField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it; onChange(it) },
        label = { Text(label, fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
private fun HistoryTab(
    ui: UiState,
    vm: ScaleViewModel,
    snackbar: SnackbarHostState,
    syncingIds: Set<Long>,
    onSyncHc: (ScaleMeasurement) -> Unit,
    onExport: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<ScaleMeasurement?>(null) }
    var detail by remember { mutableStateOf<ScaleMeasurement?>(null) }
    val fmt = remember { java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT) }
    val dayFormat = remember { java.text.DateFormat.getDateInstance(java.text.DateFormat.LONG) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val historyByDay = remember(ui.history, dayFormat) {
        ui.history.groupBy { dayFormat.format(Date(it.timeMillis)) }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(pluralStringResource(R.plurals.scale_records_count, ui.history.size, ui.history.size), color = Dim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            IconButton(onClick = onExport) {
                Icon(Icons.Outlined.FileDownload, contentDescription = stringResource(R.string.scale_export_json), tint = Accent)
            }
            TextButton(onClick = { confirmClear = true }, enabled = ui.history.isNotEmpty()) {
                Text(stringResource(R.string.scale_clear))
            }
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(Modifier.fillMaxSize()) {
            if (ui.history.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.scale_empty_history),
                        color = Dim, fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    )
                }
            }
            historyByDay.forEach { (day, entries) ->
                item(key = day) {
                    Text(day, Modifier.padding(top = 16.dp, bottom = 6.dp), style = MaterialTheme.typography.titleMedium)
                }
                items(entries, key = { it.id }) { m ->
                    Column(Modifier.fillMaxWidth().clickable { detail = m }) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(String.format("%.2f", m.weightKg), style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"))
                                Spacer(Modifier.width(6.dp))
                                Text("kg", color = Dim, fontSize = 12.sp)
                                Spacer(Modifier.weight(1f))
                                Text(
                                    fmt.format(Date(m.timeMillis)),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp,
                                )
                            }
                            val extra = buildString {
                                m.composition?.let {
                                    append(String.format(Locale.US, "BMI %.1f  ", it.bmi))
                                    append(String.format(Locale.US, "体脂 %.1f%%  ", it.fatPercent))
                                    append(String.format(Locale.US, "肌肉 %.1f%%  ", it.musclePercent))
                                } ?: run {
                                    m.bodyFatPercent?.let { append(String.format(Locale.US, "体脂 %.1f%%  ", it)) }
                                }
                                m.resistance?.let { append("阻抗 $it  ") }
                                m.userId?.let { append("用户#$it") }
                            }
                            if (extra.isNotBlank()) Text(extra, color = Dim, fontSize = 11.sp)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                val syncing = m.id in syncingIds
                                TextButton(
                                    enabled = !syncing,
                                    onClick = {
                                        if (!vm.healthConnect.isAvailable) {
                                            scope.launch { snackbar.showSnackbar(context.getString(R.string.scale_hc_unavailable)) }
                                        } else {
                                            onSyncHc(m)
                                        }
                                    },
                                ) {
                                    if (syncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = Accent,
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.scale_hc_syncing), fontSize = 12.sp)
                                    } else {
                                        Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = Accent)
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (m.hcSynced) stringResource(R.string.scale_hc_synced) else stringResource(R.string.scale_hc_sync),
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                IconButton(onClick = { pendingDelete = m }) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = stringResource(R.string.scale_record_delete),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.scale_clear)) },
            text = { Text(stringResource(R.string.scale_clear_local_warning)) },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; vm.clearHistory() }) {
                    Text(stringResource(R.string.scale_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }

    // 详情
    detail?.let { m ->
        AlertDialog(
            onDismissRequest = { detail = null },
            title = { Text(stringResource(R.string.scale_record_details)) },
            text = { MeasurementDetail(m) },
            confirmButton = { TextButton(onClick = { detail = null }) { Text(stringResource(R.string.scale_record_close)) } },
        )
    }

    // 删除确认（已同步的记录询问是否一并删除 Health Connect 数据）
    pendingDelete?.let { m ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.scale_record_delete_title)) },
            text = {
                Column {
                    Text(
                        "${fmt.format(Date(m.timeMillis))} · ${String.format(Locale.US, "%.2f", m.weightKg)} kg",
                        color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (m.hcSynced) {
                            stringResource(R.string.scale_record_delete_hc_question)
                        } else {
                            stringResource(R.string.scale_record_delete_warning)
                        },
                        color = Dim, fontSize = 13.sp,
                    )
                }
            },
            confirmButton = {
                if (m.hcSynced) {
                    Row {
                        TextButton(onClick = {
                            vm.deleteMeasurement(m, alsoDeleteHc = false) { msg ->
                                scope.launch { snackbar.showSnackbar(msg) }
                            }
                            pendingDelete = null
                        }) { Text(stringResource(R.string.scale_record_delete_local)) }
                        Spacer(Modifier.width(4.dp))
                        TextButton(onClick = {
                            vm.deleteMeasurement(m, alsoDeleteHc = true) { msg ->
                                scope.launch { snackbar.showSnackbar(msg) }
                            }
                            pendingDelete = null
                        }) { Text(stringResource(R.string.scale_record_delete_hc), color = MaterialTheme.colorScheme.error) }
                    }
                } else {
                    TextButton(onClick = {
                        vm.deleteMeasurement(m, alsoDeleteHc = false) { msg ->
                            scope.launch { snackbar.showSnackbar(msg) }
                        }
                        pendingDelete = null
                    }) { Text(stringResource(R.string.scale_record_delete), color = MaterialTheme.colorScheme.error) }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.scale_record_cancel)) }
            },
        )
    }
}

@Composable
private fun MeasurementDetail(m: ScaleMeasurement) {
    val fmtFull = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US) }
    Column {
        DetailRow(stringResource(R.string.scale_record_time), fmtFull.format(Date(m.timeMillis)))
        DetailRow(stringResource(R.string.scale_metric_weight), String.format(Locale.US, "%.2f kg", m.weightKg))
        m.bodyFatPercent?.let { DetailRow(stringResource(R.string.scale_metric_fat), String.format(Locale.US, "%.1f %%", it)) }
        m.resistance?.let { DetailRow(stringResource(R.string.scale_metric_impedance), it.toString()) }
        m.heartRate?.let { DetailRow(stringResource(R.string.scale_metric_heart_rate), "$it bpm") }
        m.userId?.let { DetailRow(stringResource(R.string.scale_record_scale_user), it.toString()) }
        m.composition?.let { c ->
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.scale_metric_composition), color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            DetailRow("BMI", String.format(Locale.US, "%.1f", c.bmi))
            DetailRow(stringResource(R.string.scale_metric_fat), String.format(Locale.US, "%.1f %%", c.fatPercent))
            DetailRow(stringResource(R.string.scale_metric_muscle), String.format(Locale.US, "%.1f %%", c.musclePercent))
            DetailRow(stringResource(R.string.scale_metric_water), String.format(Locale.US, "%.1f %%", c.waterPercent))
            DetailRow(stringResource(R.string.scale_metric_protein), String.format(Locale.US, "%.1f %%", c.proteinPercent))
            DetailRow(stringResource(R.string.scale_metric_bone), String.format(Locale.US, "%.2f kg", c.boneKg))
            DetailRow(stringResource(R.string.scale_metric_visceral), c.visceralFat.toString())
            DetailRow(stringResource(R.string.scale_metric_bmr), String.format(Locale.US, "%.0f kcal", c.bmr))
            DetailRow(stringResource(R.string.scale_metric_age), "${c.bodyAge} 岁")
            DetailRow(stringResource(R.string.scale_metric_lean_mass), String.format(Locale.US, "%.2f kg", c.leanBodyMassKg))
            DetailRow(stringResource(R.string.scale_metric_fat_mass), String.format(Locale.US, "%.2f kg", c.fatMassKg))
        }
        DetailRow(stringResource(R.string.scale_record_protocol), "0x" + Integer.toHexString(m.protoVersion).uppercase(Locale.US) + " (${m.protoVersion})")
        DetailRow(stringResource(R.string.scale_record_raw_frame), m.rawHex)
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = Dim, fontSize = 12.sp, modifier = Modifier.width(88.dp))
        Text(value, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun DebugTab(ui: UiState, vm: ScaleViewModel) {
    var hex by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = hex, onValueChange = { hex = it },
                label = { Text(stringResource(R.string.scale_debug_hex_label), fontSize = 11.sp) },
                singleLine = true, modifier = Modifier.weight(1f),
            )
            Button(onClick = { vm.sendHex(hex) }) { Text(stringResource(R.string.scale_debug_send)) }
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.scale_debug_logs), color = Dim, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.small)) {
            LazyColumn(Modifier.fillMaxSize().padding(8.dp)) {
                items(ui.log) { line ->
                    Text(
                        line,
                        color = if (line.contains("收 ")) Accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }
    }
}
