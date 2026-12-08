package org.smartiscan.calculator.logic

import java.math.BigDecimal

/** The two rows of the display (A11 IDisplay). */
interface IDisplay {
    fun displayInput(s: String)
    fun displayValue(bd: BigDecimal): String
    fun reset()
    fun showError()
}

/** What the logic needs from the screen (the calls A11 made on Calculator.getInstance()). */
interface CalcHost : IDisplay {
    fun updateUI()
    fun highlight(op: Int)
    fun cancelHighlightIfHave()
    fun setHighlightFlag(op: Int)
    fun updateMemoHighlight(exists: Boolean)
    fun getMaxDigit(): Int
    fun displayProcedure(items: List<Item>)
    fun resetShowView()
    fun beginTranslateShowX(x: Float)
    fun updateShowX(x: Float)
    fun endTranslateShowX(x: Float)

}

/** The activity on screen, null when there is none (A11 Calculator.getInstance()). */
object HostHolder {
    @JvmStatic
    @Volatile
    var current: CalcHost? = null
}

/**
 * The state machine behind the keys (A11 CalculatorLogic). The typed expression is a list of
 * [Term]s; the screen gets the number being typed (result row) and the expression as [Item]s
 * (input row).
 */
class CalculatorLogic {
    enum class DisplayMode { INPUT, DISPLAY }

    private var existMemo = false
    private var inputFieldEmpty = true
    private var isShowMemory = false
    private var memory: BigDecimal = BigDecimal.ZERO
    private var displayValue: BigDecimal = BigDecimal.ZERO
    private val terms = ArrayList<Term>()
    private val savedTmpList = ArrayList<Item>()
    private var displayMode = DisplayMode.INPUT
    private var isError = false

    private fun host(): CalcHost? = HostHolder.current

    private fun addEqualsTerm() {
        terms.add(TermFactory.createTerm(Item(true, Item.OP_EQUALS, Item.DEFAULT_VALUE))!!)
    }

    private fun addHighLight(item: Item) {
        val op = item.op
        if (op == Item.OP_ADD || op == Item.OP_MINUS || op == Item.OP_MUL || op == Item.OP_DIV) host()?.highlight(op)
    }

    private fun addMemoryDataToInputField() {
        if (terms.isNotEmpty()) {
            val last = terms[terms.size - 1]
            if (last is Operator) {
                // only a minus sign in front of the number being typed counts as part of it
                if (last.opId != Operator.OP_NEGATE) {
                    addMemoryDataToList(memory.toString())
                    return
                }
            } else if (last !is NNumber) {
                return
            }
            removeLastNumber()
        }
        addMemoryDataToList(memory.toString())
    }

    private fun addMemoryDataToList(s: String) {
        if (s.isEmpty()) return
        for (c in s) terms.add(if (c == '-') TermFactory.createNegate() else TermFactory.createNumber(c.toString()))
    }

    private fun calculateAndShowResult() {
        if (terms.size > 1) {
            terms.removeAt(terms.size - 1)
            val last = terms[terms.size - 1]
            if (last is Operator) {
                if (last.opId != Operator.OP_RIGHTPAREN && !last.isLeftOperator() && !last.isRightOperator()) {
                    terms.remove(last)
                }
            }
        }
        val status = formatTerms(terms)
        if (status < -1) {
            // A11 only logged here
        } else {
            if (status != 0) return
            val result = MathSupports.calculate(terms, UIState.showRad, CalcConfig.maxLand)
            if (result != null) {
                show(result)
                Varible.ans = result.toString()
                return
            }
        }
        setError()
    }

