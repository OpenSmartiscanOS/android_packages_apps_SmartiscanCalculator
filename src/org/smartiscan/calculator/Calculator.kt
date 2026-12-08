package org.smartiscan.calculator

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.TextUtils
import android.view.KeyEvent
import android.view.View
import org.smartiscan.calculator.logic.CalcConfig
import org.smartiscan.calculator.logic.CalcHost
import org.smartiscan.calculator.logic.CalculatorLogic
import org.smartiscan.calculator.logic.HostHolder
import org.smartiscan.calculator.logic.Item
import org.smartiscan.calculator.logic.LastResult
import org.smartiscan.calculator.logic.SavedState
import org.smartiscan.calculator.logic.UIState
import org.smartiscan.sdk.theme.ThemeInfo
import org.smartiscan.sdk.theme.ThemeManager
import java.math.BigDecimal

/**
 * The calculator screen (A11 Calculator): portrait with the basic keys, landscape with the scientific
 * keys. Rotation rebuilds the screen; the logic and what it shows survive in [CalculatorLogic],
 * [UIState] and [LastResult].
 */
open class Calculator : Activity(), CalcHost {
    lateinit var logic: CalculatorLogic
        private set

    private lateinit var skin: Skin
    private lateinit var controller: KeyController
    private lateinit var layout: CalcLayout
    private lateinit var input: DisplayInputView
    private lateinit var result: DisplayResultView
    private lateinit var shine: ShineAnimator
    private var sound: HammerSound? = null
    private var vibrator: Vibrator? = null
    private val handler = Handler(Looper.getMainLooper())
    private var builtLandscape = false
    // what the landscape screen shows now; null after a rebuild
    private var shownSecond: Boolean? = false
    private var shownRad: Boolean? = false

    private val themeListener = ThemeManager.ThemeListener { _: ThemeInfo -> onThemeChanged() }

