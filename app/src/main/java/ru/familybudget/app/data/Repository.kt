package ru.familybudget.app.data

import ru.familybudget.core.balance.shareBp
import ru.familybudget.core.balance.reserveTab
import ru.familybudget.core.balance.asReserveTransfer
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.CapitalBucket

import ru.familybudget.core.exporting.ImportedTableRow

import androidx.room.withTransaction
import ru.familybudget.core.balance.Balances
import ru.familybudget.core.category.Taxonomy
import ru.familybudget.core.importing.CategorySuggest
import ru.familybudget.core.importing.CounterLink
import ru.familybudget.core.importing.DraftDisposition
import ru.familybudget.core.importing.DraftLine
import ru.familybudget.core.importing.ExistingOpRef
import ru.familybudget.core.importing.ImportPipeline
import ru.familybudget.core.model.Account
import ru.familybudget.core.model.Credit
import ru.familybudget.core.model.CapitalGroup
import ru.familybudget.core.model.Category
import ru.familybudget.core.model.CategoryKind
import ru.familybudget.core.model.Frequency
import ru.familybudget.core.model.OccurrenceStatus
import ru.familybudget.core.model.OperationSource
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.model.PlannedPayment
import ru.familybudget.core.model.RuleKind
import ru.familybudget.core.model.TransferDirection
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.money.formatRub
import ru.familybudget.core.recurrence.Recurrence
import ru.familybudget.core.text.Ru
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

data class DueNotice(
    val occurrenceId: String?,
    val title: String,
    val body: String,
    val auto: Boolean,
)

data class AutomationResult(
    val notices: List<DueNotice>,
    val propertyStale: Boolean,
)

data class BackupData(
    val version: Int = 4,
    val createdAt: Long,
    val meta: MetaEntity?,
    val members: List<MemberEntity>,
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val operations: List<OperationEntity>,
    val limits: List<LimitEntity>,
    val snapshots: List<SnapshotEntity>,
    val lines: List<SnapshotLineEntity>,
    val planned: List<PlannedEntity>,
    val occurrences: List<OccurrenceEntity>,
    val rules: List<RuleEntity>,
    val excluded: List<ExcludedEntity>,
    val credits: List<CreditEntity>,
    val attachments: List<AttachmentEntity>,
    val categoryGroups: List<CategoryGroupEntity> = emptyList(),
)

