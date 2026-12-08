package org.smartiscan.calculator.logic

import java.math.BigDecimal

/** An element of the expression being typed (A11 MathSupports.Term and subclasses). */
open class Term {
    /** A copy for saved state. */
    open fun copy(): Term = Term()
}

/** A number, built up digit by digit; its text is the value. */
open class NNumber(@JvmField var value: String = "") : Term() {
    fun append(s: String) {
        value += s
    }

    fun toBigDecimal(): BigDecimal = BigDecimal(value)

    override fun toString(): String = value

    override fun copy(): Term = NNumber(value)
}

/** pi, Ran# and Ans: numbers whose value is looked up (Ran# once, when it is made). */
class Varible(@JvmField val id: Int) : NNumber() {
    init {
        if (id == Operator.OP_RANDOM) value = valueOf(id)
    }

    override fun toString(): String = if (id == Operator.OP_RANDOM) value else valueOf(id)

    override fun copy(): Term = Varible(id).also { it.value = value }

    companion object {
        /** The last result, for Ans. */
        @JvmStatic
        var ans: String = Item.DEFAULT_VALUE

        fun valueOf(id: Int): String = when (id) {
            Operator.OP_PI -> "3.141592653589793"
            Operator.OP_RANDOM -> Math.random().toString()
            Operator.OP_ANS -> ans
            else -> ""
        }

        @JvmStatic
        fun resetAns() {
            ans = Item.DEFAULT_VALUE
        }
    }
}

/** What an operator computes: one argument for the unary ones, two for the binary ones. */
fun interface Operate {
    fun calc(args: Array<NNumber>, rad: Boolean): NNumber?
}

/** An operator in the expression. [mLeftBinding]/[mRightBinding]: it takes an operand on that side. */
class Operator(
    @JvmField val opId: Int,
    @JvmField val leftBinding: Boolean,
    @JvmField val rightBinding: Boolean,
    @JvmField val operate: Operate?,
) : Term() {
    fun getPri(): Int = opId shr 8

    /** Takes an operand on the left only: x^2, x!, %. */
    fun isLeftOperator(): Boolean = leftBinding && !rightBinding

    /** Takes an operand on the right only: sin, sqrt, (, negate. */
    fun isRightOperator(): Boolean = !leftBinding && rightBinding

    override fun toString(): String = getOperator(opId)

    override fun copy(): Term = Operator(opId, leftBinding, rightBinding, operate)

    companion object {
        const val OP_1X = 2053
        const val OP_2X = 1564
        const val OP_ADD = 513
        const val OP_ANS = 2594
        const val OP_COS = 1550
        const val OP_COSH = 1558
        const val OP_COSH_1 = 1562
        const val OP_COS_1 = 1554
        const val OP_DIV = 772
        const val OP_EE = 1053
        const val OP_EQUALS = 2598
        const val OP_EX = 1560
        const val OP_FAC = 2057
        const val OP_LEFTPAREN = 30
        const val OP_LN = 1552
        const val OP_LOG = 1548
        const val OP_LOG2 = 1556
        const val OP_MINUS = 514
        const val OP_MOD = 2048
        const val OP_MUL = 771
        const val OP_NEGATE = 1571
        const val OP_PI = 2592
        const val OP_POINT_MULTIPLY = 1573
        const val OP_POWER = 2084
        const val OP_RANDOM = 2593
        const val OP_RIGHTPAREN = 2335
        const val OP_SIN = 1549
        const val OP_SINH = 1557
        const val OP_SINH_1 = 1561
        const val OP_SIN_1 = 1553
        const val OP_SQRT = 1546
        const val OP_TAN = 1551
        const val OP_TANH = 1559
        const val OP_TANH_1 = 1563
        const val OP_TAN_1 = 1555
        const val OP_X2 = 2054
        const val OP_X3 = 2055
        const val OP_XY = 1035
        const val OP_YX = 1032

        fun getOperator(id: Int): String = when (id) {
            OP_ADD -> "+"
            OP_MINUS -> "-"
            OP_MUL -> "*"
            OP_DIV -> "/"
            OP_LEFTPAREN -> "("
            OP_YX -> "^"
            OP_XY -> "y√x"
            OP_EE -> "ee"
            OP_SQRT -> "√"
            OP_NEGATE -> "-"
            OP_POINT_MULTIPLY -> "@"
            OP_MOD -> "%"
            OP_FAC -> "!"
            OP_RIGHTPAREN -> ")"
            OP_EQUALS -> "="
            OP_LOG -> "log"
            OP_SIN -> "sin"
            OP_COS -> "cos"
            OP_TAN -> "tan"
            OP_LN -> "ln"
            OP_SIN_1 -> "asin"
            OP_COS_1 -> "acos"
            OP_TAN_1 -> "atan"
            OP_LOG2 -> "log2"
            OP_SINH -> "sinh"
            OP_COSH -> "cosh"
            OP_TANH -> "tanh"
            OP_EX -> "e^"
            OP_SINH_1 -> "asinh"
            OP_COSH_1 -> "acosh"
            OP_TANH_1 -> "atanh"
            OP_2X -> "2^"
            OP_1X -> "^-1"
            OP_X2 -> "^2"
            OP_X3 -> "^3"
            OP_PI -> "π"
            OP_RANDOM -> "Ran#"
            OP_ANS -> "Ans"
            else -> ""
        }
    }
}

