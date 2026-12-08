package org.smartiscan.calculator

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import org.smartiscan.calculator.logic.CalcConfig
import org.smartiscan.calculator.logic.CalcMath
import org.smartiscan.calculator.logic.IDisplay
import org.smartiscan.calculator.logic.Item
import org.smartiscan.ui.Design
import java.math.BigDecimal

/**
 * The first row: the typed expression as dot matrix cells, right aligned (A11 DisplayInputView).
 * Dragging with a finger shows the part that does not fit; it snaps back after the finger leaves.
 */
class DisplayInputView(context: Context, private val skin: Skin) : View(context), IDisplay {
    private val items = ArrayList<Item>()
    private var shownValue = Item.DEFAULT_VALUE
    private var ready = false

    private var gap = 0
    private var offset = 0
    private var maxOffset = 0
    private var lastX = 0
    private var translating = false

    private var cellBg: Bitmap? = null
    private var cell0: Bitmap? = null

    /** Cached glyphs by key name; loaded off the main thread by [load]. */
    private val glyphs = HashMap<String, Bitmap?>()

    init {
        isFocusable = false
    }

    /** Reads all glyphs of the row; call on a worker thread, then [onLoaded] on the main thread. */
    fun load() {
        val m = HashMap<String, Bitmap?>()
        for (n in NAMES) m[n] = skin.bitmap("dot_array_$n")
        post {
            glyphs.clear()
            glyphs.putAll(m)
            cellBg = glyphs["bg"]
            cell0 = glyphs["0"]
            ready = true
            requestLayout()
            invalidate()
        }
    }

    private fun g(n: String): Bitmap? = glyphs[n]

    /** A11 m214a: the cells of an operator; null entries are blank cells. */
    private fun opCells(item: Item): List<Bitmap?>? {
        if (!item.isOp && !item.isOpValue()) return null
        val names: List<String?> = when (item.op) {
            Item.OP_EQUALS -> listOf("equals")
            Item.OP_RIGHTPAREN -> listOf("right_parent")
            Item.OP_ADD -> listOf("plus")
            Item.OP_MINUS -> listOf("minus")
            Item.OP_MUL -> listOf("multiply")
            Item.OP_DIV -> listOf("div")
            Item.OP_SQRT -> listOf("sqrt")
            Item.OP_YX -> listOf("power")
            Item.OP_XY -> listOf("x_uper", "sqrt")
            Item.OP_EE -> listOf("e", "e")
            Item.OP_MOD -> listOf("mod")
            Item.OP_FAC -> listOf("frac")
            Item.OP_EX -> listOf("e_small")
            Item.OP_2X -> listOf("2")
            Item.OP_NEGATE -> listOf("negative")
            Item.OP_LEFTPAREN -> listOf("left_parent")
            Item.OP_PI -> listOf("pi")
            Item.OP_RANDOM -> listOf("r", "a_small", "n_small", "pound")
            Item.OP_ANS -> listOf("a", "n_small", "s_small")
            Item.OP_LOG -> listOf("l_small", "o_small", "g_small", null)
            Item.OP_SIN -> listOf("s_small", "i_small", "n_small", null)
            Item.OP_COS -> listOf("c_small", "o_small", "s_small", null)
            Item.OP_TAN -> listOf("t_small", "a_small", "n_small", null)
            Item.OP_LN -> listOf("l_small", "n_small", null)
            Item.OP_SIN_1 -> listOf("s_small", "i_small", "n_small", "power_minus_1", null)
            Item.OP_COS_1 -> listOf("c_small", "o_small", "s_small", "power_minus_1", null)
            Item.OP_TAN_1 -> listOf("t_small", "a_small", "n_small", "power_minus_1", null)
            Item.OP_LOG2 -> listOf("l_small", "o_small", "g_small", "power_2", null)
            Item.OP_SINH -> listOf("s_small", "i_small", "n_small", "h_small", null)
            Item.OP_COSH -> listOf("c_small", "o_small", "s_small", "h_small", null)
            Item.OP_TANH -> listOf("t_small", "a_small", "n_small", "h_small", null)
            Item.OP_SINH_1 -> listOf("s_small", "i_small", "n_small", "h_small", "power_minus_1", null)
            Item.OP_COSH_1 -> listOf("c_small", "o_small", "s_small", "h_small", "power_minus_1", null)
            Item.OP_TANH_1 -> listOf("t_small", "a_small", "n_small", "h_small", "power_minus_1", null)
            Item.OP_1X -> listOf("power_minus_1")
            Item.OP_X2 -> listOf("power_2")
            Item.OP_X3 -> listOf("power_3")
            else -> return null
        }
        return names.map { if (it == null) null else g(it) }
    }

