package org.rayista.subobus.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.rayista.subobus.R
import org.rayista.subobus.data.OverlayButton
import org.rayista.subobus.data.OVERLAY_BUTTON_IDS
import org.rayista.subobus.data.RULE_TYPES
import org.rayista.subobus.data.defaultRuleEnabled
import org.rayista.subobus.i18n.AppLanguage
import org.rayista.subobus.i18n.AppStrings
import org.rayista.subobus.i18n.LocalStrings
import org.rayista.subobus.vm.UiState
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private data class SettingsActions(
    val back: () -> Unit,
    val routesZip: (Uri) -> Unit,
    val audioZip: (Uri) -> Unit,
    val rules: (Uri) -> Unit,
    val allZip: (Uri) -> Unit,
    val exportAll: () -> Unit,
    val selectRoute: (String) -> Unit,
    val editRoute: (String) -> Unit,
    val newRoute: () -> Unit,
    val limitOverride: (Boolean) -> Unit,
    val manualLimit: (Int) -> Unit,
    val overspeedEnabled: (Boolean) -> Unit,
    val overspeedRepeat: (Int) -> Unit,
    val overspeedInterval: (Int) -> Unit,
    val sensitivityOverride: (Boolean) -> Unit,
    val arrivalSensitivity: (Int) -> Unit,
    val overlapSensitivity: (Int) -> Unit,
    val departureSensitivity: (Int) -> Unit,
    val doubleTapOverwrite: (Boolean) -> Unit,
    val ruleOverride: (Boolean) -> Unit,
    val ruleFlag: (String, Boolean) -> Unit,
    val editRules: () -> Unit,
    val separateChannels: (Boolean) -> Unit,
    val angleCheck: (Boolean) -> Unit,
    val overspeedDuration: (Int) -> Unit,
    val overlayScale: (Float) -> Unit,
    val overlayAlpha: (Float) -> Unit,
    val overlayButton: (String, Boolean) -> Unit,
    val themeMode: (String) -> Unit,
    val themePalette: (String) -> Unit,
    val overlayEnabled: (Boolean) -> Unit,
    val keepScreenOn: (Boolean) -> Unit,
    val hapticEnabled: (Boolean) -> Unit,
    val loudnessNormalization: (Boolean) -> Unit,
    val language: (String) -> Unit,
    val backgroundRun: (Boolean) -> Unit
)

private data class SettingsLaunchers(
    val pickRoutes: () -> Unit,
    val pickAudio: () -> Unit,
    val pickRules: () -> Unit,
    val pickAll: () -> Unit
)

