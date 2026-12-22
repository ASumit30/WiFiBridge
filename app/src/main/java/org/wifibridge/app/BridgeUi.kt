package org.wifibridge.app

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Local Android-view design system. No account, tracking or UI web runtime. */
internal object BridgeUi {
    const val BACKGROUND = 0xFF080E17.toInt()
    const val SURFACE = 0xFF111C2B.toInt()
    const val SURFACE_HIGH = 0xFF19283A.toInt()
    const val MUTED = 0xFF97A9BA.toInt()
    const val TEXT = 0xFFF2F7FC.toInt()
    const val MINT = 0xFF8DF1C6.toInt()
    const val CYAN = 0xFF7DDCF2.toInt()
    const val VIOLET = 0xFFB0A6FF.toInt()
    const val BORDER = 0xFF2A3A4A.toInt()
    const val WARNING = 0xFFFFC98B.toInt()

    fun dp(ctx: Context, size: Int): Int = (size * ctx.resources.displayMetrics.density + .5f).toInt()

    fun background(ctx: Context, color: Int, radius: Int = 22, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color)
            cornerRadius = dp(ctx, radius).toFloat()
            stroke?.let { setStroke(dp(ctx, 1), it) }
        }

    fun gradient(ctx: Context): GradientDrawable =
        GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFF17364C.toInt(), 0xFF19273C.toInt(), 0xFF24204C.toInt())
        ).apply { cornerRadius = dp(ctx, 28).toFloat() }

    fun text(
        ctx: Context, value: String, size: Float = 14f,
        color: Int = TEXT, heavy: Boolean = false
    ): TextView = TextView(ctx).apply {
        text = value
        textSize = size
        setTextColor(color)
        setLineSpacing(dp(ctx, 1).toFloat(), 1.07f)
        includeFontPadding = true
        if (heavy) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    fun card(ctx: Context, color: Int = SURFACE, inset: Int = 20): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = background(ctx, color, 24, BORDER)
            setPadding(dp(ctx, inset), dp(ctx, inset), dp(ctx, inset), dp(ctx, inset))
        }

    fun gradientCard(ctx: Context): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = gradient(ctx)
            setPadding(dp(ctx, 22), dp(ctx, 23), dp(ctx, 22), dp(ctx, 23))
        }

    fun line(ctx: Context): View = View(ctx).apply {
        setBackgroundColor(BORDER)
        layoutParams = LinearLayout.LayoutParams(-1, dp(ctx, 1))
    }

    fun spacer(ctx: Context, height: Int): View =
        View(ctx).apply { layoutParams = LinearLayout.LayoutParams(1, dp(ctx, height)) }

    fun button(ctx: Context, label: String, primary: Boolean = false, danger: Boolean = false): Button =
        Button(ctx).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            val onColor = when {
                primary -> BACKGROUND
                danger -> 0xFFFFC6BD.toInt()
                else -> TEXT
            }
            setTextColor(
                ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_enabled), intArrayOf()),
                    intArrayOf(onColor, MUTED)
                )
            )
            val onFill = when {
                primary -> MINT
                danger -> 0xFF40252C.toInt()
                else -> SURFACE_HIGH
            }
            val shape = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_enabled),
                    background(ctx, onFill, 15, if (primary) null else BORDER))
                addState(intArrayOf(), background(ctx, 0xFF1B2935.toInt(), 15, BORDER))
            }
            background = RippleDrawable(ColorStateList.valueOf(0x2FFFFFFF), shape, null)
            minHeight = dp(ctx, 52)
            minimumHeight = dp(ctx, 52)
            setPadding(dp(ctx, 14), 0, dp(ctx, 14), 0)
        }

    fun chip(ctx: Context, value: String, tone: Int = MINT): TextView =
        text(ctx, value, 11f, tone, true).apply {
            gravity = Gravity.CENTER
            background = background(ctx, 0xFF1B3037.toInt(), 40)
            setPadding(dp(ctx, 12), dp(ctx, 7), dp(ctx, 12), dp(ctx, 7))
            letterSpacing = 0.04f
        }

    fun vertical(
        ctx: Context, content: LinearLayout, gap: Int = 14
    ) { content.addView(spacer(ctx, gap)) }

    fun sectionTitle(ctx: Context, step: String, title: String): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val number = text(ctx, step, 12f, MINT, true).apply {
                gravity = Gravity.CENTER
                background = background(ctx, 0xFF1F3C3F.toInt(), 12)
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 38), dp(ctx, 34))
            }
            addView(number)
            addView(text(ctx, title, 18f, TEXT, true).apply {
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                    marginStart = dp(ctx, 12)
                }
            })
        }

    fun label(ctx: Context, value: String): TextView =
        text(ctx, value.uppercase(), 11f, MUTED, true).apply { letterSpacing = 0.15f }
}
