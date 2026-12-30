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

/** Match the original purchase by both IDs. A later revaluation has no payment. */
fun purchaseFor(assetId: String, operations: List<Operation>): Pair<Operation, Operation>? {
    val valuation = operations.singleOrNull { it.accountId == assetId && it.shareBp() != null &&
        it.status == OperationStatus.POSTED && it.linkedOperationId != null } ?: return null
    val payment = operations.singleOrNull { it.id == valuation.linkedOperationId &&
        it.linkedOperationId == valuation.id && it.status == OperationStatus.POSTED &&
        it.type == OperationType.TRANSFER && it.toAccountId == null && it.direction == TransferDirection.OUT }
        ?: return null
    return valuation to payment
}

// A payment is counted once, on its cash side. The paired valuation never enters spending.
fun List<Operation>.purchasePayments(): Map<String, Operation> {
    val index = associateBy { it.id }
    return mapNotNull { payment ->
        if (payment.status != OperationStatus.POSTED || payment.type != OperationType.TRANSFER ||
            payment.direction != TransferDirection.OUT || payment.toAccountId != null) return@mapNotNull null
        val valuation = index[payment.linkedOperationId] ?: return@mapNotNull null
        if (valuation.linkedOperationId != payment.id || valuation.status != OperationStatus.POSTED ||
            valuation.shareBp() == null) return@mapNotNull null
        payment.id to valuation
    }.toMap()
}

data class Spending(val ordinary: Long, val property: Long) {
    val total: Long get() = Math.addExact(ordinary, property)
    fun average(days: Long): Long {
        require(days > 0)
        return ordinary.toBigDecimal().divide(days.toBigDecimal(), 0, java.math.RoundingMode.HALF_UP).longValueExact()
    }
}

fun List<Operation>.spending(purchases: Map<String, Operation>): Spending {
    var ordinary = 0L
    var property = 0L
    for (op in this) {
        if (op.status != OperationStatus.POSTED) continue
        if (op.type == OperationType.EXPENSE) ordinary = Math.addExact(ordinary, op.amountKopecks)
        else if (op.id in purchases) property = Math.addExact(property, op.amountKopecks)
    }
    return Spending(ordinary, property)
}

// A reserve transfer is one ledger entry. Its cash side determines the history tab.
fun Operation.reserveTab(accounts: Map<String, Account>): OperationType? {
    if (type != OperationType.TRANSFER || status != OperationStatus.POSTED || linkedOperationId != null) return null
    val from = accounts[accountId]?.capitalBucket
    val to = accounts[toAccountId]?.capitalBucket
    return when {
        from == CapitalBucket.RESERVE && to == CapitalBucket.CASH -> OperationType.INCOME
        from == CapitalBucket.CASH && to == CapitalBucket.RESERVE -> OperationType.EXPENSE
        else -> null
    }
}

fun Operation.canConvertReserve() = status == OperationStatus.POSTED && source == OperationSource.MANUAL &&
    (type == OperationType.INCOME || type == OperationType.EXPENSE) && creditId == null &&
    principalKopecks == null && !isPenalty && plannedOccurrenceId == null && linkedOperationId == null &&
    toAccountId == null && categoryId != Taxonomy.CREDIT_INCOME && categoryId != Taxonomy.CREDIT_PAYMENT

fun Operation.asReserveTransfer(tab: OperationType, cash: String, reserve: String, amount: Long): Operation {
    require(tab == OperationType.INCOME || tab == OperationType.EXPENSE)
    require(amount > 0 && cash != reserve)
    if (type != OperationType.TRANSFER) {
        require(canConvertReserve() && accountId == cash && type == tab && amountKopecks == amount)
    }
    return copy(type = OperationType.TRANSFER, categoryId = null, direction = null, amountKopecks = amount,
        accountId = if (tab == OperationType.INCOME) reserve else cash,
        toAccountId = if (tab == OperationType.INCOME) cash else reserve)
}
