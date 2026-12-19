package ru.familybudget.core.importing

import ru.familybudget.core.model.CategoryRule
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.model.TransferDirection
import ru.familybudget.core.text.Ru
import java.security.MessageDigest
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

enum class RowHint { NORMAL, INTERNAL, PERSON }

enum class DraftDisposition { POST, REVIEW, TRANSFER, DUPLICATE, EXCLUDED, SKIPPED_OLD, SKIPPED_STATUS }

data class DraftLine(
    val key: String,
    val disposition: DraftDisposition,
    val fingerprint: String,
    val altFingerprint: String?,
    val date: LocalDate,
    val amountKopecks: Long,
    val type: OperationType,
    val direction: TransferDirection?,
    val description: String,
    val categoryId: String?,
    val suggestionReason: String?,
    val bank: String,
    val mask: String?,
    val counterBank: String?,
    val counterMask: String?,
    val currency: String,
    val plannedOccurrenceId: String?,
    val fileName: String,
    val mcc: String?,
    val bankCategory: String?,
)

data class CounterLink(
    val existingOperationId: String,
    val altFingerprint: String,
    val counterBank: String,
    val counterMask: String?,
    val counterIsDestination: Boolean,
)

data class DetectedAccount(
    val bank: String,
    val mask: String,
    val title: String,
    val excluded: Boolean,
)

data class ExistingOpRef(
    val id: String,
    val fingerprint: String?,
    val altFingerprint: String?,
    val type: String,
    val date: LocalDate,
    val amountKopecks: Long,
    val toAccountId: String?,
    val direction: String?,
)

data class OccurrenceRef(
    val id: String,
    val due: LocalDate,
    val amountKopecks: Long,
    val categoryId: String?,
    val status: String,
)

data class ImportPlan(
    val lines: List<DraftLine>,
    val links: List<CounterLink>,
    val detectedAccounts: List<DetectedAccount>,
    val warnings: List<String>,
)

object ImportPipeline {
    fun hint(
        description: String,
        analyticsIncluded: Boolean?,
        bankCategory: String? = null,
        mcc: String? = null,
    ): RowHint {
        val d = description.lowercase().replace('ё', 'е')
        val sbp = d.contains("сбп") || d.contains("sbp") || d.contains("система быстрых платежей")
        val toSelf = d.contains("между своими") || d.contains("своими счетами") || d.contains("перевод себе") ||
            d.contains("себе в друг") || d.contains("себе из друг") ||
            d.contains("свой счет") || d.contains("свой счёт") ||
            d.contains("внутренний перевод") || d.contains("перевод с договора") || d.contains("перевод на договор")
        val externalPerson = d.contains("номер телефона") || d.contains("внешний перевод") || d.contains("внешний банковский")
        val topUp = d.contains("пополнение")
        if (toSelf) return RowHint.INTERNAL
        if (topUp && analyticsIncluded != false) return RowHint.NORMAL
        if (sbp || externalPerson) return RowHint.PERSON
        val category = bankCategory?.lowercase()?.replace('ё', 'е').orEmpty()
        val spendingMcc = !mcc.isNullOrBlank() && mcc.any { it.isDigit() && it != '0' } && !category.contains("перевод")
        if (analyticsIncluded == false && !spendingMcc) return RowHint.INTERNAL
        return RowHint.NORMAL
    }

