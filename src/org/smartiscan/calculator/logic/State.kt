package org.smartiscan.calculator.logic

import java.math.BigDecimal

/** What the screen shows apart from the typed expression (A11 UIState, one per process). */
object UIState {
    /** 0: Del, 1: C, 2: AC on the clear key. */
    @JvmField var showAC: Int = 2
    @JvmField var showAdvance: Boolean = false
    @JvmField var showRad: Boolean = false
    @JvmField var highlightOp: Int = -1
    @JvmField var existMemo: Boolean = false
    @JvmField var showClip: Boolean = false
}

/** The last shown number, kept for the next start of the activity (A11 Result, one per process). Named LastResult: kotlin.Result exists. */
object LastResult {
    const val MODE_SCIENCE = 1
    const val MODE_SIMPLE = 2

    @JvmField var isError: Boolean = false
    @JvmField var number: NNumber? = TermFactory.createNumber(Item.DEFAULT_VALUE) as NNumber
    @JvmField var parentMode: Int = MODE_SIMPLE

    fun clear() {
        isError = false
        number = TermFactory.createNumber(Item.DEFAULT_VALUE) as NNumber
        parentMode = MODE_SIMPLE
    }

    fun setIsError(error: Boolean = true) {
        isError = error
    }

    fun setNumber(s: String) {
        number = TermFactory.createNumber(s) as NNumber
    }

    fun setResult(s: String, mode: Int) {
        isError = false
        setNumber(s)
        parentMode = mode
    }
}

/** A snapshot of the logic, so a new activity continues where the old one stopped (A11 SavedInstanceHelper). */
class LogicState(
    val isError: Boolean,
    val existMemo: Boolean,
    val inputFieldEmpty: Boolean,
    val isShowMemory: Boolean,
    val memory: BigDecimal,
    val displayValue: BigDecimal,
    val displayMode: CalculatorLogic.DisplayMode,
    val terms: List<Term>,
    val savedItems: List<Item>,
)

object SavedState {
    @JvmField var logic: LogicState? = null

    fun clear() {
        logic = null
    }
}