    /** Turns the typed digits into numbers and puts the implicit multiplication between neighbours. */
    private fun formatTerms(list: MutableList<Term>?): Int {
        if (list == null || list.isEmpty()) return -1
        var number: NNumber? = null
        var i = 0
        var collecting = false
        while (i < list.size) {
            if (list[i] is NNumber && list[i] !is Varible) {
                if (!collecting) {
                    number = NNumber()
                    collecting = true
                }
                number!!.append(list[i].toString())
                list.removeAt(i)
                i--
            } else if (collecting) {
                list.add(i, number!!)
                i++
                number = null
                collecting = false
            }
            i++
        }
        if (collecting) list.add(number!!)
        var j = 0
        while (j < list.size - 1) {
            val a = list[j]
            val k = j + 1
            val b = list[k]
            val aIsNumber = a is NNumber
            if (aIsNumber && b is Operator && b.opId == Operator.OP_NEGATE) return -2
            val aIsOperator = a is Operator
            if (aIsOperator && (a as Operator).opId == Operator.OP_RIGHTPAREN && b is NNumber) return -3
            val ca: Int = if (aIsOperator) {
                val o = a as Operator
                if (!o.leftBinding || o.rightBinding) 0 else 12
            } else if (aIsNumber) 3 else 0
            val cb: Int = if (b is Operator) {
                if (b.leftBinding || !b.rightBinding) 0 else 10
            } else if (b is Varible) 5 else 0
            if ((ca and cb) != 0) {
                list.add(k, TermFactory.createPointMultiply())
                j = k
            }
            j++
        }
        return 0
    }

    private fun getFirstChar(): Char {
        val t = terms[0]
        if (t is Operator && t.opId == Operator.OP_NEGATE) return '-'
        if (t !is NNumber || t is Varible) return '0'
        return t.value[0]
    }

    private fun getNumberStringFromIndex(list: List<Term>, from: Int): String? {
        if (list.isEmpty() || from < 0 || from > list.size) return null
        val sb = StringBuilder()
        var i = from
        while (i >= 0 && list[i] is NNumber && list[i] !is Varible) {
            sb.append(list[i].toString())
            i--
        }
        return sb.toString()
    }

    private fun isExceedMaxLength(): Boolean {
        val last = getLastNumber()
        if (last.isEmpty()) return false
        var length = last.length
        if (last.contains(".")) length--
        return length >= (host()?.getMaxDigit() ?: CalcConfig.maxPort)
    }

    private fun removeLastNumber() {
        for (i in terms.size - 1 downTo 0) {
            val t = terms[i]
            val minus = t is Operator && t.opId == Operator.OP_NEGATE
            if (t !is NNumber && !minus) return
            terms.remove(t)
        }
    }

    private fun resetHighLight() {
        host()?.cancelHighlightIfHave()
        host()?.setHighlightFlag(-1)
    }

    private fun setInputViewStatus(empty: Boolean) {
        inputFieldEmpty = empty
    }

    /** AC: clear everything, including the memory flag of the display. */
    fun ac() {
        val h = host() ?: return
        LastResult.clear()
        h.reset()
        displayMode = DisplayMode.INPUT
        displayValue = BigDecimal.ZERO
        terms.clear()
        isError = false
        setInputViewStatus(true)
        resetHighLight()
        Varible.resetAns()
        onInputChanged()
        isShowMemory = false
    }

    fun beginTranslate(x: Float) {
        host()?.beginTranslateShowX(x)
    }

    /** C: clear the expression, show AC next. */
    fun c() {
        val h = host() ?: return
        LastResult.clear()
        h.reset()
        displayMode = DisplayMode.INPUT
        displayValue = BigDecimal.ZERO
        terms.clear()
        isError = false
        Varible.resetAns()
        setInputViewStatus(true)
        resetHighLight()
        UIState.showAC = 2
        h.updateUI()
        onInputChanged()
    }

