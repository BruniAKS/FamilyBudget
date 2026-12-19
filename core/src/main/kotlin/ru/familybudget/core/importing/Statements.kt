package ru.familybudget.core.importing

import ru.familybudget.core.money.parseAmount
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

data class StatementRow(
    val bank: String,
    val fileName: String,
    val date: LocalDate,
    val signedKopecks: Long,
    val description: String,
    val mcc: String?,
    val bankCategory: String?,
    val analyticsIncluded: Boolean?,
    val mask: String?,
    val accountNumber: String?,
    val currency: String,
    val skippedReason: String?,
    val accountTitle: String? = null,
    /** Дата обработки банком, если она отличается от даты операции. */
    val bookedOn: LocalDate? = null,
)

data class ParsedStatement(
    val fileName: String,
    val bank: String,
    val rows: List<StatementRow>,
    val warnings: List<String>,
)

object BankDetect {
    fun fromText(text: String, fileName: String): String {
        val hay = (text.take(4000) + " " + fileName).lowercase().replace('ё', 'е')
        return when {
            hay.contains("т-банк") || hay.contains("тбанк") || hay.contains("тинькофф") ||
                hay.contains("tinkoff") || hay.contains("t-bank") || hay.contains("справка о движении") -> "tbank"
            hay.contains("втб") || hay.contains("vtb") -> "vtb"
            else -> "unknown"
        }
    }
}

object Dates {
    private val iso = DateTimeFormatter.ISO_LOCAL_DATE
    private val dmy = DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT)
    private val dmyShort = DateTimeFormatter.ofPattern("dd.MM.uu").withResolverStyle(ResolverStyle.STRICT)

    fun parse(raw: String): LocalDate? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        tryParse(t, dmy)?.let { return it }
        tryParse(t, iso)?.let { return it }
        tryParse(t, dmyShort)?.let { return it }
        val head = t.take(10)
        if (head.length == 10 && head[2] == '.' && head[5] == '.') {
            tryParse(head, dmy)?.let { return it }
        }
        val token = t.substringBefore(' ').substringBefore('T')
        if (token != t) return tryParse(token, dmy) ?: tryParse(token, iso) ?: tryParse(token, dmyShort)
        return null
    }

    private fun tryParse(value: String, formatter: DateTimeFormatter): LocalDate? = try {
        LocalDate.parse(value, formatter)
    } catch (_: Exception) {
        null
    }
}

object Masks {
    fun last4(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val digits = raw.filter { it.isDigit() }
        if (digits.length >= 4) return digits.takeLast(4)
        return null
    }

    fun account20(text: String): String? {
        val match = Regex("""(?<!\d)(\d{20})(?!\d)""").find(text) ?: return null
        return match.groupValues[1]
    }
}

private fun normHeader(value: String) = value.trim().trim('"').lowercase().replace('ё', 'е')

private fun column(headers: List<String>, vararg names: String): Int {
    val wanted = names.map { normHeader(it) }.toSet()
    return headers.indexOfFirst { normHeader(it) in wanted }
}

private fun isRub(currency: String?): Boolean {
    if (currency.isNullOrBlank()) return true
    val c = currency.trim().lowercase().replace('ё', 'е')
    return c == "rub" || c == "₽" || c == "руб" || c == "руб." || c == "643" || c.contains("руб")
}

private fun statusDecision(status: String?): String? {
    if (status.isNullOrBlank()) return null
    val s = status.trim().lowercase().replace('ё', 'е')
    val ok = setOf("ok", "ок", "успешно", "выполнено", "выполнена", "исполнено", "проведено")
    val pending = setOf("в обработке", "pending", "hold", "авторизация", "авторизовано")
    val bad = listOf("fail", "отклон", "отмен", "cancel", "отказ")
    return when {
        s in ok -> null
        pending.any { s.contains(it) } -> "статус «$status»"
        bad.any { s.contains(it) } -> "статус «$status»"
        else -> null
    }
}

