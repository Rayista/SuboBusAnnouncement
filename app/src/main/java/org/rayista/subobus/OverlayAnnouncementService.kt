package org.rayista.subobus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import org.rayista.subobus.i18n.LocalStrings
import org.rayista.subobus.i18n.stringsFor
import org.rayista.subobus.ui.OverlayPanel
import org.rayista.subobus.ui.SuboTheme
import org.rayista.subobus.ui.isDarkTheme
import kotlin.math.max

/**
 * 跨应用悬浮窗：用前台服务 + WindowManager(TYPE_APPLICATION_OVERLAY) + ComposeView。
 *
 * 悬浮窗只在 App 退到后台时由 [MainActivity] 调 [show] 拉起，回到前台调 [hide] 关闭。
 * 报站状态直接读 [SuboApp] 里的单例 ViewModel，按钮也直接调它的方法，
 * 所以和主界面永远是同一份数据。
 */
class OverlayAnnouncementService :
    Service(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry by lazy { LifecycleRegistry(this) }
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    private val store = ViewModelStore()
    override val viewModelStore: ViewModelStore get() = store

    private val savedStateController by lazy { SavedStateRegistryController.create(this) }
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private lateinit var windowManager: WindowManager
    private var overlayView: ComposeView? = null
    private var params: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED

        createChannel()
        startForegroundSafely()

        if (!Settings.canDrawOverlays(this)) {
            // 没有悬浮窗权限：安静退出，不崩溃
            stopSelf()
            return
        }
        instanceRunning = true
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW -> if (overlayView == null) attachOverlay()
            ACTION_HIDE -> detachOverlay()
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // 换语言/换深浅色时重建内容
        overlayView?.let { view ->
            view.setContent { OverlayContent() }
        }
    }

    override fun onDestroy() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        detachOverlay()
        instanceRunning = false
        store.clear()
        super.onDestroy()
    }

    private fun detachOverlay() {
        val view = overlayView ?: return
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: Exception) {
        }
        overlayView = null
        params = null
    }

    /* ---------------- 悬浮窗 ---------------- */

    private fun attachOverlay() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: run {
            stopSelf()
            return
        }

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OverlayAnnouncementService)
            setViewTreeViewModelStoreOwner(this@OverlayAnnouncementService)
            setViewTreeSavedStateRegistryOwner(this@OverlayAnnouncementService)
        }
        view.setContent { OverlayContent() }

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(96)
        }

        try {
            windowManager.addView(view, layoutParams)
        } catch (_: Exception) {
            // 权限被临时收回等异常：安全退出
            stopSelf()
            return
        }
        overlayView = view
        params = layoutParams
    }

    private fun moveWindow(dx: Float, dy: Float) {
        val p = params ?: return
        val view = overlayView ?: return
        val metrics = resources.displayMetrics
        val maxX = max(0, metrics.widthPixels - view.width)
        val maxY = max(0, metrics.heightPixels - view.height)
        p.x = (p.x + dx.toInt()).coerceIn(0, maxX)
        p.y = (p.y + dy.toInt()).coerceIn(0, maxY)
        try {
            windowManager.updateViewLayout(view, p)
        } catch (_: Exception) {
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    @Composable
    private fun OverlayContent() {
        val vm = (application as? SuboApp)?.busVm ?: return
        val state = vm.uiState
        val t = stringsFor(state.language)
        val dark = isDarkTheme(state.themeMode, isSystemInDarkTheme())
        // 悬浮窗大小：把整个内容按比例缩放（dp / sp 一起变），布局尺寸也跟着变
        val base = LocalDensity.current
        val scaled = Density(base.density * state.overlayScale, base.fontScale)
        SuboTheme(paletteId = state.themePaletteId, dark = dark) {
            CompositionLocalProvider(LocalStrings provides t, LocalDensity provides scaled) {
                OverlayPanel(
                    state = state,
                    t = t,
                    buttons = state.overlayButtons,
                    onAnnounce = { vm.announce() },
                    onStop = { vm.stop() },
                    onRepeat = { vm.repeat() },
                    onSettings = { openApp() },
                    onDirection = { vm.toggleDirection() },
                    onKey = { vm.pressKey(it) },
                    onPrev = { vm.moveStation(-1) },
                    onNext = { vm.moveStation(1) },
                    onClose = { stopSelf() },
                    onDrag = { dx, dy -> moveWindow(dx, dy) }
                )
            }
        }
    }

    /** 悬浮窗上的「设置」按钮：把 App 拉回前台（回到前台后悬浮窗会自动收起）。 */
    private fun openApp() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
        } catch (_: Exception) {
        }
    }

    /* ---------------- 前台通知 ---------------- */

    private fun startForegroundSafely() {
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            stringsFor((application as? SuboApp)?.busVm?.uiState?.language ?: "zh_cn").overlayChannel,
            NotificationManager.IMPORTANCE_MIN
        )
        channel.setShowBadge(false)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            this,
            REQUEST_OPEN,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            flags
        )
        val t = stringsFor((application as? SuboApp)?.busVm?.uiState?.language ?: "zh_cn")
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bus)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(t.overlayRunning)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    companion object {
        const val ACTION_SHOW = "org.rayista.subobus.overlay.SHOW"
        const val ACTION_HIDE = "org.rayista.subobus.overlay.HIDE"

        @Volatile
        private var instanceRunning = false

        private const val CHANNEL_ID = "subo_overlay"
        private const val NOTIFICATION_ID = 1002
        private const val REQUEST_OPEN = 21

        /** 在前台时先把服务拉起来（此时允许启动前台服务），之后才能安全地显示/隐藏窗口。 */
        fun ensureStarted(context: Context) {
            if (instanceRunning) return
            if (!Settings.canDrawOverlays(context)) return
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, OverlayAnnouncementService::class.java)
                )
            } catch (_: Exception) {
            }
        }

        /** App 退到后台：只发“显示”指令，避免在后台启动前台服务被系统拦截。 */
        fun showWindow(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            ensureStarted(context)
            try {
                context.startService(
                    Intent(context, OverlayAnnouncementService::class.java).setAction(ACTION_SHOW)
                )
            } catch (_: Exception) {
            }
        }

        fun hideWindow(context: Context) {
            if (!instanceRunning) return
            try {
                context.startService(
                    Intent(context, OverlayAnnouncementService::class.java).setAction(ACTION_HIDE)
                )
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, OverlayAnnouncementService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
