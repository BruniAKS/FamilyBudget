package ru.familybudget.app.data

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.*
import org.junit.Test
import ru.familybudget.app.ui.PaletteColors
import ru.familybudget.core.balance.*
import ru.familybudget.core.model.*
import java.time.LocalDate

class ReserveTransferTest {
    private val day = LocalDate.of(2026, 12, 12)
    private val cash = Account("card", "Депозит", CapitalGroup.ACCOUNTS, null, null, "RUB",
        5_000_000L, day, null, false, capitalBucket = CapitalBucket.CASH)
    private val reserve = cash.copy(id = "reserve", openingBalanceKopecks = 80_000_000L,
        group = CapitalGroup.RESERVE, capitalBucket = CapitalBucket.RESERVE)
    private val accounts = listOf(cash, reserve)
    private val index = accounts.associateBy { it.id }
    private val old = Operation("dec", OperationType.INCOME, 10_000_000L, null, "user", cash.id, null,
        "me", day, "Декабрь", OperationSource.MANUAL, OperationStatus.POSTED, null, null, null, day.atTime(19, 7))

    private fun balance(a: Account, op: Operation) =
        Balances.balanceAt(a.id, day, accounts, emptyList(), listOf(op))

    @Test fun decemberWithdrawal() {
        val converted = old.asReserveTransfer(old.type, cash.id, reserve.id, old.amountKopecks)
        assertEquals(old.copy(type = OperationType.TRANSFER, categoryId = null, accountId = reserve.id,
            toAccountId = cash.id), converted)
        assertEquals(balance(cash, old), balance(cash, converted))
        assertEquals(15_000_000L, balance(cash, converted))
        assertEquals(70_000_000L, balance(reserve, converted))
        assertEquals(OperationType.INCOME, converted.reserveTab(index))
        assertEquals(0L, converted.ownFlow())
        assertEquals(85_000_000L, Balances.netWorth(day, accounts, emptyList(), listOf(converted)))
    }

    @Test fun depositIsNotSpending() {
        val expense = old.copy(type = OperationType.EXPENSE, amountKopecks = 1_000_075L)
        val transfer = expense.asReserveTransfer(expense.type, cash.id, reserve.id, expense.amountKopecks)
        assertEquals(balance(cash, expense), balance(cash, transfer))
        assertEquals(81_000_075L, balance(reserve, transfer))
        assertEquals(OperationType.EXPENSE, transfer.reserveTab(index))
        assertEquals(0L, listOf(transfer).spending(emptyMap()).total)
        assertNull(transfer.copy(toAccountId = cash.id).reserveTab(index))
        assertNull(transfer.copy(toAccountId = null).reserveTab(index))
    }

    @Test fun noSilentReclassification() {
        assertNull(old.reserveTab(index))
        for (special in listOf(old.copy(creditId = "c"), old.copy(linkedOperationId = "x"),
            old.copy(plannedOccurrenceId = "p"), old.copy(source = OperationSource.IMPORT))) {
            assertFalse(special.canConvertReserve())
        }
        assertTrue(runCatching { old.asReserveTransfer(old.type, cash.id, reserve.id, 100L) }.isFailure)
    }

    @Test fun colorsRetainTheirIds() {
        assertEquals(36, PaletteColors.standard.distinct().size)
        for (id in 0..15) assertEquals(PaletteColors.darkColors[id], PaletteColors.colorFor(id))
        for (id in 16..51) assertEquals(PaletteColors.standard[id - 16], PaletteColors.colorFor(id))
        val rgb = 0xff18a3d8.toInt()
        assertEquals(rgb, PaletteColors.colorFor(rgb, false).toArgb())
    }
}
