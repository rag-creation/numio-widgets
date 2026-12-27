package com.rr.numio.widgets

import android.content.Context
import org.json.JSONObject
import java.math.BigDecimal
import java.math.MathContext
import java.util.Locale

/**
 * The calculator on the home screen: what was typed, and what each key does with it.
 * The rules and the exact maths come from Numio Calculator, so both give the same answers:
 * every digit is kept for + − ×, and 34 digits for ÷.
 */
data class Calc(
    /** The sum so far. [ANSWER] at the start stands for [answer]. */
    val typed: String = "",
    /** The last answer that is still used in the sum, with all its digits */
    val answer: String = "",
    /** After = : the result with all its digits */
    val result: String? = null,
    /** After = : this can't be worked out, like ÷ 0 */
    val error: Boolean = false,
    /** The last key didn't fit any more */
    val full: Boolean = false
) {
    fun press(key: String): Calc = when (key) {
        "AC" -> Calc()
        "⌫" -> copy(typed = typed.dropLast(1), result = null, error = false, full = false)
        "=" -> equals()
        else -> type(key)
    }

    private fun equals(): Calc {
        if (result != null || !isComplete(typed)) return this
        val value = value() ?: return copy(error = true, full = false)
        return copy(typed = closed(typed), result = value.toString(), error = false, full = false)
    }

    private fun type(key: String): Calc {
        val goesOn = key in OPERATORS || key == "%"
        // After = an operator carries on from the answer, and anything else starts again
        val base = if (result == null) this else if (goesOn) Calc(ANSWER.toString(), result) else Calc()
        val next = append(base.typed, key)
        return if (next.length > LONGEST) copy(error = false, full = true) else base.copy(typed = next, error = false, full = false)
    }

    /** What is typed, ready to show. */
    fun sum(): String = typed.replace("$ANSWER", if (answer.isEmpty()) "0" else format(BigDecimal(answer))).replace('-', '–')

    /** The answer: the final one after =, or the one so far while typing. Empty if there is nothing to tell. */
    fun outcome(): String = when {
        error -> "Can't work that out"
        full -> "No more room"
        result != null -> format(BigDecimal(result))
        !isComplete(typed) -> ""
        else -> value()?.let { format(it) }.orEmpty()
    }.replace('-', '–').let { if (result == null && it == sum().trimEnd('.')) "" else it }

    private fun value(): BigDecimal? = try {
        Parser(closed(typed), answer).parse().let { if (it.scale() > 0) it.round(PRECISE) else it }.takeIf { fits(it) }
    } catch (e: ArithmeticException) {
        null
    } catch (e: NumberFormatException) {
        null
    }

    fun toJson(): String = JSONObject().put("typed", typed).put("answer", answer).put("error", error).put("full", full).apply { if (result != null) put("result", result) }.toString()

    /**
     * expression := term (+|- term)* ; term := unary (×|÷ unary)*
     * unary := -unary | atom %* ; atom := number | answer | ( expression )
     */
    private class Parser(private val s: String, private val answer: String) {
        private var pos = 0

        fun parse(): BigDecimal = expression().also { if (pos != s.length) throw NumberFormatException() }

        private fun peek(): Char? = s.getOrNull(pos)

        private fun expression(): BigDecimal {
            var value = term()
            while (peek() == '+' || peek() == '-') value = if (s[pos++] == '+') value.add(term()) else value.subtract(term())
            return value
        }

        private fun term(): BigDecimal {
            var value = unary()
            while (peek() == '×' || peek() == '÷') value = if (s[pos++] == '×') value.multiply(unary()) else value.divide(unary(), MathContext.DECIMAL128)
            return value
        }

        private fun unary(): BigDecimal {
            if (peek() == '-') {
                pos++
                return unary().negate()
            }
            var value = atom()
            while (peek() == '%') {
                pos++
                value = value.movePointLeft(2)
            }
            return value
        }

        private fun atom(): BigDecimal {
            if (peek() == ANSWER) {
                pos++
                return BigDecimal(answer)
            }
            if (peek() == '(') {
                pos++
                val value = expression()
                if (peek() != ')') throw NumberFormatException()
                pos++
                return value
            }
            val start = pos
            while (peek()?.let { it in '0'..'9' || it == '.' } == true) pos++
            return BigDecimal(s.substring(start, pos))
        }
    }

    companion object {
        const val ANSWER = 'A'
        val KEYS = listOf("AC", "⌫", "%", "÷", "7", "8", "9", "×", "4", "5", "6", "-", "1", "2", "3", "+", "()", "0", ".", "=")
        private val OPERATORS = setOf("+", "-", "×", "÷")
        /** Long enough for any real sum. After that the calculator says so. */
        const val LONGEST = 200
        private val PRECISE = MathContext(60)
        private val BIG = BigDecimal("1E15")
        private val TINY = BigDecimal("1E-6")

        /** Answers that keep growing would fill the phone's memory. */
        private fun fits(v: BigDecimal) = v.signum() == 0 || (v.precision().toLong() - v.scale()) in -400L..400L

        private fun isValueEnd(c: Char?) = c != null && (c in '0'..'9' || c == '%' || c == ')' || c == ANSWER)

        private fun open(s: String) = s.count { it == '(' } - s.count { it == ')' }
        private fun closed(s: String) = s.trimEnd('.') + ")".repeat(open(s).coerceAtLeast(0))
        private fun isComplete(s: String) = isValueEnd(s.trimEnd('.').lastOrNull())

        private fun append(s: String, key: String): String {
            val last = s.lastOrNull()
            val afterClosed = last == '%' || last == ')' || last == ANSWER
            return when (key) {
                "()" -> when {
                    // One smart key: closes an open bracket after a value, otherwise opens one
                    isValueEnd(s.trimEnd('.').lastOrNull()) -> s.trimEnd('.') + if (open(s) > 0) ")" else "×("
                    else -> s.trimEnd('.') + "("
                }
                in OPERATORS -> {
                    if (key == "-" && (last == null || last in "×÷(")) return "$s-"
                    val trimmed = s.trimEnd { it in "+-×÷." }
                    // Nothing to work on yet: at the start, or right after "("
                    if (trimmed.isEmpty() || trimmed.last() == '(') s else trimmed + key
                }
                "%" -> {
                    val trimmed = s.trimEnd { it in "+-×÷." }
                    if (trimmed.isEmpty() || trimmed.last() in "%(") s else "$trimmed%"
                }
                "." -> {
                    val number = s.takeLastWhile { it in '0'..'9' || it == '.' }
                    if ('.' in number) s else if (number.isEmpty()) s + (if (afterClosed) "×0." else "0.") else "$s."
                }
                else -> {
                    val number = s.takeLastWhile { it in '0'..'9' || it == '.' }
                    if (afterClosed) "$s×$key" else if (number == "0") s.dropLast(1) + key else s + key
                }
            }
        }

        /** Whole numbers up to 20 digits in full, others with 15 digits, and very big or small ones like 1.5E20. */
        fun format(value: BigDecimal): String {
            if (value.signum() == 0) return "0"
            val plain = value.stripTrailingZeros()
            if (plain.scale() <= 0 && plain.precision() - plain.scale() <= 20) return plain.toPlainString()
            val size = plain.abs()
            if (size >= BIG || size < TINY) {
                val text = String.format(Locale.ROOT, "%.11e", plain)
                return text.substringBefore('e').trimEnd('0').trimEnd('.') + "E" + text.substringAfter('e').toInt()
            }
            return plain.round(MathContext(15)).stripTrailingZeros().toPlainString()
        }

        fun fromJson(text: String?): Calc = runCatching {
            val o = JSONObject(text!!)
            Calc(o.getString("typed"), o.getString("answer"), if (o.has("result")) o.getString("result") else null, o.optBoolean("error"), o.optBoolean("full"))
                .also { it.sum(); it.outcome() }
        }.getOrDefault(Calc())
    }
}

/** What stands on each placed calculator. */
object CalcStore {
    private fun prefs(c: Context) = c.getSharedPreferences("calc", Context.MODE_PRIVATE)

    fun get(c: Context, id: Int): Calc = Calc.fromJson(prefs(c).getString("$id", null))
    fun save(c: Context, id: Int, calc: Calc) = prefs(c).edit().putString("$id", calc.toJson()).apply()
    fun remove(c: Context, ids: IntArray) = prefs(c).edit().apply { ids.forEach { remove("$it") } }.apply()
}