/** Builds [Term]s from keys and converts between the key codes ([Item]) and the term codes ([Operator]). */
object TermFactory {
    // Item operator code -> Operator code (A11 TermFactory.f382a)
    private val toOperator: Map<Int, Int> = mapOf(
        Item.OP_MOD to 2048, Item.OP_ADD to 513, Item.OP_MINUS to Operator.OP_MINUS, Item.OP_MUL to Operator.OP_MUL,
        Item.OP_DIV to Operator.OP_DIV, Item.OP_1X to Operator.OP_1X, Item.OP_X2 to Operator.OP_X2,
        Item.OP_X3 to Operator.OP_X3, Item.OP_YX to Operator.OP_YX, Item.OP_FAC to Operator.OP_FAC,
        Item.OP_SQRT to Operator.OP_SQRT, Item.OP_XY to Operator.OP_XY, Item.OP_LOG to Operator.OP_LOG,
        Item.OP_SIN to Operator.OP_SIN, Item.OP_COS to Operator.OP_COS, Item.OP_TAN to Operator.OP_TAN,
        Item.OP_LN to Operator.OP_LN, Item.OP_SIN_1 to Operator.OP_SIN_1, Item.OP_COS_1 to Operator.OP_COS_1,
        Item.OP_TAN_1 to Operator.OP_TAN_1, Item.OP_LOG2 to Operator.OP_LOG2, Item.OP_SINH to Operator.OP_SINH,
        Item.OP_COSH to Operator.OP_COSH, Item.OP_TANH to Operator.OP_TANH, Item.OP_EX to Operator.OP_EX,
        Item.OP_SINH_1 to Operator.OP_SINH_1, Item.OP_COSH_1 to Operator.OP_COSH_1,
        Item.OP_TANH_1 to Operator.OP_TANH_1, Item.OP_2X to Operator.OP_2X, Item.OP_EE to Operator.OP_EE,
        Item.OP_LEFTPAREN to 30, 2335 to 2335, Item.OP_PI to Operator.OP_PI, Item.OP_RANDOM to Operator.OP_RANDOM,
        Item.OP_ANS to Operator.OP_ANS, Item.OP_NEGATE to Operator.OP_NEGATE, 2084 to 2084,
        Item.OP_EQUALS to Operator.OP_EQUALS,
    )

    private val toItem: Map<Int, Int> = toOperator.entries.associate { it.value to it.key }

    private fun binary(item: Int) = Operate { a, _ ->
        if (a.size < 2) null else createNumber(CalcMath.decimalValue(BigDecimal(a[0].toString()), item, BigDecimal(a[1].toString())))
    }

    private fun unary(item: Int) = Operate { a, rad ->
        if (a.size != 1) null else createNumber(CalcMath.singleValue(item, BigDecimal(a[0].toString()), rad))
    }

    private val pointMultiply = Operate { a, _ ->
        if (a.size < 2) null else createNumber(BigDecimal(a[0].toString()).multiply(BigDecimal(a[1].toString())))
    }

    fun createNegate(): Operator = Operator(Operator.OP_NEGATE, false, true, unary(Item.OP_NEGATE))

    fun createPointMultiply(): Operator = Operator(Operator.OP_POINT_MULTIPLY, true, true, pointMultiply)

    fun createNumber(v: BigDecimal?): NNumber? = v?.let { NNumber(it.toPlainString()) }

    fun createNumber(s: String): Term = NNumber(s)

