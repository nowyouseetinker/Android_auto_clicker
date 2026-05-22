package com.autoclicker.ui

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View

/**
 * 悬浮控制面板 —— 可拖拽的半透明控制浮窗
 *
 * 布局（垂直排列）：
 * ┌──────────────────────┐
 * │ ═══ 拖拽条 ═══ [×]   │  ← 标题栏（拖拽手柄）
 * │                      │
 * │  [▶ 开始]  [■ 停止]   │  ← 核心控制按钮
 * │                      │
 * │  [⚙ 选择区域]        │  ← 设置/区域选择入口
 * │                      │
 * │  已点击: 0 次        │  ← 状态显示
 * │  区域: -             │
 * └──────────────────────┘
 *
 * 交互：
 * - 长按标题栏区域拖拽移动悬浮窗
 * - 点击按钮触发对应操作
 * - 边界碰撞检测（不超出屏幕）
 */
class ControlPanelView(context: Context) : View(context) {

    // ── 尺寸常量（Float，因为 Canvas / RectF 全都接受 Float）──
    private val panelWidth = dpToPx(180).toFloat()
    private val panelHeight = dpToPx(200).toFloat()
    private val titleBarHeight = dpToPx(32).toFloat()
    private val cornerRadius = dpToPx(12).toFloat()
    private val padding = dpToPx(12).toFloat()
    private val buttonHeight = dpToPx(40).toFloat()
    private val buttonSpacing = dpToPx(8).toFloat()

    // ── 状态 ──
    private var isClicking = false
    private var clickCount = 0
    private var areaInfo = "未选择"
    private var screenWidth = 1080f
    private var screenHeight = 1920f

    // ── 拖拽 ──
    private var isDragging = false
    private var dragOffsetX = 0f
    private var dragOffsetY = 0f
    private var panelX = 0f
    private var panelY = 0f

    // ── 按钮区域（相对坐标） ──
    private val startBtnRect = RectF()
    private val stopBtnRect = RectF()
    private val settingsBtnRect = RectF()
    private val closeBtnRect = RectF()

    // ── 监听器 ──
    private var onStartClick: (() -> Unit)? = null
    private var onStopClick: (() -> Unit)? = null
    private var onSettingsClick: (() -> Unit)? = null
    private var onCloseClick: (() -> Unit)? = null

