package ru.familybudget.core.money

import kotlin.math.abs

/** Деньги хранятся целым числом копеек. 1 ₽ = 100. */
data class Kopecks(val value: Long) : Comparable<Kopecks> {
    operator fun plus(other: Kopecks) = Kopecks(value + other.value)
    operator fun minus(other: Kopecks) = Kopecks(value - other.value)
    operator fun unaryMinus() = Kopecks(-value)
    fun abs(): Kopecks = Kopecks(abs(value))
    val isZero: Boolean get() = value == 0L
    val isNegative: Boolean get() = value < 0L

    override fun compareTo(other: Kopecks): Int = value.compareTo(other.value)

    companion object {
        val ZERO = Kopecks(0)
        fun rubles(rubles: Long) = Kopecks(Math.multiplyExact(rubles, 100L))
    }
}

/**
 * Разбирает сумму из банковской выписки: пробелы и неразрывные пробелы как разделители тысяч,
 * запятая или точка как десятичный разделитель, знак минус или «−».
 */
fun parseAmount(raw: String): Kopecks {
    var s = raw.trim()
        .replace("\u00A0", "")
        .replace("\u202F", "")
        .replace(" ", "")
        .replace("₽", "")
        .replace("руб.", "")
        .replace("руб", "")
        .replace("RUB", "")
        .replace("rub", "")
    if (s.isBlank() || s == "—" || s == "-" || s == "−") return Kopecks.ZERO
    val negative = s.startsWith("-") || s.startsWith("−") || (s.startsWith("(") && s.endsWith(")"))
    s = s.trim { it == '-' || it == '−' || it == '+' || it == '(' || it == ')' }
    if (s.isBlank()) return Kopecks.ZERO

    val lastComma = s.lastIndexOf(',')
    val lastDot = s.lastIndexOf('.')
    val intPart: String
    val fracPart: String
    when {
        lastComma >= 0 && lastDot >= 0 -> {
            val decimal = maxOf(lastComma, lastDot)
            intPart = s.substring(0, decimal)
            fracPart = s.substring(decimal + 1)
        }
        lastComma >= 0 -> {
            val after = s.length - lastComma - 1
            if (after in 1..2) {
                intPart = s.substring(0, lastComma)
                fracPart = s.substring(lastComma + 1)
            } else {
                intPart = s
                fracPart = ""
            }
        }
        lastDot >= 0 -> {
            val after = s.length - lastDot - 1
            val dots = s.count { it == '.' }
            if (dots == 1 && after in 1..2) {
                intPart = s.substring(0, lastDot)
                fracPart = s.substring(lastDot + 1)
            } else {
                intPart = s
                fracPart = ""
            }
        }
        else -> {
            intPart = s
            fracPart = ""
        }
    }
    val rubles = intPart.filter { it.isDigit() }.ifEmpty { "0" }.toLong()
    val fracDigits = fracPart.filter { it.isDigit() }
    val kops = when (fracDigits.length) {
        0 -> 0L
        1 -> fracDigits.toLong() * 10
        else -> fracDigits.take(2).toLong()
    }
    val value = Math.addExact(Math.multiplyExact(rubles, 100L), kops)
    return Kopecks(if (negative) -value else value)
}

fun Kopecks.formatRub(withSign: Boolean = false): String {
    val negative = value < 0
    val absValue = abs(value)
    val rubles = absValue / 100
    val kops = (absValue % 100).toInt()
    val grouped = groupThousands(rubles)
    val body = if (kops == 0) grouped else "$grouped,${kops.toString().padStart(2, '0')}"
    val sign = when {
        negative -> "−"
        withSign && value > 0 -> "+"
        else -> ""
    }
    return "$sign$body ₽"
}

fun Kopecks.toCsvNumber(): String {
    val negative = value < 0
    val absValue = abs(value)
    val body = "${absValue / 100},${(absValue % 100).toString().padStart(2, '0')}"
    return if (negative) "-$body" else body
}

private fun groupThousands(value: Long): String {
    val digits = value.toString()
    val sb = StringBuilder()
    digits.forEachIndexed { index, c ->
        if (index > 0 && (digits.length - index) % 3 == 0) sb.append(' ')
        sb.append(c)
    }
    return sb.toString()
}

data class Spendable(
    val amount: Kopecks,
    val spent: Kopecks,
    val limit: Kopecks,
    val income: Kopecks,
    val pendingPlanned: Kopecks,
    val basedOnLimit: Boolean,
)

/**
 * «Можно потратить» = база − уже потрачено − оставшиеся обязательные плановые платежи месяца.
 * База — сумма лимитов, если они заданы, иначе доходы месяца.
 */
fun computeSpendable(
    limit: Kopecks,
    spent: Kopecks,
    income: Kopecks,
    pendingPlanned: Kopecks,
    hasLimits: Boolean,
): Spendable {
    val base = if (hasLimits) limit else income
    return Spendable(
        amount = base - spent - pendingPlanned,
        spent = spent,
        limit = limit,
        income = income,
        pendingPlanned = pendingPlanned,
        basedOnLimit = hasLimits,
    )
}

/** Strict input for editable amounts, unlike the permissive statement parser. */
fun editableAmount(value: Long): String = Kopecks(value).toCsvNumber().removeSuffix(",00")

fun positiveAmountOrNull(raw: String): Long? {
    val text = raw.trim()
    if (!Regex("[0-9]{1,17}([.,][0-9]{1,2})?").matches(text)) return null
    return try {
        parseAmount(text).value.takeIf { it > 0L }
    } catch (_: ArithmeticException) {
        null
    }
}