    fun fingerprint(bank: String, accountKey: String, date: LocalDate, signed: Long, description: String): String {
        val norm = CategorySuggest.normalizeMerchant(description)
        val raw = "$bank|$accountKey|$date|$signed|$norm"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    fun prepare(
        statements: List<ParsedStatement>,
        existing: List<ExistingOpRef>,
        excludedKeys: Set<String>,
        rules: List<CategoryRule>,
        occurrences: List<OccurrenceRef>,
        earliest: LocalDate = Ru.importStart(),
    ): ImportPlan {
        val warnings = statements.flatMap { it.warnings }.toMutableList()
        val known = existing.flatMap { listOfNotNull(it.fingerprint, it.altFingerprint) }.toMutableSet()
        val seen = mutableSetOf<String>()
        val flat = statements.flatMap { st -> st.rows.map { it } }
        val detected = linkedMapOf<String, DetectedAccount>()
        flat.forEach { row ->
            val mask = row.mask ?: return@forEach
            val key = "${row.bank}:$mask"
            if (key !in detected) {
                detected[key] = DetectedAccount(row.bank, mask, title(row.bank, mask), key in excludedKeys)
            }
        }

        val internals = mutableListOf<Leg>()
        val normals = mutableListOf<Leg>()
        var skippedOld = 0
        var skippedStatus = 0
        var excluded = 0
        var duplicates = 0
        val dupLines = mutableListOf<DraftLine>()

        flat.forEach { row ->
            if (row.skippedReason != null) {
                skippedStatus++
                return@forEach
            }
            if (row.signedKopecks == 0L) return@forEach
            if (row.date.isBefore(earliest)) {
                skippedOld++
                return@forEach
            }
            val mask = row.mask
            if (mask != null && "${row.bank}:$mask" in excludedKeys) {
                excluded++
                return@forEach
            }
            val fp = fingerprint(row.bank, accountKey(row), row.date, row.signedKopecks, row.description)
            if (fp in known || fp in seen) {
                duplicates++
                dupLines.add(placeholder(row, fp, DraftDisposition.DUPLICATE))
                return@forEach
            }
            seen.add(fp)
            val leg = Leg(row, fp)
            when (hint(row.description, row.analyticsIncluded, row.bankCategory, row.mcc)) {
                RowHint.INTERNAL -> internals.add(leg)
                else -> normals.add(leg)
            }
        }

        val lines = mutableListOf<DraftLine>()
        val links = mutableListOf<CounterLink>()
        val used = mutableSetOf<String>()
        internals.forEach { leg ->
            if (leg.fp in used) return@forEach
            val pair = internals.firstOrNull { other ->
                other.fp !in used && other.fp != leg.fp &&
                    other.row.date == leg.row.date &&
                    other.row.signedKopecks == -leg.row.signedKopecks &&
                    accountKey(other.row) != accountKey(leg.row)
            }
            if (pair != null) {
                used.add(leg.fp)
                used.add(pair.fp)
                val (outLeg, inLeg) = if (leg.row.signedKopecks < 0) leg to pair else pair to leg
                lines.add(
                    DraftLine(
                        key = outLeg.fp,
                        disposition = DraftDisposition.TRANSFER,
                        fingerprint = outLeg.fp,
                        altFingerprint = inLeg.fp,
                        date = outLeg.row.date,
                        amountKopecks = abs(outLeg.row.signedKopecks),
                        type = OperationType.TRANSFER,
                        direction = null,
                        description = outLeg.row.description.ifBlank { "Между своими счетами" },
                        categoryId = null,
                        suggestionReason = "перевод между своими счетами",
                        bank = outLeg.row.bank,
                        mask = outLeg.row.mask,
                        counterBank = inLeg.row.bank,
                        counterMask = inLeg.row.mask,
                        currency = "RUB",
                        plannedOccurrenceId = null,
                        fileName = outLeg.row.fileName,
                        mcc = null,
                        bankCategory = null,
                    ),
                )
            } else {
                used.add(leg.fp)
                val linked = linkExisting(leg, existing)
                if (linked != null) {
                    links.add(linked)
                } else {
                    val out = leg.row.signedKopecks < 0
                    lines.add(
                        DraftLine(
                            key = leg.fp,
                            disposition = DraftDisposition.TRANSFER,
                            fingerprint = leg.fp,
                            altFingerprint = null,
                            date = leg.row.date,
                            amountKopecks = abs(leg.row.signedKopecks),
                            type = OperationType.TRANSFER,
                            direction = if (out) TransferDirection.OUT else TransferDirection.IN,
                            description = leg.row.description.ifBlank { "Между своими счетами" },
                            categoryId = null,
                            suggestionReason = "перевод, вторая сторона не найдена",
                            bank = leg.row.bank,
                            mask = leg.row.mask,
                            counterBank = null,
                            counterMask = null,
                            currency = "RUB",
                            plannedOccurrenceId = null,
                            fileName = leg.row.fileName,
                            mcc = null,
                            bankCategory = null,
                        ),
                    )
                }
            }
        }

        val pending = occurrences.filter { it.status == "pending" }.toMutableList()
        normals.forEach { leg ->
            val row = leg.row
            val person = hint(row.description, row.analyticsIncluded, row.bankCategory, row.mcc) == RowHint.PERSON
            val foreign = !row.currency.equals("RUB", true)
            val suggestion = if (person || foreign) Suggestion(null, "", false) else CategorySuggest.suggest(row, rules)
            val expense = row.signedKopecks < 0
            var categoryId = suggestion.categoryId
            var plannedId: String? = null
            var reason = suggestion.reason
            if (!person && !foreign) {
                val match = matchPlanned(pending, row.date, abs(row.signedKopecks), expense)
                if (match != null) {
                    pending.remove(match)
                    plannedId = match.id
                    categoryId = match.categoryId ?: categoryId
                    reason = "плановый платёж"
                }
            }
            val review = person || foreign || (categoryId == null && plannedId == null)
            lines.add(
                DraftLine(
                    key = leg.fp,
                    disposition = if (review) DraftDisposition.REVIEW else DraftDisposition.POST,
                    fingerprint = leg.fp,
                    altFingerprint = null,
                    date = row.date,
                    amountKopecks = abs(row.signedKopecks),
                    type = if (expense) OperationType.EXPENSE else OperationType.INCOME,
                    direction = null,
                    description = row.description,
                    categoryId = categoryId,
                    suggestionReason = when {
                        person -> "перевод человеку, нужна категория"
                        foreign -> "валюта ${row.currency}"
                        else -> reason
                    },
                    bank = row.bank,
                    mask = row.mask,
                    counterBank = null,
                    counterMask = null,
                    currency = row.currency,
                    plannedOccurrenceId = plannedId,
                    fileName = row.fileName,
                    mcc = CategorySuggest.normalizeMcc(row.mcc),
                    bankCategory = row.bankCategory?.lowercase()?.replace('ё', 'е')?.trim(),
                ),
            )
        }

        if (skippedOld > 0) warnings.add("Пропущено до 2027 года: $skippedOld")
        if (skippedStatus > 0) warnings.add("Пропущено по статусу: $skippedStatus")
        if (excluded > 0) warnings.add("Исключены счета: $excluded")
        if (duplicates > 0) warnings.add("Дубликаты: $duplicates")
        return ImportPlan(
            lines = lines + dupLines,
            links = links,
            detectedAccounts = detected.values.toList(),
            warnings = warnings,
        )
    }

    private fun matchPlanned(
        pending: List<OccurrenceRef>,
        date: LocalDate,
        amount: Long,
        expense: Boolean,
    ): OccurrenceRef? {
        if (!expense) return null
        return pending
            .mapNotNull { occ ->
                val days = abs(ChronoUnit.DAYS.between(occ.due, date))
                if (days > 3) return@mapNotNull null
                val diff = abs(occ.amountKopecks - amount)
                val tolerance = maxOf(100L, occ.amountKopecks * 5 / 100)
                if (diff > tolerance) return@mapNotNull null
                occ to (days * 1_000_000L + diff)
            }
            .minByOrNull { it.second }
            ?.first
    }

    private fun linkExisting(leg: Leg, existing: List<ExistingOpRef>): CounterLink? {
        val candidates = existing.filter { op ->
            op.type == "transfer" &&
                op.toAccountId == null &&
                op.date == leg.row.date &&
                op.amountKopecks == abs(leg.row.signedKopecks) &&
                op.fingerprint != leg.fp &&
                op.altFingerprint != leg.fp &&
                ((leg.row.signedKopecks < 0 && op.direction == "in") ||
                    (leg.row.signedKopecks > 0 && op.direction == "out"))
        }
        val only = candidates.singleOrNull() ?: return null
        val incomingNew = leg.row.signedKopecks > 0
        return CounterLink(
            existingOperationId = only.id,
            altFingerprint = leg.fp,
            counterBank = leg.row.bank,
            counterMask = leg.row.mask,
            counterIsDestination = incomingNew,
        )
    }

    private fun accountKey(row: StatementRow): String =
        row.mask ?: row.accountNumber?.takeLast(4)
            ?: row.accountTitle?.lowercase()?.replace(Regex("""\s+"""), " ")?.take(32)
            ?: row.fileName

    private fun placeholder(row: StatementRow, fp: String, disposition: DraftDisposition) = DraftLine(
        key = fp,
        disposition = disposition,
        fingerprint = fp,
        altFingerprint = null,
        date = row.date,
        amountKopecks = abs(row.signedKopecks),
        type = if (row.signedKopecks < 0) OperationType.EXPENSE else OperationType.INCOME,
        direction = null,
        description = row.description,
        categoryId = null,
        suggestionReason = null,
        bank = row.bank,
        mask = row.mask,
        counterBank = null,
        counterMask = null,
        currency = row.currency,
        plannedOccurrenceId = null,
        fileName = row.fileName,
        mcc = null,
        bankCategory = null,
    )

    fun title(bank: String, mask: String): String = when (bank) {
        "tbank" -> "Т-Банк *$mask"
        "vtb" -> "ВТБ *$mask"
        else -> "Счёт *$mask"
    }

    private class Leg(val row: StatementRow, val fp: String)
}
