package org.smartiscan.calculator.logic

import java.math.BigDecimal
import java.math.MathContext
import java.util.Locale

/**
 * How many digits fit in the result row: 10 in portrait and 28 in landscape on R2 (A11 integers
 * max_number_port / max_number_land of the sw432dp resources; the same on every screen, the row
 * has this many cells). Divisions use [maxLand] + 6 decimals.
 */
object CalcConfig {
    @JvmField var maxPort: Int = 10
    @JvmField var maxLand: Int = 28
}

/** The arithmetic and the number formatting of A11 Utils. */
object CalcMath {
    const val NAN = "NaN"

    /** Gamma function, for x! (A11 Utils.Gamma): exact products for small integers, Lanczos otherwise. */
    fun gamma(d: Double): Double {
        if (d >= 173.0 || d < 0.0) return Double.NaN
        var r = 1.0
        if (d > 172.0 || !isInt(d)) {
            val c = doubleArrayOf(76.18009172947146, -86.50532032941678, 24.01409824083091, -1.231739572450155, 0.001208650973866179, -5.395239384953E-6)
            val t = 5.5 + d
            val logT = t - ((0.5 + d) * Math.log(t))
            var s = 1.000000000190015
            var y = d
            for (i in 0..5) {
                y += 1.0
                s += c[i] / y
            }
            return d * Math.exp(-logT + Math.log((s * 2.5066282746310007) / d))
        }
        var i = 1
        while (true) {
            val f = i.toDouble()
            if (f > d) return r
            r *= f
            i++
        }
    }

    /** A11 Utils.isInt: only multiples of 0.1 at most are looked at. */
    fun isInt(d: Double): Boolean = ((10.0 * d).toInt() / 10).toDouble() == d

    /** The shared tail of both formatters: cut the exponent off, trim zeros after the point, put it back. */
    private fun finish(formatted: String): String {
        var s = formatted
        var exponent: String? = null
        val e = s.indexOf('e')
        if (e != -1) {
            val mantissa = s.substring(0, e)
            var ex = s.substring(e + 1)
            if (ex.startsWith("+")) ex = ex.substring(1)
            exponent = ex.toInt().toString()
            s = mantissa
        }
        var point = s.indexOf('.')
        if (point == -1) point = s.indexOf(',')
        if (point != -1) {
            while (s.isNotEmpty() && s.endsWith("0")) s = s.substring(0, s.length - 1)
            if (s.length == point + 1) s = s.substring(0, s.length - 1)
        }
        if (exponent != null) s = s + 'e' + exponent
        return s.trim()
    }

    /** A11 Utils.m239a: [bd] with [digits] significant digits, formatted from the BigDecimal. */
    private fun formatDecimal(bd: BigDecimal, digits: Int, width: Int): String {
        if (bd.compareTo(BigDecimal.ZERO) == 0) return Item.DEFAULT_VALUE
        var fmt = "%.${digits}g"
        if (bd.toBigInteger().signum() == 0 && bd.scale() <= digits) fmt = "%$width.${digits}f"
        val s = String.format(Locale.US, fmt, bd)
        if (s == NAN) return s
        return finish(s)
    }

    /** A11 Utils.m241b: the same through a double. */
    private fun formatDouble(bd: BigDecimal, digits: Int, width: Int): String {
        var fmt = "%.${digits}g"
        if (bd.toBigInteger().signum() == 0 && bd.scale() <= digits) fmt = "%$width.${digits}f"
        val s = String.format(Locale.US, fmt, bd.toDouble())
        if (s == NAN) return s
        return finish(s)
    }

    /** A11 Utils.m240a. */
    private fun pointBeforeExponent(s: String): Boolean {
        val point = s.indexOf('.')
        val ePlus = s.indexOf("E+")
        return point == -1 || ePlus == -1 || ePlus <= point
    }

    fun acosh(d: Double): Double {
        var r = d * d
        if (!r.isInfinite() && !r.isNaN()) {
            val d2 = r - 1.0
            if (d2 < 0.0) return Double.NaN
            r = Math.sqrt(d2) + d
            if (!r.isInfinite() && !r.isNaN()) return Math.log(r)
        }
        return r
    }