object TBankCsvParser {
    fun parse(text: String, fileName: String = "tbank.csv"): ParsedStatement {
        val separator = if (text.substringBefore('\n').count { it == ';' } >= 2) ';' else ','
        val table = Csv.records(text, separator)
        if (table.isEmpty()) {
            return ParsedStatement(fileName, "tbank", emptyList(), listOf("$fileName: пустой файл"))
        }
        val headers = table.first()
        val datePay = column(headers, "Дата платежа")
        val dateOp = column(headers, "Дата операции", "Дата")
        val amountAccount = column(headers, "Сумма в валюте счёта", "Сумма в валюте счета")
        val curAccount = column(headers, "Валюта счёта", "Валюта счета")
        val amountPay = column(headers, "Сумма платежа")
        val amountOp = column(headers, "Сумма операции", "Сумма")
        val curPay = column(headers, "Валюта платежа")
        val curOp = column(headers, "Валюта операции", "Валюта")
        val card = column(headers, "Номер карты", "Карта")
        val accountTitle = column(headers, "Имя счёта", "Имя счета")
        val status = column(headers, "Статус")
        val category = column(headers, "Категория")
        val userCategory = column(headers, "Ваша категория")
        val categoryDefault = column(headers, "Категория по-умолчанию", "Категория по умолчанию")
        val mcc = column(headers, "MCC", "МСС")
        val description = column(headers, "Описание", "Назначение")
        val analytics = column(headers, "Учёт в аналитике", "Учет в аналитике")
        if (datePay < 0 && dateOp < 0 || amountPay < 0 && amountOp < 0 && amountAccount < 0) {
            return ParsedStatement(
                fileName,
                "unknown",
                emptyList(),
                listOf("$fileName: не похоже на CSV операций Т-Банка"),
            )
        }
        val rows = mutableListOf<StatementRow>()
        val warnings = mutableListOf<String>()
        table.drop(1).forEachIndexed { index, cells ->
            fun cell(idx: Int): String = if (idx in cells.indices) cells[idx].trim() else ""
            val date = (if (datePay >= 0) Dates.parse(cell(datePay)) else null)
                ?: (if (dateOp >= 0) Dates.parse(cell(dateOp)) else null)
            if (date == null) {
                if (cells.any { it.isNotBlank() }) warnings.add("$fileName: строка ${index + 2} без даты")
                return@forEachIndexed
            }
            val accountCur = if (curAccount >= 0) cell(curAccount) else ""
            val payCur = if (curPay >= 0) cell(curPay) else ""
            val useAccount = amountAccount >= 0 && isRub(accountCur.ifBlank { null })
            val usePay = !useAccount && amountPay >= 0 && isRub(payCur.ifBlank { null })
            val amountRaw = when {
                useAccount -> cell(amountAccount)
                usePay -> cell(amountPay)
                else -> cell(amountOp)
            }
            val currency = when {
                useAccount -> accountCur.ifBlank { "RUB" }
                usePay -> payCur.ifBlank { "RUB" }
                else -> cell(curOp).ifBlank { "RUB" }
            }
            val foreign = !isRub(currency)
            val signed = parseAmount(amountRaw).value
            val desc = cell(description)
            val cat = cell(userCategory).ifBlank { cell(category) }.ifBlank { cell(categoryDefault) }.ifBlank { null }
            val analyticsRaw = if (analytics >= 0) cell(analytics) else ""
            val analyticsFlag = when (analyticsRaw.lowercase().replace('ё', 'е')) {
                "" -> null
                "нет", "no", "false", "0" -> false
                else -> true
            }
            val skip = statusDecision(if (status >= 0) cell(status) else null)
            rows.add(
                StatementRow(
                    bank = "tbank",
                    fileName = fileName,
                    date = date,
                    signedKopecks = signed,
                    description = desc,
                    mcc = cell(mcc).ifBlank { null },
                    bankCategory = cat,
                    analyticsIncluded = analyticsFlag,
                    mask = Masks.last4(cell(card)),
                    accountNumber = null,
                    currency = if (foreign) currency else "RUB",
                    skippedReason = skip,
                    accountTitle = cell(accountTitle).ifBlank { null },
                ),
            )
        }
        if (rows.isEmpty()) warnings.add("$fileName: операции не найдены")
        return ParsedStatement(fileName, "tbank", rows, warnings)
    }
}

object TBankPdfParser {
    private val legacyLine = Regex(
        """^(\d{2}\.\d{2}\.\d{4})(?:\s+\d{2}\.\d{2}\.\d{4})?\s+(.+?)\s+([+\-−]?\d[\d\s\u00A0\u202F]*[.,]\d{2})(?:\s*₽)?\s*$""",
    )

    fun parse(text: String, fileName: String = "tbank.pdf"): ParsedStatement {
        val modern = parseBlocks(text, fileName)
        if (modern.rows.isNotEmpty()) return modern
        return parseLegacy(text, fileName)
    }

