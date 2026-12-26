package ru.familybudget.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import ru.familybudget.core.model.Account
import ru.familybudget.core.model.Attachment
import ru.familybudget.core.model.Credit
import ru.familybudget.core.model.Category
import ru.familybudget.core.model.CategoryGroup
import ru.familybudget.core.model.CategoryLimit
import ru.familybudget.core.model.CategoryRule
import ru.familybudget.core.model.ExcludedAccount
import ru.familybudget.core.model.Member
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.PlannedOccurrence
import ru.familybudget.core.model.PlannedPayment
import ru.familybudget.core.model.Snapshot
import ru.familybudget.core.text.Ru
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton
data class Ledger(
    val ready: Boolean = false,
    val loadFailed: Boolean = false,
    val householdId: String = Ids.HOUSEHOLD,
    val householdName: String = "Семейный бюджет",
    val members: List<Member> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val categoryGroups: List<CategoryGroup> = emptyList(),
    val operations: List<Operation> = emptyList(),
    val limits: List<CategoryLimit> = emptyList(),
    val snapshots: List<Snapshot> = emptyList(),
    val planned: List<PlannedPayment> = emptyList(),
    val occurrences: List<PlannedOccurrence> = emptyList(),
    val rules: List<CategoryRule> = emptyList(),
    val excluded: List<ExcludedAccount> = emptyList(),
    val credits: List<Credit> = emptyList(),
    val attachments: Map<String, List<Attachment>> = emptyMap(),
)

@Singleton
class MonthStore @Inject constructor() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val state = kotlinx.coroutines.flow.MutableStateFlow(Ru.defaultMonth())
    val month: StateFlow<YearMonth> = state.stateIn(scope, SharingStarted.Eagerly, state.value)

    fun shift(delta: Long) {
        val next = state.value.plusMonths(delta)
        if (!next.isBefore(Ru.earliestMonth())) state.value = next
    }
}

@Singleton
class Session @Inject constructor(private val dao: BudgetDao) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val refresh = kotlinx.coroutines.flow.MutableStateFlow(0)
    fun retry() { refresh.value++ }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val ledger: StateFlow<Ledger> = refresh.flatMapLatest { observeLedger() }
        .stateIn(scope, SharingStarted.Eagerly, Ledger())

    private fun observeLedger() = combine(
        dao.observeMeta(),
        dao.observeMembers(),
        dao.observeAccounts(),
        dao.observeCategories(),
        dao.observeOperations(),
    ) { meta, members, accounts, categories, operations ->
        BasePack(meta.firstOrNull(), members, accounts, categories, operations)
    }.combine(
        combine(
            dao.observeLimits(),
            dao.observeSnapshots(),
            dao.observeLines(),
            dao.observePlanned(),
            dao.observeOccurrences(),
        ) { limits, snapshots, lines, planned, occurrences ->
            MoneyPack(limits, snapshots, lines, planned, occurrences)
        },
    ) { base, money -> base to money }
        .combine(
            combine(dao.observeRules(), dao.observeExcluded()) { rules, excluded -> rules to excluded },
        ) { (base, money), (rules, excluded) ->
            Ledger(
                ready = true,
                householdId = base.meta?.householdId ?: Ids.HOUSEHOLD,
                householdName = base.meta?.householdName ?: "Семейный бюджет",
                members = base.members.map { it.toDomain() },
                accounts = base.accounts.map { it.toDomain() },
                categories = base.categories.map { it.toDomain() },
                operations = base.operations.map { it.toDomain() },
                limits = money.limits.map { it.toDomain() },
                snapshots = snapshotsOf(money.snapshots, money.lines),
                planned = money.planned.mapNotNull { it.validSchedule() },
                occurrences = money.occurrences.mapNotNull {
                    try { it.toDomain() } catch (_: java.time.format.DateTimeParseException) { null }
                },
                rules = rules.map { it.toDomain() },
                excluded = excluded.map { it.toDomain() },
            )
        }
        .combine(combine(dao.observeCredits(), dao.observeAttachments()) { credits, attachments -> credits to attachments }) { ledger, (credits, attachments) ->
            ledger.copy(
                credits = credits.map { it.toDomain() },
                attachments = attachments.groupBy { it.operationId }.mapValues { (_, rows) -> rows.map { it.toDomain() } },
            )
        }
        .combine(dao.observeCategoryGroups()) { ledger, groups ->
            ledger.copy(
                categoryGroups = groups
                    .filterNot { it.deleted }
                    .map { it.toDomain() }
                    .sortedWith(compareBy({ it.sort }, { it.name })),
            )
        }
        .catch { failure ->
            if (failure !is Exception) throw failure
            android.util.Log.e("FamilyBudget", "Ledger unavailable", failure)
            emit(Ledger(loadFailed = true))
        }

    private data class BasePack(
        val meta: MetaEntity?,
        val members: List<MemberEntity>,
        val accounts: List<AccountEntity>,
        val categories: List<CategoryEntity>,
        val operations: List<OperationEntity>,
    )

    private data class MoneyPack(
        val limits: List<LimitEntity>,
        val snapshots: List<SnapshotEntity>,
        val lines: List<SnapshotLineEntity>,
        val planned: List<PlannedEntity>,
        val occurrences: List<OccurrenceEntity>,
    )
}

object Ids {
    const val HOUSEHOLD = "hh_local"
    const val OWNER = "mem_owner"
    const val SEED_TS = 1L
    fun new(): String = java.util.UUID.randomUUID().toString()

    /** Последняя сохранённая операция, чтобы она встала первой в списке на главной. */
    var lastSavedId: String? = null
}
