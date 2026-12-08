package org.smartiscan.calculator

import android.content.Context
import org.smartiscan.calculator.logic.Item

/** The spoken name of an operator, for the content description of the input row (A11 Item.getOperatorString). */
object OpText {
    fun of(ctx: Context, item: Item): String? {
        if (!item.isOp && !item.isOpValue()) return null
        val id = when (item.op) {
            Item.OP_EQUALS -> R.string.cd_equals
            Item.OP_RIGHTPAREN -> R.string.cd_right_parent
            Item.OP_ADD -> R.string.cd_add
            Item.OP_MINUS -> R.string.cd_subtract
            Item.OP_MUL -> R.string.cd_multiply
            Item.OP_DIV -> R.string.cd_divide
            Item.OP_SQRT -> R.string.cd_square_root
            Item.OP_YX -> R.string.cd_power
            Item.OP_XY -> R.string.cd_root
            Item.OP_EE -> R.string.cd_engineering_experiment
            Item.OP_MOD -> R.string.cd_percent
            Item.OP_FAC -> R.string.cd_factorial
            Item.OP_EX -> R.string.cd_exponential
            Item.OP_2X -> R.string.cd_two_x
            Item.OP_NEGATE -> R.string.cd_negative
            Item.OP_LEFTPAREN -> R.string.cd_left_parent
            Item.OP_PI -> R.string.cd_pie
            Item.OP_RANDOM -> R.string.cd_random
            Item.OP_ANS -> R.string.cd_ans
            Item.OP_LOG -> R.string.cd_log
            Item.OP_SIN -> R.string.cd_sine
            Item.OP_COS -> R.string.cd_cosine
            Item.OP_TAN -> R.string.cd_tangent
            Item.OP_LN -> R.string.cd_natural_logarithm
            Item.OP_SIN_1 -> R.string.cd_sine_reci
            Item.OP_COS_1 -> R.string.cd_cos_reci
            Item.OP_TAN_1 -> R.string.cd_tan_reci
            Item.OP_LOG2 -> R.string.cd_log2x
            Item.OP_SINH -> R.string.cd_hyperbolic_sine
            Item.OP_COSH -> R.string.cd_hyperbolic_cosine
            Item.OP_TANH -> R.string.cd_hyperbolic_tangent
            Item.OP_SINH_1 -> R.string.cd_sinh_reci
            Item.OP_COSH_1 -> R.string.cd_cosh_reci
            Item.OP_TANH_1 -> R.string.cd_tanh_reci
            Item.OP_1X -> R.string.cd_reciprocal
            Item.OP_X2 -> R.string.cd_square
            Item.OP_X3 -> R.string.cd_cubed
            else -> return null
        }
        return ctx.getString(id)
    }
}