    /** A key of an operator or function. */
    fun dealOp(item: Item) {
        if (isError || host() == null) return
        if (displayMode == DisplayMode.DISPLAY) terms.clear()
        val operator = TermFactory.createTerm(item) as? Operator ?: return
        var add = true
        if (terms.isNotEmpty()) {
            val last = terms[terms.size - 1]
            if (last is Operator) {
                if (item.op == Item.OP_NEGATE) {
                    if (last.opId == Operator.OP_NEGATE) {
                        terms.removeAt(terms.size - 1)
                        add = false
                    }
                } else if (!last.isLeftOperator() && !operator.isRightOperator()) {
                    if (last.opId == Operator.OP_NEGATE) terms.removeAt(terms.size - 1)
                    terms.removeAt(terms.size - 1)
                }
            } else if (last is NNumber && last !is Varible && item.op == Item.OP_NEGATE) {
                // +/- on the number being typed: put a minus in front of it, or take it away
                val sb = StringBuilder()
                var index = terms.size - 1
                var firstIndex = -1
                while (index >= 0) {
                    val t = terms[index]
                    if (t !is NNumber) {
                        if (t !is Operator) {
                            // not a number or operator: skipped, as in A11 (keeps index)
                            continue
                        } else if (t.opId != Operator.OP_NEGATE) {
                            break
                        } else {
                            sb.append("-")
                        }
                    } else {
                        sb.append(t.value)
                    }
                    val at = index
                    index--
                    firstIndex = at
                }
                val s = sb.toString()
                if (s.contains("-")) {
                    terms.removeAt(firstIndex)
                } else {
                    var length = s.length
                    if (s.contains(".")) length--
                    if (length >= (host()?.getMaxDigit() ?: CalcConfig.maxPort)) return
                    terms.add(firstIndex, operator)
                }
                add = false
            }
        } else if (operator.leftBinding && displayMode == DisplayMode.DISPLAY) {
            terms.add(Varible(Operator.OP_ANS))
            isShowMemory = false
        } else if (item.op == Item.OP_NEGATE) {
            if (existMemo && isShowMemory) {
                val s = memory.toString()
                var start = 1
                if (s[0] != '-') {
                    terms.add(operator)
                    start = 0
                }
                for (i in start until s.length) terms.add(TermFactory.createNumber(s[i].toString()))
            } else {
                terms.add(operator)
                terms.add(TermFactory.createNumber(Item.DEFAULT_VALUE))
            }
            add = false
        } else if (operator.leftBinding) {
            return
        }
        if (add) terms.add(operator)
        setInputViewStatus(false)
        savedTmpList.clear()
        addHighLight(item)
        displayValue = BigDecimal.ZERO
        onInputChanged()
    }

    /** pi, Ran# (their value is looked up when the expression is evaluated). */
    private fun dealVarible(id: Int) {
        if (isError) return
        if (displayMode == DisplayMode.DISPLAY) terms.clear()
        terms.add(Varible(id))
        setInputViewStatus(false)
        onInputChanged()
    }

    fun endTranslate(x: Float) {
        host()?.endTranslateShowX(x)
    }

    /** The number the copy bubble puts on the clipboard. */
    fun getClipValue(): String {
        if (isError) return ERROR
        return LastResult.number?.value ?: Item.DEFAULT_VALUE
    }

    fun getLastNumber(): String {
        val sb = StringBuilder()
        for (i in terms.size - 1 downTo 0) {
            val t = terms[i]
            if ((t !is NNumber || t is Varible) && !(t is Operator && t.opId == Operator.OP_NEGATE)) break
            sb.append(t.toString())
        }
        return sb.reverse().toString()
    }

    fun getLastNumberFilterOper(): String {
        val sb = StringBuilder()
        for (i in terms.size - 1 downTo 0) {
            val t = terms[i]
            if (t is NNumber) {
                if (t is Varible) {
                    if (t.id == Operator.OP_ANS) {
                        sb.append("sna")
                        break
                    }
                } else {
                    sb.append(t.toString())
                }
            } else if (!(t is Operator && t.opId == Operator.OP_NEGATE)) {
                if (sb.toString().isNotEmpty()) break
            } else {
                sb.append(t.toString())
            }
        }
        return sb.reverse().toString()
    }

