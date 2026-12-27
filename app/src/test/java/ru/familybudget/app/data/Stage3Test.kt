package ru.familybudget.app.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test
import ru.familybudget.core.model.*
import ru.familybudget.app.ui.canSplit
import ru.familybudget.app.ui.gridColumns
import ru.familybudget.app.ui.theme.LightPalette
import ru.familybudget.app.ui.theme.DarkPalette

class Stage3Test {
    @Test fun stage4EditorRetainsKopecks() {
        for (amount in listOf(125075L, 75L)) assertEquals(amount, ru.familybudget.app.ui.editAmount(ru.familybudget.core.money.editableAmount(amount)))
        for (bad in listOf("10+", "5÷0", "7,", "1e9", "2-4")) assertNull(ru.familybudget.app.ui.editAmount(bad))
    }
    @Test fun stage4OverspendingIsNotCapped() {
        assertEquals(125L, ru.familybudget.app.ui.budgetPercent(1_500_000L, 1_200_000L))
        assertEquals(0L, ru.familybudget.app.ui.budgetPercent(1L, 0L))
    }
    @Test fun reserveAdjustmentPreservesTransferAndOpening() {
        val day = java.time.LocalDate.of(2026, 12, 26)
        val deposit = Account("r", "Депозит", CapitalGroup.RESERVE, null, null, "RUB", 80_000_000L, day, null, false,
            capitalBucket = CapitalBucket.RESERVE)
        val transfer = Operation("t", OperationType.TRANSFER, 10_000_000L, null, null, "r", "cash", null,
            day, "", OperationSource.MANUAL, OperationStatus.POSTED, null, null, null)
        fun balance(ops: List<Operation>) = ru.familybudget.core.balance.Balances.balanceAt("r", day, listOf(deposit), emptyList(), ops)
        val current = balance(listOf(transfer))
        assertEquals(70_000_000L, current)
        for (target in listOf(100_000_000L, 50_000_000L, 0L)) {
            val adjustment = transfer.copy(id = "a", type = OperationType.CAPITAL, toAccountId = null,
                amountKopecks = kotlin.math.abs(target - current),
                direction = if (target > current) TransferDirection.IN else TransferDirection.OUT)
            assertEquals(target, balance(listOf(transfer, adjustment)))
            assertEquals(current, balance(listOf(transfer, adjustment.copy(status = OperationStatus.POSTED)).filterNot { it.id == "a" }))
        }
    }

    @Test fun panelWidths() {
        assertTrue(canSplit(540f, 1.3f, 600f))
        assertFalse(canSplit(540f, 1f, 600f, ru.familybudget.app.data.PanelMode.SINGLE))
        assertTrue(canSplit(520f, 1f, 850f, ru.familybudget.app.data.PanelMode.DOUBLE))
        assertFalse(canSplit(350f, 1f, 760f, ru.familybudget.app.data.PanelMode.DOUBLE))
        assertFalse(canSplit(390f, 1f))
        assertFalse(canSplit(599f, 1f))
        assertTrue(canSplit(600f, 1f))
        assertTrue(canSplit(720f, 1.15f))
        assertFalse(canSplit(720f, 2f))
        assertEquals(4, gridColumns(360f, 1f))
        assertEquals(2, gridColumns(360f, 2f))
    }

    @Test fun textContrast() {
        fun ratio(a: Color, b: Color): Float {
            val x = a.luminance()
            val y = b.luminance()
            return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
        }
        for (p in listOf(LightPalette, DarkPalette)) {
            val pairs = listOf(p.ink to p.page, p.ink to p.card, p.muted to p.page, p.muted to p.card,
                p.navSelectedInk to p.navSelected, p.buttonInk to p.button, p.ink to p.calcOpKey,
                p.ink to p.calcExpenseKey, p.ink to p.accountTile, p.negative to p.accountTile,
                p.positive to p.page)
            pairs.forEach { (text, bg) -> assertTrue("$text against $bg", ratio(text,bg) >= 4.5f) }
        }
    }
}
