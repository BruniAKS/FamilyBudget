package ru.familybudget.core

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.familybudget.core.credit.Credits
import ru.familybudget.core.model.Credit
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.OperationSource
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.period.Periods
import java.time.LocalDate
import java.time.YearMonth

class CreditPeriodTest {
    @Test fun budgetMonthStartsOnChosenDay() {
        val (from, to) = Periods.budgetMonth(YearMonth.of(2027, 6), 10)
        assertEquals(LocalDate.of(2027, 6, 10), from)
        assertEquals(LocalDate.of(2027, 7, 9), to)
        assertEquals(YearMonth.of(2027, 5), Periods.budgetMonthOf(LocalDate.of(2027, 6, 9), 10))
        assertEquals(YearMonth.of(2027, 6), Periods.budgetMonthOf(LocalDate.of(2027, 6, 10), 10))
    }

    @Test fun annuityAndSplit() {
        val payment = Credits.annuityPayment(1_000_000_00, 1200, 12)
        assertEquals(true, payment in 80_000_00..95_000_00)
        val (principal, interest) = Credits.split(1_000_000_00, 1200, payment)
        assertEquals(payment, principal + interest)
    }

    @Test fun outstandingFallsByPrincipal() {
        val credit = Credit("c", "Ипотека", "a", 100_000_00, 1000, LocalDate.of(2027, 1, 1), 12, 10_000_00, 5, "", false)
        val op = Operation("o", OperationType.EXPENSE, 10_000_00, null, "cat_credit", "a", null, null, LocalDate.of(2027, 2, 5), "", OperationSource.MANUAL, OperationStatus.POSTED, null, null, null, principalKopecks = 8_000_00, creditId = "c")
        assertEquals(92_000_00, Credits.outstanding(credit, listOf(op), LocalDate.of(2027, 3, 1)))
        assertEquals(10_000_00, Credits.paidInPeriod("c", listOf(op), LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 28)))
        assertEquals(2_000_00, Credits.interestInPeriod("c", listOf(op), LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 28)))
    }
}
