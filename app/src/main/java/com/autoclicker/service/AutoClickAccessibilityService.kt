package com.autoclicker.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent

/**
 * 无障碍点击服务
 *
 * 核心职责：
 * 通过 AccessibilityService.dispatchGesture() 模拟手指点击操作。
 * 这是 Android 官方推荐的跨应用模拟点击方式（API 26+）。
 *
 * 工作流程：
 * 1. ClickManager 持有此服务的弱引用
 * 2. 每次点击时 ClickManager 调用 performClick(x, y)
 * 3. performClick 构造一个 Tap 手势并 dispatch
 * 4. 通过 GestureResultCallback 回调查看结果
 *
 * Android 16 / MIUI 注意：
 * - 此服务需要在「设置 → 无障碍 → 已安装应用」中启用
 * - Android 16 受限设置可能阻止侧载应用直接在此处显示
 * - 备选方案：通过 ADB 命令启用（详见 PermissionsGuideActivity）
 */
class AutoClickAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "无障碍服务已连接")
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 不需要处理具体事件，只用于手势派发
    }

    override fun onInterrupt() {
        Log.d(TAG, "无障碍服务被中断")
        instance = null
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "无障碍服务已销毁")
        instance = null
    }

    /**
     * 在目标坐标执行一次点击
     *
     * @param x 屏幕 x 坐标
     * @param y 屏幕 y 坐标
     * @param callback 点击完成后的回调
     */
    fun performClick(x: Int, y: Int, callback: ((Boolean) -> Unit)? = null) {
        // 构建点击手势：按下 + 抬起 = 一次 Tap
        val clickPath = Path().apply {
            moveTo(x.toFloat(), y.toFloat())
            lineTo(x.toFloat(), y.toFloat())
        }

        val clickGesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(clickPath, 0L, 50L)) // 50ms 按下
            .build()

        dispatchGesture(clickGesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                super.onCompleted(gestureDescription)
                Log.d(TAG, "点击成功: ($x, $y)")
                callback?.invoke(true)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                super.onCancelled(gestureDescription)
                Log.w(TAG, "点击被取消: ($x, $y)")
                callback?.invoke(false)
            }
        }, null)
    }

    /**
     * 检查服务是否正在运行
     */
    fun isRunning(): Boolean = instance != null

    companion object {
        private const val TAG = "AutoClickService"
        var instance: AutoClickAccessibilityService? = null
            private set
    }
}
