package org.smartiscan.calculator

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.StateListDrawable
import org.smartiscan.sdk.theme.ThemeManager
import java.util.concurrent.ConcurrentHashMap

/**
 * Every picture, colour and sound of the calculator comes from the theme (ThemeManager, keys
 * app.calculator.*). Bitmaps are cached until [reset]: after a theme or orientation change.
 */
class Skin(private val ctx: Context) {
    private val tm: ThemeManager get() = ThemeManager.from(ctx)
    private val bitmaps = ConcurrentHashMap<String, Bitmap>()
    private val missing = ConcurrentHashMap.newKeySet<String>()

    fun reset() {
        bitmaps.clear()
        missing.clear()
    }

    /** The drawable of key [name] (without the app.calculator. prefix), a copy of its own. */
    fun drawable(name: String): Drawable? {
        val d = tm.getDrawable(KEY + name) ?: return null
        return d.constantState?.newDrawable(ctx.resources)?.mutate() ?: d
    }

    /** The bitmap of key [name]; null when the theme has none. Safe on any thread. */
    fun bitmap(name: String): Bitmap? {
        bitmaps[name]?.let { return it }
        if (name in missing) return null
        val d = tm.getDrawable(KEY + name)
        val b = toBitmap(d)
        if (b == null) missing.add(name) else bitmaps[name] = b
        return b
    }

    fun color(name: String, fallback: Int): Int = tm.getColor(KEY + name, fallback)

    /** Black key with pressed state, plus focused state showing btn_focus (A11 cal_selector_btn_*_focus). */
    fun focusSelector(base: String, pressedFirst: Boolean): Drawable? {
        val normal = drawable(base) ?: return null
        val focus = drawable("btn_focus")
        val s = StateListDrawable()
        if (pressedFirst) {
            s.addState(intArrayOf(android.R.attr.state_pressed), drawable(base))
            if (focus != null) s.addState(intArrayOf(android.R.attr.state_focused), focus)
        } else {
            if (focus != null) s.addState(intArrayOf(android.R.attr.state_focused), focus)
            s.addState(intArrayOf(android.R.attr.state_pressed), drawable(base))
        }
        s.addState(intArrayOf(), normal)
        return s
    }

    private fun toBitmap(d: Drawable?): Bitmap? {
        if (d == null) return null
        if (d is BitmapDrawable && d.bitmap != null) return d.bitmap
        val w = d.intrinsicWidth
        val h = d.intrinsicHeight
        if (w <= 0 || h <= 0) return null
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, w, h)
        d.draw(Canvas(b))
        return b
    }

    companion object {
        const val KEY = "app.calculator."
    }
}
