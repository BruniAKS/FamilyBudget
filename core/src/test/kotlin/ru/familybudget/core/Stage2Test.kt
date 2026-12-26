package ru.familybudget.core

import org.junit.Assert.*
import org.junit.Test
import ru.familybudget.core.balance.*
import ru.familybudget.core.model.*
import java.time.LocalDate

class Stage2Test {
    private val d = LocalDate.of(2026, 11, 1)
    private val cash = Account("a", "Депозит", CapitalGroup.ACCOUNTS, null, null, "RUB", 1000000, d, null, false)
    private val reserve = cash.copy(id = "b", capitalBucket = CapitalBucket.RESERVE, openingBalanceKopecks = 80000000)
    private val credit = Credit("c", "Банк", "a", 50000000, 1200, d, 24, 2500000, 5, "")
    private fun op(type: OperationType, rub: Long) = Operation("$type$rub", type, rub * 100, null, null,
        "a", null, null, d, "", OperationSource.MANUAL, OperationStatus.POSTED, null, null, null)

    @Test fun creditAndMonth() {
        val loan = op(OperationType.INCOME, 500000).copy(creditId = "c", principalKopecks = 50000000)
        fun net(ops: List<Operation>) = Balances.netWorthWithDebt(d.plusMonths(1), listOf(cash), emptyList(), ops, listOf(credit))
        assertEquals(1000000L, net(listOf(loan)))
        assertEquals(-49000000L, net(listOf(loan, op(OperationType.EXPENSE, 500000))))
        val first = listOf(loan, op(OperationType.EXPENSE, 10000))
        assertEquals(0L, net(first))
        val month = listOf(op(OperationType.INCOME, 150000), op(OperationType.EXPENSE, 60000),
            op(OperationType.EXPENSE, 25000).copy(creditId = "c", principalKopecks = 2000000)).map { it.copy(date = d.plusMonths(1)) }
        assertEquals(8500000L, net(first + month))
        assertEquals(6500000L, month.sumOf { it.ownFlow() })
        assertEquals(0L, loan.ownFlow())
    }

    @Test fun reserveAndDate() {
        val accounts = listOf(cash.copy(openingBalanceKopecks = 5000000), reserve)
        val transfer = op(OperationType.TRANSFER, 100000).copy(accountId = "b", toAccountId = "a")
        fun balance(id: String, t: Operation) = Balances.balanceAt(id, d, accounts, emptyList(), listOf(t))
        assertEquals(15000000L, balance("a", transfer))
        assertEquals(70000000L, balance("b", transfer))
        assertEquals(5000000L, balance("a", transfer.copy(date = d.plusDays(1))))
        assertEquals(77000000L, Balances.netWorth(d, accounts, emptyList(), listOf(transfer, op(OperationType.EXPENSE, 80000))))
        assertEquals(0L, transfer.ownFlow())
    }

    @Test fun datedShare() {
        val a = op(OperationType.CAPITAL, 15600000).copy(categoryId = valuationKey(5000))
        val b = a.copy(date = d.plusDays(1), amountKopecks = 1600000000)
        fun value(date: LocalDate) = Balances.balanceAt("a", date, listOf(cash), emptyList(), listOf(b, a))
        assertEquals(800000000L, value(b.date))
        assertEquals(20000000L, value(b.date) - value(d))
        assertEquals(1L, shareValue(1, 5000))
        assertEquals(Long.MAX_VALUE, shareValue(Long.MAX_VALUE, 10000))
    }

    @Test fun purchaseUndoAndRestore() {
        val accounts = listOf(cash.copy(openingBalanceKopecks = 200000000), reserve.copy(
            capitalBucket = CapitalBucket.MOVABLE, openingBalanceKopecks = 0))
        val payment = op(OperationType.TRANSFER, 2000000).copy(direction = TransferDirection.OUT, linkedOperationId = "v")
        val value = op(OperationType.CAPITAL, 2000000).copy(id = "v", accountId = "b",
            categoryId = valuationKey(10000), linkedOperationId = payment.id)
        val posted = listOf(payment, value)
        val revised = value.copy(id = "new", linkedOperationId = null, amountKopecks = 300000000)
        assertEquals(value to payment, purchaseFor("b", posted + revised))
        assertNull(purchaseFor("a", posted))
        assertNull(purchaseFor("b", listOf(payment.copy(linkedOperationId = null), value)))
        assertNull(purchaseFor("b", listOf(revised)))
        val undone = posted.filterNot { it.id == value.id || it.id == value.linkedOperationId }
        for (events in listOf(posted, undone, undone + posted)) {
            assertEquals(200000000L, Balances.netWorth(d, accounts, emptyList(), events))
            assertEquals(0L, events.sumOf { it.ownFlow() })
            assertEquals(if (events.isEmpty()) 200000000L else 0L,
                Balances.balanceAt("a", d, accounts, emptyList(), events))
        }
    }

    @Test fun backdatedCorrectionAndSnapshot() {
        val value = op(OperationType.CAPITAL, 800000).copy(categoryId = valuationKey(10000))
        val later = op(OperationType.TRANSFER, 100000).copy(toAccountId = "b", recordedAt = d.atTime(14, 0))
        val before = later.copy(recordedAt = d.atTime(9, 0))
        fun at(event: Operation, locks: List<Snapshot> = emptyList()) =
            Balances.balanceAt("a", d, listOf(cash), locks, listOf(event, value))
        assertEquals(70000000L, at(later))
        assertEquals(80000000L, at(before))
        assertEquals(62000000L, at(later, listOf(Snapshot("s", d, mapOf("a" to 62000000L), ""))))
    }

    @Test fun oldWithdrawalsStayOutOfIncome() {
        val received = op(OperationType.INCOME, 100000).copy(categoryId = "cat_invest_withdraw", linkedOperationId = "v")
        val withdrawn = op(OperationType.CAPITAL, 100000).copy(id = "v", accountId = "b",
            direction = TransferDirection.OUT, linkedOperationId = received.id)
        val events = listOf(received, withdrawn)
        assertEquals(0L, events.sumOf { it.ownFlow() })
        assertEquals(81000000L, Balances.netWorth(d, listOf(cash, reserve), emptyList(), events))
    }

    @Test fun purchasesCountOnceButDoNotDistortAverage() {
        val payment = op(OperationType.TRANSFER, 30000).copy(direction = TransferDirection.OUT, linkedOperationId = "v")
        val value = op(OperationType.CAPITAL, 45000).copy(id = "v", accountId = "b",
            categoryId = valuationKey(5000), linkedOperationId = payment.id)
        val ordinary = op(OperationType.EXPENSE, 2000)
        val events = listOf(ordinary, payment, value, op(OperationType.TRANSFER, 100000).copy(toAccountId = "b"))
        val index = events.purchasePayments()
        val totals = events.spending(index)
        assertEquals(3200000L, totals.total)
        assertEquals(3000000L, totals.property)
        assertEquals(200000L, totals.average(1))
        assertEquals(100000L, totals.average(2))
        assertEquals(0L, listOf(value).spending(index).total)
        assertEquals(200000L, listOf(ordinary).spending(index).total)
        assertTrue(listOf(payment, value.copy(linkedOperationId = null)).purchasePayments().isEmpty())
    }
}