    private fun isLandscape() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        HostHolder.current = this
        skin = Skin(this)
        sound = HammerSound(this)
        vibrator = getSystemService(Vibrator::class.java)
        controller = KeyController(this)
        controller.attach()
        shine = ShineAnimator { map -> if (::result.isInitialized) result.digitAlpha = map }
        logic = CalculatorLogic()
        SavedState.logic?.let { logic.restoreState(it) }
        SavedState.clear()
        buildContent()
        ThemeManager.from(this).addListener(mainExecutor, themeListener)
    }

    /** Builds the screen for the current orientation and starts reading the pictures of the two rows. */
    private fun buildContent() {
        builtLandscape = isLandscape()
        shownSecond = false
        shownRad = false
        layout = CalcLayout(this, skin, controller, builtLandscape) { getMaxDigit() }
        setContentView(layout.build(skin.color("status_bar_underline", DEFAULT_STATUS_UNDERLINE)))
        input = layout.input
        result = layout.result
        input.setOnTouchListener(controller)
        result.setOnTouchListener(controller)
        layout.copy.setOnClickListener { copyResult() }
        Thread {
            input.load()
            result.load()
        }.start()
        updateUI()
    }

    private fun onThemeChanged() {
        shine.cancel()
        skin.reset()
        sound?.release()
        sound = HammerSound(this)
        buildContent()
        reset()
        setInitialValue()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        shine.cancel()
        skin.reset()
        buildContent()
        reset()
        setInitialValue()
    }

    override fun onStart() {
        super.onStart()
        setInitialValue()
    }

    override fun onResume() {
        super.onResume()
        handler.post {
            if (builtLandscape != isLandscape()) onConfigurationChanged(resources.configuration)
            updateUI()
            logic.restoreDisplay(this)
        }
    }

    override fun onPause() {
        super.onPause()
        if (shine.running) shine.cancel()
    }

    override fun onDestroy() {
        super.onDestroy()
        // the next activity in this process continues the expression, also after Back (A11). A11 dropped it
        // when the window was swiped away (hidden onWindowDismissed); there is no public callback for that.
        SavedState.logic = logic.saveState()
        ThemeManager.from(this).removeListener(themeListener)
        controller.detach()
        handler.removeCallbacksAndMessages(null)
        sound?.release()
        sound = null
        if (HostHolder.current === this) HostHolder.current = null
    }

    /** The number of the last session, or the error, as the first thing on screen (A11 setInitialValue). */
    private fun setInitialValue() {
        if (LastResult.isError) {
            logic.setError()
            logic.showInputData()
            return
        }
        val s = LastResult.number?.toString()
        if (!TextUtils.isEmpty(s)) logic.setInitialValue(s!!)
        UIState.showAC = 2
    }

    // ------------------------------------------------------------------ feedback

    fun vibrate() {
        val v = vibrator ?: return
        if (v.hasVibrator()) v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
    }

    fun playDown() {
        sound?.playDown()
    }

    // ------------------------------------------------------------------ copy bubble

    private fun showClipBubble(show: Boolean) {
        val bubble = layout.copy
        if (!show) {
            bubble.visibility = View.INVISIBLE
            return
        }
        val resultWidth = result.getResultWidth()
        val loc = IntArray(2)
        result.getLocationInWindow(loc)
        bubble.x = ((loc[0] + result.width) - ((bubble.width - resultWidth) / 2) - resultWidth).toFloat()
        bubble.y = (loc[1] - bubble.height).toFloat()
        bubble.visibility = View.VISIBLE
    }

    /** Puts the number on the clipboard, hides the bubble and shines the digits. */
    private fun copyResult() {
        val value = logic.getClipValue()
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("calc", value))
        UIState.showClip = false
        updateUI()
        shine.start(result.getDisplayedLength())
    }

    // ------------------------------------------------------------------ keyboard

    private fun click(id: Int): Boolean {
        findViewById<View>(id)?.performClick()
        return true
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val code = e.keyCode
        if (code == KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(e)
        if (e.action == KeyEvent.ACTION_UP) return true
        val ctrl = e.isCtrlPressed
        val shift = e.isShiftPressed
        return when (code) {
            KeyEvent.KEYCODE_C -> {
                if (ctrl) copyResult()
                true
            }
            KeyEvent.KEYCODE_PERIOD, KeyEvent.KEYCODE_NUMPAD_DOT -> click(R.id.dot)
            KeyEvent.KEYCODE_SPACE -> click(if (UIState.showAC == 2) R.id.ac else R.id.c)
            KeyEvent.KEYCODE_SLASH, KeyEvent.KEYCODE_NUMPAD_DIVIDE -> click(R.id.div)
            KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_NUMPAD_ADD -> click(R.id.add)
            KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_NUMPAD_ENTER -> click(if (shift) R.id.add else R.id.equal)
            KeyEvent.KEYCODE_ENTER -> click(R.id.equal)
            KeyEvent.KEYCODE_DEL -> click(R.id.del)
            KeyEvent.KEYCODE_MINUS, KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> click(R.id.minus)
            KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_NUMPAD_MULTIPLY -> click(R.id.mul)
            KeyEvent.KEYCODE_NUM_LOCK -> {
                val ac = findViewById<View>(R.id.ac)
                click(if (ac != null && ac.visibility == View.VISIBLE) R.id.ac else R.id.c)
            }
            KeyEvent.KEYCODE_1 -> if (ctrl) setPortrait() else click(R.id.digit1)
            KeyEvent.KEYCODE_2 -> if (ctrl) setLandscape() else click(R.id.digit2)
            KeyEvent.KEYCODE_8 -> click(if (shift) R.id.mul else R.id.digit8)
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> click(KeyController.DIGITS[code - KeyEvent.KEYCODE_0])
            in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 ->
                click(KeyController.DIGITS[code - KeyEvent.KEYCODE_NUMPAD_0])
            else -> super.dispatchKeyEvent(e)
        }
    }

    private fun setPortrait(): Boolean {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        return true
    }

    private fun setLandscape(): Boolean {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        return true
    }

    // ------------------------------------------------------------------ CalcHost

    override fun displayInput(s: String) = result.displayInput(s)

    override fun displayValue(bd: BigDecimal): String = result.displayValue(bd)

    override fun reset() {
        input.reset()
        result.reset()
    }

    override fun showError() = result.showError()

    override fun displayProcedure(items: List<Item>) = input.showProcedure(items)

    override fun resetShowView() = input.reset()

    override fun getMaxDigit(): Int = if (isLandscape()) CalcConfig.maxLand else CalcConfig.maxPort

    override fun beginTranslateShowX(x: Float) = input.beginTranslate(x)

    override fun updateShowX(x: Float) = input.movePosition(x)

    override fun endTranslateShowX(x: Float) = input.endTranslate()

    override fun highlight(op: Int) {
        cancelHighlightIfHave()
        setHighlightFlag(op)
    }

    override fun setHighlightFlag(op: Int) {
        UIState.highlightOp = op
    }

    override fun cancelHighlightIfHave() {
        for (op in intArrayOf(Item.OP_ADD, Item.OP_MINUS, Item.OP_MUL, Item.OP_DIV, UIState.highlightOp)) {
            operatorKey(op)?.cancelHighlight()
        }
    }

    private fun operatorKey(op: Int): HammerButton? {
        val id = when (op) {
            Item.OP_ADD -> R.id.add
            Item.OP_MINUS -> R.id.minus
            Item.OP_MUL -> R.id.mul
            Item.OP_DIV -> R.id.div
            Item.OP_YX -> R.id.yx
            Item.OP_XY -> R.id.x_sqrt_y
            Item.OP_EE -> R.id.ee
            else -> return null
        }
        return findViewById<View>(id) as? HammerButton
    }

    override fun updateMemoHighlight(exists: Boolean) {
        UIState.existMemo = exists
        updateUI()
    }

    override fun updateUI() {
        if (!::layout.isInitialized) return
        showClearKey(UIState.showAC)
        showAdvance(UIState.showAdvance)
        showRad(UIState.showRad)
        showClipBubble(UIState.showClip)
        UIState.showClip = false
        cancelHighlightIfHave()
        if (!builtLandscape) operatorKey(UIState.highlightOp)?.setHighlight()
        (findViewById<View>(R.id.mr) as? HammerButton)?.let {
            if (UIState.existMemo) it.setHighlight() else it.cancelHighlight()
        }
    }

    private fun vis(id: Int, visible: Boolean) {
        findViewById<View>(id)?.visibility = if (visible) View.VISIBLE else View.INVISIBLE
    }

    /** 0: del, 1: C, 2: AC. */
    private fun showClearKey(mode: Int) {
        when (mode) {
            0 -> { vis(R.id.del, true); vis(R.id.ac, false); vis(R.id.c, false) }
            1 -> { vis(R.id.del, false); vis(R.id.ac, false); vis(R.id.c, true) }
            2 -> { vis(R.id.del, false); vis(R.id.ac, true); vis(R.id.c, false) }
        }
    }

    /** The "2nd" key: inverse and hyperbolic functions instead of the plain ones. */
    private fun showAdvance(second: Boolean) {
        if (findViewById<View>(R.id.sin) == null) return
        for (id in intArrayOf(R.id.sin, R.id.cos, R.id.tan, R.id.ln, R.id.sinh, R.id.cosh, R.id.tanh, R.id.ex)) vis(id, !second)
        for (id in intArrayOf(R.id.sin_reci, R.id.cos_reci, R.id.tan_reci, R.id.log2x, R.id.sinh_reci, R.id.cosh_reci,
            R.id.tanh_reci, R.id.twoc)) vis(id, second)
        if (shownSecond != second) {
            shownSecond = second
            (findViewById<View>(R.id.second) as? android.widget.ImageView)
                ?.setImageDrawable(skin.drawable(if (second) "nd2_highlight" else "nd2"))
        }
    }

    private fun showRad(rad: Boolean) {
        val label = findViewById<View>(R.id.rad_deg) ?: return
        if (shownRad != rad) {
            shownRad = rad
            label.background = skin.drawable(if (rad) "pic_rad" else "pic_deg")
        }
        vis(R.id.rad, !rad)
        vis(R.id.deg, rad)
    }

    companion object {
        const val DEFAULT_STATUS_UNDERLINE = 0xFFDCDBDA.toInt()
    }
}
