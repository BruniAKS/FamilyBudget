package ru.familybudget.core.balance

import ru.familybudget.core.credit.Credits
import ru.familybudget.core.model.Account
import ru.familybudget.core.model.Credit
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.model.Snapshot
import ru.familybudget.core.model.TransferDirection
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object Balances {
    /**
     * Остаток на конец дня [asOf].
     * Снимок — это остаток на конец своего дня: операции этого дня в него уже входят
     * и второй раз не прибавляются. Без снимка база — начальный остаток на начало
     * [Account.openingDate] (операции этого дня учитываются).
     * Операции со статусом «на разбор» на остаток не влияют.
     */
    fun balanceAt(
        accountId: String,
        asOf: LocalDate,
        accounts: List<Account>,
        snapshots: List<Snapshot>,
        operations: List<Operation>,
    ): Long {
        val account = accounts.firstOrNull { it.id == accountId } ?: return 0L
        val snapshot = snapshots
            .asSequence()
            .filter { !it.date.isAfter(asOf) && accountId in it.lines }
            .maxByOrNull { it.date }
        val base: Long
        val after: LocalDate
        if (snapshot != null) {
            base = snapshot.lines.getValue(accountId)
            after = snapshot.date
        } else {
            base = account.openingBalanceKopecks
            after = account.openingDate.minusDays(1)
        }
        if (asOf < account.openingDate && snapshot == null) return 0L
        val order = compareBy<Operation>({ it.date }, { it.recordedAt }, { it.id })
        val events = operations.filter { it.status == OperationStatus.POSTED &&
            it.date > after && it.date <= asOf && (it.accountId == accountId || it.toAccountId == accountId) }
        val valuation = events.filter { it.accountId == accountId && it.shareBp() != null }
            .maxWithOrNull(order)
        val start = valuation?.let { shareValue(it.amountKopecks, checkNotNull(it.shareBp())) } ?: base
        return start + events.sumOf { op ->
            if (valuation == null || order.compare(op, valuation) > 0) effect(op, accountId) else 0L
        }
    }

    fun netWorth(
        asOf: LocalDate,
        accounts: List<Account>,
        snapshots: List<Snapshot>,
        operations: List<Operation>,
    ): Long = accounts.filter { !it.archived }.sumOf { balanceAt(it.id, asOf, accounts, snapshots, operations) }

    fun netWorthWithDebt(
        asOf: LocalDate,
        accounts: List<Account>,
        snapshots: List<Snapshot>,
        operations: List<Operation>,
        credits: List<Credit>,
    ): Long = netWorth(asOf, accounts, snapshots, operations) - Credits.totalOutstanding(credits, operations, asOf)

    /**
     * Точки чистого капитала от [from] до [to] включительно.
     * Короткий период — каждый день, длинный — редкая выборка и обязательно конец.
     * Одна дата даёт одну точку: график рисует ровную линию, а не пустое место.
     */
    fun netWorthSeries(
        from: LocalDate,
        to: LocalDate,
        accounts: List<Account>,
        snapshots: List<Snapshot>,
        operations: List<Operation>,
        valueAt: ((LocalDate) -> Long)? = null,
    ): List<Long> {
        val active = accounts.filter { !it.archived }
        if ((active.isEmpty() && valueAt == null) || to.isBefore(from)) return emptyList()
        val span = ChronoUnit.DAYS.between(from, to).toInt().coerceAtLeast(0)
        val step = when {
            span <= 31 -> 1
            span <= 180 -> 7
            else -> (span / 24).coerceAtLeast(1)
        }
        val dates = ArrayList<LocalDate>(span / step + 2)
        var cursor = from
        while (!cursor.isAfter(to)) {
            dates += cursor
            cursor = cursor.plusDays(step.toLong())
        }
        if (dates.last() != to) dates += to
        return dates.map { valueAt?.invoke(it) ?: netWorth(it, active, snapshots, operations) }
    }

    fun effect(op: Operation, accountId: String): Long = when (op.type) {
        OperationType.EXPENSE -> if (op.accountId == accountId) -op.amountKopecks else 0L
        OperationType.INCOME -> if (op.accountId == accountId) op.amountKopecks else 0L
        OperationType.CAPITAL -> if (op.accountId == accountId) signed(op) else 0L
        OperationType.TRANSFER -> when {
            op.toAccountId != null && op.accountId == accountId -> -op.amountKopecks
            op.toAccountId != null && op.toAccountId == accountId -> op.amountKopecks
            op.toAccountId == null && op.accountId == accountId && op.direction == TransferDirection.OUT -> -op.amountKopecks
            op.toAccountId == null && op.accountId == accountId && op.direction == TransferDirection.IN -> op.amountKopecks
            else -> 0L
        }
    }

    private fun signed(op: Operation): Long = when (op.direction) {
        TransferDirection.IN -> op.amountKopecks
        TransferDirection.OUT, null -> -op.amountKopecks
    }
}