    // ── 画笔 ──
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#DD1E1E1E")
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dpToPx(14).toFloat()
        textAlign = Paint.Align.CENTER
    }
    private val smallTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#A0FFFFFF")
        textSize = dpToPx(11).toFloat()
        textAlign = Paint.Align.CENTER
    }
    private val startBtnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF4CAF50")
    }
    private val stopBtnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFF44336")
    }
    private val settingsBtnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF607D8B")
    }
    private val closeBtnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#66FFFFFF")
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#40000000")
        setShadowLayer(dpToPx(4).toFloat(), 0f, dpToPx(2).toFloat(), Color.parseColor("#80000000"))
    }

    init {
        // 设置 View 的大小为悬浮窗大小
        setLayerType(LAYER_TYPE_SOFTWARE, null) // 阴影需要
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(panelWidth.toInt(), panelHeight.toInt())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()

        // 绘制阴影背景
        val bgRect = RectF(
            cornerRadius, cornerRadius,
            w - cornerRadius,
            h - cornerRadius
        )
        canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, bgPaint)

        // 绘制标题栏
        canvas.drawText("📌 自动连点器", w / 2f, titleBarHeight / 2f + dpToPx(5).toFloat(),
            Paint(textPaint).apply { textSize = dpToPx(13).toFloat() })

        // 关闭按钮 (右上角)
        closeBtnRect.set(
            w - dpToPx(28).toFloat(), dpToPx(4).toFloat(),
            w - dpToPx(4).toFloat(), dpToPx(28).toFloat()
        )
        canvas.drawRoundRect(closeBtnRect, dpToPx(8).toFloat(), dpToPx(8).toFloat(), closeBtnPaint)
        canvas.drawText("✕", closeBtnRect.centerX(), closeBtnRect.centerY() + dpToPx(5).toFloat(), smallTextPaint)

        // 分隔线
        val linePaint = Paint().apply { color = Color.parseColor("#33FFFFFF"); strokeWidth = 1f }
        canvas.drawLine(padding, titleBarHeight, w - padding, titleBarHeight, linePaint)

        // 开始 / 停止按钮（并排）
        val btnY = titleBarHeight + padding
        val btnWidth = (w - padding * 3f) / 2f

        // ▶ 开始
        startBtnRect.set(padding, btnY, padding + btnWidth, btnY + buttonHeight)
        canvas.drawRoundRect(startBtnRect, dpToPx(8).toFloat(), dpToPx(8).toFloat(), startBtnPaint)
        canvas.drawText("▶ 开始", startBtnRect.centerX(), startBtnRect.centerY() + dpToPx(5).toFloat(), textPaint)

        // ■ 停止
        stopBtnRect.set(padding + btnWidth + padding, btnY, w - padding, btnY + buttonHeight)
        canvas.drawRoundRect(stopBtnRect, dpToPx(8).toFloat(), dpToPx(8).toFloat(), stopBtnPaint)
        canvas.drawText("■ 停止", stopBtnRect.centerX(), stopBtnRect.centerY() + dpToPx(5).toFloat(), textPaint)

        // ⚙ 选择区域
        val settingsY = btnY + buttonHeight + buttonSpacing
        settingsBtnRect.set(padding, settingsY, w - padding, settingsY + buttonHeight)
        canvas.drawRoundRect(settingsBtnRect, dpToPx(8).toFloat(), dpToPx(8).toFloat(), settingsBtnPaint)
        canvas.drawText("⚙ 选择区域", settingsBtnRect.centerX(), settingsBtnRect.centerY() + dpToPx(5).toFloat(), textPaint)

        // 状态信息
        val statusY = settingsY + buttonHeight + padding
        canvas.drawText("已点击: $clickCount 次", w / 2f, statusY, smallTextPaint)
        canvas.drawText(areaInfo, w / 2f, statusY + dpToPx(16).toFloat(), smallTextPaint)

        // 点击中状态的指示圆点
        if (isClicking) {
            val indicatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FF4CAF50")
            }
            canvas.drawCircle(
                dpToPx(16).toFloat(),
                h - dpToPx(16).toFloat(),
                dpToPx(5).toFloat(),
                indicatorPaint
            )
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.rawX
        val y = event.rawY

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                // 判断是否在标题栏区域（允许拖拽）
                if (event.y < titleBarHeight + dpToPx(8).toFloat()
                    && !closeBtnRect.contains(event.x, event.y)) {
                    isDragging = true
                    dragOffsetX = x - panelX
                    dragOffsetY = y - panelY
                    return true
                }
                // 判断点击了哪个按钮
                if (startBtnRect.contains(event.x, event.y)) {
                    onStartClick?.invoke()
                    return true
                }
                if (stopBtnRect.contains(event.x, event.y)) {
                    onStopClick?.invoke()
                    return true
                }
                if (settingsBtnRect.contains(event.x, event.y)) {
                    onSettingsClick?.invoke()
                    return true
                }
                if (closeBtnRect.contains(event.x, event.y)) {
                    onCloseClick?.invoke()
                    return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (isDragging) {
                    // 更新位置并做边界检查
                    var newX = x - dragOffsetX
                    var newY = y - dragOffsetY

                    // 边界：不能超出屏幕
                    newX = newX.coerceIn(0f, screenWidth - panelWidth)
                    newY = newY.coerceIn(0f, screenHeight - panelHeight)

                    panelX = newX
                    panelY = newY

                    // 通过 LayoutParams 更新位置
                    val params = layoutParams as? android.view.WindowManager.LayoutParams
                    params?.let {
                        it.x = newX.toInt()
                        it.y = newY.toInt()
                        (context.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager)
                            ?.updateViewLayout(this@ControlPanelView, it)
                    }
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
            }
        }
        return super.onTouchEvent(event)
    }

    // ── 公共 API ──

    fun setOnStartClickListener(listener: () -> Unit) { onStartClick = listener }
    fun setOnStopClickListener(listener: () -> Unit) { onStopClick = listener }
    fun setOnSettingsClickListener(listener: () -> Unit) { onSettingsClick = listener }
    fun setOnCloseClickListener(listener: () -> Unit) { onCloseClick = listener }

    fun setClickingState(clicking: Boolean) {
        isClicking = clicking
        invalidate()
    }

    fun updateClickCount(count: Int) {
        clickCount = count
        postInvalidate()
    }

    fun setAreaInfo(info: String) {
        areaInfo = info
        postInvalidate()
    }

    fun setScreenBounds(width: Int, height: Int) {
        screenWidth = width.toFloat()
        screenHeight = height.toFloat()
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * context.resources.displayMetrics.density).toInt()
    }
}