    fun asinh(d: Double): Double {
        var r = d * d
        if (!r.isInfinite() && !r.isNaN()) {
            r = Math.sqrt(r + 1.0) + d
            if (!r.isInfinite() && !r.isNaN()) return Math.log(r)
        }
        return r
    }

    fun atanh(d: Double): Double = Math.log((d + 1.0) / (1.0 - d)) / 2.0

    /**
     * [bd] as text of at most [length] digits (and one point): fewer significant digits until it
     * fits, then an exponent (A11 Utils.getDisplayByValueAndLength).
     */
    fun getDisplayByValueAndLength(bd: BigDecimal?, length: Int): String {
        if (bd == null) return ""
        var out = ""
        for (digits in length downTo 1) {
            val string = bd.toString()
            out = if (string.contains(".") && pointBeforeExponent(string)) {
                var r = formatDecimal(BigDecimal(string.split(Regex("\\."))[0]), digits, length)
                if (!r.contains("e")) r = formatDouble(bd, digits, length)
                r
            } else {
                formatDecimal(bd, digits, length)
            }
            if (out.length <= (if (out.contains(".")) length + 1 else length)) break
        }
        return out
    }

    fun isNegativeZero(s: String?): Boolean {
        if (s.isNullOrEmpty() || s[0] != '-') return false
        var i = 1
        while (i < s.length) {
            val c = s[i]
            if (c != '.' && c != '0') break
            i++
        }
        return i == s.length
    }

    /** null for infinity and NaN. */
    fun parseDecimal(d: Double): BigDecimal? = if (d.isInfinite() || d.isNaN()) null else BigDecimal(d.toString())

    fun parseStringToDecimal(s: String?): BigDecimal {
        var r = BigDecimal.ZERO
        try {
            if (!s.isNullOrEmpty()) {
                r = if (s[0] == '-') BigDecimal(s.substring(1)).negate() else BigDecimal(s)
            }
        } catch (e: Exception) {
            // an unreadable text counts as 0, like A11
        }
        return r
    }

    private val maxDouble = BigDecimal(Double.MAX_VALUE)

    /** a (op) b for the binary keys; null when the result does not exist (division by 0, too large). */
    fun decimalValue(a: BigDecimal, op: Int, b: BigDecimal): BigDecimal? {
        when (op) {
            Item.OP_ADD -> return a.add(b)
            Item.OP_MINUS -> return a.subtract(b)
            Item.OP_MUL -> {
                val p = a.multiply(b)
                if (p >= maxDouble || p <= maxDouble.negate()) return null
                return p
            }
            Item.OP_DIV -> {
                if (BigDecimal.ZERO.compareTo(b) == 0) return null
                return a.divide(b, CalcConfig.maxLand + 6, 6)
            }
            Item.OP_YX -> return parseDecimal(Math.pow(a.toDouble(), b.toDouble()))
            Item.OP_XY -> {
                val x = a.toDouble()
                val y = b.toDouble()
                if (b.compareTo(BigDecimal.ZERO) < 0) {
                    val m = x % 2.0
                    if (m == 1.0) return parseDecimal(-Math.pow(-y, 1.0 / x))
                    if (m != 0.0) return parseDecimal(Math.pow(-y, 1.0 / x))
                }
                return if (x == 2.0) parseDecimal(Math.sqrt(y)) else parseDecimal(Math.pow(y, 1.0 / x))
            }
            Item.OP_EE -> {
                val t = parseDecimal(Math.pow(10.0, b.toDouble())) ?: return null
                return a.multiply(t)
            }
            else -> return BigDecimal.ZERO
        }
    }

    private val pi = BigDecimal("3.141592653589793")
    private val piDouble = 3.141592653589793

    private fun capped(p: BigDecimal): BigDecimal? =
        if (p >= maxDouble || p <= maxDouble.negate()) null else p

