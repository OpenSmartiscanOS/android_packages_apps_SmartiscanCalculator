package org.smartiscan.calculator

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import org.smartiscan.calculator.logic.CalcConfig
import org.smartiscan.calculator.logic.CalcMath
import org.smartiscan.calculator.logic.IDisplay
import org.smartiscan.calculator.logic.Item
import org.smartiscan.ui.Design
import java.math.BigDecimal

/**
 * The second row: the number as 7-segment digits on empty cells, right aligned (A11 DisplayResultView).
 * [digitAlpha] gives each digit (counted from the left, decimal point excluded) its own alpha for the
 * "copied" shine.
 */
class DisplayResultView(context: Context, private val skin: Skin, private val maxDigits: () -> Int) : View(context), IDisplay {
    private var shown = Item.DEFAULT_VALUE
    private var error = false
    private var ready = false
    private val paint = Paint()
    private val glyphs = HashMap<String, Bitmap?>()
    private var cellBg: Bitmap? = null
    private var digit0: Bitmap? = null
    private var errorBmp: Bitmap? = null

    /** Alpha (0..1) per digit index while the shine runs, empty otherwise. */
    var digitAlpha: Map<Int, Float> = emptyMap()
        set(v) {
            field = v
            invalidate()
        }

    private val numberMargin: Int get() = Design.pxF(context, if (landscape()) 7.5f else 10f).toInt()

    init {
        isFocusable = false
    }

    private fun landscape() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    /** Worker thread: reads the pictures; then the view redraws. */
    fun load() {
        val m = HashMap<String, Bitmap?>()
        for (n in NAMES) m[n] = skin.bitmap(n)
        post {
            glyphs.clear()
            glyphs.putAll(m)
            cellBg = glyphs["pic_bg"]
            digit0 = glyphs["pic0"]
            errorBmp = glyphs["pic_error"]
            ready = true
            requestLayout()
            invalidate()
        }
    }

    private fun bitmapOf(c: Char): Bitmap? = when (c) {
        'a' -> glyphs["pic_a"]
        'e' -> glyphs["pic_e"]
        'n' -> glyphs["pic_n"]
        's' -> glyphs["pic_s"]
        '+' -> glyphs["pic_add"]
        ',' -> glyphs["comma"]
        '-' -> glyphs["pic_minus"]
        '.' -> glyphs["point"]
        in '1'..'9' -> glyphs["pic$c"]
        else -> glyphs["pic0"]
    }

    private fun updateDescription() {
        contentDescription = if (error) context.getString(R.string.cd_error) else shown
    }

    override fun displayInput(s: String) {
        var str = s.ifEmpty { Item.DEFAULT_VALUE }
        val max = maxDigits()
        if (str.length > (if (str.contains('.')) max + 1 else max)) {
            str = CalcMath.getDisplayByValueAndLength(CalcMath.parseStringToDecimal(str), max)
        }
        shown = str
        error = false
        updateDescription()
        invalidate()
    }

    override fun displayValue(bd: BigDecimal): String {
        // A11 formats with the portrait digit count, in landscape too
        val s = if (CalcMath.isNegativeZero(bd.toString())) bd.toString()
        else CalcMath.getDisplayByValueAndLength(bd, CalcConfig.maxPort)
        shown = s
        error = false
        updateDescription()
        invalidate()
        return s
    }

    override fun reset() {
        shown = Item.DEFAULT_VALUE
        error = false
        updateDescription()
        invalidate()
    }

    override fun showError() {
        error = true
        updateDescription()
        invalidate()
    }

    /** Digits shown: the decimal point shares its cell; an error covers 5. */
    fun getDisplayedLength(): Int {
        if (error && errorBmp != null) return 5
        return if (shown.contains('.')) shown.length - 1 else shown.length
    }

    /** Width of the lit part, for placing the copy bubble. */
    fun getResultWidth(): Int {
        val e = errorBmp
        if (error && e != null) return e.width
        return getDisplayedLength() * (digit0?.width ?: 0)
    }

    private fun alpha(i: Int): Int = ((digitAlpha[i] ?: 1f) * 255f).toInt()

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val h = digit0?.height
        if (ready && h != null && layoutParams?.height == ViewGroup.LayoutParams.WRAP_CONTENT) {
            setMeasuredDimension(MeasureSpec.getSize(widthSpec), h)
        } else {
            super.onMeasure(widthSpec, heightSpec)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bg = cellBg ?: return
        if (!ready) return
        val land = landscape()
        var w = width
        if (error) {
            val e = errorBmp ?: return
            val left = w - e.width
            var top = height - e.height
            if (!land) top = top shr 1
            val part = e.width / 5
            for (i in 0 until 5) {
                val x0 = part * i
                val x1 = part * (i + 1)
                paint.alpha = alpha(i)
                val last = land && i == 4
                canvas.drawBitmap(
                    e,
                    Rect(x0, 0, if (last) x1 + 2 else x1, e.height),
                    Rect(x0 + left, top, x1 + left + (if (last) 2 else 0), e.height + top),
                    paint,
                )
            }
        } else {
            var dotSeen = false
            var index = shown.length - 1
            var digitIndex = if (shown.contains('.')) index - 1 else index
            var count = 0
            while (index >= 0) {
                val c = shown[index]
                val b = bitmapOf(c)
                paint.alpha = alpha(digitIndex)
                if (b != null) {
                    if (c != '.') {
                        digitIndex--
                        val x = w - bg.width
                        val y = if (land) height - bg.height else (height - b.height) shr 1
                        canvas.drawBitmap(bg, x.toFloat(), y.toFloat(), null)
                        canvas.drawBitmap(b, x.toFloat(), y.toFloat(), paint)
                        w -= bg.width
                        if ((!shown.contains('.') || dotSeen) && !shown.contains('e')) {
                            count++
                            if (!(shown.contains('-') && index == 0)) {
                                if (count == 4) {
                                    bitmapOf(',')?.let { comma ->
                                        canvas.drawBitmap(comma, (x + b.width + (numberMargin - comma.width) / 2).toFloat(), y.toFloat(), paint)
                                    }
                                    count = 1
                                }
                            }
                        }
                    } else {
                        canvas.drawBitmap(b, (w - b.width).toFloat(), (height - b.height).toFloat(), paint)
                        dotSeen = true
                    }
                } else if (c != '.') {
                    digitIndex--
                }
                index--
            }
        }
        val y = if (land) height - bg.height else (height - bg.height) shr 1
        while (w >= bg.width) {
            w -= bg.width
            canvas.drawBitmap(bg, w.toFloat(), y.toFloat(), null)
        }
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = DisplayResultView::class.java.name
        info.text = shown
    }

    companion object {
        private val NAMES = listOf(
            "pic0", "pic1", "pic2", "pic3", "pic4", "pic5", "pic6", "pic7", "pic8", "pic9", "pic_bg", "pic_a", "pic_n",
            "pic_s", "pic_e", "pic_add", "pic_minus", "pic_error", "point", "comma",
        )
    }
}
