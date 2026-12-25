package ru.familybudget.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val id: Int = 1,
    val householdId: String,
    val householdName: String,
    val updatedAt: Long,
)

@Entity(tableName = "members")
data class MemberEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val displayName: String,
    val role: String,
    val color: Long,
    val updatedAt: Long,
    val deleted: Boolean,
)

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val name: String,
    val groupName: String,
    val bank: String?,
    val mask: String?,
    val currency: String,
    val openingBalanceKopecks: Long,
    val openingDate: String,
    val valuationDate: String?,
    val archived: Boolean,
    val updatedAt: Long,
    val deleted: Boolean,
    val showOnExpenses: Boolean = true,
    val sort: Int = 0,
    val iconKey: String = "wallet",
    val colorIdx: Int = 0,
    val isReserve: Boolean = false,
    val capitalBucket: String = "CASH",
)

@Entity(tableName = "category_groups")
data class CategoryGroupEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val name: String,
    val kind: String,
    val iconKey: String = "folder",
    val colorIdx: Int = 0,
    val sort: Int = 0,
    val archived: Boolean = false,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val name: String,
    val kind: String,
    val groupName: String,
    val icon: String,
    val color: Long,
    val container: Long,
    val archived: Boolean,
    val sort: Int,
    val updatedAt: Long,
    val deleted: Boolean,
    val groupId: String? = null,
    val iconKey: String = "star",
    val colorIdx: Int = 0,
)

@Entity(
    tableName = "operations",
    indices = [
        Index("date"),
        Index(value = ["fingerprint"], unique = true),
    ],
)
data class OperationEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val type: String,
    val amountKopecks: Long,
    val direction: String?,
    val categoryId: String?,
    val accountId: String,
    val toAccountId: String?,
    val memberId: String?,
    val date: String,
    val comment: String,
    val source: String,
    val status: String,
    val fingerprint: String?,
    val altFingerprint: String?,
    val plannedOccurrenceId: String?,
    /** Момент операции, миллисекунды. 0 — у старых строк, показываем полдень этой даты. */
    val recordedAt: Long = 0L,
    val updatedAt: Long,
    val deleted: Boolean,
    val linkedOperationId: String? = null,
    val creditId: String? = null,
    val principalKopecks: Long? = null,
    val isPenalty: Boolean = false,
)

@Entity(tableName = "limits")
data class LimitEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    /** Идентификатор категории либо "group:<groupId>" для бюджета группы. */
    val categoryId: String,
    val yearMonth: String,
    val limitKopecks: Long,
    val updatedAt: Long,
    val deleted: Boolean,
)

@Entity(tableName = "snapshots")
data class SnapshotEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val date: String,
    val note: String,
    val updatedAt: Long,
    val deleted: Boolean,
)

@Entity(tableName = "snapshot_lines", primaryKeys = ["snapshotId", "accountId"])
data class SnapshotLineEntity(
    val snapshotId: String,
    val accountId: String,
    val balanceKopecks: Long,
)

@Entity(tableName = "planned")
data class PlannedEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val categoryId: String,
    val amountKopecks: Long,
    val frequency: String,
    val accountId: String,
    val start: String,
    val end: String?,
    val comment: String,
    val autoPost: Boolean,
    val mandatory: Boolean,
    val memberId: String?,
    val updatedAt: Long,
    val deleted: Boolean,
)

@Entity(tableName = "occurrences", indices = [Index("due"), Index("plannedPaymentId")])
data class OccurrenceEntity(
    @PrimaryKey val id: String,
    val plannedPaymentId: String,
    val due: String,
    val status: String,
    val amountKopecks: Long?,
    val operationId: String?,
    val notified: Boolean,
    val updatedAt: Long,
)

@Entity(tableName = "rules")
data class RuleEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val kind: String,
    val pattern: String,
    val categoryId: String,
    val updatedAt: Long,
    val deleted: Boolean,
)