    /** Справка: дата и время на отдельных строках, две суммы с ₽, описание переносится. */
    private fun parseBlocks(text: String, fileName: String): ParsedStatement {
        val lines = text.lines().map { it.trim().replace('\u00A0', ' ') }
        val account = Regex("""лицевого сч[её]та:\s*(\d{20})""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.get(1)
            ?: Masks.account20(text)
        val rows = mutableListOf<StatementRow>()
        var i = 0
        while (i < lines.size) {
            if (!blockStart(lines, i)) {
                i++
                continue
            }
            val date = Dates.parse(lines[i])
            var j = i + 4
            while (j < lines.size && !lines[j].contains('₽') && !lines[j].contains("RUB")) {
                if (blockStart(lines, j)) break
                j++
            }
            if (date == null || j >= lines.size || blockStart(lines, j)) {
                i++
                continue
            }
            val amounts = PdfMoney.values(lines[j])
            if (amounts.size < 2) {
                i = j + 1
                continue
            }
            val inline = lines[j].substringAfterLast('₽').substringAfterLast("RUB").trim()
            val parts = mutableListOf<String>()
            if (inline.isNotBlank() && !PdfMoney.isChrome(inline)) parts += inline
            var card: String? = null
            var k = j + 1
            while (k < lines.size && !blockStart(lines, k)) {
                val piece = lines[k].trim()
                k++
                if (piece.isEmpty() || PdfMoney.isChrome(piece)) continue
                if (piece.matches(Regex("""\d{4}"""))) {
                    card = piece
                    continue
                }
                if (piece.matches(Regex("""\d{1,2}"""))) continue
                parts += piece
            }
            val description = parts.joinToString(" ").replace(Regex("""\s+"""), " ").trim()
            if (description.isNotBlank() && amounts[1] != 0L) {
                rows += statement("tbank", fileName, date, amounts[1], description, card, account)
            }
            i = k
        }
        return ParsedStatement(fileName, "tbank", rows, emptyList())
    }

    private fun blockStart(lines: List<String>, index: Int): Boolean {
        if (index + 3 >= lines.size) return false
        return isDate(lines[index]) && isTime(lines[index + 1]) && isDate(lines[index + 2]) && isTime(lines[index + 3])
    }

    private fun isDate(value: String) = value.trim().matches(Regex("""\d{2}\.\d{2}\.\d{4}"""))
    private fun isTime(value: String) = value.trim().matches(Regex("""\d{2}:\d{2}(:\d{2})?"""))

    private fun parseLegacy(text: String, fileName: String): ParsedStatement {
        val bank = BankDetect.fromText(text, fileName).let { if (it == "unknown") "tbank" else it }
        val mask = Regex("""карт[аы]\s*\*?(\d{4})""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)
        val account = Masks.account20(text)
        val rows = mutableListOf<StatementRow>()
        text.lines().forEach { raw ->
            val normalized = raw.trim().replace('\u00A0', ' ')
            if (normalized.isEmpty() || PdfMoney.isChrome(normalized)) return@forEach
            val match = legacyLine.matchEntire(normalized) ?: return@forEach
            val date = Dates.parse(match.groupValues[1]) ?: return@forEach
            rows += statement("tbank", fileName, date, parseAmount(match.groupValues[3]).value, match.groupValues[2].trim(), mask, account)
        }
        val warnings = mutableListOf<String>()
        if (rows.isEmpty()) warnings.add("$fileName: в тексте справки Т-Банка нет операций")
        return ParsedStatement(fileName, bank, rows, warnings)
    }
}

object VtbPdfParser {
    private val legacy = Regex(
        """^(\d{2}\.\d{2}\.\d{4})\s+(.+?)\s+(\d[\d\s\u00A0\u202F]*[.,]\d{2})\s+(\d[\d\s\u00A0\u202F]*[.,]\d{2})\s*$""",
    )
    private val twoDates = Regex("""^(\d{2}\.\d{2}\.\d{4})\s+(\d{2}\.\d{2}\.\d{4})\b""")

    fun parse(text: String, fileName: String = "vtb.pdf"): ParsedStatement {
        val modern = parseColumns(text, fileName)
        if (modern.rows.isNotEmpty()) return modern
        return parseLegacy(text, fileName)
    }