    /** A digit or the point. */
    fun insert(s: String) {
        if (isError) isError = false
        if (displayMode == DisplayMode.DISPLAY) {
            terms.clear()
            displayMode = DisplayMode.INPUT
        }
        if (s == ".") {
            if (terms.isEmpty()) {
                terms.add(TermFactory.createNumber(Item.DEFAULT_VALUE))
            } else {
                val last = terms[terms.size - 1]
                if (last is Operator) {
                    terms.add(TermFactory.createNumber(Item.DEFAULT_VALUE))
                } else if (last is NNumber) {
                    val n = getNumberStringFromIndex(terms, terms.size - 1)
                    if (n != null && n.contains(".")) return
                }
            }
        } else if (terms.size > 0) {
            val last = getLastNumber()
            if (last == Item.DEFAULT_VALUE || last == "-0") {
                if (s == Item.DEFAULT_VALUE) return
                terms.removeAt(terms.size - 1)
            }
        }
        if (isExceedMaxLength()) return
        setInputViewStatus(false)
        isShowMemory = false
        terms.add(TermFactory.createNumber(s))
        resetHighLight()
        onInputChanged()
    }

    fun madd() {
        val h = host() ?: return
        if (isError) return
        var v = displayValue
        if (existMemo) v = memory.add(v) else existMemo = true
        memory = v
        UIState.showAC = 1
        h.updateUI()
        h.updateMemoHighlight(true)
        displayMode = DisplayMode.DISPLAY
        isShowMemory = true
    }

    fun mc() {
        val h = host() ?: return
        if (isError) return
        existMemo = false
        memory = BigDecimal.ZERO
        h.updateMemoHighlight(existMemo)
        isShowMemory = false
    }

    fun mminus() {
        val h = host() ?: return
        if (isError) return
        val v = displayValue
        if (!existMemo) existMemo = true
        memory = memory.subtract(v)
        UIState.showAC = 1
        h.updateUI()
        h.updateMemoHighlight(true)
        displayMode = DisplayMode.DISPLAY
        isShowMemory = true
    }

    fun mr() {
        if (isError || !existMemo || host() == null) return
        isShowMemory = true
        if (displayMode == DisplayMode.DISPLAY) {
            terms.clear()
        } else if (terms.isEmpty()) {
            displayMode = DisplayMode.DISPLAY
            show(memory)
        }
        addMemoryDataToInputField()
        onInputChanged()
    }

    fun onAdvanceClick() {
        val h = host() ?: return
        UIState.showAdvance = !UIState.showAdvance
        h.updateUI()
    }

    fun onDegClick() {
        val h = host() ?: return
        UIState.showRad = false
        h.updateUI()
    }

    /** Del: one digit or one operator less. */
    fun onDelete() {
        if (terms.size > 0) {
            val first = getFirstChar()
            val last = getLastNumber()
            if (first != '-' || terms.size != 2 || last.length != 2) {
                val removed = terms.removeAt(terms.size - 1)
                if (removed is NNumber && removed !is Varible) {
                    val s = removed.value
                    if (s.length > 1) terms.add(terms.size, NNumber(s.substring(0, s.length - 1)))
                }
            } else if (last[1] != '0') {
                terms.removeAt(1)
                terms.add(TermFactory.createNumber(Item.DEFAULT_VALUE))
            } else {
                terms.removeAt(0)
            }
        }
        onInputChanged()
    }

    /** =. */
    fun onEnter() {
        val h = host() ?: return
        if (isError || terms.isEmpty() || displayMode == DisplayMode.DISPLAY) return
        addEqualsTerm()
        displayMode = DisplayMode.DISPLAY
        UIState.showAC = 1
        h.updateUI()
        showInputData()
        calculateAndShowResult()
    }

    fun onInputChanged() {
        val h = host() ?: return
        displayMode = DisplayMode.INPUT
        UIState.showAC = if (terms.isEmpty()) 2 else 0
        h.updateUI()
        showInputData()
        val last = getLastNumberFilterOper()
        h.displayInput(last)
        val shown: String
        if (last == ANS) {
            shown = last
        } else {
            displayValue = CalcMath.parseStringToDecimal(last)
            shown = if (CalcMath.isNegativeZero(last)) last else displayValue.toString()
        }
        LastResult.setResult(shown, 1)
    }

