package ru.familybudget.app.data

import ru.familybudget.core.model.Account
import ru.familybudget.core.model.Attachment
import ru.familybudget.core.model.Credit
import ru.familybudget.core.model.CapitalBucket
import ru.familybudget.core.model.CapitalGroup
import ru.familybudget.core.model.Category
import ru.familybudget.core.model.CategoryGroup
import ru.familybudget.core.model.CategoryKind
import ru.familybudget.core.model.CategoryLimit
import ru.familybudget.core.model.CategoryRule
import ru.familybudget.core.model.ExcludedAccount
import ru.familybudget.core.model.Frequency
import ru.familybudget.core.model.Member
import ru.familybudget.core.model.MemberRole
import ru.familybudget.core.model.OccurrenceStatus
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.OperationSource
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.model.PlannedOccurrence
import ru.familybudget.core.model.PlannedPayment
import ru.familybudget.core.model.RuleKind
import ru.familybudget.core.model.Snapshot
import ru.familybudget.core.model.TransferDirection
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

fun MemberEntity.toDomain() = Member(id, displayName, enumValueOf<MemberRole>(role), color)

fun AccountEntity.toDomain() = Account(
    id = id,
    name = name,
    group = enumValueOf<CapitalGroup>(groupName),
    bank = bank,
    mask = mask,
    currency = currency,
    openingBalanceKopecks = openingBalanceKopecks,
    openingDate = LocalDate.parse(openingDate),
    valuationDate = valuationDate?.let(LocalDate::parse),
    archived = archived,
    showOnExpenses = showOnExpenses,
    sort = sort,
    iconKey = iconKey,
    colorIdx = colorIdx,
    isReserve = resolvedBucket() != CapitalBucket.CASH,
    capitalBucket = resolvedBucket(),
)

internal fun AccountEntity.resolvedBucket(): CapitalBucket {
    val bucket = CapitalBucket.entries.find { it.name == capitalBucket }
    // v5 seed rows inherited CASH by default even when the group was explicitly reserve.
    return when {
        bucket != null && bucket != CapitalBucket.CASH -> bucket
        groupName == CapitalGroup.PROPERTY.name -> CapitalBucket.PROPERTY
        isReserve || groupName == CapitalGroup.INVESTMENTS.name || groupName == CapitalGroup.RESERVE.name -> CapitalBucket.RESERVE
        else -> CapitalBucket.CASH
    }
}

fun CategoryGroupEntity.toDomain() = CategoryGroup(
    id = id,
    name = name,
    kind = enumValueOf<CategoryKind>(kind),
    iconKey = iconKey,
    colorIdx = colorIdx,
    sort = sort,
    archived = archived,
)

fun CategoryEntity.toDomain() = Category(
    id = id,
    name = name,
    kind = enumValueOf<CategoryKind>(kind),
    groupName = groupName,
    icon = icon,
    color = color,
    container = container,
    archived = archived,
    sort = sort,
    groupId = groupId,
    iconKey = iconKey,
    colorIdx = colorIdx,
)

fun OperationEntity.toDomain() = Operation(
    id,
    enumValueOf<OperationType>(type),
    amountKopecks,
    direction?.let { enumValueOf<TransferDirection>(it) },
    categoryId,
    accountId,
    toAccountId,
    memberId,
    LocalDate.parse(date),
    comment,
    runCatching { enumValueOf<OperationSource>(source.uppercase()) }.getOrDefault(OperationSource.MANUAL),
    runCatching { enumValueOf<OperationStatus>(status.uppercase()) }.getOrDefault(OperationStatus.POSTED),
    fingerprint,
    altFingerprint,
    plannedOccurrenceId,
    recordedAt.toLocalDateTime(LocalDate.parse(date)),
    linkedOperationId,
    creditId,
    principalKopecks,
    isPenalty,
)

fun CreditEntity.toDomain() = Credit(
    id, name, accountId, principalKopecks, annualRateBp, LocalDate.parse(startDate),
    termMonths, paymentKopecks, paymentDay, comment, closed,
)

fun AttachmentEntity.toDomain() = Attachment(id, operationId, path, createdAt)

fun Long.toLocalDateTime(fallbackDay: LocalDate): LocalDateTime =
    if (this < 1_000_000_000_000L) fallbackDay.atTime(12, 0)
    else Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDateTime()

fun LocalDateTime.toEpochMillis(): Long =
    atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun LimitEntity.toDomain() = CategoryLimit(categoryId, yearMonth, limitKopecks)

fun PlannedEntity.toDomain() = PlannedPayment(
    id, categoryId, amountKopecks, runCatching { enumValueOf<Frequency>(frequency.uppercase()) }.getOrDefault(Frequency.MONTHLY), accountId,
    LocalDate.parse(start), end?.let(LocalDate::parse), comment, autoPost, mandatory, memberId,
)

fun OccurrenceEntity.toDomain() = PlannedOccurrence(
    id, plannedPaymentId, LocalDate.parse(due), runCatching { enumValueOf<OccurrenceStatus>(status.uppercase()) }.getOrDefault(OccurrenceStatus.PENDING), amountKopecks, operationId,
)

fun RuleEntity.toDomain() = CategoryRule(id, runCatching { enumValueOf<RuleKind>(kind.uppercase()) }.getOrDefault(RuleKind.MERCHANT), pattern, categoryId)

fun ExcludedEntity.toDomain() = ExcludedAccount(bank, mask, title)

fun snapshotsOf(headers: List<SnapshotEntity>, lines: List<SnapshotLineEntity>): List<Snapshot> {
    val grouped = lines.groupBy { it.snapshotId }
    return headers.map { header ->
        Snapshot(
            header.id,
            LocalDate.parse(header.date),
            grouped[header.id].orEmpty().associate { it.accountId to it.balanceKopecks },
            header.note,
        )
    }
}

// Reject malformed schedules for execution, without deleting their stored data.
internal fun PlannedEntity.validSchedule(): PlannedPayment? {
    if (deleted || Frequency.entries.none { it.name.equals(frequency, true) }) return null
    return try {
        toDomain().takeUnless { it.end?.isBefore(it.start) == true }
    } catch (_: java.time.format.DateTimeParseException) {
        null
    }
}

internal fun OccurrenceEntity.canPost(plan: PlannedEntity, siblings: List<OccurrenceEntity>): Boolean {
    if (plannedPaymentId != plan.id || operationId != null ||
        !status.equals(OccurrenceStatus.PENDING.name, true)) return false
    val schedule = plan.validSchedule() ?: return false
    val date = try { LocalDate.parse(due) } catch (_: java.time.format.DateTimeParseException) { return false }
    if (date < schedule.start || schedule.end?.isBefore(date) == true) return false
    val months = java.time.temporal.ChronoUnit.MONTHS.between(
        schedule.start.withDayOfMonth(1), date.withDayOfMonth(1),
    )
    val step = when (schedule.frequency) {
        Frequency.WEEKLY -> java.time.temporal.ChronoUnit.WEEKS.between(schedule.start, date)
        Frequency.MONTHLY -> months
        Frequency.QUARTERLY -> months / 3
        Frequency.YEARLY -> months / 12
    }
    if (step > Int.MAX_VALUE || ru.familybudget.core.recurrence.Recurrence.advance(
            schedule.start, schedule.frequency, step.toInt()) != date) return false
    return siblings.none { other ->
        other.id != id && other.plannedPaymentId == plan.id && other.due == due &&
            (other.operationId != null || !other.status.equals(OccurrenceStatus.PENDING.name, true))
    }
}
