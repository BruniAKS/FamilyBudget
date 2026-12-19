package ru.familybudget.core.period

import java.time.LocalDate
import java.time.YearMonth

object Periods {
    fun budgetMonth(month: YearMonth, startDay: Int): Pair<LocalDate, LocalDate> {
        val day = startDay.coerceIn(1, 28)
        val start = month.atDay(minOf(day, month.lengthOfMonth()))
        val nextMonth = month.plusMonths(1)
        val nextStart = nextMonth.atDay(minOf(day, nextMonth.lengthOfMonth()))
        return start to nextStart.minusDays(1)
    }

    fun budgetMonthOf(date: LocalDate, startDay: Int): YearMonth {
        val day = startDay.coerceIn(1, 28)
        val month = YearMonth.from(date)
        return if (date.dayOfMonth >= day) month else month.minusMonths(1)
    }
}