    /** The term for key [item], or null for an unknown code. pi, Ran# and Ans give [Varible]s. */
    fun createTerm(item: Item): Term? = when (item.op) {
        Operator.OP_POINT_MULTIPLY -> createPointMultiply()
        Item.OP_EQUALS -> Operator(Operator.OP_EQUALS, false, false, null)
        2335 -> Operator(2335, true, false, null)
        Item.OP_ADD -> Operator(513, true, true, binary(Item.OP_ADD))
        Item.OP_MINUS -> Operator(Operator.OP_MINUS, true, true, binary(Item.OP_MINUS))
        Item.OP_MUL -> Operator(Operator.OP_MUL, true, true, binary(Item.OP_MUL))
        Item.OP_DIV -> Operator(Operator.OP_DIV, true, true, binary(Item.OP_DIV))
        Item.OP_SQRT -> Operator(Operator.OP_SQRT, false, true, unary(Item.OP_SQRT))
        Item.OP_YX -> Operator(Operator.OP_YX, true, true, binary(Item.OP_YX))
        Item.OP_XY -> Operator(Operator.OP_XY, true, true, binary(Item.OP_XY))
        Item.OP_EE -> Operator(Operator.OP_EE, true, true, binary(Item.OP_EE))
        Item.OP_MOD -> Operator(2048, true, false, unary(Item.OP_MOD))
        Item.OP_FAC -> Operator(Operator.OP_FAC, true, false, unary(Item.OP_FAC))
        Item.OP_EX -> Operator(Operator.OP_EX, false, true, unary(Item.OP_EX))
        Item.OP_2X -> Operator(Operator.OP_2X, false, true, unary(Item.OP_2X))
        Item.OP_NEGATE -> createNegate()
        Item.OP_LEFTPAREN -> Operator(30, false, true, null)
        Item.OP_PI -> Varible(Operator.OP_PI)
        Item.OP_RANDOM -> Varible(Operator.OP_RANDOM)
        Item.OP_ANS -> Varible(Operator.OP_ANS)
        Item.OP_LOG -> Operator(Operator.OP_LOG, false, true, unary(Item.OP_LOG))
        Item.OP_SIN -> Operator(Operator.OP_SIN, false, true, unary(Item.OP_SIN))
        Item.OP_COS -> Operator(Operator.OP_COS, false, true, unary(Item.OP_COS))
        Item.OP_TAN -> Operator(Operator.OP_TAN, false, true, unary(Item.OP_TAN))
        Item.OP_LN -> Operator(Operator.OP_LN, false, true, unary(Item.OP_LN))
        Item.OP_SIN_1 -> Operator(Operator.OP_SIN_1, false, true, unary(Item.OP_SIN_1))
        Item.OP_COS_1 -> Operator(Operator.OP_COS_1, false, true, unary(Item.OP_COS_1))
        Item.OP_TAN_1 -> Operator(Operator.OP_TAN_1, false, true, unary(Item.OP_TAN_1))
        Item.OP_LOG2 -> Operator(Operator.OP_LOG2, false, true, unary(Item.OP_LOG2))
        Item.OP_SINH -> Operator(Operator.OP_SINH, false, true, unary(Item.OP_SINH))
        Item.OP_COSH -> Operator(Operator.OP_COSH, false, true, unary(Item.OP_COSH))
        Item.OP_TANH -> Operator(Operator.OP_TANH, false, true, unary(Item.OP_TANH))
        Item.OP_SINH_1 -> Operator(Operator.OP_SINH_1, false, true, unary(Item.OP_SINH_1))
        Item.OP_COSH_1 -> Operator(Operator.OP_COSH_1, false, true, unary(Item.OP_COSH_1))
        Item.OP_TANH_1 -> Operator(Operator.OP_TANH_1, false, true, unary(Item.OP_TANH_1))
        Item.OP_1X -> Operator(Operator.OP_1X, true, false, unary(Item.OP_1X))
        Item.OP_X2 -> Operator(Operator.OP_X2, true, false, unary(Item.OP_X2))
        Item.OP_X3 -> Operator(Operator.OP_X3, true, false, unary(Item.OP_X3))
        else -> null
    }

    /** Item (key) code of a term code, 0 if there is none. */
    fun trans2ItemId(opId: Int): Int = toItem[opId] ?: 0

    fun trans2OperatorId(itemOp: Int): Int = toOperator[itemOp] ?: 0
}