@Entity(tableName = "credits")
data class CreditEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val name: String,
    val accountId: String,
    val principalKopecks: Long,
    val annualRateBp: Int,
    val startDate: String,
    val termMonths: Int,
    val paymentKopecks: Long,
    val paymentDay: Int,
    val comment: String,
    val closed: Boolean,
    val updatedAt: Long,
    val deleted: Boolean,
)

@Entity(tableName = "attachments", indices = [Index("operationId")])
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val operationId: String,
    val path: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deleted: Boolean,
)

@Entity(tableName = "excluded")
data class ExcludedEntity(
    @PrimaryKey val key: String,
    val householdId: String,
    val bank: String,
    val mask: String,
    val title: String,
    val updatedAt: Long,
    val deleted: Boolean,
)

@Dao
interface BudgetDao {
    @Query("SELECT COUNT(*) FROM categories")
    suspend fun categoryCount(): Int

    @Query("SELECT COUNT(*) FROM operations WHERE deleted = 0 AND source != 'seed'")
    suspend fun userOperationCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeta(entity: MetaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMembers(entities: List<MemberEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(entities: List<AccountEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(entities: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOperation(entity: OperationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLimit(entity: LimitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(entity: SnapshotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLines(entities: List<SnapshotLineEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlanned(entity: PlannedEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOccurrences(entities: List<OccurrenceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(entity: RuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExcluded(entity: ExcludedEntity)

    @Query("SELECT * FROM meta WHERE id = 1")
    fun observeMeta(): Flow<List<MetaEntity>>

    @Query("SELECT * FROM members WHERE deleted = 0")
    fun observeMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM accounts WHERE deleted = 0 ORDER BY name")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM categories WHERE deleted = 0 ORDER BY sort, name")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM category_groups WHERE deleted = 0 ORDER BY sort, name")
    fun observeCategoryGroups(): Flow<List<CategoryGroupEntity>>

    @Query("SELECT * FROM operations WHERE deleted = 0")
    fun observeOperations(): Flow<List<OperationEntity>>

    @Query("SELECT * FROM limits WHERE deleted = 0")
    fun observeLimits(): Flow<List<LimitEntity>>

    @Query("SELECT * FROM snapshots WHERE deleted = 0")
    fun observeSnapshots(): Flow<List<SnapshotEntity>>

    @Query("SELECT * FROM snapshot_lines")
    fun observeLines(): Flow<List<SnapshotLineEntity>>

    @Query("SELECT * FROM planned WHERE deleted = 0")
    fun observePlanned(): Flow<List<PlannedEntity>>

    @Query("SELECT * FROM occurrences")
    fun observeOccurrences(): Flow<List<OccurrenceEntity>>

    @Query("SELECT * FROM rules WHERE deleted = 0")
    fun observeRules(): Flow<List<RuleEntity>>

    @Query("SELECT * FROM excluded WHERE deleted = 0")
    fun observeExcluded(): Flow<List<ExcludedEntity>>

    @Query("SELECT * FROM meta WHERE id = 1")
    suspend fun meta(): MetaEntity?

    @Query("SELECT * FROM operations WHERE id = :id")
    suspend fun operation(id: String): OperationEntity?

    @Query("SELECT * FROM operations WHERE deleted = 0")
    suspend fun operations(): List<OperationEntity>

    @Query("SELECT fingerprint FROM operations WHERE fingerprint IS NOT NULL AND deleted = 0 UNION SELECT altFingerprint FROM operations WHERE altFingerprint IS NOT NULL AND deleted = 0")
    suspend fun fingerprints(): List<String>

    @Query("SELECT * FROM accounts WHERE deleted = 0")
    suspend fun accounts(): List<AccountEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun category(id: String): CategoryEntity?

    @Query("SELECT * FROM category_groups")
    suspend fun categoryGroupsAll(): List<CategoryGroupEntity>

    @Query("SELECT * FROM category_groups WHERE id = :id")
    suspend fun categoryGroup(id: String): CategoryGroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategoryGroups(items: List<CategoryGroupEntity>)

    @Query("DELETE FROM category_groups")
    suspend fun deleteAllCategoryGroups()

    @Query("SELECT * FROM planned WHERE id = :id")
    suspend fun planned(id: String): PlannedEntity?

    @Query("SELECT * FROM planned WHERE deleted = 0")
    suspend fun plannedAll(): List<PlannedEntity>

    @Query("SELECT * FROM occurrences WHERE id = :id")
    suspend fun occurrence(id: String): OccurrenceEntity?

    @Query("SELECT * FROM occurrences WHERE plannedPaymentId = :id")
    suspend fun occurrencesOf(id: String): List<OccurrenceEntity>

    @Query("DELETE FROM occurrences WHERE plannedPaymentId = :id AND LOWER(status) = 'pending'")
    suspend fun deletePending(id: String)

    @Query("DELETE FROM snapshot_lines WHERE snapshotId = :id")
    suspend fun deleteLines(id: String)

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun account(id: String): AccountEntity?

    @Query("SELECT * FROM members WHERE deleted = 0")
    suspend fun members(): List<MemberEntity>

    @Query("SELECT * FROM excluded WHERE deleted = 0")
    suspend fun excluded(): List<ExcludedEntity>

    @Query("SELECT * FROM rules WHERE deleted = 0")
    suspend fun rules(): List<RuleEntity>

    @Query("SELECT * FROM limits WHERE deleted = 0 AND yearMonth = :month")
    suspend fun limitsFor(month: String): List<LimitEntity>

    @Query("SELECT * FROM categories")
    suspend fun categoriesAll(): List<CategoryEntity>

    @Query("SELECT * FROM limits")
    suspend fun limitsAll(): List<LimitEntity>

    @Query("SELECT * FROM occurrences")
    suspend fun occurrencesAll(): List<OccurrenceEntity>

    @Query("SELECT * FROM snapshots")
    suspend fun snapshotsAll(): List<SnapshotEntity>

    @Query("SELECT * FROM snapshot_lines")
    suspend fun linesAll(): List<SnapshotLineEntity>

    @Query("SELECT * FROM credits WHERE deleted = 0")
    fun observeCredits(): Flow<List<CreditEntity>>

    @Query("SELECT * FROM credits WHERE deleted = 0")
    suspend fun credits(): List<CreditEntity>

    @Query("SELECT * FROM credits WHERE id = :id")
    suspend fun credit(id: String): CreditEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCredit(entity: CreditEntity)

    @Query("SELECT * FROM attachments WHERE deleted = 0")
    fun observeAttachments(): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE operationId = :operationId AND deleted = 0")
    suspend fun attachmentsFor(operationId: String): List<AttachmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachment(entity: AttachmentEntity)

    @Query("SELECT * FROM attachments WHERE id = :id")
    suspend fun attachment(id: String): AttachmentEntity?

    @Query("SELECT * FROM accounts")
    suspend fun accountsEvery(): List<AccountEntity>

    @Query("SELECT * FROM operations")
    suspend fun operationsEvery(): List<OperationEntity>

    @Query("SELECT * FROM members")
    suspend fun membersEvery(): List<MemberEntity>

    @Query("SELECT * FROM planned")
    suspend fun plannedEvery(): List<PlannedEntity>

    @Query("SELECT * FROM rules")
    suspend fun rulesEvery(): List<RuleEntity>

    @Query("SELECT * FROM excluded")
    suspend fun excludedEvery(): List<ExcludedEntity>

    @Query("SELECT * FROM credits")
    suspend fun creditsEvery(): List<CreditEntity>

    @Query("SELECT * FROM attachments")
    suspend fun attachmentsEvery(): List<AttachmentEntity>

    @Query("DELETE FROM meta")
    suspend fun clearMeta()

    @Query("DELETE FROM members")
    suspend fun clearMembers()

    @Query("DELETE FROM accounts")
    suspend fun clearAccounts()

    @Query("DELETE FROM categories")
    suspend fun clearCategories()

    @Query("DELETE FROM operations")
    suspend fun clearOperations()

    @Query("DELETE FROM limits")
    suspend fun clearLimits()

    @Query("DELETE FROM snapshots")
    suspend fun clearSnapshots()

    @Query("DELETE FROM snapshot_lines")
    suspend fun clearLines()

    @Query("DELETE FROM planned")
    suspend fun clearPlanned()

    @Query("DELETE FROM occurrences")
    suspend fun clearOccurrences()

    @Query("DELETE FROM rules")
    suspend fun clearRules()

    @Query("DELETE FROM excluded")
    suspend fun clearExcluded()

    @Query("DELETE FROM credits")
    suspend fun clearCredits()

    @Query("DELETE FROM attachments")
    suspend fun clearAttachments()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCredits(entities: List<CreditEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachments(entities: List<AttachmentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOperations(entities: List<OperationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLimits(entities: List<LimitEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshots(entities: List<SnapshotEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlannedAll(entities: List<PlannedEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRules(entities: List<RuleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExcludedAll(entities: List<ExcludedEntity>)
}

@Database(
    entities = [
        MetaEntity::class,
        MemberEntity::class,
        AccountEntity::class,
        CategoryEntity::class,
        CategoryGroupEntity::class,
        OperationEntity::class,
        LimitEntity::class,
        SnapshotEntity::class,
        SnapshotLineEntity::class,
        PlannedEntity::class,
        OccurrenceEntity::class,
        RuleEntity::class,
        ExcludedEntity::class,
        CreditEntity::class,
        AttachmentEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): BudgetDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE operations ADD COLUMN recordedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE operations SET recordedAt = updatedAt WHERE updatedAt > 1000000000000")
            }
        }

        val MIGRATION_2_3_SQL = listOf(
            "ALTER TABLE accounts ADD COLUMN showOnExpenses INTEGER NOT NULL DEFAULT 1",
            "UPDATE accounts SET showOnExpenses = 0 WHERE groupName IN ('INVESTMENTS','PROPERTY')",
            "ALTER TABLE accounts ADD COLUMN sort INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE operations ADD COLUMN linkedOperationId TEXT",
            "ALTER TABLE operations ADD COLUMN creditId TEXT",
            "ALTER TABLE operations ADD COLUMN principalKopecks INTEGER",
            "CREATE TABLE IF NOT EXISTS `credits` (`id` TEXT NOT NULL, `householdId` TEXT NOT NULL, `name` TEXT NOT NULL, `accountId` TEXT NOT NULL, `principalKopecks` INTEGER NOT NULL, `annualRateBp` INTEGER NOT NULL, `startDate` TEXT NOT NULL, `termMonths` INTEGER NOT NULL, `paymentKopecks` INTEGER NOT NULL, `paymentDay` INTEGER NOT NULL, `comment` TEXT NOT NULL, `closed` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `attachments` (`id` TEXT NOT NULL, `householdId` TEXT NOT NULL, `operationId` TEXT NOT NULL, `path` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_attachments_operationId` ON `attachments` (`operationId`)",
            "UPDATE categories SET name = 'Платежи по кредиту' WHERE id = 'cat_credit'",
            "UPDATE categories SET name = 'Прочие' WHERE id = 'cat_other_income'",
        )

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_2_3_SQL.forEach { db.execSQL(it) }
            }
        }

        val MIGRATION_3_4_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS category_groups (id TEXT NOT NULL PRIMARY KEY, householdId TEXT NOT NULL, name TEXT NOT NULL, kind TEXT NOT NULL, iconKey TEXT NOT NULL DEFAULT 'folder', colorIdx INTEGER NOT NULL DEFAULT 0, sort INTEGER NOT NULL DEFAULT 0, archived INTEGER NOT NULL DEFAULT 0, updatedAt INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0)",
            "ALTER TABLE categories ADD COLUMN groupId TEXT",
            "ALTER TABLE categories ADD COLUMN iconKey TEXT NOT NULL DEFAULT 'star'",
            "ALTER TABLE categories ADD COLUMN colorIdx INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE accounts ADD COLUMN iconKey TEXT NOT NULL DEFAULT 'wallet'",
            "ALTER TABLE accounts ADD COLUMN colorIdx INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE accounts ADD COLUMN isReserve INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE operations ADD COLUMN isPenalty INTEGER NOT NULL DEFAULT 0",
            "UPDATE accounts SET isReserve = 1 WHERE groupName IN ('RESERVE', 'INVESTMENTS', 'PROPERTY')",
        )

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_3_4_SQL.forEach { db.execSQL(it) }
            }
        }

        val MIGRATION_4_5_SQL: List<String> = listOf(
            "ALTER TABLE accounts ADD COLUMN capitalBucket TEXT NOT NULL DEFAULT 'CASH'",
            "UPDATE accounts SET capitalBucket = 'PROPERTY', isReserve = 1 WHERE groupName = 'PROPERTY'",
            "UPDATE accounts SET capitalBucket = 'RESERVE', isReserve = 1 WHERE groupName != 'PROPERTY' AND (isReserve = 1 OR groupName IN ('RESERVE', 'INVESTMENTS'))",
            "UPDATE accounts SET capitalBucket = 'CASH', isReserve = 0 WHERE capitalBucket NOT IN ('PROPERTY', 'RESERVE')",
        )

        private val KNOWN_CATEGORY_VISUALS: Map<String, Pair<String, Int>> = mapOf(
            "cat_food" to ("cart" to 0),
            "cat_home" to ("home" to 2),
            "cat_telecom" to ("phone" to 4),
            "cat_auto" to ("car" to 1),
            "cat_kids" to ("child" to 6),
            "cat_health" to ("medkit" to 3),
            "cat_pets" to ("paw" to 5),
            "cat_credit" to ("percent" to 7),
            "cat_tax" to ("receipt" to 1),
            "cat_travel" to ("beach" to 3),
            "cat_fun" to ("movie" to 6),
            "cat_hobby" to ("palette" to 5),
            "cat_gifts" to ("gift" to 6),
            "cat_clothes" to ("shirt" to 4),
            "cat_unplanned" to ("bolt" to 7),
            "cat_work" to ("briefcase" to 2),
            "cat_other" to ("grid" to 0),
            "cat_salary" to ("salary" to 2),
            "cat_bonus" to ("bonus" to 1),
            "cat_invest_withdraw" to ("chart_up" to 3),
            "cat_savings" to ("piggy" to 4),
            "cat_refund" to ("refund" to 5),
            "cat_business" to ("business" to 4),
            "cat_gift_income" to ("gift" to 6),
            "cat_credit_income" to ("percent" to 7),
            "cat_interest" to ("dividend" to 3),
            "cat_other_income" to ("transfer_in" to 0),
        )

        fun resolveCategoryVisual(
            id: String,
            name: String,
            legacyIcon: String,
            currentIconKey: String,
            currentColorIdx: Int,
        ): Pair<String, Int> {
            val needsIcon = currentIconKey.isBlank() || currentIconKey == "star"
            val needsColor = currentColorIdx == 0
            if (!needsIcon && !needsColor) return currentIconKey to currentColorIdx

            val known = KNOWN_CATEGORY_VISUALS[id]
            val n = name.lowercase()
            val l = legacyIcon.lowercase()
            val inferredIcon = known?.first ?: when {
                "продукт" in n || "питан" in n || "еда" in n || l == "food" -> "cart"
                "кафе" in n || "ресторан" in n || "кофе" in n -> "restaurant"
                "жиль" in n || "жкх" in n || "дом" in n || "кварт" in n || "аренд" in n || l == "home" -> "home"
                "ремонт" in n -> "wrench"
                "связ" in n || "телефон" in n || "интернет" in n || l == "phone" -> "phone"
                "авто" in n || "бензин" in n || "азс" in n || "транспорт" in n || l == "car" -> "car"
                "такси" in n -> "taxi"
                "дет" in n || "школ" in n || "сад" in n || l == "child" -> "child"
                "здоров" in n || "аптек" in n || "врач" in n || "мед" in n || l == "health" -> "medkit"
                "животн" in n || "питом" in n || "кот" in n || "собак" in n || l == "pets" -> "paw"
                "кредит" in n || "ипотек" in n || "займ" in n || "долг" in n || l == "credit" || l == "loan" -> "percent"
                "налог" in n || "штраф" in n || "помощ" in n || l == "tax" -> "receipt"
                "отдых" in n || "отпуск" in n || "путеш" in n || "отел" in n || l == "travel" -> "beach"
                "развлеч" in n || "кино" in n || "театр" in n || l == "fun" -> "movie"
                "хобби" in n || "спорт" in n || "фитнес" in n || l == "hobby" -> "palette"
                "подар" in n || "цвет" in n || l == "gift" -> "gift"
                "одежд" in n || "обув" in n || "покуп" in n || l == "clothes" -> "shirt"
                "внеплан" in n || l == "alert" -> "bolt"
                "работ" in n || "офис" in n || l == "work" -> "briefcase"
                "зарплат" in n || "оклад" in n || l == "salary" -> "salary"
                "прем" in n || "бонус" in n || l == "bonus" -> "bonus"
                "инвест" in n || "брокер" in n || "акц" in n || l == "invest" -> "chart_up"
                "сбереж" in n || "вклад" in n || "депозит" in n || l == "savings" -> "piggy"
                "возврат" in n || "кэшбэк" in n || "кешбэк" in n || l == "refund" -> "refund"
                "бизнес" in n || l == "business" -> "business"
                "процент" in n || "дивиденд" in n || l == "interest" -> "dividend"
                "проч" in n || "разн" in n || l == "other" -> "grid"
                l == "income" -> "transfer_in"
                else -> "tag"
            }
            val inferredColor = known?.second ?: ((name.trim().lowercase().hashCode() and 0x7fffffff) % 8)
            return (if (needsIcon) inferredIcon else currentIconKey) to (if (needsColor) inferredColor else currentColorIdx)
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_4_5_SQL.forEach { db.execSQL(it) }
                val updates = mutableListOf<Triple<String, String, Int>>()
                db.query("SELECT id, name, icon, iconKey, colorIdx FROM categories").use { c ->
                    while (c.moveToNext()) {
                        val id = c.getString(0)
                        val name = c.getString(1) ?: ""
                        val legacyIcon = c.getString(2) ?: ""
                        val curIcon = c.getString(3) ?: "star"
                        val curColor = c.getInt(4)
                        val (newIcon, newColor) = resolveCategoryVisual(id, name, legacyIcon, curIcon, curColor)
                        if (newIcon != curIcon || newColor != curColor) {
                            updates += Triple(id, newIcon, newColor)
                        }
                    }
                }
                updates.forEach { (id, newIcon, newColor) ->
                    db.execSQL(
                        "UPDATE categories SET iconKey = ?, colorIdx = ? WHERE id = ?",
                        arrayOf<Any>(newIcon, newColor, id),
                    )
                }
                val groupUpdates = mutableListOf<Triple<String, String, Int>>()
                db.query("SELECT id, name, iconKey, colorIdx FROM category_groups").use { c ->
                    while (c.moveToNext()) {
                        val id = c.getString(0)
                        val name = c.getString(1) ?: ""
                        val curIcon = c.getString(2) ?: "folder"
                        val curColor = c.getInt(3)
                        if (curIcon.isBlank() || curIcon == "star" || curColor == 0) {
                            val (newIcon, newColor) = resolveCategoryVisual(id, name, "", if (curIcon == "folder") "folder" else curIcon, curColor)
                            val finalIcon = if (curIcon.isBlank() || curIcon == "star") "folder" else newIcon
                            if (finalIcon != curIcon || newColor != curColor) {
                                groupUpdates += Triple(id, finalIcon, newColor)
                            }
                        }
                    }
                }
                groupUpdates.forEach { (id, newIcon, newColor) ->
                    db.execSQL(
                        "UPDATE category_groups SET iconKey = ?, colorIdx = ? WHERE id = ?",
                        arrayOf<Any>(newIcon, newColor, id),
                    )
                }
            }
        }
    }
}
