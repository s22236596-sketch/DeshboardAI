package com.deshboard.ai.web

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.PI
import kotlin.math.E
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Small, safe calculator for the AI (small models are bad at arithmetic). No eval, no reflection:
 * + - * / ^ ( ), postfix %, "20% of 500", sqrt/abs/sin/cos/tan/ln/log/exp/round/floor/ceil, pi, e.
 * Trigonometry uses radians.
 */
object Calc {
    private const val MAX_LEN = 200
    private const val MAX_DEPTH = 40

    fun eval(raw: String): String {
        var s = raw.trim().lowercase()
        if (s.isEmpty()) throw ToolError("Expression khaali hai.")
        if (s.length > MAX_LEN) throw ToolError("Expression bahut lamba hai.")
        s = s.replace('×', '*').replace('÷', '/').replace('−', '-').replace('–', '-')
            .replace("**", "^").replace("=", " ").replace("?", " ")
            .replace(Regex("(?<=\\d),(?=\\d{3}(\\D|$))"), "")   // 1,000 -> 1000
            .replace(Regex("(\\d+(?:\\.\\d+)?)\\s*%\\s*of\\s*"), "($1/100)*")
            .replace(Regex("(?<=\\d)\\s*x\\s*(?=[\\d(])"), "*")  // 3 x 4
            .replace("rupees", "").replace("₹", "").replace("$", "")
            .trim()
        val p = Parser(s)
        val v = p.parse()
        if (v.isNaN() || v.isInfinite()) throw ToolError("Is expression ka jawab define nahi hota.")
        return format(v)
    }

    fun format(v: Double): String {
        if (v == 0.0) return "0"
        if (abs(v) >= 1e15 || abs(v) < 1e-9) return String.format(java.util.Locale.US, "%.6e", v)
        if (v == floor(v) && abs(v) < 1e15) return v.toLong().toString()
        val bd = BigDecimal(v).round(MathContext(12)).stripTrailingZeros()
        return bd.toPlainString()
    }

    private class Parser(val s: String) {
        var i = 0
        var depth = 0

        fun parse(): Double {
            val v = expr()
            skip()
            if (i < s.length) throw ToolError("Expression samajh nahi aaya, '${s[i]}' ke paas gadbad hai.")
            return v
        }

        fun skip() { while (i < s.length && s[i].isWhitespace()) i++ }

        fun peek(): Char { skip(); return if (i < s.length) s[i] else '\u0000' }

        fun expr(): Double {
            var v = term()
            while (true) {
                when (peek()) {
                    '+' -> { i++; v += term() }
                    '-' -> { i++; v -= term() }
                    else -> return v
                }
            }
        }

        fun term(): Double {
            var v = unary()
            while (true) {
                when (peek()) {
                    '*' -> { i++; v *= unary() }
                    '/' -> {
                        i++
                        val d = unary()
                        if (d == 0.0) throw ToolError("Zero se divide nahi kar sakte.")
                        v /= d
                    }
                    '(' -> v *= unary()          // 2(3+4)
                    else -> return v
                }
            }
        }

        fun unary(): Double {
            val c = peek()
            if (c == '-') { i++; return -unary() }
            if (c == '+') { i++; return unary() }
            return power()
        }

        fun power(): Double {
            val base = postfix()
            if (peek() == '^') {
                i++
                if (++depth > MAX_DEPTH) throw ToolError("Expression bahut gehra hai.")
                val exp = unary()
                depth--
                val r = base.pow(exp)
                if (r.isNaN() || r.isInfinite()) throw ToolError("Power ka jawab bahut bada ya galat hai.")
                return r
            }
            return base
        }

        fun postfix(): Double {
            var v = primary()
            while (peek() == '%') { i++; v /= 100.0 }
            return v
        }

        fun primary(): Double {
            val c = peek()
            if (c == '(') {
                i++
                if (++depth > MAX_DEPTH) throw ToolError("Expression bahut gehra hai.")
                val v = expr()
                if (peek() != ')') throw ToolError("Bracket band nahi hua.")
                i++
                depth--
                return v
            }
            if (c.isDigit() || c == '.') {
                val st = i
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                return s.substring(st, i).toDoubleOrNull() ?: throw ToolError("Number galat hai: ${s.substring(st, i)}")
            }
            if (c.isLetter()) {
                val st = i
                while (i < s.length && (s[i].isLetter() || s[i] == '_')) i++
                val name = s.substring(st, i)
                when (name) {
                    "pi" -> return PI
                    "e" -> return E
                }
                if (peek() != '(') throw ToolError("Samajh nahi aaya: $name")
                i++
                if (++depth > MAX_DEPTH) throw ToolError("Expression bahut gehra hai.")
                val a = expr()
                if (peek() != ')') throw ToolError("Bracket band nahi hua.")
                i++
                depth--
                return when (name) {
                    "sqrt" -> if (a < 0) throw ToolError("Negative ka sqrt nahi hota.") else sqrt(a)
                    "cbrt" -> cbrt(a)
                    "abs" -> abs(a)
                    "sin" -> sin(a)
                    "cos" -> cos(a)
                    "tan" -> tan(a)
                    "asin" -> asin(a)
                    "acos" -> acos(a)
                    "atan" -> atan(a)
                    "ln" -> if (a <= 0) throw ToolError("ln sirf positive number ka hota hai.") else ln(a)
                    "log", "log10" -> if (a <= 0) throw ToolError("log sirf positive number ka hota hai.") else log10(a)
                    "log2" -> if (a <= 0) throw ToolError("log sirf positive number ka hota hai.") else log2(a)
                    "exp" -> exp(a)
                    "round" -> round(a)
                    "floor" -> floor(a)
                    "ceil" -> ceil(a)
                    else -> throw ToolError("Function support nahi: $name")
                }
            }
            throw ToolError(if (c == '\u0000') "Expression adhoora hai." else "Samajh nahi aaya: '$c'")
        }
    }
}
