package ru.familybudget.app.data

import org.junit.Assert.*
import org.junit.Test
import ru.familybudget.core.money.editableAmount
import ru.familybudget.core.money.positiveAmountOrNull

class Stage1Test {
    private val plan = PlannedEntity(
        "p", "h", "c", 125075L, "weekly", "a", "2026-12-18", null,
        "", true, true, null, 0, false,
    )
    private val due = OccurrenceEntity("o", "p", "2026-12-25", "pending", null, null, false, 0)

    @Test fun exactAmountsSurviveEditing() {
        for (value in listOf(1L, 75L, 100L, 125075L, Long.MAX_VALUE)) {
            assertEquals(value, positiveAmountOrNull(editableAmount(value)))
        }
        assertEquals("1250,75", editableAmount(125075))
        assertEquals(75L, positiveAmountOrNull("0.75"))
        for (bad in listOf("0", "-1", "1,002", "2..2", "99999999999999999,99")) {
            assertNull(positiveAmountOrNull(bad))
        }
    }

    @Test fun legacyWeeklyDoesNotBecomeMonthly() {
        assertTrue(due.canPost(plan, listOf(due)))
        assertFalse(due.copy(due = "2027-01-18").canPost(plan, emptyList()))
        assertFalse(due.canPost(plan.copy(end = "2026-12-24"), emptyList()))
        assertFalse(due.canPost(plan.copy(deleted = true), emptyList()))
    }

    @Test fun terminalAndDuplicateOccurrencesCannotChargeAgain() {
        for (status in listOf("POSTED", "skipped", "invalid")) {
            val done = due.copy(status = status)
            assertFalse(done.canPost(plan, emptyList()))
            assertFalse(due.canPost(plan, listOf(done.copy(id = "other"))))
        }
        assertFalse(due.copy(operationId = "recorded").canPost(plan, emptyList()))
    }

    @Test fun invalidDatesCannotPost() {
        assertNull(plan.copy(start = "not-a-date").validSchedule())
        assertNull(plan.copy(frequency = "unknown").validSchedule())
        assertFalse(due.copy(due = "2026-02-30").canPost(plan, emptyList()))
    }

    @Test fun monthlyDateRespectsLastDayAndOriginalAnchor() {
        val monthly = plan.copy(start = "2027-01-31", frequency = "MONTHLY")
        assertTrue(due.copy(due = "2027-02-28").canPost(monthly, emptyList()))
        assertTrue(due.copy(due = "2027-03-31").canPost(monthly, emptyList()))
        assertFalse(due.copy(due = "2027-03-28").canPost(monthly, emptyList()))
    }
}
