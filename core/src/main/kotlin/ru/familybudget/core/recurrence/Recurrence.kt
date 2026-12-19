package ru.familybudget.core.recurrence

import ru.familybudget.core.model.Frequency
import java.time.LocalDate

object Recurrence {
    /**
     * Даты графика от [start] включительно до [end] включительно (если задан),
     * попадающие в окно [windowFrom]…[windowTo]. День месяца зажимается календарём
     * (31 января → 28/29 февраля).
     */
    fun occurrences(
        start: LocalDate,
        end: LocalDate?,
        frequency: Frequency,
        windowFrom: LocalDate,
        windowTo: LocalDate,
    ): List<LocalDate> {
        if (windowTo.isBefore(windowFrom)) return emptyList()
        val out = ArrayList<LocalDate>()
        var step = 0
        while (step < 4000) {
            val date = advance(start, frequency, step)
            if (end != null && date.isAfter(end)) break
            if (date.isAfter(windowTo)) break
            if (!date.isBefore(windowFrom)) out.add(date)
            step++
        }
        return out
    }

    fun advance(start: LocalDate, frequency: Frequency, steps: Int): LocalDate {
        val n = steps.toLong()
        return when (frequency) {
            Frequency.WEEKLY -> start.plusWeeks(n)
            Frequency.MONTHLY -> start.plusMonths(n)
            Frequency.QUARTERLY -> start.plusMonths(3 * n)
            Frequency.YEARLY -> start.plusYears(n)
        }
    }
}
