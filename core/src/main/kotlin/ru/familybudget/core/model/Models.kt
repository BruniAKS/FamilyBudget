package ru.familybudget.core.model

import java.time.LocalDate
import java.time.LocalDateTime

enum class OperationType { EXPENSE, INCOME, TRANSFER, CAPITAL }

enum class OperationStatus { POSTED, REVIEW }

enum class OperationSource { MANUAL, IMPORT, PLANNED }

enum class TransferDirection { OUT, IN }

enum class CapitalGroup { RESERVE, INVESTMENTS, ACCOUNTS, CASH, PROPERTY }

enum class CapitalBucket { CASH, RESERVE, PROPERTY, MOVABLE }

enum class Frequency { WEEKLY, MONTHLY, QUARTERLY, YEARLY }

enum class OccurrenceStatus { PENDING, POSTED, SKIPPED }

enum class MemberRole { OWNER, MEMBER }

enum class CategoryKind { EXPENSE, INCOME }

enum class RuleKind { MCC, MERCHANT, BANK_CATEGORY }

enum class CreditTermKind { SHORT_TERM, LONG_TERM }

data class Member(
    val id: String,
    val displayName: String,
    val role: MemberRole,
    val color: Long,
)

data class Account(
    val id: String,
    val name: String,
    val group: CapitalGroup,
    val bank: String?,
    val mask: String?,
    val currency: String,
    val openingBalanceKopecks: Long,
    val openingDate: LocalDate,
    val valuationDate: LocalDate?,
    val archived: Boolean,
    val showOnExpenses: Boolean = true,
    val sort: Int = 0,
    val iconKey: String = "wallet",
    val colorIdx: Int = 0,
    val isReserve: Boolean = (group == CapitalGroup.RESERVE || group == CapitalGroup.INVESTMENTS || group == CapitalGroup.PROPERTY),
    val capitalBucket: CapitalBucket = when {
        group == CapitalGroup.PROPERTY -> CapitalBucket.PROPERTY
        isReserve || group == CapitalGroup.RESERVE || group == CapitalGroup.INVESTMENTS -> CapitalBucket.RESERVE
        else -> CapitalBucket.CASH
    },
)

data class CategoryGroup(
    val id: String,
    val name: String,
    val kind: CategoryKind,
    val iconKey: String = "folder",
    val colorIdx: Int = 0,
    val sort: Int = 0,
    val archived: Boolean = false,
)

data class Category(
    val id: String,
    val name: String,
    val kind: CategoryKind,
    val groupName: String,
    val icon: String,
    val color: Long,
    val container: Long,
    val archived: Boolean,
    val sort: Int,
    val groupId: String? = null,
    val iconKey: String = "star",
    val colorIdx: Int = 0,
)

data class Operation(
    val id: String,
    val type: OperationType,
    val amountKopecks: Long,
    val direction: TransferDirection?,
    val categoryId: String?,
    val accountId: String,
    val toAccountId: String?,
    val memberId: String?,
    val date: LocalDate,
    val comment: String,
    val source: OperationSource,
    val status: OperationStatus,
    val fingerprint: String?,
    val altFingerprint: String?,
    val plannedOccurrenceId: String?,
    val recordedAt: LocalDateTime = date.atTime(12, 0),
    val linkedOperationId: String? = null,
    val creditId: String? = null,
    val principalKopecks: Long? = null,
    val isPenalty: Boolean = false,
)

data class CategoryLimit(
    val categoryId: String,
    val yearMonth: String,
    val limitKopecks: Long,
)

data class Snapshot(
    val id: String,
    val date: LocalDate,
    val lines: Map<String, Long>,
    val note: String,
)

data class PlannedPayment(
    val id: String,
    val categoryId: String,
    val amountKopecks: Long,
    val frequency: Frequency,
    val accountId: String,
    val start: LocalDate,
    val end: LocalDate?,
    val comment: String,
    val autoPost: Boolean,
    val mandatory: Boolean,
    val memberId: String?,
)

data class PlannedOccurrence(
    val id: String,
    val plannedPaymentId: String,
    val due: LocalDate,
    val status: OccurrenceStatus,
    val amountKopecks: Long?,
    val operationId: String?,
)

data class CategoryRule(
    val id: String,
    val kind: RuleKind,
    val pattern: String,
    val categoryId: String,
)

data class Credit(
    val id: String,
    val name: String,
    val accountId: String,
    val principalKopecks: Long,
    val annualRateBp: Int,
    val startDate: LocalDate,
    val termMonths: Int,
    val paymentKopecks: Long,
    val paymentDay: Int,
    val comment: String,
    val closed: Boolean = false,
)

val Credit.termKind: CreditTermKind
    get() = if (termMonths <= 12) CreditTermKind.SHORT_TERM else CreditTermKind.LONG_TERM

data class Attachment(
    val id: String,
    val operationId: String,
    val path: String,
    val createdAt: Long,
)

data class ExcludedAccount(
    val bank: String,
    val mask: String,
    val title: String,
) {
    val key: String get() = "$bank:$mask"
}