@Composable
fun SettingsScreen(
    state: UiState,
    page: String,
    onPageChange: (String) -> Unit,
    onBack: () -> Unit,
    onImportRoutesZip: (Uri) -> Unit,
    onImportAudioZip: (Uri) -> Unit,
    onImportRules: (Uri) -> Unit,
    onImportAllZip: (Uri) -> Unit,
    onExportAll: (Uri) -> Unit,
    onSelectRoute: (String) -> Unit,
    onEditRoute: (String) -> Unit,
    onNewRoute: () -> Unit,
    onLimitOverride: (Boolean) -> Unit,
    onManualLimit: (Int) -> Unit,
    onOverspeedEnabled: (Boolean) -> Unit,
    onOverspeedRepeat: (Int) -> Unit,
    onOverspeedInterval: (Int) -> Unit,
    onSensitivityOverride: (Boolean) -> Unit,
    onArrivalSensitivity: (Int) -> Unit,
    onOverlapSensitivity: (Int) -> Unit,
    onDepartureSensitivity: (Int) -> Unit,
    onDoubleTapOverwrite: (Boolean) -> Unit,
    onRuleOverride: (Boolean) -> Unit,
    onRuleFlag: (String, Boolean) -> Unit,
    onEditRules: () -> Unit,
    onSeparateChannels: (Boolean) -> Unit,
    onAngleCheck: (Boolean) -> Unit,
    onOverspeedDuration: (Int) -> Unit,
    onOverlayScale: (Float) -> Unit,
    onOverlayAlpha: (Float) -> Unit,
    onOverlayButton: (String, Boolean) -> Unit,
    onThemeMode: (String) -> Unit,
    onThemePalette: (String) -> Unit,
    onOverlayEnabled: (Boolean) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onHapticEnabled: (Boolean) -> Unit,
    onLoudnessNormalization: (Boolean) -> Unit,
    onLanguage: (String) -> Unit,
    onBackgroundRun: (Boolean) -> Unit
) {
    val t = LocalStrings.current
    val context = LocalContext.current

    var langDialog by remember { mutableStateOf(false) }

    val routesPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportRoutesZip(uri)
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportAudioZip(uri)
    }
    val rulesPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportRules(uri)
    }
    val allPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportAllZip(uri)
    }
    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) onExportAll(uri)
    }
    val overlayPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        onOverlayEnabled(Settings.canDrawOverlays(context))
    }

    fun requestOverlay() {
        overlayPermission.launch(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
        )
    }

    fun changeOverlay(on: Boolean) {
        if (on && !Settings.canDrawOverlays(context)) requestOverlay() else onOverlayEnabled(on)
    }

    val actions = SettingsActions(
        back = onBack,
        routesZip = onImportRoutesZip,
        audioZip = onImportAudioZip,
        rules = onImportRules,
        allZip = onImportAllZip,
        exportAll = {
            val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm").format(LocalDateTime.now())
            exportPicker.launch("subo-backup-$stamp.zip")
        },
        selectRoute = onSelectRoute,
        editRoute = onEditRoute,
        newRoute = onNewRoute,
        limitOverride = onLimitOverride,
        manualLimit = onManualLimit,
        overspeedEnabled = onOverspeedEnabled,
        overspeedRepeat = onOverspeedRepeat,
        overspeedInterval = onOverspeedInterval,
        sensitivityOverride = onSensitivityOverride,
        arrivalSensitivity = onArrivalSensitivity,
        overlapSensitivity = onOverlapSensitivity,
        departureSensitivity = onDepartureSensitivity,
        doubleTapOverwrite = onDoubleTapOverwrite,
        ruleOverride = onRuleOverride,
        ruleFlag = onRuleFlag,
        editRules = onEditRules,
        separateChannels = onSeparateChannels,
        angleCheck = onAngleCheck,
        overspeedDuration = onOverspeedDuration,
        overlayScale = onOverlayScale,
        overlayAlpha = onOverlayAlpha,
        overlayButton = onOverlayButton,
        themeMode = onThemeMode,
        themePalette = onThemePalette,
        overlayEnabled = onOverlayEnabled,
        keepScreenOn = onKeepScreenOn,
        hapticEnabled = onHapticEnabled,
        loudnessNormalization = onLoudnessNormalization,
        language = onLanguage,
        backgroundRun = onBackgroundRun
    )

    val launchers = SettingsLaunchers(
        pickRoutes = { routesPicker.launch(arrayOf("*/*")) },
        pickAudio = { audioPicker.launch(arrayOf("*/*")) },
        pickRules = { rulesPicker.launch(arrayOf("*/*")) },
        pickAll = { allPicker.launch(arrayOf("*/*")) }
    )

    val cs = MaterialTheme.colorScheme

    // 主设置页 <-> 二级页（主题 / audiolist / 悬浮窗）之间用 MD3 Expressive shared axis X 过渡；
    // 容器自带不透明背景，避免交叉淡入淡出时露出窗口底色闪屏
    AnimatedContent(
        targetState = page,
        transitionSpec = { sharedAxisX(forward = targetState.isNotEmpty()) },
        label = "settingsPage",
        modifier = Modifier
            .fillMaxSize()
            .background(cs.surface)
    ) { current ->
        when (current) {
            "theme" -> ThemeSettingsScreen(
                state = state,
                onBack = { onPageChange("") },
                onMode = actions.themeMode,
                onPalette = actions.themePalette
            )

            "rules" -> RulesSettingsScreen(
                state = state,
                actions = actions,
                t = t,
                onBack = { onPageChange("") }
            )

            "overlay" -> OverlaySettingsScreen(
                state = state,
                actions = actions,
                t = t,
                onBack = { onPageChange("") },
                onOverlayChange = ::changeOverlay
            )

            else -> Column(Modifier.fillMaxSize().background(cs.surface)) {
                SettingsTopBar(t.settingsTitle, actions.back)

                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val landscape = maxWidth > maxHeight

                    if (landscape) {
                        // 横屏：左边设置项，右边线路选择 + 数据，减少滚动
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1.15f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                ThemeEntryGroup(state, t) { onPageChange("theme") }
                                GeneralGroup(state, actions, t, { langDialog = true }, { onPageChange("overlay") })
                                AnnounceGroup(state, actions, t, { onPageChange("rules") })
                                ExperimentalGroup(state, actions, t)
                            }
                            Column(
                                modifier = Modifier
                                    .weight(0.85f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                RouteGroup(state, actions)
                                DataGroup(launchers, actions, t)
                                FeedbackText(state.feedback)
                                Spacer(Modifier.height(24.dp))
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp)
                        ) {
                            Spacer(Modifier.height(4.dp))
                            ThemeEntryGroup(state, t) { onPageChange("theme") }
                            GeneralGroup(state, actions, t, { langDialog = true }, { onPageChange("overlay") })
                            AnnounceGroup(state, actions, t, { onPageChange("rules") })
                            ExperimentalGroup(state, actions, t)
                            RouteGroup(state, actions)
                            DataGroup(launchers, actions, t)
                            FeedbackText(state.feedback)
                            Spacer(Modifier.height(24.dp))
                        }
                    }
                }
            }
        }
    }

    if (langDialog) {
        AlertDialog(
            onDismissRequest = { langDialog = false },
            title = { Text(t.languageLabel) },
            text = {
                Column {
                    AppLanguage.entries.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    langDialog = false
                                    actions.language(item.id)
                                }
                                .padding(horizontal = 8.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                item.label,
                                color = if (item.id == state.language) {
                                    cs.primary
                                } else {
                                    cs.onSurface
                                },
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { langDialog = false }) { Text(t.cancel) }
            }
        )
    }
}

