package ru.familybudget.core.text

import java.time.LocalDate
import java.time.YearMonth

object Ru {
    val MONTHS_NOM = listOf(
        "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
        "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь",
    )
    val MONTHS_GEN = listOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря",
    )

    fun monthTitle(month: YearMonth): String = "${MONTHS_NOM[month.monthValue - 1]} ${month.year}"

    fun dayMonth(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
        today -> "сегодня"
        today.minusDays(1) -> "вчера"
        else -> "${date.dayOfMonth} ${MONTHS_GEN[date.monthValue - 1]}"
    }

    fun dayMonthYear(date: LocalDate): String =
        "${date.dayOfMonth} ${MONTHS_GEN[date.monthValue - 1]} ${date.year}"

    const val EARLIEST_YEAR = 2027

    /** Импорт истории раньше этой даты не берём. Ручной ввод может быть в текущем месяце, даже если он ещё 2026. */
    fun importStart(): LocalDate = LocalDate.of(EARLIEST_YEAR, 1, 1)

    fun earliestMonth(today: LocalDate = LocalDate.now()): YearMonth {
        val current = YearMonth.from(today)
        val start = YearMonth.of(EARLIEST_YEAR, 1)
        return if (current.isBefore(start)) current else start
    }

    fun earliestDay(today: LocalDate = LocalDate.now()): LocalDate = earliestMonth(today).atDay(1)

    /** Текущий месяц телефона, без сдвига на январь 2027. */
    fun defaultMonth(today: LocalDate = LocalDate.now()): YearMonth = YearMonth.from(today)
}