    /**
     * Выписка: две даты, затем сумма операции, приход и расход (0 или 0.00 тоже сумма).
     * Описание и контрагент идут следующими строками.
     * Движение по счёту = приход + расход, где расход уже со знаком минус.
     */
    private fun parseColumns(text: String, fileName: String): ParsedStatement {
        val lines = text.lines().map { it.trim().replace('\u00A0', ' ') }
        val account = Regex("""номер сч[её]та\s*(\d{20})""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)
            ?: Masks.account20(text)
        val rows = mutableListOf<StatementRow>()
        var i = 0
        while (i < lines.size) {
            val header = twoDates.find(lines[i])
            val amounts = PdfMoney.values(lines[i])
            if (header == null || amounts.size < 3) {
                i++
                continue
            }
            val date = Dates.parse(header.groupValues[1])
            val booked = Dates.parse(header.groupValues[2])
            if (date == null) {
                i++
                continue
            }
            val signed = amounts[1] + amounts[2]
            val inline = lines[i].substringAfterLast("RUB").trim()
            val parts = mutableListOf<String>()
            if (inline.isNotBlank() && !PdfMoney.isChrome(inline)) parts += inline
            var j = i + 1
            while (j < lines.size) {
                val next = lines[j].trim()
                if (twoDates.containsMatchIn(next) && PdfMoney.values(next).size >= 3) break
                j++
                if (next.isEmpty() || PdfMoney.isChrome(next)) continue
                parts += next
            }
            val description = parts.joinToString(" ").replace(Regex("""\s+"""), " ").trim()
            if (signed != 0L && description.isNotBlank()) {
                rows += statement(
                    "vtb", fileName, date, signed, description,
                    account?.takeLast(4), account, bookedOn = booked,
                )
            }
            i = j
        }
        return ParsedStatement(fileName, "vtb", rows, emptyList())
    }

    private fun parseLegacy(text: String, fileName: String): ParsedStatement {
        val account = Masks.account20(text)
        val rows = mutableListOf<StatementRow>()
        text.lines().forEach { raw ->
            val normalized = raw.trim().replace('\u00A0', ' ')
            if (normalized.isEmpty() || PdfMoney.isChrome(normalized)) return@forEach
            val match = legacy.matchEntire(normalized) ?: return@forEach
            val date = Dates.parse(match.groupValues[1]) ?: return@forEach
            val debit = parseAmount(match.groupValues[3]).value
            val credit = parseAmount(match.groupValues[4]).value
            val signed = when {
                debit > 0 && credit == 0L -> -debit
                credit > 0 && debit == 0L -> credit
                debit == 0L && credit == 0L -> 0L
                else -> credit - debit
            }
            rows += statement("vtb", fileName, date, signed, match.groupValues[2].trim(), account?.takeLast(4), account)
        }
        val warnings = mutableListOf<String>()
        if (rows.isEmpty()) warnings.add("$fileName: в тексте выписки ВТБ нет операций")
        return ParsedStatement(fileName, "vtb", rows, warnings)
    }
}

private object PdfMoney {
    private val token = Regex("""([+\-−]?(?:\d{1,3}(?:[ \u00A0]\d{3})+|\d+)(?:[.,]\d{2})?)\s*(?:RUB|₽)""")

    fun values(line: String): List<Long> = token.findAll(line).map { parseAmount(it.groupValues[1]).value }.toList()

    fun isChrome(line: String): Boolean {
        val value = line.lowercase().replace('ё', 'е').trim()
        if (value.isEmpty()) return true
        return value.contains("дата и время") || value.contains("дата обработки") || value.contains("дата списания") ||
            value.contains("сумма операции") || value.contains("сумма в валюте") || value.contains("описание операции") ||
            value.contains("наименование") || value.startsWith("отправителя") ||
            (value.contains("приход") && value.contains("расход") && value.length < 48) ||
            value.contains("универсальная лицензия") || value.contains("всегда ваш") || value.startsWith("исх.") ||
            value.startsWith("бик ") || value.contains("пополнения:") || value.contains("расходы:") ||
            value.contains("с уважением") || value.contains("руководитель управления") ||
            value.contains("информация о счете") || value.contains("операции по счету") ||
            value.contains("баланс на ") || value.startsWith("период выписки") ||
            value.contains("акционерное общество")
    }
}

private fun statement(
    bank: String,
    fileName: String,
    date: LocalDate,
    signed: Long,
    description: String,
    mask: String?,
    account: String?,
    bookedOn: LocalDate? = null,
) = StatementRow(
    bank = bank,
    fileName = fileName,
    date = date,
    signedKopecks = signed,
    description = description,
    mcc = null,
    bankCategory = null,
    analyticsIncluded = null,
    mask = mask,
    accountNumber = account,
    currency = "RUB",
    skippedReason = null,
    bookedOn = bookedOn,
)

object StatementParsers {
    fun parse(fileName: String, text: String, kindHint: String? = null): ParsedStatement {
        val lowerName = fileName.lowercase()
        val head = text.take(1500).lowercase()
        val looksCsv = lowerName.endsWith(".csv") || text.contains(";") && head.contains("дата")
        if (looksCsv) return TBankCsvParser.parse(text, fileName)
        val bank = kindHint ?: BankDetect.fromText(text, fileName)
        return when (bank) {
            "vtb" -> VtbPdfParser.parse(text, fileName)
            "tbank" -> TBankPdfParser.parse(text, fileName)
            else -> {
                val vtb = VtbPdfParser.parse(text, fileName)
                if (vtb.rows.isNotEmpty()) vtb else TBankPdfParser.parse(text, fileName)
            }
        }
    }
}
