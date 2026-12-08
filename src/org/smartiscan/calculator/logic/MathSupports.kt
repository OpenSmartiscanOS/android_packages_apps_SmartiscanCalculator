package org.smartiscan.calculator.logic

import java.math.BigDecimal
import java.util.Stack

/** Evaluation of a typed expression: shunting yard to reverse Polish, then the stack machine (A11 MathSupports). */
object MathSupports {
    /** The terms in reverse Polish order, or null when the parentheses do not match. */
    fun shuntingYard(list: List<Term>): MutableList<Term>? {
        val out = ArrayList<Term>()
        val stack = Stack<Operator>()
        for (term in list) {
            if (term is NNumber) out.add(term)
            if (term is Operator) {
                if (term.opId == Operator.OP_LEFTPAREN) {
                    stack.push(term)
                } else if (term.opId == Operator.OP_RIGHTPAREN) {
                    var found = false
                    while (!stack.empty()) {
                        val top = stack.pop()
                        if (top.opId == Operator.OP_LEFTPAREN) {
                            found = true
                            break
                        }
                        out.add(top)
                    }
                    if (!found) return null
                } else {
                    if (stack.size != 0) {
                        do {
                            val top = stack.peek()
                            val stop = ((!term.leftBinding || term.getPri() > top.getPri()) &&
                                (term.leftBinding || term.getPri() >= top.getPri())) ||
                                (term.opId == Operator.OP_POINT_MULTIPLY && term.getPri() == top.getPri())
                            if (stop) break
                            out.add(top)
                            stack.pop()
                        } while (!stack.empty())
                    }
                    stack.push(term)
                }
            }
        }
        while (!stack.empty()) {
            if (stack.peek().opId == Operator.OP_LEFTPAREN) {
                stack.pop()
            } else {
                if (stack.peek().opId == Operator.OP_RIGHTPAREN) return null
                out.add(stack.pop())
            }
        }
        return out
    }

    /** The value of [list], or null when it has none (syntax error, division by 0, overflow ...). */
    fun calculate(list: List<Term>, rad: Boolean, maxLength: Int): BigDecimal? = try {
        calculateRPN(shuntingYard(list), rad, maxLength)
    } catch (e: RuntimeException) {
        // A11 only caught NumberFormatException here; a malformed expression that raised a
        // ClassCastException crashed the app. It is an error result here.
        null
    }

    fun calculateRPN(rpn: MutableList<Term>?, rad: Boolean, maxLength: Int): BigDecimal? {
        val list = rpn ?: return null
        var i = 0
        while (i < list.size) {
            val t = list[i]
            if (t is Operator) {
                val args: Array<NNumber>
                if (t.leftBinding && t.rightBinding) {
                    if (i < 2) return null
                    args = arrayOf(list[i - 2] as NNumber, list[i - 1] as NNumber)
                } else {
                    if (i < 1) return null
                    args = arrayOf(list[i - 1] as NNumber)
                }
                val r = t.operate?.calc(args, rad) ?: return null
                r.value = CalcMath.getDisplayByValueAndLength(r.toBigDecimal(), maxLength)
                list[i] = r
                if (args.size == 1) {
                    list.removeAt(i - 1)
                    i--
                }
                if (args.size == 2) {
                    list.removeAt(i - 1)
                    list.removeAt(i - 2)
                    i -= 2
                }
            }
            i++
        }
        return if (list.size == 1 && list[0] is NNumber) BigDecimal(list[0].toString()) else null
    }
}
