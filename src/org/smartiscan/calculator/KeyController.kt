package org.smartiscan.calculator

import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import org.smartiscan.calculator.logic.Item

/** Touch and click handling of the keys and the two rows (A11 EventListener). */
class KeyController(private val host: Calculator) : View.OnClickListener, View.OnTouchListener {
    private val handler = Handler(Looper.getMainLooper())
    private var repeated = false
    private var gesture: GestureDetector? = null

    private val repeatDelete = object : Runnable {
        override fun run() {
            host.logic.onDelete()
            repeated = true
            handler.postDelayed(this, REPEAT_MS)
        }
    }

    fun attach() {
        gesture = GestureDetector(host, object : GestureDetector.SimpleOnGestureListener() {
            override fun onLongPress(e: MotionEvent) {
                host.logic.setClipMenuVisibility(true)
            }
        })
    }

    fun detach() {
        handler.removeCallbacksAndMessages(null)
        gesture = null
    }

    override fun onClick(v: View) {
        val l = host.logic
        l.setClipMenuVisibility(false)
        val op = OPS[v.id]
        when {
            op != null -> l.dealOp(Item(true, op, Item.DEFAULT_VALUE))
            v.id == R.id.c -> l.c()
            v.id == R.id.del -> {
                if (!repeated) l.onDelete()
                repeated = false
            }
            v.id == R.id.neg -> l.dealOp(Item(true, Item.OP_NEGATE, Item.DEFAULT_VALUE))
            v.id == R.id.equal -> l.onEnter()
            v.id == R.id.dot -> l.insert(".")
            v.id == R.id.mc -> l.mc()
            v.id == R.id.madd -> l.madd()
            v.id == R.id.mminus -> l.mminus()
            v.id == R.id.mr -> l.mr()
            v.id == R.id.pi -> l.pi()
            v.id == R.id.rand -> l.rand()
            v.id == R.id.second -> l.onAdvanceClick()
            v.id == R.id.rad -> l.onRadClick()
            v.id == R.id.deg -> l.onDegClick()
            else -> {
                val digit = DIGITS.indexOf(v.id)
                if (digit >= 0) l.insert(digit.toString()) else l.ac()
            }
        }
    }

    override fun onTouch(v: View, e: MotionEvent): Boolean {
        val id = v.id
        val rows = id == R.id.show_result || id == R.id.show_input
        when (e.action) {
            MotionEvent.ACTION_DOWN -> {
                if (!rows) {
                    host.vibrate()
                    host.playDown()
                }
                host.logic.setClipMenuVisibility(false)
                if (id == R.id.del) {
                    handler.removeCallbacks(repeatDelete)
                    handler.postDelayed(repeatDelete, REPEAT_START_MS)
                }
                if (id == R.id.show_input) host.logic.beginTranslate(e.rawX)
            }
            MotionEvent.ACTION_MOVE -> if (id == R.id.show_input) host.logic.updateTranslateX(e.rawX)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (id == R.id.del) handler.removeCallbacks(repeatDelete)
                else if (id == R.id.show_input) host.logic.endTranslate(e.rawX)
            }
        }
        if (id == R.id.show_result) {
            gesture?.onTouchEvent(e)
        }
        return true
    }

    companion object {
        const val REPEAT_START_MS = 500L
        const val REPEAT_MS = 150L

        val DIGITS = intArrayOf(
            R.id.digit0, R.id.digit1, R.id.digit2, R.id.digit3, R.id.digit4,
            R.id.digit5, R.id.digit6, R.id.digit7, R.id.digit8, R.id.digit9,
        )

        /** Keys that add an operator or function to the expression. */
        val OPS: Map<Int, Int> = mapOf(
            R.id.add to Item.OP_ADD, R.id.minus to Item.OP_MINUS, R.id.mul to Item.OP_MUL, R.id.div to Item.OP_DIV,
            R.id.sin to Item.OP_SIN, R.id.sin_reci to Item.OP_SIN_1, R.id.cos to Item.OP_COS, R.id.cos_reci to Item.OP_COS_1,
            R.id.tan to Item.OP_TAN, R.id.tan_reci to Item.OP_TAN_1, R.id.sinh to Item.OP_SINH,
            R.id.sinh_reci to Item.OP_SINH_1, R.id.cosh to Item.OP_COSH, R.id.cosh_reci to Item.OP_COSH_1,
            R.id.tanh to Item.OP_TANH, R.id.tanh_reci to Item.OP_TANH_1, R.id.ee to Item.OP_EE, R.id.ex to Item.OP_EX,
            R.id.fac to Item.OP_FAC, R.id.leftparen to Item.OP_LEFTPAREN, R.id.rightparen to Item.OP_RIGHTPAREN,
            R.id.ln to Item.OP_LN, R.id.log to Item.OP_LOG, R.id.log2x to Item.OP_LOG2, R.id.mod to Item.OP_MOD,
            R.id.reci to Item.OP_1X, R.id.sqrt to Item.OP_SQRT, R.id.twoc to Item.OP_2X, R.id.x2 to Item.OP_X2,
            R.id.x3 to Item.OP_X3, R.id.x_sqrt_y to Item.OP_XY, R.id.yx to Item.OP_YX,
        )
    }
}