/* ---------------- 各分组 ---------------- */

@Composable
private fun ThemeEntryGroup(state: UiState, t: AppStrings, onOpen: () -> Unit) {
    SettingsGroup(title = t.themeTitle) {
        SettingsItem(
            index = 0,
            total = 1,
            iconPainter = painterResource(R.drawable.ic_group_theme),
            title = t.themeTitle,
            subtitle = themeSummary(state, t),
            onClick = onOpen
        ) { Chevron() }
    }
}

@Composable
private fun GeneralGroup(
    state: UiState,
    actions: SettingsActions,
    t: AppStrings,
    onOpenLanguage: () -> Unit,
    onOpenOverlay: () -> Unit
) {
    SettingsGroup(title = t.general) {
        var index = 0
        val total = 6
        SettingsItem(
            index = index++, total = total,
            icon = Icons.Default.Settings,
            title = t.keepScreenOn,
            onClick = { actions.keepScreenOn(!state.keepScreenOn) }
        ) {
            Switch(checked = state.keepScreenOn, onCheckedChange = actions.keepScreenOn)
        }
        SettingsItem(
            index = index++, total = total,
            icon = Icons.Default.Settings,
            title = t.haptic,
            onClick = { actions.hapticEnabled(!state.hapticEnabled) }
        ) {
            Switch(checked = state.hapticEnabled, onCheckedChange = actions.hapticEnabled)
        }
        SettingsItem(
            index = index++, total = total,
            icon = Icons.Default.Settings,
            title = t.loudness,
            onClick = { actions.loudnessNormalization(!state.loudnessNormalization) }
        ) {
            Switch(
                checked = state.loudnessNormalization,
                onCheckedChange = actions.loudnessNormalization
            )
        }
        SettingsItem(
            index = index++, total = total,
            icon = Icons.Default.Notifications,
            title = t.backgroundRun,
            onClick = { actions.backgroundRun(!state.backgroundRun) }
        ) {
            Switch(checked = state.backgroundRun, onCheckedChange = actions.backgroundRun)
        }
        SettingsItem(
            index = index++, total = total,
            iconPainter = painterResource(R.drawable.ic_mode_sync),
            title = t.overlayPageTitle,
            subtitle = if (state.overlayEnabled) t.overlayRunning else null,
            note = t.overlayHint,
            onClick = onOpenOverlay
        ) { Chevron() }
        SettingsItem(
            index = index++, total = total,
            icon = Icons.Default.Settings,
            title = t.languageLabel,
            subtitle = AppLanguage.fromId(state.language).label,
            onClick = onOpenLanguage
        ) { Chevron() }
    }
}