    /** op(a) for the unary keys; [rad]: angles in radians, else degrees. null when it does not exist. */
    fun singleValue(op: Int, a: BigDecimal, rad: Boolean): BigDecimal? {
        var x = a
        when (op) {
            Item.OP_MOD -> return x.divide(BigDecimal("100"))
            Item.OP_1X -> {
                if (BigDecimal.ZERO.compareTo(x) == 0) return null
                return BigDecimal.ONE.divide(x, CalcConfig.maxLand + 6, 6)
            }
            Item.OP_X2 -> return capped(x.pow(2, MathContext.DECIMAL64))
            Item.OP_X3 -> return capped(x.pow(3, MathContext.DECIMAL64))
            Item.OP_FAC -> return parseDecimal(gamma(x.toDouble()))
            Item.OP_SQRT -> return parseDecimal(Math.sqrt(x.toDouble()))
            Item.OP_LOG -> return parseDecimal(Math.log10(x.toDouble()))
            Item.OP_SIN -> {
                if (!rad) {
                    val p = parseDecimal(piDouble)
                    if (p != null) x = x.multiply(p).divide(BigDecimal("180"), CalcConfig.maxLand + 6, 6)
                }
                return if (x.remainder(pi).compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO
                else BigDecimal(getDisplayByValueAndLength(parseDecimal(Math.sin(x.toDouble())), CalcConfig.maxPort))
            }
            Item.OP_SIN_1 -> {
                val r = Math.asin(x.toDouble())
                return if (!rad) parseDecimal((r / piDouble) * 180.0) else parseDecimal(r)
            }
            Item.OP_COS -> {
                if (!rad) {
                    if (x.remainder(BigDecimal(180)) == BigDecimal(90)) return BigDecimal.ZERO
                    x = x.multiply(parseDecimal(piDouble)!!).divide(BigDecimal("180"), CalcConfig.maxLand + 6, 6)
                }
                return BigDecimal(getDisplayByValueAndLength(parseDecimal(Math.cos(x.toDouble())), CalcConfig.maxPort))
            }
            Item.OP_COS_1 -> {
                val r = Math.acos(x.toDouble())
                return if (!rad) parseDecimal((r / piDouble) * 180.0) else parseDecimal(r)
            }
            Item.OP_TAN -> {
                if (!rad) {
                    if (x.remainder(BigDecimal("180")) == BigDecimal("90")) return null
                    x = x.multiply(parseDecimal(piDouble)!!).divide(BigDecimal("180"), CalcConfig.maxLand + 6, 6)
                }
                return if (x.remainder(pi).compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO
                else BigDecimal(getDisplayByValueAndLength(parseDecimal(Math.tan(x.toDouble())), CalcConfig.maxPort))
            }
            Item.OP_TAN_1 -> {
                val r = Math.atan(x.toDouble())
                return if (!rad) parseDecimal((r / piDouble) * 180.0) else parseDecimal(r)
            }
            Item.OP_LN -> return parseDecimal(Math.log(x.toDouble()))
            Item.OP_LOG2 -> return parseDecimal(Math.log(x.toDouble()) / Math.log(2.0))
            Item.OP_SINH -> return parseDecimal(Math.sinh(x.toDouble()))
            Item.OP_SINH_1 -> return parseDecimal(asinh(x.toDouble()))
            Item.OP_COSH -> return parseDecimal(Math.cosh(x.toDouble()))
            Item.OP_COSH_1 -> return parseDecimal(acosh(x.toDouble()))
            Item.OP_TANH -> return parseDecimal(Math.tanh(x.toDouble()))
            Item.OP_TANH_1 -> return parseDecimal(atanh(x.toDouble()))
            Item.OP_2X -> return parseDecimal(Math.pow(2.0, x.toDouble()))
            Item.OP_EX -> return parseDecimal(Math.pow(2.718281828459045, x.toDouble()))
            Item.OP_NEGATE -> return x.negate()
            else -> return BigDecimal.ZERO
        }
    }
}

/** A BigDecimal that remembers it was written "-0" (the calculator shows a negative zero). */
class CustomBigDecimal(private val text: String) : BigDecimal(text) {
    fun isNegativeZero(): Boolean = CalcMath.isNegativeZero(text)

    override fun negate(): BigDecimal = if (CalcMath.isNegativeZero(text)) BigDecimal(text) else super.negate()

    override fun toString(): String = if (CalcMath.isNegativeZero(text)) "-" + super.toString() else super.toString()

    override fun toByte(): Byte = super.toInt().toByte()

    override fun toShort(): Short = super.toInt().toShort()
}
