package org.wifibridge.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/**
 * Decorative, real-state-aware visualization: upstream → Android → Windows.
 * It is not a claim that Windows has Internet until the HTTPS proxy is on.
 */
internal class SignalPathView(context: Context) : View(context) {
    var localActive = false
        set(value) { field = value; invalidate() }
    var proxyActive = false
        set(value) { field = value; invalidate() }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), BridgeUi.dp(context, 126))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val centerY = BridgeUi.dp(context, 57).toFloat()
        val x1 = w * .16f
        val x2 = w * .50f
        val x3 = w * .84f
        val r = BridgeUi.dp(context, 27).toFloat()

        drawPath(canvas, x1 + r, x2 - r, centerY, localActive)
        drawPath(canvas, x2 + r, x3 - r, centerY, proxyActive)

        drawNode(canvas, x1, centerY, r, BridgeUi.CYAN)
        drawNode(canvas, x2, centerY, r, BridgeUi.MINT)
        drawNode(canvas, x3, centerY, r, BridgeUi.VIOLET)

        // Radio waves for router
        p.style = Paint.Style.STROKE
        p.color = BridgeUi.CYAN
        p.strokeWidth = BridgeUi.dp(context, 2).toFloat()
        p.pathEffect = null
        val radioX = x1
        canvas.drawArc(RectF(radioX - 13f, centerY - 14f, radioX + 13f, centerY + 12f), 213f, 114f, false, p)
        canvas.drawArc(RectF(radioX - 7f, centerY - 7f, radioX + 7f, centerY + 8f), 215f, 110f, false, p)
        p.style = Paint.Style.FILL
        canvas.drawCircle(x1, centerY + BridgeUi.dp(context, 8), BridgeUi.dp(context, 2).toFloat(), p)

        // Android phone outline
        p.color = BridgeUi.MINT
        p.style = Paint.Style.STROKE
        p.strokeWidth = BridgeUi.dp(context, 2).toFloat()
        val phW = BridgeUi.dp(context, 18).toFloat()
        val phH = BridgeUi.dp(context, 28).toFloat()
        canvas.drawRoundRect(
            RectF(x2 - phW / 2, centerY - phH / 2, x2 + phW / 2, centerY + phH / 2),
            4f, 4f, p
        )
        p.style = Paint.Style.FILL
        canvas.drawCircle(x2, centerY + phH / 2 - BridgeUi.dp(context, 4), 1.3f, p)

        // Windows laptop outline
        p.color = BridgeUi.VIOLET
        p.style = Paint.Style.STROKE
        p.strokeWidth = BridgeUi.dp(context, 2).toFloat()
        canvas.drawRoundRect(
            RectF(x3 - BridgeUi.dp(context, 13), centerY - BridgeUi.dp(context, 10),
                x3 + BridgeUi.dp(context, 13), centerY + BridgeUi.dp(context, 8)),
            2f, 2f, p
        )
        canvas.drawLine(
            x3 - BridgeUi.dp(context, 18), centerY + BridgeUi.dp(context, 11),
            x3 + BridgeUi.dp(context, 18), centerY + BridgeUi.dp(context, 11), p
        )

        drawLabel(canvas, "ROUTER", x1, centerY + r + BridgeUi.dp(context, 23))
        drawLabel(canvas, "PHONE", x2, centerY + r + BridgeUi.dp(context, 23))
        drawLabel(canvas, "WINDOWS", x3, centerY + r + BridgeUi.dp(context, 23))
    }

    private fun drawPath(canvas: Canvas, from: Float, to: Float, y: Float, active: Boolean) {
        p.style = Paint.Style.STROKE
        p.strokeWidth = BridgeUi.dp(context, 2).toFloat()
        p.color = if (active) BridgeUi.MINT else 0xFF5C6E7E.toInt()
        p.pathEffect = if (active) null else DashPathEffect(floatArrayOf(7f, 7f), 0f)
        canvas.drawLine(from + 4f, y, to - 4f, y, p)
        p.pathEffect = null
        p.style = Paint.Style.FILL
    }

    private fun drawNode(canvas: Canvas, cx: Float, cy: Float, radius: Float, tint: Int) {
        p.style = Paint.Style.FILL
        p.color = 0xFF1E2F42.toInt()
        canvas.drawCircle(cx, cy, radius, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = BridgeUi.dp(context, 1).toFloat()
        p.color = tint
        canvas.drawCircle(cx, cy, radius, p)
        p.style = Paint.Style.FILL
    }

    private fun drawLabel(canvas: Canvas, label: String, cx: Float, y: Float) {
        p.style = Paint.Style.FILL
        p.color = BridgeUi.MUTED
        p.textSize = BridgeUi.dp(context, 10).toFloat()
        p.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        p.textAlign = Paint.Align.CENTER
        canvas.drawText(label, cx, y, p)
    }
}
