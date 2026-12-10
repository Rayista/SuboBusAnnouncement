package org.rayista.subobus

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import org.rayista.subobus.share.ShareImportActivity
import org.rayista.subobus.i18n.LocalStrings
import org.rayista.subobus.i18n.stringsFor
import org.rayista.subobus.ui.MainScreen
import org.rayista.subobus.ui.RouteEditorScreen
import org.rayista.subobus.ui.RulesEditorScreen
import org.rayista.subobus.ui.SettingsScreen
import org.rayista.subobus.ui.SuboTheme
import org.rayista.subobus.ui.isDarkTheme
import org.rayista.subobus.vm.BusViewModel
import org.rayista.subobus.vm.RouteEditorViewModel
import java.io.File

class MainActivity : ComponentActivity() {

    // 页面状态放在 Activity 上，收到“分享导入”时可以强制回到主界面
    private var showSettings by mutableStateOf(false)
    private var editorOpen by mutableStateOf(false)
    private var rulesEditorOpen by mutableStateOf(false)
    private var rulesDraft by mutableStateOf("")

    // 报站状态放在 Application 里，界面退出后后台服务仍能继续报站
    private val vm: BusViewModel get() = (application as SuboApp).busVm
    private val editorVm: RouteEditorViewModel by viewModels()

    private val locationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.startLocation()
            startBackground()
        } else {
            vm.locationDenied()
        }
    }

    // Android 13+ 需要通知权限，否则前台服务的通知不会显示
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 拒绝也能继续用，只是通知栏看不到“报站 / 停止” */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val state = vm.uiState

            // 前台保持屏幕常亮（可在设置里关闭）
            DisposableEffect(state.keepScreenOn) {
                if (state.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            // 同一套配色同时提供亮色/暗色版本，暗色背景为纯黑
            val dark = isDarkTheme(state.themeMode, isSystemInDarkTheme())
            SuboTheme(paletteId = state.themePaletteId, dark = dark) {
              CompositionLocalProvider(LocalStrings provides stringsFor(state.language)) {
                BackHandler(enabled = showSettings && !editorOpen && !rulesEditorOpen) {
                    showSettings = false
                }

                if (rulesEditorOpen) {
                    RulesEditorScreen(
                        initialText = rulesDraft,
                        onBack = { rulesEditorOpen = false },
                        onSave = { text ->
                            vm.saveRulesText(text)
                            rulesEditorOpen = false
                        }
                    )
                } else if (editorOpen) {
                    RouteEditorScreen(
                        vm = editorVm,
                        onBack = { editorOpen = false },
                        onSaved = { route -> vm.refreshRoutes(route) },
                        onDeleted = { route ->
                            editorOpen = false
                            vm.refreshAfterDelete(route)
                        }
                    )
                } else if (showSettings) {
                    SettingsScreen(
                        state = state,
                        onBack = { showSettings = false },
                        onImportRoutesZip = { vm.importRoutesZip(it) },
                        onImportAudioZip = { vm.importAudioZip(it) },
                        onImportRules = { vm.importRules(it) },
                        onImportAllZip = { vm.importAllZip(it) },
                        onExportAll = { vm.exportAllData(it) },
                        onSelectRoute = {
                            vm.selectRoute(it)
                            showSettings = false
                        },
                        onEditRoute = { route ->
                            editorVm.open(route, false)
                            editorOpen = true
                        },
                        onNewRoute = {
                            editorVm.open("", true)
                            editorOpen = true
                        },
                        onLimitOverride = { vm.setLimitOverride(it) },
                        onManualLimit = { vm.setManualLimit(it) },
                        onOverspeedEnabled = { vm.setOverspeedEnabled(it) },
                        onOverspeedRepeat = { vm.setOverspeedRepeat(it) },
                        onOverspeedInterval = { vm.setOverspeedInterval(it) },
                        onSensitivityOverride = { vm.setSensitivityOverride(it) },
                        onArrivalSensitivity = { vm.setArrivalSensitivity(it) },
                        onOverlapSensitivity = { vm.setOverlapSensitivity(it) },
                        onDepartureSensitivity = { vm.setDepartureSensitivity(it) },
                        onDoubleTapOverwrite = { vm.setDoubleTapOverwrite(it) },
                        onRuleOverride = { vm.setRuleOverride(it) },
                        onRuleFlag = { type, enabled -> vm.setRuleEnabled(type, enabled) },
                        onEditRules = {
                            rulesDraft = vm.rulesEditorContent()
                            rulesEditorOpen = true
                        },
                        onSeparateChannels = { vm.setSeparateChannels(it) },
                        onThemeMode = { vm.setThemeMode(it) },
                        onThemePalette = { vm.setThemePalette(it) },
                        onOverlayEnabled = { vm.setOverlayEnabled(it) },
                        onKeepScreenOn = { vm.setKeepScreenOn(it) },
                        onHapticEnabled = { vm.setHapticEnabled(it) },
                        onLoudnessNormalization = { vm.setLoudnessNormalization(it) },
                        onLanguage = { vm.setLanguage(it) },
                        onBackgroundRun = { vm.setBackgroundRun(it) }
                    )
                } else {
                    MainScreen(
                        state = state,
                        onAnnounce = { vm.announce() },
                        onStop = { vm.stop() },
                        onRepeat = { vm.repeat() },
                        onSettings = { showSettings = true },
                        onDirection = { vm.toggleDirection() },
                        onKey = { vm.pressKey(it) },
                        onPrevStation = { vm.moveStation(-1) },
                        onNextStation = { vm.moveStation(1) },
                        onOverwriteLocation = { vm.overwriteStationLocation() }
                    )
                }
              }
            }
        }

        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            vm.startLocation()
            startBackground()
        } else {
            locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        handleShareIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    /**
     * 处理车机文件管理器“分享到”进来的文件。
     * 分享 Activity 已经把文件复制到缓存，这里只按入口类型调用对应的导入。
     */
    private fun handleShareIntent(intent: Intent?) {
        val path = intent?.getStringExtra(ShareImportActivity.EXTRA_FILE) ?: return
        val scope = intent.getStringExtra(ShareImportActivity.EXTRA_SCOPE)
            ?: ShareImportActivity.SCOPE_ALL

        // 去掉标记，避免旋转屏幕时重复导入
        intent.removeExtra(ShareImportActivity.EXTRA_FILE)
        intent.removeExtra(ShareImportActivity.EXTRA_SCOPE)

        showSettings = false
        editorOpen = false

        val uri = Uri.fromFile(File(path))
        when (scope) {
            ShareImportActivity.SCOPE_ROUTES -> vm.importRoutesZip(uri)
            ShareImportActivity.SCOPE_AUDIO -> vm.importAudioZip(uri)
            ShareImportActivity.SCOPE_RULES -> vm.importRules(uri)
            else -> vm.importAllZip(uri)
        }
    }

    override fun onStart() {
        super.onStart()
        // 回到前台就收起悬浮窗；开关打开时顺便把服务在前台拉起
        if (vm.uiState.overlayEnabled) {
            OverlayAnnouncementService.ensureStarted(this)
            OverlayAnnouncementService.hideWindow(this)
        }
    }

    override fun onStop() {
        super.onStop()
        // 退到后台且开了「后台显示悬浮窗」时才显示
        if (!isChangingConfigurations && vm.uiState.overlayEnabled) {
            OverlayAnnouncementService.showWindow(this)
        }
    }

    /** 启动前台服务，让 GPS 与自动报站在后台继续运行（设置里关掉通知时不起服务）。 */
    private fun startBackground() {
        if (!vm.uiState.backgroundRun) return
        AnnouncerService.start(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
