package ru.familybudget.core

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import ru.familybudget.core.importing.ImportPipeline
import ru.familybudget.core.importing.RowHint
import ru.familybudget.core.importing.TBankCsvParser
import ru.familybudget.core.importing.TBankPdfParser
import ru.familybudget.core.importing.VtbPdfParser
import ru.familybudget.core.money.parseAmount
import java.io.File
import java.time.LocalDate

/**
 * Читает выписки только из каталога BUDGET_STATEMENTS вне репозитория.
 * Ожидаемые итоги берутся из самих файлов, в исходники суммы не записываются.
 */
class RealStatementsTest {
    private val dir: File? = System.getenv("BUDGET_STATEMENTS")?.let { File(it) }

    @Test
    fun tbankWebCsv() {
        val file = csv() ?: return
        val text = file.readText(Charsets.UTF_8)
        val parsed = TBankCsvParser.parse(text, file.name)
        val table = ru.familybudget.core.importing.Csv.records(text, ';')
        assertEquals(table.size - 1, parsed.rows.size)
        assertTrue(parsed.warnings.none { it.contains("без даты") })
        val headers = table.first().map { it.trim().lowercase().replace('ё', 'е') }
        val amountIndex = headers.indexOf("сумма в валюте счета")
        val expected = table.drop(1).sumOf { parseAmount(it[amountIndex]).value }
        assertEquals(expected, parsed.rows.sumOf { it.signedKopecks })
        parsed.rows.filter { row ->
            row.description.contains("себе в другой", true) || row.description.contains("себе из другого", true) ||
                row.description.contains("между своими", true)
        }.forEach { row ->
            assertEquals(RowHint.INTERNAL, ImportPipeline.hint(row.description, row.analyticsIncluded, row.bankCategory, row.mcc))
        }
        parsed.rows.filter { row ->
            row.analyticsIncluded == false && !row.mcc.isNullOrBlank() &&
                !(row.bankCategory ?: "").contains("еревод")
        }.forEach { row ->
            assertFalse(ImportPipeline.hint(row.description, row.analyticsIncluded, row.bankCategory, row.mcc) == RowHint.INTERNAL)
        }
    }

    @Test
    fun tbankMovementPdf() {
        val file = pdf { it.contains("справка о движении") || it.contains("тбанк") } ?: return
        val text = pdfText(file)
        val parsed = TBankPdfParser.parse(text, file.name)
        val income = totalAfter(text, "Пополнения")
        val expense = totalAfter(text, "Расходы")
        assertTrue(parsed.rows.isNotEmpty())
        assertEquals(income, parsed.rows.filter { it.signedKopecks > 0 }.sumOf { it.signedKopecks })
        assertEquals(expense, parsed.rows.filter { it.signedKopecks < 0 }.sumOf { -it.signedKopecks })
        assertTrue(parsed.rows.none { it.description.contains("лицензия", true) || it.description.contains("Пополнения") })
        val internals = parsed.rows.filter {
            it.description.contains("Внутренний перевод", true) || it.description.contains("Перевод с договора", true)
        }
        assertTrue(internals.isNotEmpty())
        internals.forEach { assertEquals(RowHint.INTERNAL, ImportPipeline.hint(it.description, null)) }
        parsed.rows.filter { it.description.contains("номеру телефона", true) }.forEach {
            assertEquals(RowHint.PERSON, ImportPipeline.hint(it.description, null))
        }
    }

    @Test
    fun vtbStatementPdf() {
        val file = pdf { it.contains("втб") && !it.contains("справка о движении") } ?: return
        val text = pdfText(file)
        val parsed = VtbPdfParser.parse(text, file.name)
        val income = labeledAmount(text, "Поступления")
        val expense = labeledAmount(text, "Расходные операции")
        val period = period(text)
        assertTrue(parsed.rows.isNotEmpty())
        assertEquals(income, parsed.rows.filter { it.signedKopecks > 0 }.sumOf { it.signedKopecks })
        val debits = parsed.rows.filter { it.signedKopecks < 0 && inPeriod(it.bookedOn ?: it.date, period) }
        assertEquals(expense, debits.sumOf { -it.signedKopecks })
        val ownLines = text.lines().count { it.contains("Перевод между своими") }
        val ownRows = parsed.rows.count { it.description.contains("между своими", true) }
        assertEquals(ownLines, ownRows)
        parsed.rows.filter { it.description.contains("между своими", true) }.forEach {
            assertEquals(RowHint.INTERNAL, ImportPipeline.hint(it.description, null))
        }
        parsed.rows.filter { it.description.contains("сбп", true) && !it.description.contains("своими", true) }.forEach {
            assertEquals(RowHint.PERSON, ImportPipeline.hint(it.description, null))
        }
    }

    private fun csv(): File? {
        val root = dir ?: return null.also { assumeTrue("BUDGET_STATEMENTS не задан", false) }
        assumeTrue(root.isDirectory)
        return root.listFiles { f -> f.extension.equals("csv", true) }?.firstOrNull()
    }

    private fun pdf(match: (String) -> Boolean): File? {
        val root = dir ?: return null.also { assumeTrue("BUDGET_STATEMENTS не задан", false) }
        assumeTrue(root.isDirectory)
        return root.listFiles { f -> f.extension.equals("pdf", true) }?.firstOrNull { file ->
            match(pdfText(file).lowercase().replace('ё', 'е'))
        }
    }

    private fun pdfText(file: File): String = PDDocument.load(file).use { PDFTextStripper().getText(it) }

    private fun totalAfter(text: String, label: String): Long {
        val line = text.lines().first { it.contains(label) }
        val number = Regex("""([+\-−]?(?:\d{1,3}(?:[ \u00A0]\d{3})+|\d+)(?:[.,]\d{2})?)""").find(line)!!.groupValues[1]
        return parseAmount(number).value
    }

    private fun labeledAmount(text: String, label: String): Long {
        val line = text.lines().first { it.contains(label) }
        val numbers = Regex("""([+\-−]?(?:\d{1,3}(?:[ \u00A0]\d{3})+|\d+)(?:[.,]\d{2})?)""").findAll(line).map { it.groupValues[1] }.toList()
        return parseAmount(numbers.last()).value
    }

    private fun period(text: String): Pair<LocalDate, LocalDate> {
        val line = text.lines().first { it.contains("Период выписки") }
        val dates = Regex("""\d{2}\.\d{2}\.\d{4}""").findAll(line).map { it.value }.toList()
        val fmt = java.time.format.DateTimeFormatter.ofPattern("dd.MM.uuuu")
        return LocalDate.parse(dates[0], fmt) to LocalDate.parse(dates[1], fmt)
    }

    private fun inPeriod(date: LocalDate, period: Pair<LocalDate, LocalDate>): Boolean =
        !date.isBefore(period.first) && !date.isAfter(period.second)
}
