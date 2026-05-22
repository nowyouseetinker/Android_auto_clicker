package com.autoclicker.ui

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View

/**
 * 区域选择器 —— 全屏半透明覆盖层 + 可拖拽缩放的选框
 *
 * UI 结构：
 * ┌──────────────────────────────────┐
 * │                                  │
 * │  半透明遮罩层（80% 黑）            │
 * │                                  │
 * │       ┌─────────────────┐        │
 * │       │  ▫️ 选区 (透明)  │        │
 * │       │                 │        │
 * │       │  ┌─── 手柄 ──┐  │        │
 * │       │  │ 中心坐标   │  │        │
 * │       │  └───────────┘  │        │
 * │       └─────────────────┘        │
 * │                                  │
 * │   [确认区域]  [取消]             │
 * └──────────────────────────────────┘
 *
 * 交互：
 * - 拖动四角的圆点：自由缩放
 * - 拖动四条边的中点：单方向缩放
 * - 拖拽选框内部：整体移动选框
 * - 显示选框的坐标和宽高
 *
 * 边界：
 * - 最小尺寸 60×60 dp
 * - 不能超出屏幕范围
 */
class AreaSelectorView(context: Context) : View(context) {

    // ── 选框状态（全部 Float，避免与 Canvas/RectF 的 Int/Float 混合错误）──
    private var selLeft = 200f
    private var selTop = 400f
    private var selRight = 600f
    private var selBottom = 700f

    // ── 拖拽状态 ──
    private enum class DragMode { NONE, MOVE, RESIZE_TL, RESIZE_TR, RESIZE_BL, RESIZE_BR,
        RESIZE_T, RESIZE_B, RESIZE_L, RESIZE_R }
    private var dragMode = DragMode.NONE
    private var dragStartX = 0f
    private var dragStartY = 0f
    private var dragStartSel = RectF()

    // ── 句柄半径 ──
    private val handleRadius = dpToPx(14).toFloat()
    private val minSize = dpToPx(60).toFloat()

    // ── 监听器 ──
    private var onConfirm: ((Rect) -> Unit)? = null
    private var onCancel: (() -> Unit)? = null

