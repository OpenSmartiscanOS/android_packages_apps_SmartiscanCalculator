package org.smartiscan.calculator.logic

import java.math.BigDecimal

/**
 * One entry of the displayed input (A11 Item): an operator or a number, with the operator codes of
 * the keys (priority in the high byte, see [priority]). Pure Kotlin so the logic runs on a plain JVM.
 */
class Item private constructor(var isOp: Boolean, var op: Int) {
    var value: BigDecimal = BigDecimal.ZERO
    var valueString: String = DEFAULT_VALUE

    constructor(isOp: Boolean, op: Int, s: String) : this(isOp, op) {
        valueString = s
        value = if ("." == s) BigDecimal.ZERO else BigDecimal(s)
    }

    constructor(isOp: Boolean, op: Int, v: BigDecimal) : this(isOp, op) {
        value = v
        valueString = v.toString()
    }

    /** A copy for saved state: items are never changed after they are made, but the lists are. */
    fun copy(): Item = Item(isOp, op).also {
        it.value = value
        it.valueString = valueString
    }

    /** 0: binary (left and right), 1: unary after its operand (x^2 ...), 2: unary before its operand. */
    fun getOpType(): Int = when (op) {
        OP_ADD, OP_MINUS, OP_MUL, OP_DIV, OP_YX, OP_XY, OP_EE -> OP_TYPE_MUL
        OP_1X, OP_X2, OP_X3, OP_FAC, OP_MOD -> OP_TYPE_SINGLE_LEFT
        else -> OP_TYPE_SINGLE_RIGHT
    }

    /** pi, Ran#, Ans: operators in the key table but values in the expression. */
    fun isOpValue(): Boolean = op == OP_PI || op == OP_RANDOM || op == OP_ANS

    fun isPowerType(): Boolean = op == OP_YX || op == OP_EX

    fun isSqrtType(): Boolean = op == OP_XY

    fun pri(): Int = priority(op)

    companion object {
        const val DEFAULT_VALUE = "0"

        const val OP_TYPE_MUL = 0
        const val OP_TYPE_SINGLE_LEFT = 1
        const val OP_TYPE_SINGLE_RIGHT = 2

        const val OP_1X = 4357
        const val OP_2X = 4380
        const val OP_ADD = 2817
        const val OP_ANS = 2082
        const val OP_COS = 3854
        const val OP_COSH = 3862
        const val OP_COSH_1 = 3866
        const val OP_COS_1 = 3858
        const val OP_DIV = 3588
        const val OP_EE = 4125
        const val OP_EQUALS = 1829
        const val OP_EX = 4376
        const val OP_FAC = 4361
        const val OP_LEFTPAREN = 4894
        const val OP_LN = 3856
        const val OP_LOG = 3852
        const val OP_LOG2 = 3860
        const val OP_MINUS = 3074
        const val OP_MOD = 4352
        const val OP_MUL = 3331
        const val OP_NEGATE = 4643
        const val OP_PI = 2080
        const val OP_POWER = 2084
        const val OP_RANDOM = 2081
        const val OP_RIGHTPAREN = 2335
        const val OP_SIN = 3853
        const val OP_SINH = 3861
        const val OP_SINH_1 = 3865
        const val OP_SIN_1 = 3857
        const val OP_SQRT = 3850
        const val OP_TAN = 3855
        const val OP_TANH = 3863
        const val OP_TANH_1 = 3867
        const val OP_TAN_1 = 3859
        const val OP_X2 = 4358
        const val OP_X3 = 4359
        const val OP_XY = 4107
        const val OP_YX = 4104

        fun priority(op: Int): Int = op shr 8
    }
}
