package ru.familybudget.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.familybudget.core.credit.Credits
import ru.familybudget.core.credit.termKindLabel
import ru.familybudget.core.money.AmountExpr
import ru.familybudget.core.model.Account
import ru.familybudget.core.model.CapitalGroup
import ru.familybudget.core.model.CategoryKind
import ru.familybudget.core.model.Credit
import ru.familybudget.core.model.CreditTermKind
import ru.familybudget.core.model.termKind
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.OperationSource
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import java.time.LocalDate

class V120CoreTest {

    private fun credit(
        termMonths: Int = 12,
        principalKopecks: Long = 1_000_000_00L,
        closed: Boolean = false,
    ) = Credit(
        id = "c1",
        name = "Ипотека",
        accountId = "acc",
        principalKopecks = principalKopecks,
        annualRateBp = 1200,
        startDate = LocalDate.of(2027, 1, 1),
        termMonths = termMonths,
        paymentKopecks = 88_849_00L,
        paymentDay = 5,
        comment = "",
        closed = closed,
    )

    private fun op(
        id: String,
        amountKopecks: Long,
        principalKopecks: Long? = null,
        isPenalty: Boolean = false,
        date: LocalDate = LocalDate.of(2027, 1, 5),
        status: OperationStatus = OperationStatus.POSTED,
    ) = Operation(
        id = id,
        type = OperationType.EXPENSE,
        amountKopecks = amountKopecks,
        direction = null,
        categoryId = "cat_credit",
        accountId = "acc",
        toAccountId = null,
        memberId = null,
        date = date,
        comment = "",
        source = OperationSource.MANUAL,
        status = status,
        fingerprint = null,
        altFingerprint = null,
        plannedOccurrenceId = null,
        creditId = "c1",
        principalKopecks = principalKopecks,
        isPenalty = isPenalty,
    )

    // --- Credit.termKind и termKindLabel ---

    @Test fun twelveMonthsIsShortTerm() {
        assertEquals(CreditTermKind.SHORT_TERM, credit(termMonths = 12).termKind)
    }

    @Test fun thirteenMonthsIsLongTerm() {
        assertEquals(CreditTermKind.LONG_TERM, credit(termMonths = 13).termKind)
    }

    @Test fun termKindLabelsMatchBoundary() {
        assertEquals("Краткосрочный (до 1 года)", termKindLabel(12))
        assertEquals("Долгосрочный (> 1 года)", termKindLabel(13))
    }

    // --- Штрафы не уменьшают основной долг ---

    @Test fun penaltyOperationsDoNotReduceOutstandingPrincipal() {
        val c = credit(principalKopecks = 1_000_000_00L)
        val regular = op("op1", 88_849_00L, principalKopecks = 50_000_00L)
        val penalty = op("op2", 500_00L, principalKopecks = 0L, isPenalty = true)

        // Обычный платёж уменьшает долг
        assertEquals(950_000_00L, Credits.outstanding(c, listOf(regular)))

        // Штраф не уменьшает основной долг
        assertEquals(950_000_00L, Credits.outstanding(c, listOf(regular, penalty)))
        assertEquals(1_000_000_00L, Credits.outstanding(c, listOf(penalty)))
    }

    @Test fun onlyPenaltiesLeavePrincipalIntact() {
        val c = credit(principalKopecks = 500_000_00L)
        val penalties = listOf(
            op("p1", 1_000_00L, principalKopecks = 0L, isPenalty = true),
            op("p2", 2_000_00L, principalKopecks = 0L, isPenalty = true),
        )
        assertEquals(500_000_00L, Credits.outstanding(c, penalties))
    }

    @Test fun reviewOperationsDoNotCount() {
        val c = credit(principalKopecks = 1_000_000_00L)
        val review = op("r1", 50_000_00L, principalKopecks = 50_000_00L, status = OperationStatus.REVIEW)
        assertEquals(1_000_000_00L, Credits.outstanding(c, listOf(review)))
    }

    @Test fun closedCreditHasNoOutstanding() {
        val c = credit(closed = true)
        assertEquals(0L, Credits.outstanding(c, listOf(op("op1", 50_000_00L, principalKopecks = 50_000_00L))))
    }

    // --- Значения по умолчанию CategoryGroup и Account.isReserve ---

    @Test fun categoryGroupDefaults() {
        val group = ru.familybudget.core.model.CategoryGroup(
            id = "grp1",
            name = "Продукты",
            kind = CategoryKind.EXPENSE,
        )
        assertEquals("folder", group.iconKey)
        assertEquals(0, group.colorIdx)
        assertEquals(0, group.sort)
        assertFalse(group.archived)
    }

    private fun account(group: CapitalGroup) = Account(
        id = "a",
        name = "Счёт",
        group = group,
        bank = null,
        mask = null,
        currency = "RUB",
        openingBalanceKopecks = 0L,
        openingDate = LocalDate.of(2027, 1, 1),
        valuationDate = null,
        archived = false,
    )

    @Test fun accountIsReserveDefaultsByGroup() {
        assertTrue(account(CapitalGroup.RESERVE).isReserve)
        assertTrue(account(CapitalGroup.INVESTMENTS).isReserve)
        assertTrue(account(CapitalGroup.PROPERTY).isReserve)
        assertFalse(account(CapitalGroup.ACCOUNTS).isReserve)
        assertFalse(account(CapitalGroup.CASH).isReserve)
    }

    @Test fun accountIconAndColorDefaults() {
        val a = account(CapitalGroup.ACCOUNTS)
        assertEquals("wallet", a.iconKey)
        assertEquals(0, a.colorIdx)
        assertEquals(0, a.sort)
        assertTrue(a.showOnExpenses)
    }

    // --- AmountExpr ---

    @Test fun multiplicationProducesKopecks() {
        assertEquals(31413000L, AmountExpr.evaluateKopecks("566 × 555"))
    }

    @Test fun multiStepExpressionRespectsPrecedence() {
        // 100 + 50 × 2 = 200.00
        assertEquals(20000L, AmountExpr.evaluateKopecks("100 + 50 × 2"))
        // 1000 ÷ 4 − 100,50 = 149.50
        assertEquals(14950L, AmountExpr.evaluateKopecks("1000 ÷ 4 − 100,50"))
        // 12,5 × 4 = 50.00
        assertEquals(5000L, AmountExpr.evaluateKopecks("12,5 × 4"))
    }

    @Test fun prettyAndPushBuildExpressions() {
        var expr = AmountExpr.push("", "5")
        expr = AmountExpr.push(expr, "6")
        expr = AmountExpr.push(expr, "6")
        expr = AmountExpr.push(expr, "×")
        expr = AmountExpr.push(expr, "5")
        expr = AmountExpr.push(expr, "5")
        expr = AmountExpr.push(expr, "5")
        assertEquals("566 × 555", expr)
        assertEquals(31413000L, AmountExpr.evaluateKopecks(expr))
    }

    @Test fun invalidAndEmptyExpressionsReturnNull() {
        assertNull(AmountExpr.evaluateKopecks(""))
        assertNull(AmountExpr.evaluateKopecks("÷ 5"))
        assertNull(AmountExpr.evaluateKopecks("5 ÷ 0"))
    }
}