    fun onRadClick() {
        val h = host() ?: return
        UIState.showRad = true
        h.updateUI()
    }

    fun pi() = dealVarible(Operator.OP_PI)

    fun rand() = dealVarible(Operator.OP_RANDOM)

    /** Draws the number again after the screen was rebuilt. */
    fun restoreDisplay(display: IDisplay) {
        if (host() == null) return
        if (isError) {
            display.showError()
            return
        }
        val s = LastResult.number?.toString()
        if (s == ANS) {
            host()?.displayInput(s)
            return
        }
        host()?.displayValue(displayValue)
    }

    /** The logic keeps no reference to the activity, so there is nothing to release. */
    fun setCalculatorInstance() {}

    fun setClipMenuVisibility(visible: Boolean) {
        val h = host() ?: return
        UIState.showClip = visible
        h.updateUI()
    }

    fun setError() {
        val h = host() ?: return
        isError = true
        h.updateUI()
        h.showError()
        Varible.resetAns()
        LastResult.setIsError()
    }

    /** Shows [s] (the number of the last session) as the starting value. */
    fun setInitialValue(s: String) {
        val h = host() ?: return
        if (s.isEmpty()) return
        h.updateUI()
        if (s == ANS) {
            h.displayInput(s)
        } else {
            val bd = try {
                CustomBigDecimal(s)
            } catch (e: Exception) {
                BigDecimal(Item.DEFAULT_VALUE)
            }
            show(bd)
        }
        if (inputFieldEmpty) return
        if (savedTmpList.size > 0) h.displayProcedure(savedTmpList) else showInputData()
    }

    fun show(bd: BigDecimal?) {
        val h = host() ?: return
        if (bd == null) {
            setError()
            return
        }
        try {
            h.displayValue(bd)
            val s = if (CalcMath.isNegativeZero(bd.toString())) bd.toString()
            else CalcMath.getDisplayByValueAndLength(bd, h.getMaxDigit())
            LastResult.setResult(s, 1)
            displayValue = bd
        } catch (e: NumberFormatException) {
            setError()
        }
    }

    fun showInputData() {
        savedTmpList.clear()
        if (terms.size <= 0) {
            host()?.resetShowView()
        } else {
            transTerm2Item()
            host()?.displayProcedure(savedTmpList)
        }
    }

    private fun transTerm2Item() {
        for (t in terms) {
            try {
                val item: Item = if (t is Operator) {
                    if (t.opId == Operator.OP_POINT_MULTIPLY) continue
                    Item(true, TermFactory.trans2ItemId(t.opId), Item.DEFAULT_VALUE)
                } else if (t is Varible) {
                    Item(false, TermFactory.trans2ItemId(t.id), Item.DEFAULT_VALUE)
                } else {
                    Item(false, 0, t.toString())
                }
                savedTmpList.add(item)
            } catch (e: NumberFormatException) {
                // an unreadable term is left out
            }
        }
    }

    fun updateTranslateX(x: Float) {
        host()?.updateShowX(x)
    }

    /** The state for a new activity. */
    fun saveState(): LogicState = LogicState(
        isError, existMemo, inputFieldEmpty, isShowMemory, memory, displayValue, displayMode,
        terms.map { it.copy() }, savedTmpList.map { it.copy() },
    )

    fun restoreState(s: LogicState) {
        isError = s.isError
        existMemo = s.existMemo
        inputFieldEmpty = s.inputFieldEmpty
        isShowMemory = s.isShowMemory
        memory = s.memory
        displayValue = s.displayValue
        displayMode = s.displayMode
        terms.clear()
        terms.addAll(s.terms.map { it.copy() })
        savedTmpList.clear()
        savedTmpList.addAll(s.savedItems.map { it.copy() })
    }

    companion object {
        const val ERROR = "ERROR"
        const val ANS = "ans"
    }
}
