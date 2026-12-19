package ru.familybudget.core.exporting

import ru.familybudget.core.importing.Csv
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.money.toCsvNumber
import ru.familybudget.core.model.OperationType
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class ExportRow(
    val date: LocalDate,
    val type: OperationType,
    val signedKopecks: Long,
    val currency: String,
    val category: String,
    val account: String,
    val counterAccount: String,
    val member: String,
    val comment: String,
    val status: String,
    val source: String,
)

object CsvExport {
    private val dateFmt = DateTimeFormatter.ofPattern("dd.MM.uuuu")

    const val HEADER =
        "Дата;Тип;Сумма;Валюта;Категория;Счёт;Счёт получателя;Участник;Комментарий;Статус;Источник"

    fun render(rows: List<ExportRow>): String {
        val sb = StringBuilder("\uFEFF")
        sb.append(HEADER).append('\n')
        rows.sortedWith(compareBy({ it.date }, { it.account }, { it.comment })).forEach { row ->
            val cells = listOf(
                row.date.format(dateFmt),
                typeName(row.type),
                Kopecks(row.signedKopecks).toCsvNumber(),
                row.currency,
                row.category,
                row.account,
                row.counterAccount,
                row.member,
                row.comment,
                row.status,
                row.source,
            )
            sb.append(cells.joinToString(";") { Csv.escape(it) }).append('\n')
        }
        return sb.toString()
    }

    fun typeName(type: OperationType): String = when (type) {
        OperationType.EXPENSE -> "Расход"
        OperationType.INCOME -> "Доход"
        OperationType.TRANSFER -> "Перевод"
        OperationType.CAPITAL -> "Капитал"
    }

    fun sourceName(source: String): String = when (source) {
        "manual" -> "вручную"
        "import" -> "выписка"
        "planned" -> "плановый"
        else -> source
    }

    fun statusName(status: String): String = when (status) {
        "posted" -> "проведена"
        "review" -> "на разбор"
        else -> status
    }
}
