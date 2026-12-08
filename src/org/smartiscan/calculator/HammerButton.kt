package org.smartiscan.calculator

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import android.widget.ImageButton
import org.smartiscan.ui.Design

/** A key (A11 HammerButton): a themed background and glyph, and the "operator is active" mark in a corner. */
class HammerButton(
    context: Context,
    private val skin: Skin,
    private val controller: KeyController,
    private val landscape: Boolean,
) : ImageButton(context, null, 0, 0) {
    private var highlighted = false
    private var focusBitmap: Bitmap? = null

    init {
        // the platform ImageButton style draws the glyph unscaled in the middle (A11 relied on it)
        scaleType = ScaleType.CENTER
        isSoundEffectsEnabled = false
        setOnClickListener(controller)
    }

    private fun shows(): Boolean = if (!landscape || id == R.id.mr) highlighted else false

    fun setHighlight() {
        highlighted = true
        invalidate()
    }

    fun cancelHighlight() {
        highlighted = false
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!shows()) return
        val b = focusBitmap ?: skin.bitmap("focus")?.also { focusBitmap = it } ?: return
        val right = Design.pxF(context, if (landscape) 24f else 30f)
        val top = Design.pxF(context, if (landscape) 30f else 16f)
        canvas.drawBitmap(b, width - b.width - right, top, null)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        super.onTouchEvent(event)
        return controller.onTouch(this, event)
    }
}
