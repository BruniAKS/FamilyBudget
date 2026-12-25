package ru.familybudget.core

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.familybudget.core.exporting.CsvExport
import ru.familybudget.core.exporting.ExportRow
import ru.familybudget.core.exporting.XlsxExport
import ru.familybudget.core.model.OperationType
import java.time.LocalDate

class XlsxExportTest {

    @Test
    fun roundTripXlsxPreservesCyrillicAndXmlEntities() {
        val sample = listOf(
            ExportRow(
                date = LocalDate.of(2026, 12, 15),
                type = OperationType.EXPENSE,
                signedKopecks = -145050L,
                currency = "RUB",
                category = "Продукты & Еда",
                account = "Карта ВТБ",
                counterAccount = "",
                member = "Артём",
                comment = "Магазин <Пятёрочка> \"у дома\"",
                status = "проведена",
                source = "вручную",
            ),
            ExportRow(
                date = LocalDate.of(2026, 12, 20),
                type = OperationType.INCOME,
                signedKopecks = 12500000L,
                currency = "RUB",
                category = "Зарплата",
                account = "Т-Банк",
                counterAccount = "",
                member = "Артём",
                comment = "Аванс",
                status = "проведена",
                source = "выписка",
            ),
        )

        val bytes = XlsxExport.render(sample)
        val parsed = XlsxExport.parseRows(bytes)

        assertEquals(2, parsed.size)
        assertEquals(LocalDate.of(2026, 12, 15), parsed[0].date)
        assertEquals(OperationType.EXPENSE, parsed[0].type)
        assertEquals(145050L, parsed[0].amountKopecks)
        assertEquals("Продукты & Еда", parsed[0].category)
        assertEquals("Карта ВТБ", parsed[0].account)
        assertEquals("Магазин <Пятёрочка> \"у дома\"", parsed[0].comment)

        assertEquals(LocalDate.of(2026, 12, 20), parsed[1].date)
        assertEquals(OperationType.INCOME, parsed[1].type)
        assertEquals(12500000L, parsed[1].amountKopecks)
        assertEquals("Зарплата", parsed[1].category)
    }

    @Test
    fun roundTripCsvExportToImportRows() {
        val sample = listOf(
            ExportRow(
                date = LocalDate.of(2026, 11, 5),
                type = OperationType.EXPENSE,
                signedKopecks = -35000L,
                currency = "RUB",
                category = "Кофе",
                account = "Наличные",
                counterAccount = "",
                member = "Артём",
                comment = "Латте",
                status = "проведена",
                source = "вручную",
            ),
        )
        val csv = CsvExport.render(sample)
        val parsed = XlsxExport.parseCsvRows(csv)
        assertEquals(1, parsed.size)
        assertEquals(LocalDate.of(2026, 11, 5), parsed[0].date)
        assertEquals(OperationType.EXPENSE, parsed[0].type)
        assertEquals(35000L, parsed[0].amountKopecks)
        assertEquals("Кофе", parsed[0].category)
        assertEquals("Наличные", parsed[0].account)
    }
}
