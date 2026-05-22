package com.autoclicker.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import com.autoclicker.MainActivity
import com.autoclicker.R
import com.autoclicker.manager.ClickManager
import com.autoclicker.ui.AreaSelectorView
import com.autoclicker.ui.ControlPanelView

/**
 * 悬浮窗前台服务
 *
 * 职责：
 * 1. 管理悬浮控制面板 (ControlPanelView) 的创建、显示与销毁
 * 2. 管理区域选择器 (AreaSelectorView) 的弹出与收回
 * 3. 将用户操作转发给 ClickManager
 * 4. 通过前台服务通知保活
 */
class FloatingWindowService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var controlPanel: ControlPanelView
    private var areaSelector: AreaSelectorView? = null
    private val clickManager: ClickManager by lazy { ClickManager(this) }

    // 已确认的选区坐标（用户确认后持久化，关闭选择器后仍保留）
    private var confirmedArea: Rect? = null

    // 默认点击间隔：5 秒
    private val clickInterval = 5000L

    // 控制面板的 WindowManager 参数
    private val controlPanelParams by lazy {
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                    or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100
            y = 200
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForegroundNotification()
        initControlPanel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // 如果服务已重启但 view 未创建，重新初始化
        if (!::controlPanel.isInitialized) {
            initControlPanel()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        clickManager.stop()
        removeAreaSelector()
        if (::controlPanel.isInitialized) {
            windowManager.removeView(controlPanel)
        }
        isRunning = false
        super.onDestroy()
    }

    // ──────────────────────────────────────────────
    // 前台服务通知
    // ──────────────────────────────────────────────

    private fun startForegroundNotification() {
        val channelId = "autoclicker_service"
        val channel = NotificationChannel(
            channelId,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
        }

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)

        // FLAG_IMMUTABLE needs API 31+; on older APIs use MUTABLE or just UPDATE_CURRENT
        val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        val notification = Notification.Builder(this, channelId)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 0,
                    Intent(this, MainActivity::class.java),
                    pendingIntentFlags
                )
            )
            .build()

        startForeground(1001, notification)
    }

    // ──────────────────────────────────────────────
    // 控制面板初始化
    // ──────────────────────────────────────────────

    private fun initControlPanel() {
        controlPanel = ControlPanelView(this).apply {
            setOnStartClickListener { onStartClick() }
            setOnStopClickListener { onStopClick() }
            setOnSettingsClickListener { toggleAreaSelector() }
            setOnCloseClickListener { stopSelf() }
        }

        // 获取屏幕尺寸用于边界计算
        val display = windowManager.defaultDisplay
        val screenSize = Point()
        display.getRealSize(screenSize)
        controlPanel.setScreenBounds(screenSize.x, screenSize.y)

        windowManager.addView(controlPanel, controlPanelParams)
        isRunning = true
    }

    // ──────────────────────────────────────────────
    // 点击控制
    // ──────────────────────────────────────────────

    private fun onStartClick() {
        // 优先使用当前打开的选区，其次使用已确认的选区
        val area = areaSelector?.getSelectedArea() ?: confirmedArea
        if (area != null) {
            val centerX = area.left + area.width() / 2
            val centerY = area.top + area.height() / 2
            clickManager.start(centerX, centerY, clickInterval)
            controlPanel.setClickingState(true)
            controlPanel.updateClickCount(0)
            // 如果选区选择器还开着，自动关闭
            removeAreaSelector()
        }
        // 没有选区时什么也不做（ClickManager.start 内部会 log 警告）
    }

    private fun onStopClick() {
        clickManager.stop()
        controlPanel.setClickingState(false)
    }

    /**
     * 由 ClickManager 回调更新点击计数
     */
    fun onClickPerformed(count: Int) {
        controlPanel.updateClickCount(count)
    }

    // ──────────────────────────────────────────────
    // 区域选择器
    // ──────────────────────────────────────────────

    private fun toggleAreaSelector() {
        if (areaSelector != null) {
            removeAreaSelector()
        } else {
            showAreaSelector()
        }
    }

    private fun showAreaSelector() {
        if (areaSelector != null) return

        val display = windowManager.defaultDisplay
        val screenSize = Point()
        display.getRealSize(screenSize)

        val selector = AreaSelectorView(this).apply {
            setOnConfirmListener { area ->
                // 持久化保存确认的坐标（即使关闭选择器也不会丢失）
                confirmedArea = area
                controlPanel.setAreaInfo(
                    "区域: ${area.left},${area.top} ${area.width()}×${area.height()}"
                )
                // 确认后自动关闭选择器
                removeAreaSelector()
            }
            setOnCancelListener { removeAreaSelector() }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }

        windowManager.addView(selector, params)
        areaSelector = selector
    }

    private fun removeAreaSelector() {
        areaSelector?.let {
            windowManager.removeView(it)
            areaSelector = null
        }
    }

    companion object {
        var isRunning = false
            private set
    }
}
