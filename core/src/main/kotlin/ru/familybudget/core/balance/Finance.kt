package ru.familybudget.core.balance

import ru.familybudget.core.category.Taxonomy
import ru.familybudget.core.model.*

// System category on CAPITAL: absolute full price with ownership in basis points.
// Legacy adjustments have no such key and keep their signed delta semantics.
private const val PREFIX = "valuation:v1:"
fun valuationKey(bp: Int): String {
    require(bp in 1..10000)
    return PREFIX + bp
}
fun Operation.shareBp(): Int? = categoryId?.takeIf { type == OperationType.CAPITAL && it.startsWith(PREFIX) }
    ?.removePrefix(PREFIX)?.toIntOrNull()?.takeIf { it in 1..10000 }

fun shareValue(full: Long, bp: Int): Long {
    require(full >= 0 && bp in 1..10000)
    return full / 10000 * bp + (full % 10000 * bp + 5000) / 10000
}

fun Operation.externalFunding() = type == OperationType.INCOME &&
    (creditId != null || categoryId == Taxonomy.CREDIT_INCOME || categoryId == Taxonomy.INVEST_WITHDRAW)

fun Operation.ownFlow(): Long = when {
    status != OperationStatus.POSTED || externalFunding() -> 0L
    type == OperationType.INCOME -> amountKopecks
    type == OperationType.EXPENSE -> -amountKopecks
    else -> 0L
}