@Singleton
class BudgetRepository @Inject constructor(
    private val db: AppDatabase,
    private val dao: BudgetDao,
    private val sync: CloudSync,
) {
    suspend fun seedIfEmpty() {
        db.withTransaction {
            if (dao.meta() == null) {
                val now = Ids.SEED_TS
                dao.insertMeta(MetaEntity(1, Ids.HOUSEHOLD, "Семейный бюджет", now))
                dao.insertMembers(
                    listOf(MemberEntity(Ids.OWNER, Ids.HOUSEHOLD, "Я", "OWNER", 0xFF1B6B42, now, false)),
                )
            }
        }
        ensureOccurrences()
    }

    // Only materialize a built-in article when a transaction actually uses it.
    private suspend fun ensureOperationCategory(id: String?) {
        val category = Taxonomy.categories.firstOrNull { it.id == id } ?: return
        if (dao.category(category.id) == null) dao.insertCategories(listOf(category.toEntity(now())))
    }

    suspend fun correctBalance(edited: Account, expected: Long, target: Long, today: LocalDate) = db.withTransaction {
        val account = requireNotNull(dao.account(edited.id)?.takeUnless { it.archived || it.deleted }).toDomain()
        require(today == LocalDate.now() && !account.openingDate.isAfter(today))
        require(account.capitalBucket in listOf(ru.familybudget.core.model.CapitalBucket.CASH, ru.familybudget.core.model.CapitalBucket.RESERVE))
        require(account.openingBalanceKopecks == edited.openingBalanceKopecks)
        val snapshots = snapshotsOf(dao.snapshotsAll().filterNot { it.deleted }, dao.linesAll())
        require(snapshots.none { it.date == today && account.id in it.lines })
        val ops = dao.operations().filter { it.accountId == account.id || it.toAccountId == account.id }.map { it.toDomain() }
        val current = Balances.balanceAt(account.id, today, listOf(account), snapshots, ops)
        require(current == expected)
        val delta = Math.subtractExact(target, current)
        require(delta != Long.MIN_VALUE && delta != 0L)
        saveAccount(edited)
        val id = saveManual(null, OperationType.CAPITAL, kotlin.math.abs(delta),
            if (delta > 0) TransferDirection.IN else TransferDirection.OUT,
            null, account.id, null, null, today, "Корректировка остатка", balanceCorrection = true)
        val posted = requireNotNull(dao.operation(id)).toDomain()
        check(Balances.balanceAt(account.id, today, listOf(account), snapshots, ops + posted) == target)
    }

    suspend fun saveManual(
        id: String?,
        type: OperationType,
        amount: Long,
        direction: TransferDirection?,
        categoryId: String?,
        accountId: String,
        toAccountId: String?,
        memberId: String?,
        date: LocalDate,
        comment: String,
        recordedAt: java.time.LocalDateTime = java.time.LocalDateTime.of(date, java.time.LocalTime.now()),
        creditId: String? = null,
        principalKopecks: Long? = null,
        isPenalty: Boolean = false,
        balanceCorrection: Boolean = false,
        addFiles: List<String> = emptyList(),
        removeFiles: List<String> = emptyList(),
    ): String = db.withTransaction {
        ensureOperationCategory(categoryId)
        if (type == OperationType.TRANSFER && toAccountId != null) {
            val target = dao.account(toAccountId)
            if (target != null && date.toString() < target.openingDate) {
                dao.insertAccounts(listOf(target.copy(openingDate = date.toString(), updatedAt = now())))
            }
        }
        val account = dao.account(accountId)
        if (account != null && date.isBefore(LocalDate.parse(account.openingDate))) {
            val moved = account.copy(openingDate = date.toString(), updatedAt = now())
            dao.insertAccounts(listOf(moved))
            sync.pushAccount(moved)
        }
        val existing = id?.let { dao.operation(it) }
        val newId = id ?: Ids.new()
        val entity = OperationEntity(
            id = newId,
            householdId = dao.meta()?.householdId ?: Ids.HOUSEHOLD,
            type = type.name,
            amountKopecks = amount,
            direction = direction?.name,
            categoryId = categoryId,
            accountId = accountId,
            toAccountId = toAccountId,
            memberId = memberId,
            date = date.toString(),
            comment = comment.trim(),
            source = existing?.source ?: OperationSource.MANUAL.name,
            status = OperationStatus.POSTED.name,
            fingerprint = existing?.fingerprint,
            altFingerprint = existing?.altFingerprint,
            plannedOccurrenceId = existing?.plannedOccurrenceId,
            recordedAt = recordedAt.toEpochMillis(),
            updatedAt = now(),
            deleted = false,
            linkedOperationId = existing?.linkedOperationId,
            creditId = creditId ?: existing?.creditId,
            principalKopecks = principalKopecks ?: existing?.principalKopecks,
            isPenalty = isPenalty || existing?.isPenalty == true,
        )
        dao.insertOperation(entity)
        existing?.linkedOperationId?.let { other ->
            dao.operation(other)?.takeIf { it.linkedOperationId == newId && existing.categoryId == Taxonomy.INVEST_WITHDRAW }?.let {
                dao.insertOperation(it.copy(amountKopecks = amount, date = entity.date, recordedAt = entity.recordedAt, updatedAt = now()))
            }
        }
        addFiles.forEach { addAttachment(newId, it) }
        removeFiles.forEach { attachmentId ->
            if (dao.attachment(attachmentId)?.operationId == newId) deleteAttachment(attachmentId)
        }
        Ids.lastSavedId = newId
        if (type == OperationType.CAPITAL && !balanceCorrection) touchValuation(accountId, date)
        sync.pushOperation(entity)
        newId
    }

    suspend fun deleteOperation(id: String): Unit = db.withTransaction {
        val op = dao.operation(id) ?: return@withTransaction
        if (op.type == OperationType.INCOME.name && op.creditId != null) {
            if (dao.operations().any { it.creditId == op.creditId && it.type == OperationType.EXPENSE.name }) return@withTransaction
            dao.credit(op.creditId)?.let { dao.insertCredit(it.copy(deleted = true, updatedAt = now())) }
        }
        markOperationDeleted(op, true)
        op.linkedOperationId?.let { linked -> dao.operation(linked)?.let { markOperationDeleted(it, true) } }
        updatePurchaseCard(op, true)
    }

    suspend fun restoreOperation(id: String): Unit = db.withTransaction {
        val op = dao.operation(id) ?: return@withTransaction
        if (op.type == OperationType.INCOME.name && op.creditId != null) {
            dao.creditsEvery().find { it.id == op.creditId }?.let { dao.insertCredit(it.copy(deleted = false, updatedAt = now())) }
        }
        markOperationDeleted(op, false)
        op.linkedOperationId?.let { linked -> dao.operation(linked)?.let { markOperationDeleted(it, false) } }
        updatePurchaseCard(op, false)
    }

    // A card created by the purchase disappears with it only when no other records depend on it.
    private suspend fun updatePurchaseCard(op: OperationEntity, deleted: Boolean) {
        val linked = op.linkedOperationId?.let { dao.operation(it) } ?: return
        val valuation = if (op.type == OperationType.CAPITAL.name) op else linked
        val payment = if (valuation.id == op.id) linked else op
        if (ru.familybudget.core.balance.purchaseFor(valuation.accountId, listOf(valuation.toDomain(), payment.toDomain())) == null) return
        val card = dao.account(valuation.accountId) ?: return
        if (deleted && (dao.operations().any { it.toAccountId == card.id || (it.accountId == card.id && it.toDomain().shareBp() == null) } ||
            dao.linesAll().any { it.accountId == card.id })) return
        if (card.deleted != deleted) {
            val changed = card.copy(deleted = deleted, updatedAt = now())
            dao.insertAccounts(listOf(changed))
            sync.pushAccount(changed)
        }
    }

    private suspend fun markOperationDeleted(op: OperationEntity, deleted: Boolean) {
        val updated = op.copy(deleted = deleted, updatedAt = now())
        dao.insertOperation(updated)
        if (op.plannedOccurrenceId != null) {
            val occ = dao.occurrence(op.plannedOccurrenceId)
            if (occ != null && (occ.operationId == op.id || (!deleted && occ.operationId == null))) {
                // A deleted payment must not be charged again on the next worker run.
                val reset = occ.copy(
                    status = if (deleted) OccurrenceStatus.SKIPPED.name else OccurrenceStatus.POSTED.name,
                    operationId = if (deleted) null else op.id,
                    amountKopecks = if (deleted) null else op.amountKopecks,
                    notified = true,
                    updatedAt = now(),
                )
                dao.insertOccurrences(listOf(reset))
                sync.pushOccurrence(reset)
            }
        }
        dao.attachmentsEvery().filter { it.operationId == op.id }.forEach { row ->
            dao.insertAttachment(row.copy(deleted = deleted, updatedAt = now()))
        }
        sync.pushOperation(updated)
    }

    suspend fun setLimit(categoryId: String, month: YearMonth, kopecks: Long) {
        val hid = dao.meta()?.householdId ?: Ids.HOUSEHOLD
        val entity = LimitEntity(
            id = "${categoryId}_$month",
            householdId = hid,
            categoryId = categoryId,
            yearMonth = month.toString(),
            limitKopecks = kopecks,
            updatedAt = now(),
            deleted = kopecks <= 0,
        )
        dao.insertLimit(entity)
        sync.pushLimit(entity)
    }

    suspend fun copyLimits(from: YearMonth, to: YearMonth) {
        val hid = dao.meta()?.householdId ?: Ids.HOUSEHOLD
        val stamp = now()
        val saved = dao.limitsFor(from.toString()).map { item ->
            LimitEntity("${item.categoryId}_$to", hid, item.categoryId, to.toString(), item.limitKopecks, stamp, false)
        }
        saved.forEach { dao.insertLimit(it) }
        saved.forEach { sync.pushLimit(it) }
    }

    suspend fun saveAccount(
        account: Account,
        iconKey: String? = null,
        colorIdx: Int? = null,
        isReserve: Boolean? = null,
    ) {
        val hid = dao.meta()?.householdId ?: Ids.HOUSEHOLD
        val previous = dao.account(account.id)
        val bucket = account.capitalBucket
        val resolvedReserve = isReserve ?: (bucket != ru.familybudget.core.model.CapitalBucket.CASH)
        val entity = AccountEntity(
            id = account.id.ifBlank { Ids.new() },
            householdId = hid,
            name = account.name.trim(),
            groupName = account.group.name,
            bank = account.bank,
            mask = account.mask?.filter { it.isDigit() }?.takeLast(4)?.ifBlank { null },
            currency = account.currency.ifBlank { "RUB" },
            openingBalanceKopecks = account.openingBalanceKopecks,
            openingDate = account.openingDate.toString(),
            valuationDate = account.valuationDate?.toString() ?: previous?.valuationDate,
            archived = account.archived,
            updatedAt = now(),
            deleted = false,
            showOnExpenses = account.showOnExpenses,
            sort = account.sort,
            iconKey = iconKey ?: account.iconKey,
            colorIdx = colorIdx ?: account.colorIdx,
            isReserve = resolvedReserve,
            capitalBucket = bucket.name,
        )
        dao.insertAccounts(listOf(entity))
        sync.pushAccount(entity)
    }

    suspend fun archiveAccount(id: String, archived: Boolean = true) {
        val existing = dao.account(id) ?: return
        val updated = existing.copy(archived = archived, updatedAt = now())
        dao.insertAccounts(listOf(updated))
        sync.pushAccount(updated)
    }

    suspend fun saveCategory(category: Category) {
        val hid = dao.meta()?.householdId ?: Ids.HOUSEHOLD
        val entity = CategoryEntity(
            id = category.id.ifBlank { Ids.new() },
            householdId = hid,
            name = category.name.trim(),
            kind = category.kind.name,
            groupName = category.groupName,
            icon = category.icon,
            color = category.color,
            container = category.container,
            archived = category.archived,
            sort = category.sort,
            updatedAt = now(),
            deleted = false,
            groupId = category.groupId,
            iconKey = category.iconKey,
            colorIdx = category.colorIdx,
        )
        dao.insertCategories(listOf(entity))
        sync.pushCategory(entity)
    }

    suspend fun mergeArticles(name: String, kind: CategoryKind, ids: List<String>, icon: String, color: Int, sort: Int) {
        db.withTransaction {
            val rows = ids.distinct().mapNotNull { dao.category(it) }
            if (rows.size < 2 || rows.any { it.archived || it.deleted || it.kind != kind.name }) return@withTransaction
            val group = saveCategoryGroup(null, name, kind, icon, color, sort)
            rows.forEach { saveCategory(it.id, it.name, kind, group, it.iconKey, it.colorIdx, it.sort) }
        }
    }

    suspend fun saveCategoryGroup(
        id: String?,
        name: String,
        kind: CategoryKind,
        iconKey: String,
        colorIdx: Int,
        sort: Int = 0,
    ): String {
        val hid = dao.meta()?.householdId ?: Ids.HOUSEHOLD
        val gid = id?.takeIf { it.isNotBlank() } ?: Ids.new()
        val existing = dao.categoryGroup(gid)
        val entity = CategoryGroupEntity(
            id = gid,
            householdId = existing?.householdId ?: hid,
            name = name.trim(),
            kind = kind.name,
            iconKey = iconKey,
            colorIdx = colorIdx,
            sort = sort,
            archived = existing?.archived ?: false,
            updatedAt = now(),
            deleted = false,
        )
        dao.insertCategoryGroups(listOf(entity))
        sync.pushCategoryGroup(entity)
        return gid
    }

    suspend fun archiveCategoryGroup(id: String, archived: Boolean = true) {
        val existing = dao.categoryGroup(id) ?: return
        val updated = existing.copy(archived = archived, updatedAt = now())
        dao.insertCategoryGroups(listOf(updated))
        sync.pushCategoryGroup(updated)
    }

    suspend fun saveCategory(
        id: String?,
        name: String,
        kind: CategoryKind,
        groupId: String?,
        iconKey: String,
        colorIdx: Int,
        sort: Int = 0,
    ): String {
        val hid = dao.meta()?.householdId ?: Ids.HOUSEHOLD
        val cid = id?.takeIf { it.isNotBlank() } ?: Ids.new()
        val existing = dao.category(cid)
        val groupName = groupId?.let { dao.categoryGroup(it)?.name }.orEmpty()
        val entity = CategoryEntity(
            id = cid,
            householdId = existing?.householdId ?: hid,
            name = name.trim(),
            kind = kind.name,
            groupName = groupName,
            icon = existing?.icon ?: "",
            color = existing?.color ?: 0L,
            container = existing?.container ?: 0L,
            archived = existing?.archived ?: false,
            sort = sort,
            updatedAt = now(),
            deleted = false,
            groupId = groupId,
            iconKey = iconKey,
            colorIdx = colorIdx,
        )
        dao.insertCategories(listOf(entity))
        sync.pushCategory(entity)
        return cid
    }

    suspend fun archiveCategory(id: String, archived: Boolean = true) {
        val existing = dao.category(id) ?: return
        val updated = existing.copy(archived = archived, updatedAt = now())
        dao.insertCategories(listOf(updated))
        sync.pushCategory(updated)
    }

    suspend fun recordCreditPenalty(
        creditId: String,
        accountId: String,
        amountKopecks: Long,
        date: LocalDate,
        comment: String,
    ): String {
        val categoryId = if (dao.category("exp_credit") != null) "exp_credit" else Taxonomy.CREDIT_PAYMENT
        ensureOperationCategory(categoryId)
        return saveManual(
            id = null,
            type = OperationType.EXPENSE,
            amount = amountKopecks,
            direction = null,
            categoryId = categoryId,
            accountId = accountId,
            toAccountId = null,
            memberId = null,
            date = date,
            comment = comment,
            recordedAt = java.time.LocalDateTime.of(date, java.time.LocalTime.now()),
            creditId = creditId,
            principalKopecks = 0L,
            isPenalty = true,
        )
    }

    suspend fun saveSnapshot(date: LocalDate, lines: Map<String, Long>, note: String) {
        val hid = dao.meta()?.householdId ?: Ids.HOUSEHOLD
        val id = date.toString()
        val entity = SnapshotEntity(id, hid, date.toString(), note, now(), false)
        db.withTransaction {
            dao.insertSnapshot(entity)
            dao.deleteLines(id)
            dao.insertLines(lines.map { SnapshotLineEntity(id, it.key, it.value) })
            lines.keys.forEach { accountId ->
                val account = dao.account(accountId) ?: return@forEach
                if (account.groupName == CapitalGroup.PROPERTY.name) {
                    val touched = account.copy(valuationDate = date.toString(), updatedAt = now())
                    dao.insertAccounts(listOf(touched))
                    sync.pushAccount(touched)
                }
            }
        }
        sync.pushSnapshot(entity, lines)
    }

    suspend fun savePlanned(payment: PlannedPayment): Boolean {
        if (payment.amountKopecks <= 0 || payment.end?.isBefore(payment.start) == true) return false
        val hid = dao.meta()?.householdId ?: Ids.HOUSEHOLD
        val id = payment.id.ifBlank { Ids.new() }
        val entity = PlannedEntity(
            id, hid, payment.categoryId, payment.amountKopecks, payment.frequency.name, payment.accountId,
            payment.start.toString(), payment.end?.toString(), payment.comment.trim(), payment.autoPost,
            payment.mandatory, payment.memberId, now(), false,
        )
        val saved = db.withTransaction {
            if (activeCategory(entity) == null) return@withTransaction false
            val previous = dao.planned(id)
            dao.insertPlanned(entity)
            if (previous != null && (previous.accountId != entity.accountId || previous.categoryId != entity.categoryId ||
                    previous.start != entity.start || previous.end != entity.end ||
                    !previous.frequency.equals(entity.frequency, ignoreCase = true))) {
                dao.deletePending(id)
            }
            true
        }
        if (!saved) return false
        sync.pushPlanned(entity)
        ensureOccurrences()
        return true
    }

    suspend fun deletePlanned(id: String) {
        val entity = dao.planned(id) ?: return
        val updated = entity.copy(deleted = true, updatedAt = now())
        db.withTransaction {
            dao.insertPlanned(updated)
            dao.deletePending(id)
        }
        sync.pushPlanned(updated)
    }

    private suspend fun activeCategory(payment: PlannedEntity): CategoryEntity? {
        if (payment.deleted || payment.amountKopecks <= 0L) return null
        val account = dao.account(payment.accountId) ?: return null
        if (account.archived || account.deleted) return null
        return dao.category(payment.categoryId)?.takeUnless { it.archived || it.deleted }
    }

    suspend fun confirmOccurrence(id: String, amount: Long?): Boolean {
        val result = db.withTransaction {
            val occ = dao.occurrence(id) ?: return@withTransaction null
            val planned = dao.planned(occ.plannedPaymentId) ?: return@withTransaction null
            val category = activeCategory(planned) ?: return@withTransaction null
            if (!occ.canPost(planned, dao.occurrencesOf(planned.id))) return@withTransaction null
            val type = if (category.kind == CategoryKind.INCOME.name) OperationType.INCOME else OperationType.EXPENSE
            val value = amount ?: planned.amountKopecks
            if (value <= 0) return@withTransaction null
            val op = OperationEntity(
                id = Ids.new(),
                householdId = planned.householdId,
                type = type.name,
                amountKopecks = value,
                direction = null,
                categoryId = planned.categoryId,
                accountId = planned.accountId,
                toAccountId = null,
                memberId = planned.memberId,
                date = occ.due,
                comment = planned.comment,
                source = OperationSource.PLANNED.name,
                status = OperationStatus.POSTED.name,
                fingerprint = "planned:${occ.id}",
                altFingerprint = null,
                plannedOccurrenceId = occ.id,
                recordedAt = java.time.LocalDate.parse(occ.due).atTime(12, 0).toEpochMillis(),
                updatedAt = now(),
                deleted = false,
            )
            val updated = occ.copy(status = OccurrenceStatus.POSTED.name, amountKopecks = value, operationId = op.id, notified = true, updatedAt = now())
            dao.insertOperation(op)
            dao.insertOccurrences(listOf(updated))
            op to updated
        } ?: return false
        sync.pushOperation(result.first)
        sync.pushOccurrence(result.second)
        return true
    }

    suspend fun skipOccurrence(id: String) {
        val updated = db.withTransaction {
            val occ = dao.occurrence(id) ?: return@withTransaction null
            if (!occ.status.equals(OccurrenceStatus.PENDING.name, true)) return@withTransaction null
            occ.copy(status = OccurrenceStatus.SKIPPED.name, notified = true, updatedAt = now())
                .also { dao.insertOccurrences(listOf(it)) }
        } ?: return
        sync.pushOccurrence(updated)
    }

    suspend fun ensureOccurrences(today: LocalDate = LocalDate.now()) {
        val horizon = today.plusMonths(14)
        val created = db.withTransaction {
            // Read and insert under the same lock: startup and WorkManager may overlap.
            val rows = mutableListOf<OccurrenceEntity>()
            for (payment in dao.plannedAll()) {
                if (activeCategory(payment) == null) continue
                val schedule = payment.validSchedule() ?: continue
                val have = dao.occurrencesOf(payment.id).map { it.due }.toSet()
                Recurrence.occurrences(schedule.start, schedule.end, schedule.frequency, today, horizon)
                    .filter { it.toString() !in have }
                    .forEach { date ->
                        rows += OccurrenceEntity(Ids.new(), payment.id, date.toString(),
                            OccurrenceStatus.PENDING.name, null, null, false, now())
                    }
            }
            if (rows.isNotEmpty()) dao.insertOccurrences(rows)
            rows
        }
        created.forEach { sync.pushOccurrence(it) }
    }

    suspend fun runAutomations(today: LocalDate): AutomationResult {
        ensureOccurrences(today)
        val notices = mutableListOf<DueNotice>()
        val planned = dao.plannedAll().associateBy { it.id }
        val due = mutableListOf<OccurrenceEntity>()
        for (payment in planned.values) {
            dao.occurrencesOf(payment.id).forEach { occ ->
                if (occ.status.equals(OccurrenceStatus.PENDING.name, ignoreCase = true) && occ.due <= today.toString()) due += occ
            }
        }
        due.forEach { occ ->
            val payment = planned[occ.plannedPaymentId] ?: return@forEach
            val category = activeCategory(payment)?.name ?: return@forEach
            val amount = Kopecks(payment.amountKopecks).formatRub()
            if (payment.autoPost) {
                if (!confirmOccurrence(occ.id, null)) return@forEach
                notices += DueNotice(occ.id, "Платёж проведён", "$category · $amount", true)
            } else if (!occ.notified) {
                val marked = db.withTransaction {
                    val current = dao.occurrence(occ.id) ?: return@withTransaction null
                    if (current.notified || !current.canPost(payment, dao.occurrencesOf(payment.id))) {
                        return@withTransaction null
                    }
                    current.copy(notified = true, updatedAt = now()).also { dao.insertOccurrences(listOf(it)) }
                } ?: return@forEach
                notices += DueNotice(occ.id, "Плановый платёж", "$category · $amount. Подтвердите или измените сумму.", false)
                sync.pushOccurrence(marked)
            }
        }
        val stale = dao.accounts().any { account ->
            account.groupName == CapitalGroup.PROPERTY.name && !account.archived && !account.deleted &&
                (account.valuationDate == null || ChronoUnit.DAYS.between(LocalDate.parse(account.valuationDate), today) >= 90)
        }
        return AutomationResult(notices, stale)
    }

    suspend fun existingRefs(): List<ExistingOpRef> = dao.operations().map {
        ExistingOpRef(
            it.id, it.fingerprint, it.altFingerprint, it.type.lowercase(),
            LocalDate.parse(it.date), it.amountKopecks, it.toAccountId, it.direction?.lowercase(),
        )
    }

    suspend fun commitImport(lines: List<DraftLine>, links: List<CounterLink>, learnKeys: Set<String>) {
        val hid = dao.meta()?.householdId ?: Ids.HOUSEHOLD
        val stamp = now()
        val accounts = dao.accounts().toMutableList()
        val pushedOps = mutableListOf<OperationEntity>()
        val pushedAccounts = mutableListOf<AccountEntity>()
        val pushedRules = mutableListOf<RuleEntity>()
        val pushedOcc = mutableListOf<OccurrenceEntity>()

        suspend fun ensure(bank: String, mask: String?): String {
            if (!mask.isNullOrBlank()) {
                accounts.firstOrNull { it.bank == bank && it.mask == mask && !it.deleted && !it.archived }?.let { return it.id }
                val blank = accounts.filter { it.bank == bank && it.mask.isNullOrBlank() && !it.deleted && !it.archived }
                if (blank.size == 1) {
                    val updated = blank.first().copy(mask = mask, updatedAt = stamp)
                    dao.insertAccounts(listOf(updated))
                    accounts.removeAll { it.id == updated.id }
                    accounts.add(updated)
                    pushedAccounts.add(updated)
                    return updated.id
                }
            }
            val id = Ids.new()
            val entity = AccountEntity(
                id, hid, ImportPipeline.title(bank, mask ?: "0000"), CapitalGroup.ACCOUNTS.name, bank, mask,
                "RUB", 0, Ru.earliestDay().toString(), null, false, stamp, false,
            )
            dao.insertAccounts(listOf(entity))
            accounts.add(entity)
            pushedAccounts.add(entity)
            return id
        }

        db.withTransaction {
            lines.forEach { line ->
                if (line.disposition != DraftDisposition.POST &&
                    line.disposition != DraftDisposition.REVIEW &&
                    line.disposition != DraftDisposition.TRANSFER
                ) return@forEach
                val accountId = ensure(line.bank, line.mask)
                val counterId = if (line.counterMask != null) ensure(line.counterBank ?: line.bank, line.counterMask) else null
                val op = OperationEntity(
                    id = Ids.new(),
                    householdId = hid,
                    type = line.type.name,
                    amountKopecks = line.amountKopecks,
                    direction = line.direction?.name,
                    categoryId = line.categoryId,
                    accountId = accountId,
                    toAccountId = counterId,
                    memberId = null,
                    date = line.date.toString(),
                    comment = line.description,
                    source = OperationSource.IMPORT.name,
                    status = if (line.disposition == DraftDisposition.REVIEW) OperationStatus.REVIEW.name else OperationStatus.POSTED.name,
                    fingerprint = line.fingerprint,
                    altFingerprint = line.altFingerprint,
                    plannedOccurrenceId = line.plannedOccurrenceId,
                    recordedAt = line.date.atTime(12, 0).toEpochMillis(),
                    updatedAt = stamp,
                    deleted = false,
                )
                dao.insertOperation(op)
                pushedOps.add(op)
                val plannedId = line.plannedOccurrenceId
                if (plannedId != null) {
                    val occ = dao.occurrence(plannedId)
                    if (occ != null && !occ.status.equals(OccurrenceStatus.POSTED.name, ignoreCase = true)) {
                        val updated = occ.copy(status = OccurrenceStatus.POSTED.name, operationId = op.id, amountKopecks = line.amountKopecks, notified = true, updatedAt = stamp)
                        dao.insertOccurrences(listOf(updated))
                        pushedOcc.add(updated)
                    }
                }
                val learned = line.categoryId
                if (line.key in learnKeys && learned != null) {
                    pushedRules += remember(hid, line, learned, stamp)
                }
            }
            links.forEach { link ->
                val op = dao.operation(link.existingOperationId) ?: return@forEach
                val counterId = ensure(link.counterBank, link.counterMask)
                val updated = if (link.counterIsDestination) {
                    op.copy(toAccountId = counterId, direction = null, altFingerprint = link.altFingerprint, updatedAt = stamp)
                } else {
                    op.copy(
                        accountId = counterId,
                        toAccountId = op.accountId,
                        direction = null,
                        altFingerprint = link.altFingerprint,
                        updatedAt = stamp,
                    )
                }
                dao.insertOperation(updated)
                pushedOps.add(updated)
            }
        }
        pushedAccounts.forEach { sync.pushAccount(it) }
        pushedOps.forEach { sync.pushOperation(it) }
        pushedRules.forEach { sync.pushRule(it) }
        pushedOcc.forEach { sync.pushOccurrence(it) }
    }

    suspend fun setExclusion(bank: String, mask: String, title: String, excluded: Boolean) {
        val hid = dao.meta()?.householdId ?: Ids.HOUSEHOLD
        val entity = ExcludedEntity("$bank:$mask", hid, bank, mask, title, now(), deleted = !excluded)
        dao.insertExcluded(entity)
        sync.pushExcluded(entity)
    }

    suspend fun resolveReview(operationId: String, categoryId: String?, transferTo: String?, learn: Boolean) {
        val op = dao.operation(operationId) ?: return
        val updated = if (transferTo != null) {
            op.copy(type = OperationType.TRANSFER.name, toAccountId = transferTo, categoryId = null, status = OperationStatus.POSTED.name, direction = null, updatedAt = now())
        } else {
            op.copy(categoryId = categoryId, status = OperationStatus.POSTED.name, updatedAt = now())
        }
        dao.insertOperation(updated)
        sync.pushOperation(updated)
        val learnedCategory = categoryId
        if (learn && learnedCategory != null) {
            val line = DraftLine(
                key = op.fingerprint ?: op.id,
                disposition = DraftDisposition.POST,
                fingerprint = op.fingerprint ?: op.id,
                altFingerprint = null,
                date = LocalDate.parse(op.date),
                amountKopecks = op.amountKopecks,
                type = OperationType.EXPENSE,
                direction = null,
                description = op.comment,
                categoryId = categoryId,
                suggestionReason = null,
                bank = "",
                mask = null,
                counterBank = null,
                counterMask = null,
                currency = "RUB",
                plannedOccurrenceId = null,
                fileName = "",
                mcc = null,
                bankCategory = null,
            )
            remember(op.householdId, line, learnedCategory, now()).forEach { sync.pushRule(it) }
        }
    }

    suspend fun renameHousehold(name: String) {
        val meta = dao.meta() ?: return
        val updated = meta.copy(householdName = name.trim().ifBlank { meta.householdName }, updatedAt = now())
        dao.insertMeta(updated)
        sync.pushMeta(updated)
    }

    suspend fun renameMember(id: String, name: String) {
        val member = dao.members().firstOrNull { it.id == id } ?: return
        val updated = member.copy(displayName = name.trim().ifBlank { member.displayName }, updatedAt = now())
        dao.insertMembers(listOf(updated))
        sync.pushMember(updated)
    }

    fun derivedBalance(accountId: String, asOf: LocalDate, ledger: Ledger): Long =
        Balances.balanceAt(accountId, asOf, ledger.accounts, ledger.snapshots, ledger.operations)

    private suspend fun remember(hid: String, line: DraftLine, categoryId: String, stamp: Long): List<RuleEntity> {
        val saved = mutableListOf<RuleEntity>()
        val mcc = line.mcc
        if (!mcc.isNullOrBlank()) {
            val rule = RuleEntity("mcc:$mcc", hid, RuleKind.MCC.name, mcc, categoryId, stamp, false)
            dao.insertRule(rule)
            saved += rule
        }
        val pattern = CategorySuggest.rulePattern(line.description)
        if (pattern != null) {
            val rule = RuleEntity("mer:$pattern", hid, RuleKind.MERCHANT.name, pattern, categoryId, stamp, false)
            dao.insertRule(rule)
            saved += rule
        }
        val bankCategory = line.bankCategory
        if (!bankCategory.isNullOrBlank()) {
            val rule = RuleEntity("bank:$bankCategory", hid, RuleKind.BANK_CATEGORY.name, bankCategory, categoryId, stamp, false)
            dao.insertRule(rule)
            saved += rule
        }
        return saved
    }

    suspend fun reserveTransfer(original: Operation?, tab: OperationType, cash: String, reserve: String,
        amount: Long, date: LocalDate, comment: String): String = db.withTransaction {
        require(amount > 0 && cash != reserve && !date.isAfter(LocalDate.now()))
        require(tab == OperationType.INCOME || tab == OperationType.EXPENSE)
        val pair = listOf(cash, reserve).map { id ->
            requireNotNull(dao.account(id)?.takeUnless { it.deleted || it.archived })
        }
        val index = pair.map { it.toDomain() }.associateBy { it.id }
        require(index[cash]?.capitalBucket == CapitalBucket.CASH && index[reserve]?.capitalBucket == CapitalBucket.RESERVE)
        val withdrawal = tab == OperationType.INCOME
        val from = if (withdrawal) reserve else cash
        val to = if (withdrawal) cash else reserve
        if (original == null) {
            return@withTransaction saveManual(null, OperationType.TRANSFER, amount, null, null, from, to, null, date, comment)
        }
        val current = requireNotNull(dao.operation(original.id))
        require(!current.deleted && current.toDomain() == original && original.date == date)
        if (original.type == OperationType.TRANSFER) {
            require(original.source == OperationSource.MANUAL && original.plannedOccurrenceId == null &&
                original.creditId == null && original.linkedOperationId == null)
            val oldAccounts = listOfNotNull(dao.account(original.accountId), original.toAccountId?.let { dao.account(it) })
            require(original.reserveTab(oldAccounts.map { it.toDomain() }.associateBy { it.id }) == tab)
        }
        val converted = original.asReserveTransfer(tab, cash, reserve, amount)
        pair.filter { it.openingDate > date.toString() }.forEach {
            val earlier = it.copy(openingDate = date.toString(), updatedAt = now())
            dao.insertAccounts(listOf(earlier))
            sync.pushAccount(earlier)
        }
        val updated = current.copy(type = converted.type.name, direction = null, categoryId = null,
            accountId = converted.accountId, toAccountId = converted.toAccountId, amountKopecks = amount,
            comment = comment, updatedAt = now())
        dao.insertOperation(updated)
        sync.pushOperation(updated)
        updated.id
    }

    suspend fun moveOperationDate(id: String, date: LocalDate): Boolean = db.withTransaction {
        val op = dao.operation(id) ?: return@withTransaction false
        if (op.creditId != null) {
            val credit = dao.credit(op.creditId) ?: return@withTransaction false
            if (op.type == OperationType.INCOME.name) {
                if (dao.operations().any { it.creditId == credit.id && it.type == OperationType.EXPENSE.name && it.date < date.toString() }) return@withTransaction false
                dao.insertCredit(credit.copy(startDate = date.toString(), updatedAt = now()))
            } else if (date.toString() < credit.startDate) return@withTransaction false
        }
        val time = op.recordedAt.toLocalDateTime(LocalDate.parse(op.date)).toLocalTime()
        val moved = op.copy(date = date.toString(), recordedAt = java.time.LocalDateTime.of(date, time).toEpochMillis(), updatedAt = now())
        dao.insertOperation(moved)
        sync.pushOperation(moved)
        op.linkedOperationId?.let { linkedId ->
            dao.operation(linkedId)?.let { linked ->
                val linkedMoved = linked.copy(date = date.toString(), recordedAt = moved.recordedAt, updatedAt = now())
                dao.insertOperation(linkedMoved)
                sync.pushOperation(linkedMoved)
            }
        }
        true
    }

    suspend fun setShowOnExpenses(accountId: String, show: Boolean) {
        val account = dao.account(accountId) ?: return
        val updated = account.copy(showOnExpenses = show, updatedAt = now())
        dao.insertAccounts(listOf(updated))
        sync.pushAccount(updated)
    }

    suspend fun saveCredit(credit: Credit, receiveNow: Boolean): String = db.withTransaction {
        val hid = dao.meta()?.householdId ?: Ids.HOUSEHOLD
        val id = credit.id.ifBlank { Ids.new() }
        val fresh = dao.credit(id) == null
        val entity = CreditEntity(
            id, hid, credit.name.trim(), credit.accountId, credit.principalKopecks, credit.annualRateBp,
            credit.startDate.toString(), credit.termMonths, credit.paymentKopecks, credit.paymentDay.coerceIn(1, 28),
            credit.comment.trim(), credit.closed, now(), false,
        )
        dao.insertCredit(entity)
        if (!fresh) {
            dao.operations().firstOrNull { it.creditId == id && it.type == OperationType.INCOME.name }?.let {
                dao.insertOperation(it.copy(amountKopecks = credit.principalKopecks, accountId = credit.accountId,
                    principalKopecks = null, date = entity.startDate, updatedAt = now()))
            }
        }
        if (fresh && receiveNow) {
            saveManual(
                null, OperationType.INCOME, credit.principalKopecks, null, Taxonomy.CREDIT_INCOME, credit.accountId, null, null,
                credit.startDate, credit.name, java.time.LocalDateTime.of(credit.startDate, java.time.LocalTime.NOON), id, null,
            )
        }
        id
    }

    suspend fun deleteCredit(id: String): Unit = db.withTransaction {
        val entity = dao.credit(id) ?: return@withTransaction
        dao.operations().filter { it.creditId == id }.forEach { markOperationDeleted(it, true) }
        dao.insertCredit(entity.copy(deleted = true, updatedAt = now()))
    }

    suspend fun saveCreditPayment(creditId: String, amount: Long, principalPart: Long, accountId: String, date: LocalDate, comment: String): String =
        db.withTransaction {
            val credit = requireNotNull(dao.credit(creditId)?.takeUnless { it.deleted || it.closed }).toDomain()
            val account = requireNotNull(dao.account(accountId))
            require(!account.deleted && !account.archived && account.resolvedBucket() == ru.familybudget.core.model.CapitalBucket.CASH)
            val remaining = ru.familybudget.core.credit.Credits.outstanding(credit, dao.operations().filter { it.creditId == creditId }.map { it.toDomain() })
            require(date in credit.startDate..LocalDate.now() && amount > 0 && principalPart in 0..minOf(amount, remaining))
            saveManual(
                null, OperationType.EXPENSE, amount, null, Taxonomy.CREDIT_PAYMENT, accountId, null, null, date, comment,
                java.time.LocalDateTime.of(date, java.time.LocalTime.now()), creditId, principalPart,
            )
        }

    suspend fun addAttachment(operationId: String, path: String): String {
        val hid = dao.meta()?.householdId ?: Ids.HOUSEHOLD
        val id = Ids.new()
        val stamp = now()
        dao.insertAttachment(AttachmentEntity(id, hid, operationId, path, stamp, stamp, false))
        return id
    }

    suspend fun deleteAttachment(id: String) {
        val row = dao.attachment(id) ?: return
        dao.insertAttachment(row.copy(deleted = true, updatedAt = now()))
    }

    suspend fun dumpAll(): BackupData = BackupData(
        createdAt = now(),
        meta = dao.meta(),
        members = dao.membersEvery(),
        accounts = dao.accountsEvery(),
        categories = dao.categoriesAll(),
        operations = dao.operationsEvery(),
        limits = dao.limitsAll(),
        snapshots = dao.snapshotsAll(),
        lines = dao.linesAll(),
        planned = dao.plannedEvery(),
        occurrences = dao.occurrencesAll(),
        rules = dao.rulesEvery(),
        excluded = dao.excludedEvery(),
        credits = dao.creditsEvery(),
        attachments = dao.attachmentsEvery(),
        categoryGroups = dao.categoryGroupsAll(),
    )

    suspend fun exportBackup(): BackupData = dumpAll()

    suspend fun restoreBackup(data: BackupData) = restoreAll(data)

    suspend fun restoreAll(data: BackupData) {
        db.withTransaction {
            dao.clearMeta(); dao.clearMembers(); dao.clearAccounts(); dao.clearCategories(); dao.clearOperations()
            dao.clearLimits(); dao.clearSnapshots(); dao.clearLines(); dao.clearPlanned(); dao.clearOccurrences()
            dao.clearRules(); dao.clearExcluded(); dao.clearCredits(); dao.clearAttachments()
            dao.deleteAllCategoryGroups()
            data.meta?.let { dao.insertMeta(it) }
            if (data.members.isNotEmpty()) dao.insertMembers(data.members)
            if (data.accounts.isNotEmpty()) dao.insertAccounts(data.accounts)
            if (data.categoryGroups.isNotEmpty()) dao.insertCategoryGroups(data.categoryGroups)
            if (data.categories.isNotEmpty()) dao.insertCategories(data.categories)
            if (data.operations.isNotEmpty()) dao.insertOperations(data.operations)
            data.limits.forEach { dao.insertLimit(it) }
            if (data.snapshots.isNotEmpty()) dao.insertSnapshots(data.snapshots)
            if (data.lines.isNotEmpty()) dao.insertLines(data.lines)
            data.planned.forEach { dao.insertPlanned(it) }
            if (data.occurrences.isNotEmpty()) dao.insertOccurrences(data.occurrences)
            data.rules.forEach { dao.insertRule(it) }
            data.excluded.forEach { dao.insertExcluded(it) }
            if (data.credits.isNotEmpty()) dao.insertCredits(data.credits)
            if (data.attachments.isNotEmpty()) dao.insertAttachments(data.attachments)
        }
    }

    private suspend fun touchValuation(accountId: String, date: LocalDate) {
        val account = dao.account(accountId) ?: return
        if (account.groupName != CapitalGroup.PROPERTY.name || (account.valuationDate ?: "") > date.toString()) return
        val updated = account.copy(valuationDate = date.toString(), updatedAt = now())
        dao.insertAccounts(listOf(updated))
        sync.pushAccount(updated)
    }

    private fun Category.toEntity(stamp: Long) = CategoryEntity(
        id, Ids.HOUSEHOLD, name, kind.name, groupName, icon, color, container, false, sort, stamp, false,
        groupId = groupId, iconKey = iconKey, colorIdx = colorIdx,
    )

    suspend fun valueAsset(asset: Account, full: Long, bp: Int, date: LocalDate, payer: String?, price: Long): String {
        return db.withTransaction {
            val fresh = asset.id.isBlank()
            val id = if (fresh) Ids.new() else asset.id
            if (fresh) saveAccount(asset.copy(id = id, openingDate = date, openingBalanceKopecks = 0, valuationDate = date))
            else saveAccount(asset.copy(valuationDate = maxOf(asset.valuationDate ?: date, date)))
            val paymentId = if (fresh && payer != null && price > 0) {
                val account = requireNotNull(dao.account(payer))
                require(!account.deleted && !account.archived && account.resolvedBucket() == ru.familybudget.core.model.CapitalBucket.CASH)
                saveManual(null, OperationType.TRANSFER, price, TransferDirection.OUT, null, payer, null,
                    null, date, "Покупка · " + asset.name)
            } else null
            val valuationId = saveManual(null, OperationType.CAPITAL, full, TransferDirection.IN,
                ru.familybudget.core.balance.valuationKey(bp), id, null, null, date, "Оценка · " + asset.name)
            if (paymentId != null) {
                for ((a, b) in listOf(paymentId to valuationId, valuationId to paymentId)) {
                    val linked = checkNotNull(dao.operation(a)).copy(linkedOperationId = b, updatedAt = now())
                    dao.insertOperation(linked)
                    sync.pushOperation(linked)
                }
            }
            paymentId ?: valuationId
        }
    }

    suspend fun importTableRows(rows: List<ImportedTableRow>): Int {
        if (rows.isEmpty()) return 0
        val hid = dao.meta()?.householdId ?: Ids.HOUSEHOLD
        val stamp = now()
        val accounts = dao.accounts().filter { !it.deleted }
        val categories = dao.categoriesAll().filter { !it.deleted }
        val existingOps = dao.operations().filter { !it.deleted }
        val existingFingerprints = existingOps.mapNotNull { it.fingerprint }.toMutableSet()
        val fallbackAcc = accounts.firstOrNull { !it.archived }?.id ?: return 0
        var imported = 0
        db.withTransaction {
            for (row in rows) {
                val accId = accounts.firstOrNull { it.name.equals(row.account, ignoreCase = true) }?.id ?: fallbackAcc
                val counterId = if (row.counterAccount.isNotBlank()) {
                    accounts.firstOrNull { it.name.equals(row.counterAccount, ignoreCase = true) }?.id
                } else null
                val catId = if (row.category.isNotBlank()) {
                    categories.firstOrNull { it.name.equals(row.category, ignoreCase = true) }?.id
                } else null
                val fp = "tbl:${row.date}:${row.type.name}:${row.amountKopecks}:${accId}:${row.comment.trim()}"
                if (fp in existingFingerprints) continue
                existingFingerprints.add(fp)
                val op = OperationEntity(
                    id = Ids.new(),
                    householdId = hid,
                    type = row.type.name,
                    amountKopecks = row.amountKopecks,
                    direction = if (row.type == OperationType.TRANSFER && counterId == null) TransferDirection.OUT.name else null,
                    categoryId = catId,
                    accountId = accId,
                    toAccountId = counterId,
                    memberId = null,
                    date = row.date.toString(),
                    comment = row.comment,
                    source = OperationSource.IMPORT.name,
                    status = OperationStatus.POSTED.name,
                    fingerprint = fp,
                    altFingerprint = null,
                    plannedOccurrenceId = null,
                    recordedAt = row.date.atTime(12, 0).toEpochMillis(),
                    updatedAt = stamp,
                    deleted = false,
                )
                dao.insertOperation(op)
                imported++
            }
        }
        return imported
    }

    private fun now() = System.currentTimeMillis()
}
