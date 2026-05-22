package com.autoclicker.manager

import android.os.Handler
import android.os.Looper
import android.util.Log
import com.autoclicker.service.AutoClickAccessibilityService
import com.autoclicker.service.FloatingWindowService
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * 点击管理器 —— 控制自动点击的循环逻辑
 *
 * 职责：
 * 1. 记录目标点击坐标
 * 2. 使用 Handler 定时循环触发点击
 * 3. 通过 AutoClickAccessibilityService.dispatchGesture 执行实际点击
 * 4. 统计点击次数并回调到 FloatingWindowService 更新 UI
 *
 * 工作流程：
 *   start(x, y, interval)
 *     └→ handler.postDelayed(runnable, interval)
 *           └→ performClick(x, y)
 *                 └→ dispatchGesture → callback
 *                       └→ handler.postDelayed(runnable, interval)  // 递归循环
 *
 *   stop()
 *     └→ handler.removeCallbacks(runnable)  // 终止循环
 */
class ClickManager(private val service: FloatingWindowService) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val isRunning = AtomicBoolean(false)
    private val clickCount = AtomicInteger(0)

    // 默认坐标（可在区域选择中更新）
    private var targetX = -1
    private var targetY = -1
    private var clickInterval = 5000L // 默认5秒

    private val clickRunnable = object : Runnable {
        override fun run() {
            if (!isRunning.get()) return

            val accService = AutoClickAccessibilityService.instance
            if (accService == null) {
                Log.w(TAG, "无障碍服务未连接，停止点击")
                stop()
                return
            }

            if (targetX < 0 || targetY < 0) {
                Log.w(TAG, "目标坐标未设置，停止点击")
                stop()
                return
            }

            accService.performClick(targetX, targetY) { success ->
                if (success && isRunning.get()) {
                    val count = clickCount.incrementAndGet()
                    service.onClickPerformed(count)
                    // 继续循环
                    mainHandler.postDelayed(this, clickInterval)
                } else if (!success) {
                    Log.e(TAG, "点击失败，可能被系统拦截")
                    // 仍然继续尝试
                    mainHandler.postDelayed(this, clickInterval)
                }
            }
        }
    }

    /**
     * 开始循环点击
     *
     * @param x 目标 X 坐标（可为 null 使用已有值）
     * @param y 目标 Y 坐标（可为 null 使用已有值）
     * @param intervalMs 点击间隔（毫秒）
     */
    fun start(x: Int?, y: Int?, intervalMs: Long) {
        x?.let { targetX = it }
        y?.let { targetY = it }
        clickInterval = intervalMs

        if (targetX < 0 || targetY < 0) {
            Log.e(TAG, "无法开始：未设置目标坐标")
            return
        }

        if (AutoClickAccessibilityService.instance == null) {
            Log.e(TAG, "无法开始：无障碍服务未连接")
            return
        }

        isRunning.set(true)
        clickCount.set(0)
        mainHandler.post(clickRunnable)
        Log.d(TAG, "开始连点: ($targetX, $targetY) 间隔=${intervalMs}ms")
    }

    /**
     * 停止循环点击
     */
    fun stop() {
        isRunning.set(false)
        mainHandler.removeCallbacks(clickRunnable)
        Log.d(TAG, "连点已停止，共点击 ${clickCount.get()} 次")
    }

    /**
     * 更新目标坐标（可在运行中动态修改）
     */
    fun updateTarget(x: Int, y: Int) {
        targetX = x
        targetY = y
    }

    /**
     * 更新点击间隔
     */
    fun updateInterval(intervalMs: Long) {
        clickInterval = intervalMs
        // 如果正在运行，重新调度
        if (isRunning.get()) {
            mainHandler.removeCallbacks(clickRunnable)
            mainHandler.post(clickRunnable)
        }
    }

    fun isActive(): Boolean = isRunning.get()
    fun getClickCount(): Int = clickCount.get()

    companion object {
        private const val TAG = "ClickManager"
    }
}
