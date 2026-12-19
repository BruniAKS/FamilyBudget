package ru.familybudget.core.credit

import ru.familybudget.core.model.Credit
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import java.time.LocalDate
import kotlin.math.pow
import kotlin.math.roundToLong

object Credits {
    fun annuityPayment(principal: Long, annualRateBp: Int, termMonths: Int): Long {
        if (principal <= 0 || termMonths <= 0) return 0L
        if (annualRateBp <= 0) return (principal + termMonths / 2) / termMonths
        val monthly = annualRateBp / 10_000.0 / 12.0
        val factor = (1.0 + monthly).pow(termMonths.toDouble())
        return (principal * monthly * factor / (factor - 1.0)).roundToLong()
    }

    /** Процентная и основная части платежа: процент = остаток × ставка / 12. */
    fun split(outstanding: Long, annualRateBp: Int, payment: Long): Pair<Long, Long> {
        if (outstanding <= 0L) return 0L to 0L
        val interest = (outstanding * (annualRateBp / 10_000.0) / 12.0).roundToLong()
        val principal = (payment - interest).coerceIn(0L, outstanding)
        return principal to interest
    }

    fun outstanding(credit: Credit, operations: List<Operation>, asOf: LocalDate = LocalDate.MAX): Long {
        if (credit.closed) return 0L
        val paid = operations.filter {
            it.status == OperationStatus.POSTED &&
                it.creditId == credit.id &&
                !it.date.isAfter(asOf)
        }.sumOf { it.principalKopecks ?: 0L }
        return (credit.principalKopecks - paid).coerceAtLeast(0L)
    }

    fun totalOutstanding(credits: List<Credit>, operations: List<Operation>, asOf: LocalDate): Long =
        credits.filter { !it.startDate.isAfter(asOf) }.sumOf { outstanding(it, operations, asOf) }

    fun paidInPeriod(creditId: String?, operations: List<Operation>, from: LocalDate, to: LocalDate): Long =
        creditExpenses(creditId, operations, from, to).sumOf { it.amountKopecks }

    fun interestInPeriod(creditId: String?, operations: List<Operation>, from: LocalDate, to: LocalDate): Long =
        creditExpenses(creditId, operations, from, to).sumOf { it.amountKopecks - (it.principalKopecks ?: 0L) }

    private fun creditExpenses(creditId: String?, operations: List<Operation>, from: LocalDate, to: LocalDate) =
        operations.filter { op ->
            op.status == OperationStatus.POSTED &&
                op.type == OperationType.EXPENSE &&
                op.creditId != null &&
                (creditId == null || op.creditId == creditId) &&
                !op.date.isBefore(from) &&
                !op.date.isAfter(to)
        }
}
