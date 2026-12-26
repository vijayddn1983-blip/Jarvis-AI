package com.example.automation

import kotlin.math.pow

/**
 * Safe recursive-descent arithmetic evaluator (zero dynamic code loading / scripting engines).
 */
object MathEvaluator {
    fun evaluate(rawExpression: String): Result<Double> = runCatching {
        val sanitized = rawExpression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(" ", "")
        require(sanitized.isNotBlank()) { "Empty expression" }
        Parser(sanitized).parse()
    }

    private class Parser(private val input: String) {
        private var pos = 0

        fun parse(): Double {
            val result = parseExpression()
            if (pos < input.length) {
                throw IllegalArgumentException("Unexpected character '${input[pos]}'")
            }
            return result
        }

        private fun parseExpression(): Double {
            var value = parseTerm()
            while (pos < input.length) {
                when (input[pos]) {
                    '+' -> { pos++; value += parseTerm() }
                    '-' -> { pos++; value -= parseTerm() }
                    else -> return value
                }
            }
            return value
        }

        private fun parseTerm(): Double {
            var value = parsePower()
            while (pos < input.length) {
                when (input[pos]) {
                    '*' -> { pos++; value *= parsePower() }
                    '/' -> {
                        pos++
                        val divisor = parsePower()
                        require(divisor != 0.0) { "Cannot divide by zero" }
                        value /= divisor
                    }
                    '%' -> {
                        pos++
                        val rhs = parsePower()
                        require(rhs != 0.0) { "Cannot modulo by zero" }
                        value %= rhs
                    }
                    else -> return value
                }
            }
            return value
        }

        private fun parsePower(): Double {
            val base = parseFactor()
            return if (pos < input.length && input[pos] == '^') {
                pos++
                base.pow(parsePower())
            } else {
                base
            }
        }

        private fun parseFactor(): Double {
            if (pos >= input.length) throw IllegalArgumentException("Incomplete expression")
            return when (input[pos]) {
                '+' -> { pos++; parseFactor() }
                '-' -> { pos++; -parseFactor() }
                '(' -> {
                    pos++
                    val value = parseExpression()
                    require(pos < input.length && input[pos] == ')') { "Missing closing parenthesis" }
                    pos++
                    value
                }
                else -> parseNumber()
            }
        }

        private fun parseNumber(): Double {
            val start = pos
            while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) {
                pos++
            }
            if (start == pos) {
                throw IllegalArgumentException("Expected number at '${input[pos]}'")
            }
            return input.substring(start, pos).toDouble()
        }
    }
}
