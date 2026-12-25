package ru.familybudget.core.exporting

import ru.familybudget.core.importing.Csv
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.money.Kopecks
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportedTableRow(
    val date: LocalDate,
    val type: OperationType,
    val amountKopecks: Long,
    val currency: String,
    val category: String,
    val account: String,
    val counterAccount: String,
    val member: String,
    val comment: String,
)

/**
 * Минимальный генератор и парсер настоящих файлов Excel (.xlsx, OOXML)
 * на базе стандартной библиотеки JVM (без тяжёлых зависимостей).
 */
object XlsxExport {
    private val dateFmt = DateTimeFormatter.ofPattern("dd.MM.uuuu")
    private val isoDateFmt = DateTimeFormatter.ISO_LOCAL_DATE

    val HEADERS = listOf(
        "Дата",
        "Тип",
        "Сумма",
        "Валюта",
        "Категория",
        "Счёт",
        "Счёт получателя",
        "Участник",
        "Комментарий",
        "Статус",
        "Источник",
    )

    fun render(rows: List<ExportRow>): ByteArray {
        val sorted = rows.sortedWith(compareBy({ it.date }, { it.account }, { it.comment }))
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            writeEntry(zos, "[Content_Types].xml", contentTypesXml())
            writeEntry(zos, "_rels/.rels", rootRelsXml())
            writeEntry(zos, "xl/workbook.xml", workbookXml())
            writeEntry(zos, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeEntry(zos, "xl/styles.xml", stylesXml())
            writeEntry(zos, "xl/worksheets/sheet1.xml", sheetXml(sorted))
        }
        return out.toByteArray()
    }

