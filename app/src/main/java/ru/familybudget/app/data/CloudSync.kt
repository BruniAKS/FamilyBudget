package ru.familybudget.app.data

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import ru.familybudget.app.BuildConfig
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Singleton
class CloudSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: BudgetDao,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false

    fun start() {
        if (!BuildConfig.FIREBASE_ENABLED || started) return
        started = true
        try {
            FirebaseAuth.getInstance().addAuthStateListener { auth ->
                val user = auth.currentUser ?: return@addAuthStateListener
                scope.launch {
                    try {
                        onSignedIn(user.uid, user.email, user.displayName)
                    } catch (error: Exception) {
                        Log.e(TAG, "sync", error)
                    }
                }
            }
        } catch (error: Exception) {
            Log.e(TAG, "auth", error)
        }
    }

    fun signedInEmail(): String? = if (!BuildConfig.FIREBASE_ENABLED) null else try {
        FirebaseAuth.getInstance().currentUser?.email
    } catch (_: Exception) {
        null
    }

    fun signOut() {
        if (!BuildConfig.FIREBASE_ENABLED) return
        runCatching { FirebaseAuth.getInstance().signOut() }
    }

    fun invite(email: String) {
        val store = db() ?: return
        scope.launch {
            val meta = dao.meta() ?: return@launch
            val id = Ids.new()
            store.collection("households").document(meta.householdId).collection("invites").document(id)
                .set(
                    mapOf(
                        "email" to email.trim().lowercase(),
                        "status" to "pending",
                        "createdAt" to System.currentTimeMillis(),
                    ),
                ).awaitTask()
        }
    }

    fun pushMeta(entity: MetaEntity) = push(entity.householdId, "meta", "root", metaMap(entity))
    fun pushMember(entity: MemberEntity) = push(entity.householdId, "members", entity.id, memberMap(entity))
    fun pushAccount(entity: AccountEntity) = push(entity.householdId, "accounts", entity.id, accountMap(entity))
    fun pushCategory(entity: CategoryEntity) = push(entity.householdId, "categories", entity.id, categoryMap(entity))
    fun pushCategoryGroup(entity: CategoryGroupEntity) = push(entity.householdId, "categoryGroups", entity.id, categoryGroupMap(entity))
    fun pushOperation(entity: OperationEntity) = push(entity.householdId, "operations", entity.id, operationMap(entity))
    fun pushLimit(entity: LimitEntity) = push(entity.householdId, "limits", entity.id, limitMap(entity))
    fun pushPlanned(entity: PlannedEntity) = push(entity.householdId, "planned", entity.id, plannedMap(entity))
    fun pushOccurrence(entity: OccurrenceEntity) = push("", "occurrences", entity.id, occurrenceMap(entity))
    fun pushRule(entity: RuleEntity) = push(entity.householdId, "rules", entity.id, ruleMap(entity))
    fun pushExcluded(entity: ExcludedEntity) = push(entity.householdId, "excluded", entity.key, excludedMap(entity))
    fun pushSnapshot(entity: SnapshotEntity, lines: Map<String, Long>) =
        push(entity.householdId, "snapshots", entity.id, snapshotMap(entity, lines))

    private fun push(householdId: String, collection: String, id: String, data: Map<String, Any>) {
        val store = db() ?: return
        scope.launch {
            try {
                val hid = householdId.ifBlank { dao.meta()?.householdId ?: return@launch }
                val ref = if (collection == "meta") {
                    store.collection("households").document(hid)
                } else {
                    store.collection("households").document(hid).collection(collection).document(id)
                }
                ref.set(data, SetOptions.merge()).awaitTask()
            } catch (error: Exception) {
                Log.w(TAG, "push $collection", error)
            }
        }
    }

    private suspend fun onSignedIn(uid: String, email: String?, name: String?) {
        val store = FirebaseFirestore.getInstance()
        val userRef = store.collection("users").document(uid)
        val userDoc = userRef.get().awaitTask()
        val remoteHousehold = userDoc.getString("householdId")
        val local = dao.meta() ?: return
        val household = when {
            remoteHousehold != null -> remoteHousehold
            email != null && dao.userOperationCount() == 0 -> findInvite(store, email) ?: local.householdId
            else -> local.householdId
        }
        if (household != local.householdId) {
            dao.insertMeta(local.copy(householdId = household, updatedAt = System.currentTimeMillis()))
        }
        if (remoteHousehold == null) {
            uploadAll(store, household)
        } else {
            pullAll(store, household)
            uploadNewer(store, household)
        }
        userRef.set(
            mapOf(
                "householdId" to household,
                "email" to (email ?: ""),
                "name" to (name ?: ""),
                "updatedAt" to System.currentTimeMillis(),
            ),
            SetOptions.merge(),
        ).awaitTask()
        if (email != null) acceptInvite(store, household, email, uid, name ?: "Участник")
        listen(store, household)
    }

    private suspend fun findInvite(store: FirebaseFirestore, email: String): String? {
        val snap = store.collectionGroup("invites").whereEqualTo("email", email.lowercase()).get().awaitTask()
        val doc = snap.documents.firstOrNull { it.getString("status") == "pending" } ?: return null
        return doc.reference.parent.parent?.id
    }

    private suspend fun acceptInvite(store: FirebaseFirestore, household: String, email: String, uid: String, name: String) {
        val snap = store.collection("households").document(household).collection("invites")
            .whereEqualTo("email", email.lowercase()).get().awaitTask()
        snap.documents.filter { it.getString("status") == "pending" }.forEach { doc ->
            doc.reference.set(mapOf("status" to "accepted"), SetOptions.merge()).awaitTask()
        }
        val member = MemberEntity(uid, household, name, "MEMBER", 0xFF8C2C60, System.currentTimeMillis(), false)
        val existing = dao.members().any { it.id == uid }
        if (!existing && uid != Ids.OWNER) {
            dao.insertMembers(listOf(member))
        }
        store.collection("households").document(household).collection("members").document(uid)
            .set(memberMap(member), SetOptions.merge()).awaitTask()
    }

    private suspend fun uploadAll(store: FirebaseFirestore, household: String) {
        val meta = dao.meta() ?: return
        store.collection("households").document(household).set(metaMap(meta.copy(householdId = household))).awaitTask()
        dao.members().forEach { set(store, household, "members", it.id, memberMap(it)) }
        dao.accounts().forEach { set(store, household, "accounts", it.id, accountMap(it)) }
        dao.categoryGroupsAll().forEach { set(store, household, "categoryGroups", it.id, categoryGroupMap(it)) }
        dao.categoriesAll().forEach { set(store, household, "categories", it.id, categoryMap(it)) }
        dao.operations().forEach { set(store, household, "operations", it.id, operationMap(it)) }
        dao.limitsAll().forEach { set(store, household, "limits", it.id, limitMap(it)) }
        dao.plannedAll().forEach { set(store, household, "planned", it.id, plannedMap(it)) }
        dao.occurrencesAll().forEach { set(store, household, "occurrences", it.id, occurrenceMap(it)) }
        dao.rules().forEach { set(store, household, "rules", it.id, ruleMap(it)) }
        dao.excluded().forEach { set(store, household, "excluded", it.key, excludedMap(it)) }
        val lines = dao.linesAll().groupBy { it.snapshotId }
        dao.snapshotsAll().forEach { snap ->
            val map = lines[snap.id].orEmpty().associate { it.accountId to it.balanceKopecks }
            set(store, household, "snapshots", snap.id, snapshotMap(snap, map))
        }
    }

    private suspend fun uploadNewer(store: FirebaseFirestore, household: String) {
        uploadAll(store, household)
    }

    private suspend fun pullAll(store: FirebaseFirestore, household: String) {
        pull(store, household, "members") { memberFrom(household, it) }
        pull(store, household, "accounts") { accountFrom(household, it) }
        pull(store, household, "categoryGroups") { categoryGroupFrom(household, it) }
        pull(store, household, "categories") { categoryFrom(household, it) }
        pull(store, household, "operations") { operationFrom(household, it) }
        pull(store, household, "limits") { limitFrom(household, it) }
        pull(store, household, "planned") { plannedFrom(household, it) }
        pull(store, household, "occurrences") { occurrenceFrom(it) }
        pull(store, household, "rules") { ruleFrom(household, it) }
        pull(store, household, "excluded") { excludedFrom(household, it) }
        pull(store, household, "snapshots") { snapshotFrom(household, it) }
    }

    private suspend fun pull(store: FirebaseFirestore, household: String, name: String, apply: suspend (DocumentSnapshot) -> Unit) {
        val snap = store.collection("households").document(household).collection(name).get().awaitTask()
        snap.documents.forEach { apply(it) }
    }

    private fun listen(store: FirebaseFirestore, household: String) {
        fun listenTo(name: String, apply: suspend (DocumentSnapshot) -> Unit) {
            store.collection("households").document(household).collection(name)
                .addSnapshotListener { snap, error ->
                    if (error != null || snap == null) return@addSnapshotListener
                    scope.launch {
                        snap.documentChanges.forEach { change ->
                            try {
                                apply(change.document)
                            } catch (e: Exception) {
                                Log.w(TAG, name, e)
                            }
                        }
                    }
                }
        }
        listenTo("operations") { operationFrom(household, it) }
        listenTo("accounts") { accountFrom(household, it) }
        listenTo("categoryGroups") { categoryGroupFrom(household, it) }
        listenTo("categories") { categoryFrom(household, it) }
        listenTo("members") { memberFrom(household, it) }
        listenTo("limits") { limitFrom(household, it) }
        listenTo("planned") { plannedFrom(household, it) }
        listenTo("occurrences") { occurrenceFrom(it) }
        listenTo("rules") { ruleFrom(household, it) }
        listenTo("excluded") { excludedFrom(household, it) }
        listenTo("snapshots") { snapshotFrom(household, it) }
    }

    private suspend fun set(store: FirebaseFirestore, household: String, collection: String, id: String, data: Map<String, Any>) {
        store.collection("households").document(household).collection(collection).document(id).set(data, SetOptions.merge()).awaitTask()
    }

    private suspend fun memberFrom(household: String, doc: DocumentSnapshot) {
        val remote = doc.getLong("updatedAt") ?: 0L
        val local = dao.members().firstOrNull { it.id == doc.id }
        if (local != null && local.updatedAt > remote) return
        dao.insertMembers(listOf(memberEntity(household, doc)))
    }

    private suspend fun accountFrom(household: String, doc: DocumentSnapshot) {
        val remote = doc.getLong("updatedAt") ?: 0L
        val local = dao.account(doc.id)
        if (local != null && local.updatedAt > remote) return
        dao.insertAccounts(listOf(accountEntity(household, doc)))
    }

    private suspend fun categoryGroupFrom(household: String, doc: DocumentSnapshot) {
        val remote = doc.getLong("updatedAt") ?: 0L
        val local = dao.categoryGroup(doc.id)
        if (local != null && local.updatedAt > remote) return
        dao.insertCategoryGroups(listOf(categoryGroupEntity(household, doc)))
    }

    private suspend fun categoryFrom(household: String, doc: DocumentSnapshot) {
        val remote = doc.getLong("updatedAt") ?: 0L
        val local = dao.category(doc.id)
        if (local != null && local.updatedAt > remote) return
        dao.insertCategories(listOf(categoryEntity(household, doc)))
    }

    private suspend fun operationFrom(household: String, doc: DocumentSnapshot) {
        val remote = doc.getLong("updatedAt") ?: 0L
        val local = dao.operation(doc.id)
        if (local != null && local.updatedAt > remote) return
        dao.insertOperation(operationEntity(household, doc))
    }

    private suspend fun limitFrom(household: String, doc: DocumentSnapshot) {
        dao.insertLimit(limitEntity(household, doc))
    }

    private suspend fun plannedFrom(household: String, doc: DocumentSnapshot) {
        val remote = doc.getLong("updatedAt") ?: 0L
        val local = dao.planned(doc.id)
        if (local != null && local.updatedAt > remote) return
        dao.insertPlanned(plannedEntity(household, doc))
    }

    private suspend fun occurrenceFrom(doc: DocumentSnapshot) {
        val remote = doc.getLong("updatedAt") ?: 0L
        val local = dao.occurrence(doc.id)
        if (local != null && local.updatedAt > remote) return
        dao.insertOccurrences(listOf(occurrenceEntity(doc)))
    }

    private suspend fun ruleFrom(household: String, doc: DocumentSnapshot) {
        dao.insertRule(ruleEntity(household, doc))
    }

    private suspend fun excludedFrom(household: String, doc: DocumentSnapshot) {
        dao.insertExcluded(excludedEntity(household, doc))
    }

    private suspend fun snapshotFrom(household: String, doc: DocumentSnapshot) {
        val entity = snapshotEntity(household, doc)
        val lines = linesOf(doc)
        dao.insertSnapshot(entity)
        dao.deleteLines(entity.id)
        dao.insertLines(lines.map { SnapshotLineEntity(entity.id, it.key, it.value) })
    }

    private fun db(): FirebaseFirestore? {
        if (!BuildConfig.FIREBASE_ENABLED) return null
        return try {
            if (FirebaseAuth.getInstance().currentUser == null) null else FirebaseFirestore.getInstance()
        } catch (_: Exception) {
            null
        }
    }

    private fun metaMap(entity: MetaEntity) = mapOf(
        "name" to entity.householdName,
        "updatedAt" to entity.updatedAt,
    )

    private fun memberMap(e: MemberEntity) = mapOf(
        "householdId" to e.householdId, "displayName" to e.displayName, "role" to e.role,
        "color" to e.color, "updatedAt" to e.updatedAt, "deleted" to e.deleted,
    )

    private fun accountMap(e: AccountEntity) = mapOf(
        "householdId" to e.householdId, "name" to e.name, "groupName" to e.groupName,
        "bank" to (e.bank ?: ""), "mask" to (e.mask ?: ""), "currency" to e.currency,
        "openingBalanceKopecks" to e.openingBalanceKopecks, "openingDate" to e.openingDate,
        "valuationDate" to (e.valuationDate ?: ""), "archived" to e.archived,
        "updatedAt" to e.updatedAt, "deleted" to e.deleted,
        "iconKey" to e.iconKey, "colorIdx" to e.colorIdx, "isReserve" to e.isReserve, "capitalBucket" to e.capitalBucket,
    )

    private fun categoryGroupMap(e: CategoryGroupEntity) = mapOf(
        "householdId" to e.householdId, "name" to e.name, "kind" to e.kind,
        "iconKey" to e.iconKey, "colorIdx" to e.colorIdx, "sort" to e.sort,
        "archived" to e.archived, "updatedAt" to e.updatedAt, "deleted" to e.deleted,
    )

    private fun categoryMap(e: CategoryEntity) = mapOf(
        "householdId" to e.householdId, "name" to e.name, "kind" to e.kind, "groupName" to e.groupName,
        "icon" to e.icon, "color" to e.color, "container" to e.container, "archived" to e.archived,
        "sort" to e.sort, "updatedAt" to e.updatedAt, "deleted" to e.deleted,
        "groupId" to (e.groupId ?: ""), "iconKey" to e.iconKey, "colorIdx" to e.colorIdx,
    )

    private fun operationMap(e: OperationEntity) = mapOf(
        "householdId" to e.householdId, "type" to e.type, "amountKopecks" to e.amountKopecks,
        "direction" to (e.direction ?: ""), "categoryId" to (e.categoryId ?: ""),
        "accountId" to e.accountId, "toAccountId" to (e.toAccountId ?: ""),
        "memberId" to (e.memberId ?: ""), "date" to e.date, "comment" to e.comment,
        "source" to e.source, "status" to e.status, "fingerprint" to (e.fingerprint ?: ""),
        "altFingerprint" to (e.altFingerprint ?: ""), "plannedOccurrenceId" to (e.plannedOccurrenceId ?: ""),
        "recordedAt" to e.recordedAt, "updatedAt" to e.updatedAt, "deleted" to e.deleted,
        "isPenalty" to e.isPenalty,
    )

    private fun limitMap(e: LimitEntity) = mapOf(
        "householdId" to e.householdId, "categoryId" to e.categoryId, "yearMonth" to e.yearMonth,
        "limitKopecks" to e.limitKopecks, "updatedAt" to e.updatedAt, "deleted" to e.deleted,
    )

    private fun plannedMap(e: PlannedEntity) = mapOf(
        "householdId" to e.householdId, "categoryId" to e.categoryId, "amountKopecks" to e.amountKopecks,
        "frequency" to e.frequency, "accountId" to e.accountId, "start" to e.start, "end" to (e.end ?: ""),
        "comment" to e.comment, "autoPost" to e.autoPost, "mandatory" to e.mandatory,
        "memberId" to (e.memberId ?: ""), "updatedAt" to e.updatedAt, "deleted" to e.deleted,
    )

    private fun occurrenceMap(e: OccurrenceEntity) = mapOf(
        "plannedPaymentId" to e.plannedPaymentId, "due" to e.due, "status" to e.status,
        "amountKopecks" to (e.amountKopecks ?: -1L), "operationId" to (e.operationId ?: ""),
        "notified" to e.notified, "updatedAt" to e.updatedAt,
    )

    private fun ruleMap(e: RuleEntity) = mapOf(
        "householdId" to e.householdId, "kind" to e.kind, "pattern" to e.pattern,
        "categoryId" to e.categoryId, "updatedAt" to e.updatedAt, "deleted" to e.deleted,
    )

    private fun excludedMap(e: ExcludedEntity) = mapOf(
        "householdId" to e.householdId, "bank" to e.bank, "mask" to e.mask, "title" to e.title,
        "updatedAt" to e.updatedAt, "deleted" to e.deleted,
    )

    private fun snapshotMap(e: SnapshotEntity, lines: Map<String, Long>) = mapOf(
        "householdId" to e.householdId, "date" to e.date, "note" to e.note,
        "lines" to lines, "updatedAt" to e.updatedAt, "deleted" to e.deleted,
    )

    private fun memberEntity(h: String, d: DocumentSnapshot) = MemberEntity(
        d.id, h, d.str("displayName") ?: "Участник", d.str("role") ?: "MEMBER", d.lng("color"), d.lng("updatedAt"), d.bool("deleted"),
    )

    private fun accountEntity(h: String, d: DocumentSnapshot) = AccountEntity(
        d.id, h, d.str("name") ?: "Счёт", d.str("groupName") ?: "ACCOUNTS", d.str("bank").blankToNull(),
        d.str("mask").blankToNull(), d.str("currency") ?: "RUB", d.lng("openingBalanceKopecks"),
        d.str("openingDate") ?: "2027-01-01", d.str("valuationDate").blankToNull(), d.bool("archived"), d.lng("updatedAt"), d.bool("deleted"),
        iconKey = d.str("iconKey") ?: "wallet",
        colorIdx = d.lng("colorIdx").toInt(),
        isReserve = d.bool("isReserve"),
        capitalBucket = d.str("capitalBucket") ?: if (d.str("groupName") == "PROPERTY") "PROPERTY" else if (d.bool("isReserve")) "RESERVE" else "CASH",
    )

    private fun categoryGroupEntity(h: String, d: DocumentSnapshot) = CategoryGroupEntity(
        d.id, h, d.str("name") ?: "Группа", d.str("kind") ?: "EXPENSE",
        d.str("iconKey") ?: "folder", d.lng("colorIdx").toInt(), d.lng("sort").toInt(),
        d.bool("archived"), d.lng("updatedAt"), d.bool("deleted"),
    )

    private fun categoryEntity(h: String, d: DocumentSnapshot) = CategoryEntity(
        d.id, h, d.str("name") ?: "Категория", d.str("kind") ?: "EXPENSE", d.str("groupName") ?: "Прочее",
        d.str("icon") ?: "other", d.lng("color"), d.lng("container"), d.bool("archived"), d.lng("sort").toInt(), d.lng("updatedAt"), d.bool("deleted"),
        groupId = d.str("groupId").blankToNull(),
        iconKey = d.str("iconKey") ?: "star",
        colorIdx = d.lng("colorIdx").toInt(),
    )

    private fun operationEntity(h: String, d: DocumentSnapshot) = OperationEntity(
        d.id, h, d.str("type") ?: "EXPENSE", d.lng("amountKopecks"), d.str("direction").blankToNull(),
        d.str("categoryId").blankToNull(), d.str("accountId") ?: "", d.str("toAccountId").blankToNull(),
        d.str("memberId").blankToNull(), d.str("date") ?: "2027-01-01", d.str("comment") ?: "",
        d.str("source") ?: "IMPORT", d.str("status") ?: "POSTED", d.str("fingerprint").blankToNull(),
        d.str("altFingerprint").blankToNull(), d.str("plannedOccurrenceId").blankToNull(), d.lng("recordedAt"), d.lng("updatedAt"), d.bool("deleted"),
        isPenalty = d.bool("isPenalty"),
    )

    private fun limitEntity(h: String, d: DocumentSnapshot) = LimitEntity(
        d.id, h, d.str("categoryId") ?: "", d.str("yearMonth") ?: "2027-01", d.lng("limitKopecks"), d.lng("updatedAt"), d.bool("deleted"),
    )

    private fun plannedEntity(h: String, d: DocumentSnapshot) = PlannedEntity(
        d.id, h, d.str("categoryId") ?: "", d.lng("amountKopecks"), d.str("frequency") ?: "MONTHLY",
        d.str("accountId") ?: "", d.str("start") ?: "2027-01-01", d.str("end").blankToNull(), d.str("comment") ?: "",
        d.bool("autoPost"), d.bool("mandatory"), d.str("memberId").blankToNull(), d.lng("updatedAt"), d.bool("deleted"),
    )

    private fun occurrenceEntity(d: DocumentSnapshot): OccurrenceEntity {
        val amount = d.lng("amountKopecks")
        return OccurrenceEntity(
            d.id, d.str("plannedPaymentId") ?: "", d.str("due") ?: "2027-01-01", d.str("status") ?: "pending",
            if (amount < 0) null else amount, d.str("operationId").blankToNull(), d.bool("notified"), d.lng("updatedAt"),
        )
    }

    private fun ruleEntity(h: String, d: DocumentSnapshot) = RuleEntity(
        d.id, h, d.str("kind") ?: "MERCHANT", d.str("pattern") ?: "", d.str("categoryId") ?: "", d.lng("updatedAt"), d.bool("deleted"),
    )

    private fun excludedEntity(h: String, d: DocumentSnapshot) = ExcludedEntity(
        d.id, h, d.str("bank") ?: "", d.str("mask") ?: "", d.str("title") ?: "", d.lng("updatedAt"), d.bool("deleted"),
    )

    private fun snapshotEntity(h: String, d: DocumentSnapshot) = SnapshotEntity(
        d.id, h, d.str("date") ?: d.id, d.str("note") ?: "", d.lng("updatedAt"), d.bool("deleted"),
    )

    private fun linesOf(d: DocumentSnapshot): Map<String, Long> {
        val raw = d.get("lines") as? Map<*, *> ?: return emptyMap()
        return raw.mapNotNull { (key, value) ->
            val id = key as? String ?: return@mapNotNull null
            id to when (value) {
                is Long -> value
                is Int -> value.toLong()
                is Double -> value.toLong()
                else -> 0L
            }
        }.toMap()
    }

    private fun DocumentSnapshot.str(key: String) = getString(key)
    private fun DocumentSnapshot.lng(key: String) = getLong(key) ?: 0L
    private fun DocumentSnapshot.bool(key: String) = getBoolean(key) ?: false
    private fun String?.blankToNull() = this?.takeIf { it.isNotBlank() }

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnCompleteListener { task ->
            if (!cont.isActive) return@addOnCompleteListener
            if (task.isSuccessful) cont.resume(task.result)
            else cont.resumeWithException(task.exception ?: IllegalStateException("Firebase"))
        }
    }

    private companion object {
        const val TAG = "CloudSync"
    }
}
