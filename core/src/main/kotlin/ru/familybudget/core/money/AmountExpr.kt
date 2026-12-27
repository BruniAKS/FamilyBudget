package ru.familybudget.core.money

import java.math.BigDecimal
import java.math.RoundingMode

/** Выражение суммы на экране ввода: «500 + 250», запятая — десятичный знак. */
object AmountExpr {
    private val operators = setOf('+', '−', '×', '÷')

    fun push(expression: String, key: String): String {
        if (key == "C") return ""
        val compact = expression.replace(" ", "")
        if (key == "⌫") return pretty(compact.dropLast(1))
        if (key.length == 1 && key[0] in operators) {
            if (compact.isEmpty()) return ""
            val base = if (compact.last() in operators) compact.dropLast(1) else compact
            val trimmed = base.trimEnd(',')
            if (trimmed.isEmpty() || trimmed.last() in operators) return pretty(compact)
            return pretty(trimmed + key)
        }
        if (key == ",") {
            val number = currentNumber(compact)
            if (number.contains(',')) return pretty(compact)
            val next = if (compact.isEmpty() || compact.last() in operators) compact + "0," else "$compact,"
            return pretty(next)
        }
        if (key.length != 1 || !key[0].isDigit()) return pretty(compact)
        val number = currentNumber(compact)
        if (number.contains(',') && number.substringAfter(',').length >= 2) return pretty(compact)
        if (!number.contains(',') && number.count { it.isDigit() } >= 9) return pretty(compact)
        val next = if (number == "0") compact.dropLast(1) + key else compact + key
        return pretty(next)
    }

    fun evaluateKopecks(expression: String): Long? {
        val compact = expression.replace(" ", "").trimEnd { it in operators || it == ',' }
        if (compact.isEmpty()) return null
        val tokens = tokenize(compact) ?: return null
        val value = eval(tokens) ?: return null
        return try { value.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact() }
        catch (_: ArithmeticException) { null }
    }

    fun hasOperator(expression: String): Boolean = expression.any { it in operators }

    fun pretty(compact: String): String = buildString {
        compact.forEach { ch ->
            if (ch in operators) {
                if (isNotEmpty() && last() != ' ') append(' ')
                append(ch)
                append(' ')
            } else {
                append(ch)
            }
        }
    }.trimEnd()

    private fun currentNumber(compact: String): String {
        val index = compact.indexOfLast { it in operators }
        return if (index < 0) compact else compact.substring(index + 1)
    }

    private fun tokenize(compact: String): List<String>? {
        val tokens = mutableListOf<String>()
        val number = StringBuilder()
        for (ch in compact) {
            if (ch in operators) {
                if (number.isEmpty()) return null
                tokens += number.toString()
                number.clear()
                tokens += ch.toString()
            } else {
                number.append(ch)
            }
        }
        if (number.isNotEmpty()) tokens += number.toString()
        if (tokens.isEmpty() || tokens.size % 2 == 0) return null
        return tokens
    }

    private fun eval(tokens: List<String>): BigDecimal? {
        val terms = mutableListOf<BigDecimal>()
        val termOps = mutableListOf<String>()
        var index = 0
        while (index < tokens.size) {
            var value = decimal(tokens[index]) ?: return null
            index++
            while (index < tokens.size && tokens[index] in setOf("×", "÷")) {
                val op = tokens[index]
                val right = decimal(tokens.getOrNull(index + 1) ?: return null) ?: return null
                value = if (op == "×") {
                    value.multiply(right)
                } else {
                    if (right.compareTo(BigDecimal.ZERO) == 0) return null
                    value.divide(right, 8, RoundingMode.HALF_UP)
                }
                index += 2
            }
            terms += value
            if (index < tokens.size && tokens[index] in setOf("+", "−")) {
                termOps += tokens[index]
                index++
            } else if (index < tokens.size) {
                return null
            }
        }
        if (terms.size != termOps.size + 1) return null
        var acc = terms.first()
        termOps.forEachIndexed { i, op ->
            acc = if (op == "+") acc.add(terms[i + 1]) else acc.subtract(terms[i + 1])
        }
        return acc
    }

    private fun decimal(token: String): BigDecimal? = try {
        BigDecimal(token.replace(',', '.'))
    } catch (_: NumberFormatException) {
        null
    }
}
