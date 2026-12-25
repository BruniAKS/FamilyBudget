package ru.familybudget.core.balance

import ru.familybudget.core.model.Account
import ru.familybudget.core.model.CapitalGroup
import ru.familybudget.core.model.OperationType

object AccountPick {
    /** Повседневный расход или доход садится на счёт из группы «Счета и карты», не на инвестиции и резерв. */
    fun spendAccount(accounts: List<Account>, lastUsedId: String?): Account? {
        val cards = accounts.filter { !it.archived && it.group == CapitalGroup.ACCOUNTS }
        return cards.firstOrNull { it.id == lastUsedId } ?: cards.minByOrNull { it.name }
    }

    fun wouldGoNegative(
        balance: Long,
        type: OperationType,
        amount: Long,
        outgoing: Boolean,
    ): Boolean {
        if (amount <= 0) return false
        val delta = when (type) {
            OperationType.EXPENSE -> -amount
            OperationType.INCOME -> amount
            OperationType.TRANSFER -> if (outgoing) -amount else amount
            OperationType.CAPITAL -> if (outgoing) -amount else amount
        }
        return balance + delta < 0
    }
}

fun shareLabel(part: Long, total: Long): String {
    if (part == 0L || total == 0L) return "0%"
    val pct = part.toBigInteger().abs() * 100.toBigInteger() / total.toBigInteger().abs()
    val body = if (pct.signum() == 0) "<1%" else "$pct%"
    return if (part < 0) "−$body" else body
}