    // ── 画笔 ──
    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#B0000000")
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF4CAF50")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF4CAF50")
        setShadowLayer(6f, 0f, 0f, Color.parseColor("#FF4CAF50"))
    }
    private val handleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
    }
    private val infoBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CC000000")
    }
    private val infoTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dpToPx(12).toFloat()
        textAlign = Paint.Align.CENTER
    }
    private val btnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF4CAF50")
    }
    private val btnCancelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF9E9E9E")
    }
    private val btnTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dpToPx(14).toFloat()
        textAlign = Paint.Align.CENTER
    }
    private val crosshairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#664CAF50")
        strokeWidth = 1f
        pathEffect = DashPathEffect(floatArrayOf(8f, 8f), 0f)
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()

        // 绘制半透明遮罩（使用 Path 抠出选框区域）
        val maskPath = Path().apply {
            addRect(0f, 0f, w, h, Path.Direction.CW)
            addRect(selLeft, selTop, selRight, selBottom, Path.Direction.CCW)
        }
        canvas.drawPath(maskPath, maskPaint)

        // 绘制选框边框
        canvas.drawRect(selLeft, selTop, selRight, selBottom, borderPaint)

        // 绘制十字准线（选框中心）
        val cx = (selLeft + selRight) / 2f
        val cy = (selTop + selBottom) / 2f
        canvas.drawLine(cx, selTop, cx, selBottom, crosshairPaint)
        canvas.drawLine(selLeft, cy, selRight, cy, crosshairPaint)

        // 绘制中心圆点
        canvas.drawCircle(cx, cy, dpToPx(4).toFloat(), handlePaint)

        // 绘制 8 个拖拽手柄
        drawHandle(canvas, selLeft, selTop)          // TL
        drawHandle(canvas, selRight, selTop)         // TR
        drawHandle(canvas, selLeft, selBottom)       // BL
        drawHandle(canvas, selRight, selBottom)      // BR
        drawHandle(canvas, (selLeft + selRight) / 2f, selTop)     // T
        drawHandle(canvas, (selLeft + selRight) / 2f, selBottom)  // B
        drawHandle(canvas, selLeft, (selTop + selBottom) / 2f)    // L
        drawHandle(canvas, selRight, (selTop + selBottom) / 2f)   // R

        // 信息面板（选框大小）
        val infoText = "(${selLeft.toInt()}, ${selTop.toInt()})  ${(selRight - selLeft).toInt()} × ${(selBottom - selTop).toInt()}"
        val infoWidth = infoTextPaint.measureText(infoText) + dpToPx(24).toFloat()
        val infoX = (w - infoWidth) / 2f
        val infoY = h - dpToPx(80).toFloat()

        canvas.drawRoundRect(
            infoX, infoY, infoX + infoWidth, infoY + dpToPx(36).toFloat(),
            dpToPx(8).toFloat(), dpToPx(8).toFloat(), infoBgPaint
        )
        canvas.drawText(infoText, w / 2f, infoY + dpToPx(24).toFloat(), infoTextPaint)

        // 底部按钮
        val btnWidth = dpToPx(120).toFloat()
        val btnHeight = dpToPx(40).toFloat()
        val btnY = h - dpToPx(36).toFloat()

        // 确认按钮
        val confirmX = w / 2f - btnWidth - dpToPx(8).toFloat()
        canvas.drawRoundRect(confirmX, btnY, confirmX + btnWidth, btnY + btnHeight,
            dpToPx(8).toFloat(), dpToPx(8).toFloat(), btnPaint)
        canvas.drawText("✅ 确认区域", confirmX + btnWidth / 2f, btnY + btnHeight / 2f + dpToPx(5).toFloat(), btnTextPaint)

        // 取消按钮
        val cancelX = w / 2f + dpToPx(8).toFloat()
        canvas.drawRoundRect(cancelX, btnY, cancelX + btnWidth, btnY + btnHeight,
            dpToPx(8).toFloat(), dpToPx(8).toFloat(), btnCancelPaint)
        canvas.drawText("✕ 取消", cancelX + btnWidth / 2f, btnY + btnHeight / 2f + dpToPx(5).toFloat(), btnTextPaint)
    }

    private fun drawHandle(canvas: Canvas, x: Float, y: Float) {
        canvas.drawCircle(x, y, handleRadius, handlePaint)
        canvas.drawCircle(x, y, handleRadius - dpToPx(3).toFloat(), handleFillPaint)
    }

    // ── 触摸事件 ──

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                dragMode = hitTest(x, y)
                if (dragMode != DragMode.NONE) {
                    dragStartX = x
                    dragStartY = y
                    dragStartSel.set(selLeft, selTop, selRight, selBottom)
                    return true
                }
                // 检查是否点击了底部按钮 —— 全部转为 Float 运算
                val btnWidth = dpToPx(120).toFloat()
                val btnHeight = dpToPx(40).toFloat()
                val btnY = height.toFloat() - dpToPx(36).toFloat()
                val confirmX = width.toFloat() / 2f - btnWidth - dpToPx(8).toFloat()
                val cancelX = width.toFloat() / 2f + dpToPx(8).toFloat()

                if (x in confirmX..(confirmX + btnWidth) && y in btnY..(btnY + btnHeight)) {
                    onConfirm?.invoke(Rect(selLeft.toInt(), selTop.toInt(), selRight.toInt(), selBottom.toInt()))
                    return true
                }
                if (x in cancelX..(cancelX + btnWidth) && y in btnY..(btnY + btnHeight)) {
                    onCancel?.invoke()
                    return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragMode != DragMode.NONE) {
                    val dx = x - dragStartX
                    val dy = y - dragStartY
                    applyDrag(dx, dy)
                    invalidate()
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragMode = DragMode.NONE
                invalidate()
            }
        }
        return super.onTouchEvent(event)
    }

    /**
     * 命中检测：判断触摸点落在哪个拖拽区域
     */
    private fun hitTest(x: Float, y: Float): DragMode {
        val hitRadius = handleRadius + dpToPx(8).toFloat()

        // 四角（优先级最高）
        if (distance(x, y, selLeft, selTop) < hitRadius) return DragMode.RESIZE_TL
        if (distance(x, y, selRight, selTop) < hitRadius) return DragMode.RESIZE_TR
        if (distance(x, y, selLeft, selBottom) < hitRadius) return DragMode.RESIZE_BL
        if (distance(x, y, selRight, selBottom) < hitRadius) return DragMode.RESIZE_BR

        // 四边中点
        if (distance(x, y, (selLeft + selRight) / 2f, selTop) < hitRadius) return DragMode.RESIZE_T
        if (distance(x, y, (selLeft + selRight) / 2f, selBottom) < hitRadius) return DragMode.RESIZE_B
        if (distance(x, y, selLeft, (selTop + selBottom) / 2f) < hitRadius) return DragMode.RESIZE_L
        if (distance(x, y, selRight, (selTop + selBottom) / 2f) < hitRadius) return DragMode.RESIZE_R

        // 选框内部 → 整体移动
        if (x in selLeft..selRight && y in selTop..selBottom) return DragMode.MOVE

        return DragMode.NONE
    }

    private fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        return kotlin.math.sqrt((x1 - x2) * (x1 - x2) + (y1 - y2) * (y1 - y2))
    }

    /**
     * 根据拖拽模式和偏移量应用变换，带边界约束
     */
    private fun applyDrag(dx: Float, dy: Float) {
        var l = dragStartSel.left
        var t = dragStartSel.top
        var r = dragStartSel.right
        var b = dragStartSel.bottom

        when (dragMode) {
            DragMode.MOVE -> {
                l += dx; r += dx
                t += dy; b += dy
            }
            DragMode.RESIZE_TL -> { l += dx; t += dy }
            DragMode.RESIZE_TR -> { r += dx; t += dy }
            DragMode.RESIZE_BL -> { l += dx; b += dy }
            DragMode.RESIZE_BR -> { r += dx; b += dy }
            DragMode.RESIZE_T -> { t += dy }
            DragMode.RESIZE_B -> { b += dy }
            DragMode.RESIZE_L -> { l += dx }
            DragMode.RESIZE_R -> { r += dx }
            DragMode.NONE -> return
        }

        // 确保最小尺寸（所有操作数均为 Float）
        if (r - l < minSize) {
            when (dragMode) {
                DragMode.RESIZE_L, DragMode.RESIZE_TL, DragMode.RESIZE_BL -> l = r - minSize
                DragMode.RESIZE_R, DragMode.RESIZE_TR, DragMode.RESIZE_BR -> r = l + minSize
                else -> { /* 其他模式不修正 */ }
            }
        }
        if (b - t < minSize) {
            when (dragMode) {
                DragMode.RESIZE_T, DragMode.RESIZE_TL, DragMode.RESIZE_TR -> t = b - minSize
                DragMode.RESIZE_B, DragMode.RESIZE_BL, DragMode.RESIZE_BR -> b = t + minSize
                else -> { /* 其他模式不修正 */ }
            }
        }

        // 边界约束（不能超出屏幕）—— 全部 Float
        val maxW = width.toFloat()
        val maxH = height.toFloat()
        l = l.coerceIn(0f, maxW)
        t = t.coerceIn(0f, maxH)
        r = r.coerceIn(0f, maxW)
        b = b.coerceIn(0f, maxH)

        // 再次确保最小尺寸（边界约束后可能又变了）
        if (r - l < minSize) {
            if (l == 0f) r = minSize else l = r - minSize
        }
        if (b - t < minSize) {
            if (t == 0f) b = minSize else t = b - minSize
        }

        selLeft = l
        selTop = t
        selRight = r
        selBottom = b
    }

    // ── 公共 API ──

    fun setOnConfirmListener(listener: (Rect) -> Unit) { onConfirm = listener }
    fun setOnCancelListener(listener: () -> Unit) { onCancel = listener }

    fun getSelectedArea(): Rect {
        return Rect(selLeft.toInt(), selTop.toInt(), selRight.toInt(), selBottom.toInt())
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * context.resources.displayMetrics.density).toInt()
    }
}