@Composable
private fun AnnounceGroup(
    state: UiState,
    actions: SettingsActions,
    t: AppStrings,
    onOpenRules: () -> Unit
) {
    SettingsGroup(title = t.announceSettings) {
        var total = 2
        if (state.limitOverride) total++
        if (state.overspeedEnabled) total += 3
        total++
        if (state.sensitivityOverride) total += 3
        total++

        var index = 0
        SettingsItem(
            index = index++, total = total,
            icon = Icons.Default.Notifications,
            title = t.limitOverride,
            onClick = { actions.limitOverride(!state.limitOverride) }
        ) {
            Switch(checked = state.limitOverride, onCheckedChange = actions.limitOverride)
        }
        if (state.limitOverride) {
            SettingsItem(index = index++, total = total, title = t.manualLimit) {
                NumberTrailing(state.manualLimit, t.kmh, actions.manualLimit)
            }
        }
        SettingsItem(
            index = index++, total = total,
            title = t.overspeed,
            onClick = { actions.overspeedEnabled(!state.overspeedEnabled) }
        ) {
            Switch(checked = state.overspeedEnabled, onCheckedChange = actions.overspeedEnabled)
        }
        if (state.overspeedEnabled) {
            SettingsItem(index = index++, total = total, title = t.overspeedRepeat) {
                NumberTrailing(state.overspeedRepeat, t.timesUnit, actions.overspeedRepeat, max = 20)
            }
            SettingsItem(index = index++, total = total, title = t.overspeedInterval) {
                NumberTrailing(state.overspeedInterval, t.secondUnit, actions.overspeedInterval)
            }
            SettingsItem(index = index++, total = total, title = t.overspeedDuration) {
                NumberTrailing(state.overspeedDuration, t.secondUnit, actions.overspeedDuration)
            }
        }
        SettingsItem(
            index = index++, total = total,
            title = t.sensitivityOverride,
            onClick = { actions.sensitivityOverride(!state.sensitivityOverride) }
        ) {
            Switch(
                checked = state.sensitivityOverride,
                onCheckedChange = actions.sensitivityOverride
            )
        }
        if (state.sensitivityOverride) {
            SettingsItem(index = index++, total = total, title = t.arrivalSensitivity) {
                NumberTrailing(state.arrivalSensitivity, t.meterUnit, actions.arrivalSensitivity)
            }
            SettingsItem(index = index++, total = total, title = t.overlapSensitivity) {
                NumberTrailing(state.overlapSensitivity, t.meterUnit, actions.overlapSensitivity)
            }
            SettingsItem(index = index++, total = total, title = t.departureSensitivity) {
                NumberTrailing(state.departureSensitivity, t.meterUnit, actions.departureSensitivity)
            }
        }
        SettingsItem(
            index = index++, total = total,
            icon = Icons.Default.List,
            title = t.rulesOverride,
            note = t.rulesHint,
            onClick = onOpenRules
        ) { Chevron() }
    }
}

