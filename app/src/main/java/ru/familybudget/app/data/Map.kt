package ru.familybudget.app.data

import ru.familybudget.core.model.Account
import ru.familybudget.core.model.Attachment
import ru.familybudget.core.model.Credit
import ru.familybudget.core.model.CapitalGroup
import ru.familybudget.core.model.Category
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
    id, name, enumValueOf<CapitalGroup>(groupName), bank, mask, currency,
    openingBalanceKopecks, LocalDate.parse(openingDate), valuationDate?.let(LocalDate::parse), archived,
    showOnExpenses, sort,
)

fun CategoryEntity.toDomain() = Category(
    id, name, enumValueOf<CategoryKind>(kind), groupName, icon, color, container, archived, sort,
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
    enumValueOf<OperationSource>(source),
    enumValueOf<OperationStatus>(status),
    fingerprint,
    altFingerprint,
    plannedOccurrenceId,
    recordedAt.toLocalDateTime(LocalDate.parse(date)),
    linkedOperationId,
    creditId,
    principalKopecks,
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
    id, categoryId, amountKopecks, enumValueOf<Frequency>(frequency), accountId,
    LocalDate.parse(start), end?.let(LocalDate::parse), comment, autoPost, mandatory, memberId,
)

fun OccurrenceEntity.toDomain() = PlannedOccurrence(
    id, plannedPaymentId, LocalDate.parse(due), enumValueOf<OccurrenceStatus>(status), amountKopecks, operationId,
)

fun RuleEntity.toDomain() = CategoryRule(id, enumValueOf<RuleKind>(kind), pattern, categoryId)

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
