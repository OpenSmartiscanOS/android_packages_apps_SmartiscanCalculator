package org.smartiscan.calculator

import android.content.Context
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import org.smartiscan.ui.Design

/**
 * The calculator screen, built in code with design pixels (1080 px wide screen, scaled by [Design]).
 * Sizes are the R2 values of A11 CalculatorSmartisan (1 dp = 2.5 px there).
 */
class CalcLayout(
    private val ctx: Context,
    private val skin: Skin,
    private val controller: KeyController,
    private val landscape: Boolean,
    private val maxDigits: () -> Int,
) {
    lateinit var input: DisplayInputView
    lateinit var result: DisplayResultView
    lateinit var copy: TextView

    private fun d(v: Float) = Design.px(ctx, v)

    private fun linear(vertical: Boolean) = LinearLayout(ctx).apply {
        orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
    }

    private fun weight(w: Float = 1f, vertical: Boolean = false) =
        if (vertical) LinearLayout.LayoutParams(MATCH_PARENT, 0, w) else LinearLayout.LayoutParams(0, MATCH_PARENT, w)

    private fun bgOf(kind: String): Drawable? = when (kind) {
        "black" -> skin.drawable("btn_black")
        "black_focus" -> skin.focusSelector("btn_black", true)
        "gray" -> skin.drawable("btn_gray")
        "gray_focus" -> skin.focusSelector("btn_gray", false)
        "white" -> skin.drawable("btn_white")
        "zero" -> skin.drawable(if (landscape) "btn_white" else "btn_white_zero")
        "red" -> skin.drawable("btn_red")
        else -> null
    }

    private fun key(id: Int, glyph: String, bg: String, desc: Int, visible: Boolean = true): HammerButton =
        HammerButton(ctx, skin, controller, landscape).also { b ->
            b.id = id
            b.background = bgOf(bg)
            b.setImageDrawable(skin.drawable(glyph))
            b.contentDescription = ctx.getString(desc)
            if (!visible) b.visibility = View.INVISIBLE
        }

    private fun LinearLayout.add(b: View, w: Float = 1f, marginLeft: Int = 0) {
        val lp = weight(w)
        lp.leftMargin = marginLeft
        addView(b, lp)
    }

    private fun stack(vararg keys: HammerButton): FrameLayout = FrameLayout(ctx).also { f ->
        for (k in keys) f.addView(k, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    private fun digit(n: Int, bg: String = "white"): HammerButton =
        key(KeyController.DIGITS[n], "d$n", bg, DIGIT_DESC[n])

    private fun clearKeys(): FrameLayout {
        val del = key(R.id.del, "del", "gray", R.string.cd_del)
        val c = key(R.id.c, "c", "gray", R.string.cd_clear)
        val ac = key(R.id.ac, "ac", "gray", R.string.cd_ac, visible = false)
        return stack(del, c, ac)
    }

    /** The whole screen: window content with the status bar underlay. */
    fun build(statusBarColor: Int): ViewGroup {
        val frame = FrameLayout(ctx)
        val root = RelativeLayout(ctx)
        root.id = R.id.calculator_root
        root.background = skin.drawable("cal_bg")
        val mainBg = View(ctx)
        mainBg.id = R.id.main_layout
        mainBg.background = skin.drawable("cal_bg")
        root.addView(mainBg, RelativeLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        if (landscape) buildLandscape(root) else buildPortrait(root)

        copy = TextView(ctx).apply {
            id = R.id.copy
            background = skin.drawable("bubble_copy")
            gravity = Gravity.CENTER
            visibility = View.INVISIBLE
            setText(android.R.string.copy)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Design.textPx(ctx, 33.75f))
            setTextColor(
                android.content.res.ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_pressed), intArrayOf()),
                    intArrayOf(skin.color("copy_text_pressed", 0xE6FFFFFF.toInt()), skin.color("copy_text", 0x9A000000.toInt())),
                )
            )
        }
        root.addView(copy, RelativeLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
            topMargin = d(7.5f)
            addRule(RelativeLayout.ALIGN_PARENT_TOP)
        })
        frame.addView(root, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        val underlay = View(ctx)
        underlay.id = R.id.decorview
        underlay.setBackgroundColor(statusBarColor)
        underlay.isClickable = false
        frame.addView(underlay, FrameLayout.LayoutParams(MATCH_PARENT, 0, Gravity.TOP))

        // Edge to edge: system bars and the cutout push the content in; only the tappable part of the
        // navigation bar does at the bottom, so gesture navigation takes no room (A11 did the same).
        frame.setOnApplyWindowInsetsListener { _, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            val tap = insets.getInsets(WindowInsets.Type.tappableElement())
            // gesture navigation: A11 left no room at the bottom, but Android 16 still reports the bar as tappable
            val gestures = android.provider.Settings.Secure.getInt(ctx.contentResolver, "navigation_mode", 0) == 2
            root.setPadding(bars.left, bars.top, bars.right, if (gestures) 0 else tap.bottom)
            val status = insets.getInsets(WindowInsets.Type.statusBars()).top
            val lp = underlay.layoutParams
            if (lp.height != status) {
                lp.height = status
                underlay.layoutParams = lp
            }
            insets
        }
        return frame
    }

    // ---------------------------------------------------------------- portrait

    private fun buildPortrait(root: RelativeLayout) {
        val controller = linear(true).apply {
            id = R.id.controller
            gravity = Gravity.CENTER_HORIZONTAL
        }
        root.addView(controller, RelativeLayout.LayoutParams(MATCH_PARENT, d(1332f)).apply {
            leftMargin = d(16f)
            rightMargin = d(16f)
            topMargin = d(100f)
            bottomMargin = d(54f)
            addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
        })

        fun row(w: Float = 1f, vertical: Boolean = false): LinearLayout =
            linear(vertical).also { controller.addView(it, weight(w, true)) }

        row().apply {
            add(key(R.id.mc, "mc", "black", R.string.cd_memory_clear))
            add(key(R.id.madd, "madd", "black", R.string.cd_memory_add))
            add(key(R.id.mminus, "mminus", "black", R.string.cd_memory_subtract))
            add(key(R.id.mr, "mr", "black_focus", R.string.cd_memory_recall))
        }
        row().apply {
            add(clearKeys())
            add(key(R.id.neg, "addminus", "gray", R.string.cd_plus_minus))
            add(key(R.id.div, "div", "gray_focus", R.string.cd_divide))
            add(key(R.id.mul, "multiply", "gray_focus", R.string.cd_multiply))
        }
        row().apply {
            add(digit(7)); add(digit(8)); add(digit(9))
            add(key(R.id.minus, "minus", "gray_focus", R.string.cd_subtract))
        }
        row().apply {
            add(digit(4)); add(digit(5)); add(digit(6))
            add(key(R.id.add, "add", "gray_focus", R.string.cd_add))
        }
        row(2f).apply {
            val left = linear(true)
            this.add(left, 3f)
            left.addView(linear(false).apply {
                add(digit(1)); add(digit(2)); add(digit(3))
            }, weight(1f, true))
            left.addView(linear(false).apply {
                add(digit(0, "zero"), 2f)
                add(key(R.id.dot, "dot", "white", R.string.cd_dot))
            }, weight(1f, true))
            add(key(R.id.equal, "amount", "red", R.string.cd_equals), 1f)
        }

        val show = linear(true).apply {
            id = R.id.show_view
            gravity = Gravity.BOTTOM
            background = skin.drawable("typebox")
        }
        root.addView(show, RelativeLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply {
            leftMargin = d(36f)
            rightMargin = d(36f)
            topMargin = d(90f)
            addRule(RelativeLayout.ABOVE, R.id.controller)
        })
        input = DisplayInputView(ctx, skin).also { it.id = R.id.show_input }
        result = DisplayResultView(ctx, skin, maxDigits).also { it.id = R.id.show_result }
        show.addView(input, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            leftMargin = d(47.5f)
            rightMargin = d(47.5f)
            bottomMargin = d(50f)
        })
        show.addView(result, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            leftMargin = d(40f)
            rightMargin = d(40f)
            bottomMargin = d(65f)
        })
    }

    // --------------------------------------------------------------- landscape

    private fun buildLandscape(root: RelativeLayout) {
        val top = RelativeLayout(ctx).apply {
            id = R.id.top
            background = skin.drawable("typebox")
        }
        root.addView(top, RelativeLayout.LayoutParams(MATCH_PARENT, d(180f)).apply {
            leftMargin = d(30f)
            rightMargin = d(30f)
            topMargin = d(36f)
        })
        val radDeg = ImageView(ctx).apply {
            id = R.id.rad_deg
            background = skin.drawable("pic_deg")
        }
        input = DisplayInputView(ctx, skin).also { it.id = R.id.show_input }
        result = DisplayResultView(ctx, skin, maxDigits).also { it.id = R.id.show_result }
        top.addView(input, RelativeLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            rightMargin = d(30f)
            bottomMargin = d(15f)
            addRule(RelativeLayout.RIGHT_OF, R.id.rad_deg)
            addRule(RelativeLayout.ABOVE, R.id.show_result)
            addRule(RelativeLayout.ALIGN_LEFT, R.id.show_result)
        })
        top.addView(result, RelativeLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            leftMargin = d(30f)
            rightMargin = d(30f)
            bottomMargin = d(35f)
            addRule(RelativeLayout.RIGHT_OF, R.id.rad_deg)
            addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
        })
        top.addView(radDeg, RelativeLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
            leftMargin = d(30f)
            addRule(RelativeLayout.ALIGN_BOTTOM, R.id.show_result)
            addRule(RelativeLayout.ALIGN_PARENT_LEFT)
        })

        val kb = linear(true)
        root.addView(kb, RelativeLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply {
            leftMargin = d(27f)
            rightMargin = d(27f)
            topMargin = d(36f)
            bottomMargin = d(15f)
            addRule(RelativeLayout.BELOW, R.id.top)
        })
        fun row(w: Float = 1f) = linear(false).also { kb.addView(it, weight(w, true)) }
        val m = d(2.5f) // A11 button_margin_left in landscape: 1 dp
        fun w(id: Int, glyph: String, desc: Int, vis: Boolean = true) = key(id, glyph, "white", desc, vis)

        row().apply {
            add(w(R.id.second, "nd2", R.string.cd_alternative_trigonometric_functions))
            add(w(R.id.leftparen, "leftparen", R.string.cd_left_parent))
            add(w(R.id.rightparen, "rightparen", R.string.cd_right_parent))
            add(w(R.id.mod, "mod", R.string.cd_percent))
            add(key(R.id.mc, "mc", "black", R.string.cd_memory_clear))
            add(key(R.id.madd, "madd", "black", R.string.cd_memory_add))
            add(key(R.id.mminus, "mminus", "black", R.string.cd_memory_subtract))
            add(key(R.id.mr, "mr", "black", R.string.cd_memory_recall))
        }
        row().apply {
            add(w(R.id.reci, "reverse", R.string.cd_reciprocal))
            add(w(R.id.x2, "x2", R.string.cd_square))
            add(w(R.id.x3, "x3", R.string.cd_cubed))
            add(w(R.id.yx, "yx", R.string.cd_power))
            add(clearKeys())
            add(key(R.id.neg, "addminus", "gray", R.string.cd_plus_minus))
            add(key(R.id.div, "div", "gray", R.string.cd_divide))
            add(key(R.id.mul, "multiply", "gray", R.string.cd_multiply))
        }
        row().apply {
            add(w(R.id.fac, "fib", R.string.cd_factorial))
            add(w(R.id.sqrt, "sqrt", R.string.cd_square_root))
            add(w(R.id.x_sqrt_y, "x_sqrt_y", R.string.cd_root))
            add(w(R.id.log, "log", R.string.cd_log))
            add(digit(7)); add(digit(8)); add(digit(9))
            add(key(R.id.minus, "minus", "gray", R.string.cd_subtract))
        }
        row().apply {
            add(stack(w(R.id.sin, "sin", R.string.cd_sine), w(R.id.sin_reci, "sin_1", R.string.cd_sine_reci, false)))
            add(stack(w(R.id.cos, "cos", R.string.cd_cosine), w(R.id.cos_reci, "cos_1", R.string.cd_cos_reci, false)))
            add(stack(w(R.id.tan, "tan", R.string.cd_tangent), w(R.id.tan_reci, "tan_1", R.string.cd_tan_reci, false)))
            add(stack(w(R.id.ln, "ln", R.string.cd_natural_logarithm), w(R.id.log2x, "log2", R.string.cd_log2x, false)))
            add(digit(4)); add(digit(5)); add(digit(6))
            add(key(R.id.add, "add", "gray", R.string.cd_add))
        }
        row(2f).apply {
            val cols = linear(true)
            this.add(cols, 7f)
            cols.addView(linear(false).apply {
                add(stack(w(R.id.sinh, "sinh", R.string.cd_hyperbolic_sine), w(R.id.sinh_reci, "sinh_1", R.string.cd_sinh_reci, false)))
                add(stack(w(R.id.cosh, "cosh", R.string.cd_hyperbolic_cosine), w(R.id.cosh_reci, "cosh_1", R.string.cd_cosh_reci, false)), marginLeft = m)
                add(stack(w(R.id.tanh, "tanh", R.string.cd_hyperbolic_tangent), w(R.id.tanh_reci, "tanh_1", R.string.cd_tanh_reci, false)), marginLeft = m)
                add(stack(w(R.id.ex, "ex", R.string.cd_exponential), w(R.id.twoc, "two_x", R.string.cd_two_x, false)), marginLeft = m)
                add(digit(1), marginLeft = m); add(digit(2), marginLeft = m); add(digit(3), marginLeft = m)
            }, weight(1f, true))
            cols.addView(linear(false).apply {
                add(stack(w(R.id.rad, "rad", R.string.cd_radian), w(R.id.deg, "deg", R.string.cd_deg, false)))
                add(w(R.id.pi, "pi", R.string.cd_pie), marginLeft = m)
                add(w(R.id.ee, "ee", R.string.cd_engineering_experiment), marginLeft = m)
                add(w(R.id.rand, "rand", R.string.cd_random), marginLeft = m)
                add(digit(0, "zero"), 2f, m)
                add(key(R.id.dot, "dot", "white", R.string.cd_dot), marginLeft = m)
            }, weight(1f, true))
            add(key(R.id.equal, "amount", "red", R.string.cd_equals), 1f)
        }
    }

    companion object {
        val DIGIT_DESC = intArrayOf(
            R.string.cd_d0, R.string.cd_d1, R.string.cd_d2, R.string.cd_d3, R.string.cd_d4,
            R.string.cd_d5, R.string.cd_d6, R.string.cd_d7, R.string.cd_d8, R.string.cd_d9,
        )
    }
}