@Composable
private fun ExperimentalGroup(state: UiState, actions: SettingsActions, t: AppStrings) {
    SettingsGroup(title = t.experimental) {
        SettingsItem(
            index = 0, total = 3,
            icon = Icons.Default.Build,
            title = t.separateChannels,
            note = t.separateChannelsHint,
            onClick = { actions.separateChannels(!state.separateChannels) }
        ) {
            Switch(
                checked = state.separateChannels,
                onCheckedChange = actions.separateChannels
            )
        }
        SettingsItem(
            index = 1, total = 3,
            icon = Icons.Default.Build,
            title = t.angleCheck,
            note = t.angleCheckHint,
            onClick = { actions.angleCheck(!state.angleCheck) }
        ) {
            Switch(
                checked = state.angleCheck,
                onCheckedChange = actions.angleCheck
            )
        }
        SettingsItem(
            index = 2, total = 3,
            icon = Icons.Default.Build,
            title = t.doubleTap,
            note = t.doubleTapHint,
            onClick = { actions.doubleTapOverwrite(!state.doubleTapOverwrite) }
        ) {
            Switch(
                checked = state.doubleTapOverwrite,
                onCheckedChange = actions.doubleTapOverwrite
            )
        }
    }
}

@Composable
private fun DataGroup(launchers: SettingsLaunchers, actions: SettingsActions, t: AppStrings) {
    SettingsGroup(title = t.dataTitle) {
        SettingsItem(
            index = 0, total = 5,
            icon = Icons.Default.Share,
            title = t.importAll,
            onClick = launchers.pickAll
        ) { Chevron() }
        SettingsItem(index = 1, total = 5, title = t.importRoutes, onClick = launchers.pickRoutes) {
            Chevron()
        }
        SettingsItem(index = 2, total = 5, title = t.importAudio, onClick = launchers.pickAudio) {
            Chevron()
        }
        SettingsItem(index = 3, total = 5, title = t.importRules, onClick = launchers.pickRules) {
            Chevron()
        }
        SettingsItem(
            index = 4, total = 5,
            title = t.exportAll,
            note = t.dataHint,
            onClick = actions.exportAll
        ) { Chevron() }
    }
}

@Composable
private fun RouteGroup(state: UiState, actions: SettingsActions) {
    val cs = MaterialTheme.colorScheme
    val t = LocalStrings.current

    SettingsGroup(title = t.routeTitle) {
        Surface(
            shape = segmentShape(0, 3),
            color = cs.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            RouteSearch(state, actions.selectRoute, Modifier.padding(12.dp))
        }
        SettingsItem(
            index = 1, total = 3,
            icon = Icons.Default.List,
            title = t.newRoute,
            onClick = actions.newRoute
        ) { Chevron() }
        SettingsItem(
            index = 2, total = 3,
            title = t.editRoute,
            onClick = if (state.route.isNotBlank()) {
                { actions.editRoute(state.route) }
            } else {
                null
            }
        ) { Chevron() }
    }
}