    private fun numberCells(item: Item): List<Bitmap?>? {
        if (item.isOp) return null
        val s = item.valueString
        if (s.isEmpty()) return null
        return s.map { c ->
            when (c) {
                '-' -> g("negative")
                '.' -> g("dot")
                'e' -> g("e")
                in '0'..'9' -> g(c.toString())
                else -> g("0")
            }
        }
    }

    private fun cells(): List<Bitmap?> {
        val out = ArrayList<Bitmap?>()
        for (item in items) {
            val c = if (item.isOp || item.isOpValue()) opCells(item) else numberCells(item)
            if (c != null) out.addAll(c)
        }
        return out
    }

    /** Cells that count for scrolling: the decimal point of a number does not (A11 getDisplayedLength). */
    fun getDisplayedLength(): Int {
        val sb = StringBuilder()
        var n = 0
        for (item in items) {
            if (!item.isOp && !item.isOpValue()) sb.append(item.valueString)
            else opCells(item)?.let { n += it.size }
        }
        val total = sb.length + n
        return if (sb.contains('.')) total - 1 else total
    }

    private fun overflows(): Boolean {
        val w = cell0?.width ?: return false
        return getDisplayedLength() * (w + gap) - gap > width
    }

    fun beginTranslate(x: Float) {
        translating = true
        lastX = x.toInt()
    }

    fun endTranslate() {
        postDelayed({
            translating = false
            invalidate()
        }, 50)
    }

    fun movePosition(x: Float) {
        if (overflows()) {
            val d = x.toInt() - lastX
            val n = offset + d
            if (if (d <= 0) n > 0 else n < maxOffset) offset = n
            if (offset in 0..maxOffset) invalidate()
        }
        lastX = x.toInt()
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val h = cell0?.height
        if (ready && h != null && layoutParams?.height == android.view.ViewGroup.LayoutParams.WRAP_CONTENT) {
            setMeasuredDimension(MeasureSpec.getSize(widthSpec), h)
        } else {
            super.onMeasure(widthSpec, heightSpec)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bg = cellBg ?: return
        val z = cell0 ?: return
        if (!ready) return
        val w = width
        val landscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        gap = if (landscape) 0 else Design.pxF(context, 7.5f).toInt()
        maxOffset = getDisplayedLength() * (z.width + gap) - gap - w
        if (!translating) offset = 0
        val bw = bg.width
        var x = w
        while (x >= bw) {
            x -= bw
            canvas.drawBitmap(bg, (offset + x).toFloat(), 0f, null)
            x -= gap
        }
        val list = cells()
        var f = w.toFloat()
        for (i in list.indices.reversed()) {
            val b = list[i]
            if (b != null) canvas.drawBitmap(b, offset + (f - b.width), 0f, null)
            f -= gap + bw
        }
    }

    private fun content(): String? {
        if (items.isEmpty()) return null
        val sb = StringBuilder()
        for (item in items) {
            sb.append(if (item.isOp || item.isOpValue()) OpText.of(context, item) ?: "" else item.valueString)
        }
        return sb.toString()
    }

    private fun updateDescription() {
        content()?.let { contentDescription = it }
    }

    override fun displayInput(s: String) {
        shownValue = s.ifEmpty { Item.DEFAULT_VALUE }
        invalidate()
    }

    override fun displayValue(bd: BigDecimal): String {
        shownValue = CalcMath.getDisplayByValueAndLength(bd, CalcConfig.maxPort)
        invalidate()
        return shownValue
    }

    override fun reset() {
        shownValue = Item.DEFAULT_VALUE
        items.clear()
        invalidate()
        updateDescription()
    }

    override fun showError() {}

    fun showProcedure(list: List<Item>) {
        items.clear()
        items.addAll(list)
        invalidate()
        updateDescription()
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = DisplayInputView::class.java.name
        info.text = shownValue
    }

    companion object {
        private val NAMES = listOf(
            "bg", "back", "frac", "mod", "left_parent", "right_parent", "pi", "sqrt", "plus", "minus", "multiply", "div",
            "0", "1", "2", "3", "4", "5", "6", "7", "8", "9",
            "power_0", "power_1", "power_2", "power_3", "power_4", "power_5", "power_6", "power_7", "power_8", "power_9",
            "power_minus_1", "x_small", "l_small", "o_small", "g_small", "s_small", "i_small", "n_small", "c_small",
            "t_small", "a_small", "h_small", "e_small", "dot", "e", "r", "a", "x_uper", "negative", "power", "pound", "equals",
        )
    }
}