    fun parseRaw(bytes: ByteArray): List<List<String>> {
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (!entry.isDirectory && (entry.name.endsWith(".xml") || entry.name.endsWith(".rels"))) {
                    entries[entry.name] = zis.readBytes().toString(StandardCharsets.UTF_8)
                }
                zis.closeEntry()
            }
        }
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val sheetXml = entries["xl/worksheets/sheet1.xml"]
            ?: entries.entries.firstOrNull { it.key.startsWith("xl/worksheets/sheet") && it.key.endsWith(".xml") }?.value
            ?: return emptyList()
        return parseSheet(sheetXml, sharedStrings)
    }

    fun parseRows(bytes: ByteArray): List<ImportedTableRow> =
        mapTableToRows(parseRaw(bytes))

    fun parseCsvRows(text: String): List<ImportedTableRow> {
        val clean = text.removePrefix("﻿")
        val delimiter = if (clean.lineSequence().firstOrNull()?.contains(';') == true) ';' else ','
        val table = Csv.records(clean, delimiter)
        return mapTableToRows(table)
    }

    fun mapTableToRows(table: List<List<String>>): List<ImportedTableRow> {
        if (table.isEmpty()) return emptyList()
        val startIdx = if (table.first().firstOrNull()?.trim()?.equals("Дата", ignoreCase = true) == true) 1 else 0
        val result = mutableListOf<ImportedTableRow>()
        for (i in startIdx until table.size) {
            val cols = table[i]
            if (cols.size < 3) continue
            val dateStr = cols.getOrNull(0)?.trim().orEmpty()
            val date = parseDate(dateStr) ?: continue
            val typeStr = cols.getOrNull(1)?.trim().orEmpty()
            val amountStr = cols.getOrNull(2)?.trim().orEmpty()
            val signedKopecks = parseAmountKopecks(amountStr) ?: continue
            val type = parseType(typeStr, signedKopecks)
            val amount = kotlin.math.abs(signedKopecks)
            if (amount == 0L) continue
            result += ImportedTableRow(
                date = date,
                type = type,
                amountKopecks = amount,
                currency = cols.getOrNull(3)?.trim()?.ifBlank { "RUB" } ?: "RUB",
                category = cols.getOrNull(4)?.trim().orEmpty(),
                account = cols.getOrNull(5)?.trim().orEmpty(),
                counterAccount = cols.getOrNull(6)?.trim().orEmpty(),
                member = cols.getOrNull(7)?.trim().orEmpty(),
                comment = cols.getOrNull(8)?.trim().orEmpty(),
            )
        }
        return result
    }

    private fun parseDate(raw: String): LocalDate? =
        runCatching { LocalDate.parse(raw, dateFmt) }.getOrNull()
            ?: runCatching { LocalDate.parse(raw, isoDateFmt) }.getOrNull()

    private fun parseAmountKopecks(raw: String): Long? {
        val cleaned = raw.replace(" ", "").replace(" ", "").replace(",", ".").replace("−", "-")
        val value = cleaned.toDoubleOrNull() ?: return null
        return kotlin.math.round(value * 100.0).toLong()
    }

    private fun parseType(raw: String, signedKopecks: Long): OperationType = when (raw.lowercase()) {
        "расход", "expense" -> OperationType.EXPENSE
        "доход", "income" -> OperationType.INCOME
        "перевод", "transfer" -> OperationType.TRANSFER
        "капитал", "capital" -> OperationType.CAPITAL
        else -> if (signedKopecks >= 0) OperationType.INCOME else OperationType.EXPENSE
    }

    private fun writeEntry(zos: ZipOutputStream, name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(StandardCharsets.UTF_8))
        zos.closeEntry()
    }

    private fun colRef(colIndex: Int): String {
        var n = colIndex
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A'.code + (n % 26)).toChar())
            n = n / 26 - 1
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(s: String): String = buildString(s.length) {
        for (ch in s) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') append(ch)
            }
        }
    }

    private fun unescapeXml(s: String): String = s
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")

    private fun sheetXml(rows: List<ExportRow>): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        sb.append("<sheetData>")
        // Header row (r=1)
        sb.append("<row r=\"1\">")
        HEADERS.forEachIndexed { idx, h ->
            sb.append("<c r=\"").append(colRef(idx)).append("1\" t=\"inlineStr\" s=\"1\"><is><t>")
                .append(escapeXml(h)).append("</t></is></c>")
        }
        sb.append("</row>")
        // Data rows
        rows.forEachIndexed { rIdx, row ->
            val rNum = rIdx + 2
            sb.append("<row r=\"").append(rNum).append("\">")
            val amountNum = String.format(java.util.Locale.US, "%.2f", row.signedKopecks / 100.0)
            val strCells = listOf(
                0 to row.date.format(dateFmt),
                1 to CsvExport.typeName(row.type),
                3 to row.currency,
                4 to row.category,
                5 to row.account,
                6 to row.counterAccount,
                7 to row.member,
                8 to row.comment,
                9 to row.status,
                10 to row.source,
            ).toMap()
            for (c in 0..10) {
                val ref = colRef(c) + rNum
                if (c == 2) {
                    sb.append("<c r=\"").append(ref).append("\"><v>").append(amountNum).append("</v></c>")
                } else {
                    val v = strCells[c].orEmpty()
                    sb.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"><is><t>")
                        .append(escapeXml(v)).append("</t></is></c>")
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun parseSharedStrings(xml: String): List<String> {
        val result = mutableListOf<String>()
        val siRegex = Regex("<si[^>]*>(.*?)</si>", RegexOption.DOT_MATCHES_ALL)
        val tRegex = Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
        for (m in siRegex.findAll(xml)) {
            val text = tRegex.findAll(m.groupValues[1]).joinToString("") { unescapeXml(it.groupValues[1]) }
            result += text
        }
        return result
    }

    private fun parseSheet(xml: String, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val rowRegex = Regex("<row[^>]*>(.*?)</row>", RegexOption.DOT_MATCHES_ALL)
        val cellRegex = Regex("<c([^>]*)>(.*?)</c>", RegexOption.DOT_MATCHES_ALL)
        val refRegex = Regex("r=\"([A-Z]+)\\d+\"")
        val typeRegex = Regex("t=\"([^\"]+)\"")
        val vRegex = Regex("<v[^>]*>(.*?)</v>", RegexOption.DOT_MATCHES_ALL)
        val tRegex = Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)

        for (rm in rowRegex.findAll(xml)) {
            val map = mutableMapOf<Int, String>()
            var maxCol = -1
            for (cm in cellRegex.findAll(rm.groupValues[1])) {
                val attrs = cm.groupValues[1]
                val body = cm.groupValues[2]
                val colLetters = refRegex.find(attrs)?.groupValues?.get(1)
                val colIdx = if (colLetters != null) colLettersToIndex(colLetters) else maxCol + 1
                if (colIdx > maxCol) maxCol = colIdx
                val cellType = typeRegex.find(attrs)?.groupValues?.get(1)
                val value = when (cellType) {
                    "inlineStr" -> tRegex.findAll(body).joinToString("") { unescapeXml(it.groupValues[1]) }
                    "s" -> {
                        val idx = vRegex.find(body)?.groupValues?.get(1)?.trim()?.toIntOrNull()
                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                    }
                    else -> vRegex.find(body)?.groupValues?.get(1)?.let(::unescapeXml).orEmpty()
                }
                map[colIdx] = value
            }
            if (maxCol >= 0) {
                rows += (0..maxCol).map { map[it].orEmpty() }
            }
        }
        return rows
    }

    private fun colLettersToIndex(letters: String): Int {
        var idx = 0
        for (ch in letters) {
            idx = idx * 26 + (ch.code - 'A'.code + 1)
        }
        return idx - 1
    }

    private fun contentTypesXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private fun rootRelsXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Операции" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

    private fun workbookRelsXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private fun stylesXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><name val="Calibri"/></font>
  </fonts>
  <fills count="1"><fill><patternFill patternType="none"/></fill></fills>
  <borders count="1"><border/></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
  </cellXfs>
</styleSheet>"""
}