@Composable
private fun RouteSearch(state: UiState, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val t = LocalStrings.current
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf(state.route) }

    LaunchedEffect(state.route) {
        if (!expanded) query = state.route
    }

    val keyword = query.trim()
    val filtered = if (keyword.isBlank()) {
        state.routes
    } else {
        state.routes.filter { it.contains(keyword, ignoreCase = true) }
    }

    Column(modifier) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                expanded = true
            },
            label = { Text(t.routeSearchLabel) },
            placeholder = { Text(t.routePlaceholder) },
            trailingIcon = {
                IconButton(onClick = { expanded = !expanded }) {
                    Text("▼", color = cs.onSurfaceVariant, fontSize = 12.sp)
                }
            },
            singleLine = true,
            textStyle = TextStyle(color = cs.onSurface, fontSize = 16.sp),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (keyword.isNotBlank()) {
                        filtered.firstOrNull()?.let { route ->
                            query = route
                            expanded = false
                            onSelect(route)
                        }
                    }
                }
            ),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedTextColor = cs.onSurface,
                focusedTextColor = cs.onSurface,
                cursorColor = cs.primary,
                unfocusedBorderColor = cs.outline,
                focusedBorderColor = cs.primary,
                unfocusedLabelColor = cs.onSurfaceVariant,
                focusedLabelColor = cs.primary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp)
                    .padding(top = 6.dp)
                    .background(cs.surfaceContainerHigh, MaterialTheme.shapes.small)
            ) {
                if (filtered.isEmpty()) {
                    Text(
                        t.noMatch,
                        color = cs.onSurfaceVariant,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                } else {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        filtered.forEach { route ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        query = route
                                        expanded = false
                                        onSelect(route)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = if (route == state.route) {
                                        routeLabel(route, t) + t.currentMark
                                    } else {
                                        routeLabel(route, t)
                                    },
                                    color = cs.onSurface,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ---------------- 覆写 audiolist.csv 二级页 ---------------- */

@Composable
private fun RulesSettingsScreen(
    state: UiState,
    actions: SettingsActions,
    t: AppStrings,
    onBack: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(cs.surface)) {
        SettingsTopBar(t.rulesOverride, onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            SettingsGroup(title = t.announceSettings) {
                SettingsItem(
                    index = 0,
                    total = 1,
                    title = t.rulesOverride,
                    note = t.rulesHint,
                    onClick = { actions.ruleOverride(!state.ruleOverride) }
                ) {
                    Switch(checked = state.ruleOverride, onCheckedChange = actions.ruleOverride)
                }
            }
            if (state.ruleOverride) {
                SettingsGroup(title = t.rulesTitle) {
                    RULE_TYPES.forEachIndexed { idx, type ->
                        val checked = state.ruleFlags[type] ?: defaultRuleEnabled(type)
                        SettingsItem(
                            index = idx,
                            total = RULE_TYPES.size,
                            title = t.ruleLabel(type),
                            compact = true,
                            onClick = { actions.ruleFlag(type, !checked) }
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { actions.ruleFlag(type, it) }
                            )
                        }
                    }
                }
            }
            SettingsGroup(title = null) {
                SettingsItem(
                    index = 0,
                    total = 1,
                    title = t.editRules,
                    onClick = actions.editRules
                ) { Chevron() }
                Spacer(Modifier.height(6.dp))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/* ---------------- 悬浮窗二级页 ---------------- */

@Composable
private fun OverlaySettingsScreen(
    state: UiState,
    actions: SettingsActions,
    t: AppStrings,
    onBack: () -> Unit,
    onOverlayChange: (Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(cs.surface)) {
        SettingsTopBar(t.overlayPageTitle, onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            SettingsGroup(title = t.overlayPageTitle) {
                SettingsItem(
                    index = 0,
                    total = 1,
                    iconPainter = painterResource(R.drawable.ic_mode_sync),
                    title = t.overlayToggle,
                    note = t.overlayHint,
                    onClick = { onOverlayChange(!state.overlayEnabled) }
                ) {
                    Switch(
                        checked = state.overlayEnabled,
                        onCheckedChange = onOverlayChange
                    )
                }
            }
            PercentSliderCard(
                title = t.overlayScaleTitle,
                value = state.overlayScale,
                onChange = actions.overlayScale,
                resetLabel = t.overlayScaleReset,
                hapticEnabled = state.hapticEnabled,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            PercentSliderCard(
                title = t.overlayAlphaTitle,
                value = state.overlayAlpha,
                onChange = actions.overlayAlpha,
                resetLabel = t.overlayScaleReset,
                hapticEnabled = state.hapticEnabled,
                minValue = 0.10f,
                maxValue = 1.00f,
                modifier = Modifier.padding(bottom = 20.dp)
            )
            SettingsGroup(title = t.overlayButtonsTitle) {
                OVERLAY_BUTTON_IDS.forEachIndexed { idx, id ->
                    val checked = id in state.overlayButtons
                    SettingsItem(
                        index = idx,
                        total = OVERLAY_BUTTON_IDS.size,
                        title = overlayButtonLabel(id, t),
                        compact = true,
                        onClick = { actions.overlayButton(id, !checked) }
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { actions.overlayButton(id, it) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun overlayButtonLabel(id: String, t: AppStrings): String = when (id) {
    OverlayButton.ANNOUNCE -> t.announce
    OverlayButton.STOP -> t.stopPlayback
    OverlayButton.REPEAT -> t.repeat
    OverlayButton.SETTINGS -> t.settings
    OverlayButton.DIRECTION -> t.directionSwitch
    OverlayButton.KEYPAD -> t.keypad
    OverlayButton.PREV -> t.prevStation
    OverlayButton.NEXT -> t.nextStation
    else -> id
}

/* ---------------- 主题二级页 ---------------- */

@Composable
private fun ThemeSettingsScreen(
    state: UiState,
    onBack: () -> Unit,
    onMode: (String) -> Unit,
    onPalette: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val t = LocalStrings.current

    Column(Modifier.fillMaxSize().background(cs.surface)) {
        SettingsTopBar(t.themeTitle, onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            ConnectedModeToggle(state.themeMode, onMode, t)
            Spacer(Modifier.height(20.dp))

            // 8 套配色亮/暗通用，暗色统一纯黑
            PaletteGroup(
                title = t.themeTitle,
                selectedId = state.themePaletteId,
                onSelect = onPalette,
                t = t
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** MD3 Expressive 风格的连接按钮组：三段连成药丸，选中段填充并展开文字。 */
@Composable
private fun ConnectedModeToggle(mode: String, onChange: (String) -> Unit, t: AppStrings) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(50))
            .background(cs.surfaceContainerHigh)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModeSegment(
            modifier = Modifier.weight(1f),
            selected = mode == "light",
            icon = painterResource(R.drawable.ic_mode_light),
            label = t.modeLight,
            onClick = { onChange("light") }
        )
        ModeSegment(
            modifier = Modifier.weight(1f),
            selected = mode == "dark",
            icon = painterResource(R.drawable.ic_mode_dark),
            label = t.modeDark,
            onClick = { onChange("dark") }
        )
        ModeSegment(
            modifier = Modifier.weight(1f),
            selected = mode == "system",
            icon = painterResource(R.drawable.ic_mode_sync),
            label = t.modeSystem,
            onClick = { onChange("system") }
        )
    }
}

@Composable
private fun ModeSegment(
    modifier: Modifier,
    selected: Boolean,
    icon: Painter,
    label: String,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (selected) cs.primary else Color.Transparent,
        label = "segmentBackground"
    )
    val contentColor = if (selected) cs.onPrimary else cs.onSurfaceVariant

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(20.dp))
            if (selected) {
                Spacer(Modifier.width(8.dp))
                Text(
                    label,
                    color = contentColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PaletteGroup(
    title: String,
    selectedId: String,
    onSelect: (String) -> Unit,
    t: AppStrings
) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Text(
            title,
            color = cs.primary,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = cs.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            // 两行四列，正好 8 套
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp)) {
                appPalettes.chunked(4).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        row.forEach { palette ->
                            PaletteSwatch(
                                palette = palette,
                                selected = palette.id == selectedId,
                                label = paletteLabel(palette.id, t),
                                onSelect = { onSelect(palette.id) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun PaletteSwatch(
    palette: AppPalette,
    selected: Boolean,
    label: String,
    onSelect: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp)) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(palette.seed)
                .clickable(onClick = onSelect),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Text("✓", color = Color.White, fontSize = 18.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            color = if (selected) cs.primary else cs.onSurfaceVariant,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/* ---------------- 通用组件 ---------------- */

@Composable
private fun SettingsTopBar(title: String, onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Default.ArrowBack, contentDescription = null, tint = cs.onSurface)
        }
        Text(
            text = title,
            color = cs.onSurface,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}

@Composable
private fun SettingsGroup(title: String?, content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        if (title != null) {
            Text(
                text = title,
                color = cs.primary,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
    }
}

/** 分段圆角：单项 / 首项 / 中间项 / 末项各不同。 */
private fun segmentShape(index: Int, total: Int): RoundedCornerShape = when {
    total <= 1 -> RoundedCornerShape(16.dp)
    index <= 0 -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    index >= total - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
    else -> RoundedCornerShape(4.dp)
}

@Composable
private fun SettingsItem(
    index: Int,
    total: Int,
    title: String,
    subtitle: String? = null,
    note: String? = null,
    icon: ImageVector? = null,
    iconPainter: Painter? = null,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    val shape = segmentShape(index, total)

    val body: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (compact) 8.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                iconPainter != null -> {
                    Icon(
                        iconPainter,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                }

                icon != null -> {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title, color = cs.onSurface, style = MaterialTheme.typography.titleMedium)
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        subtitle,
                        color = cs.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        if (onClick != null) {
            Surface(
                onClick = onClick,
                shape = shape,
                color = cs.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) { body() }
        } else {
            Surface(
                shape = shape,
                color = cs.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) { body() }
        }
        // 说明文字放在卡片外，避免被卡片行高截断
        if (!note.isNullOrBlank()) {
            Text(
                text = note,
                color = cs.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 4.dp)
            )
        }
    }
}

@Composable
private fun Chevron() {
    Icon(
        Icons.Default.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(24.dp)
    )
}

@Composable
private fun NumberTrailing(
    value: Int,
    unit: String,
    onChange: (Int) -> Unit,
    max: Int = 999
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { raw ->
                val digits = raw.filter { it.isDigit() }.take(3)
                text = digits
                digits.toIntOrNull()?.let { if (it in 1..max) onChange(it) }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = TextStyle(color = cs.onSurface, fontSize = 15.sp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedTextColor = cs.onSurface,
                focusedTextColor = cs.onSurface,
                cursorColor = cs.primary,
                unfocusedBorderColor = cs.outline,
                focusedBorderColor = cs.primary
            ),
            modifier = Modifier.width(84.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(unit, color = cs.onSurfaceVariant, fontSize = 13.sp)
    }
}

@Composable
private fun FeedbackText(message: String) {
    Text(
        text = message,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(12.dp))
            .padding(12.dp)
    )
}

/* ---------------- 文案映射 ---------------- */

private fun paletteLabel(id: String, t: AppStrings): String = when (id) {
    "blue" -> t.themeSkyBlue
    "teal" -> t.themeTeal
    "green" -> t.themeForest
    "amber" -> t.themeAmber
    "orange" -> t.themeOrange
    "rose" -> t.themeRose
    "violet" -> t.themeViolet
    "slate" -> t.themeSlate
    else -> id
}

/** 主题入口右侧摘要：当前模式 + 选中的配色。 */
private fun themeSummary(state: UiState, t: AppStrings): String {
    val mode = when (state.themeMode) {
        "light" -> t.modeLight
        "dark" -> t.modeDark
        else -> t.modeSystem
    }
    return "$mode · ${paletteLabel(state.themePaletteId, t)}"
}
