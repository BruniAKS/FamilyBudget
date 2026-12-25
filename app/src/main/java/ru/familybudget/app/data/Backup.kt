package ru.familybudget.app.data

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: BudgetRepository,
    private val yandex: YandexDisk,
) {
    suspend fun create(): File {
        val data = repository.dumpAll()
        val dir = File(context.cacheDir, "export").apply { mkdirs() }
        val file = File(dir, "budget-backup.zip")
        ZipOutputStream(file.outputStream()).use { zip ->
            val photos = JSONArray()
            data.attachments.filter { !it.deleted }.forEach { row ->
                val source = File(row.path)
                if (!source.isFile) return@forEach
                val name = "receipts/${row.id}.jpg"
                zip.putNextEntry(ZipEntry(name))
                source.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
                photos.put(JSONObject().put("id", row.id).put("entry", name))
            }
            zip.putNextEntry(ZipEntry("backup.json"))
            zip.write(toJson(data, photos).toString().toByteArray())
            zip.closeEntry()
        }
        return file
    }

    suspend fun upload(file: File): String =
        yandex.upload(file.name, file.readBytes(), SettingsStore.BACKUP_FOLDER)

    suspend fun restore(uri: Uri) {
        val temp = File(context.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val out = File(temp, entry.name)
                    out.parentFile?.mkdirs()
                    if (!entry.isDirectory) out.outputStream().use { zip.copyTo(it) }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } ?: error("Не удалось прочитать файл")
        val json = JSONObject(File(temp, "backup.json").readText())
        val data = fromJson(json)
        val rewritten = data.attachments.map { row ->
            val entry = json.optJSONArray("photos")?.let { photos ->
                (0 until photos.length()).map { photos.getJSONObject(it) }.firstOrNull { it.getString("id") == row.id }?.optString("entry")
            }
            val source = entry?.let { File(temp, it) }?.takeIf { it.isFile }
            if (source == null) row
            else {
                val destDir = File(context.filesDir, "receipts/${row.operationId}").apply { mkdirs() }
                val dest = File(destDir, "${row.id}.jpg")
                source.copyTo(dest, overwrite = true)
                row.copy(path = dest.absolutePath)
            }
        }
        repository.restoreAll(data.copy(attachments = rewritten))
    }

    private fun toJson(data: BackupData, photos: JSONArray) = JSONObject()
        .put("version", 4)
        .put("createdAt", data.createdAt)
        .put("photos", photos)
        .put("meta", data.meta?.let { JSONObject().put("id", it.id).put("householdId", it.householdId).put("householdName", it.householdName).put("updatedAt", it.updatedAt) })
        .put("members", JSONArray(data.members.map { JSONObject().put("id", it.id).put("householdId", it.householdId).put("displayName", it.displayName).put("role", it.role).put("color", it.color).put("updatedAt", it.updatedAt).put("deleted", it.deleted) }))
        .put("accounts", JSONArray(data.accounts.map { accountJson(it) }))
        .put("categoryGroups", JSONArray(data.categoryGroups.map { groupJson(it) }))
        .put("categories", JSONArray(data.categories.map { categoryJson(it) }))
        .put("operations", JSONArray(data.operations.map { operationJson(it) }))
        .put("limits", JSONArray(data.limits.map { limitJson(it) }))
        .put("snapshots", JSONArray(data.snapshots.map { JSONObject().put("id", it.id).put("householdId", it.householdId).put("date", it.date).put("note", it.note).put("updatedAt", it.updatedAt).put("deleted", it.deleted) }))
        .put("lines", JSONArray(data.lines.map { JSONObject().put("snapshotId", it.snapshotId).put("accountId", it.accountId).put("balanceKopecks", it.balanceKopecks) }))
        .put("planned", JSONArray(data.planned.map { plannedJson(it) }))
        .put("occurrences", JSONArray(data.occurrences.map { occurrenceJson(it) }))
        .put("rules", JSONArray(data.rules.map { JSONObject().put("id", it.id).put("householdId", it.householdId).put("kind", it.kind).put("pattern", it.pattern).put("categoryId", it.categoryId).put("updatedAt", it.updatedAt).put("deleted", it.deleted) }))
        .put("excluded", JSONArray(data.excluded.map { JSONObject().put("key", it.key).put("householdId", it.householdId).put("bank", it.bank).put("mask", it.mask).put("title", it.title).put("updatedAt", it.updatedAt).put("deleted", it.deleted) }))
        .put("credits", JSONArray(data.credits.map { creditJson(it) }))
        .put("attachments", JSONArray(data.attachments.map { JSONObject().put("id", it.id).put("householdId", it.householdId).put("operationId", it.operationId).put("path", it.path).put("createdAt", it.createdAt).put("updatedAt", it.updatedAt).put("deleted", it.deleted) }))

    private fun fromJson(json: JSONObject): BackupData {
        fun arr(name: String) = json.optJSONArray(name) ?: JSONArray()
        return BackupData(
            version = json.optInt("version", 3),
            createdAt = json.optLong("createdAt"),
            meta = json.optJSONObject("meta")?.let { MetaEntity(it.optInt("id", 1), it.getString("householdId"), it.getString("householdName"), it.optLong("updatedAt")) },
            members = arr("members").objects().map { MemberEntity(it.getString("id"), it.getString("householdId"), it.getString("displayName"), it.getString("role"), it.optLong("color"), it.optLong("updatedAt"), it.optBoolean("deleted")) },
            accounts = arr("accounts").objects().map { accountOf(it) },
            categories = arr("categories").objects().map { categoryOf(it) },
            operations = arr("operations").objects().map { operationOf(it) },
            limits = arr("limits").objects().map { LimitEntity(it.getString("id"), it.getString("householdId"), it.getString("categoryId"), it.getString("yearMonth"), it.optLong("limitKopecks"), it.optLong("updatedAt"), it.optBoolean("deleted")) },
            snapshots = arr("snapshots").objects().map { SnapshotEntity(it.getString("id"), it.getString("householdId"), it.getString("date"), it.optString("note"), it.optLong("updatedAt"), it.optBoolean("deleted")) },
            lines = arr("lines").objects().map { SnapshotLineEntity(it.getString("snapshotId"), it.getString("accountId"), it.optLong("balanceKopecks")) },
            planned = arr("planned").objects().map { plannedOf(it) },
            occurrences = arr("occurrences").objects().map { OccurrenceEntity(it.getString("id"), it.getString("plannedPaymentId"), it.getString("due"), it.getString("status"), it.optLong("amountKopecks").takeIf { value -> it.has("amountKopecks") && !it.isNull("amountKopecks") }, it.optString("operationId").ifBlank { null }, it.optBoolean("notified"), it.optLong("updatedAt")) },
            rules = arr("rules").objects().map { RuleEntity(it.getString("id"), it.getString("householdId"), it.getString("kind"), it.getString("pattern"), it.getString("categoryId"), it.optLong("updatedAt"), it.optBoolean("deleted")) },
            excluded = arr("excluded").objects().map { ExcludedEntity(it.getString("key"), it.getString("householdId"), it.getString("bank"), it.getString("mask"), it.getString("title"), it.optLong("updatedAt"), it.optBoolean("deleted")) },
            credits = arr("credits").objects().map { creditOf(it) },
            attachments = arr("attachments").objects().map { AttachmentEntity(it.getString("id"), it.getString("householdId"), it.getString("operationId"), it.optString("path"), it.optLong("createdAt"), it.optLong("updatedAt"), it.optBoolean("deleted")) },
            categoryGroups = arr("categoryGroups").objects().map { groupOf(it) },
        )
    }

    private fun groupJson(it: CategoryGroupEntity) = JSONObject().put("id", it.id).put("householdId", it.householdId).put("name", it.name).put("kind", it.kind).put("iconKey", it.iconKey).put("colorIdx", it.colorIdx).put("sort", it.sort).put("archived", it.archived).put("updatedAt", it.updatedAt).put("deleted", it.deleted)
    private fun groupOf(it: JSONObject) = CategoryGroupEntity(it.getString("id"), it.getString("householdId"), it.getString("name"), it.optString("kind", "EXPENSE"), it.optString("iconKey", "folder").ifBlank { "folder" }, it.optInt("colorIdx"), it.optInt("sort"), it.optBoolean("archived"), it.optLong("updatedAt"), it.optBoolean("deleted"))

    private fun accountJson(it: AccountEntity) = JSONObject().put("id", it.id).put("householdId", it.householdId).put("name", it.name).put("groupName", it.groupName).put("bank", it.bank).put("mask", it.mask).put("currency", it.currency).put("openingBalanceKopecks", it.openingBalanceKopecks).put("openingDate", it.openingDate).put("valuationDate", it.valuationDate).put("archived", it.archived).put("updatedAt", it.updatedAt).put("deleted", it.deleted).put("showOnExpenses", it.showOnExpenses).put("sort", it.sort).put("iconKey", it.iconKey).put("colorIdx", it.colorIdx).put("isReserve", it.isReserve).put("capitalBucket", it.capitalBucket)
    private fun accountOf(it: JSONObject): AccountEntity {
        val group = it.getString("groupName")
        val reserveDefault = group == "RESERVE" || group == "INVESTMENTS" || group == "PROPERTY"
        return AccountEntity(it.getString("id"), it.getString("householdId"), it.getString("name"), group, it.optString("bank").ifBlank { null }, it.optString("mask").ifBlank { null }, it.optString("currency", "RUB"), it.optLong("openingBalanceKopecks"), it.getString("openingDate"), it.optString("valuationDate").ifBlank { null }, it.optBoolean("archived"), it.optLong("updatedAt"), it.optBoolean("deleted"), it.optBoolean("showOnExpenses", true), it.optInt("sort"), it.optString("iconKey", "wallet").ifBlank { "wallet" }, it.optInt("colorIdx"), if (it.has("isReserve") && !it.isNull("isReserve")) it.optBoolean("isReserve") else reserveDefault, it.optString("capitalBucket").ifBlank { when { group == "PROPERTY" -> "PROPERTY"; (if (it.has("isReserve") && !it.isNull("isReserve")) it.optBoolean("isReserve") else reserveDefault) -> "RESERVE"; else -> "CASH" } })
    }
    private fun categoryJson(it: CategoryEntity) = JSONObject().put("id", it.id).put("householdId", it.householdId).put("name", it.name).put("kind", it.kind).put("groupName", it.groupName).put("icon", it.icon).put("color", it.color).put("container", it.container).put("archived", it.archived).put("sort", it.sort).put("updatedAt", it.updatedAt).put("deleted", it.deleted).put("groupId", it.groupId).put("iconKey", it.iconKey).put("colorIdx", it.colorIdx)
    private fun categoryOf(it: JSONObject) = CategoryEntity(it.getString("id"), it.getString("householdId"), it.getString("name"), it.getString("kind"), it.optString("groupName"), it.optString("icon"), it.optLong("color"), it.optLong("container"), it.optBoolean("archived"), it.optInt("sort"), it.optLong("updatedAt"), it.optBoolean("deleted"), it.optString("groupId").ifBlank { null }, it.optString("iconKey", "star").ifBlank { "star" }, it.optInt("colorIdx"))
    private fun operationJson(it: OperationEntity) = JSONObject().put("id", it.id).put("householdId", it.householdId).put("type", it.type).put("amountKopecks", it.amountKopecks).put("direction", it.direction).put("categoryId", it.categoryId).put("accountId", it.accountId).put("toAccountId", it.toAccountId).put("memberId", it.memberId).put("date", it.date).put("comment", it.comment).put("source", it.source).put("status", it.status).put("fingerprint", it.fingerprint).put("altFingerprint", it.altFingerprint).put("plannedOccurrenceId", it.plannedOccurrenceId).put("recordedAt", it.recordedAt).put("updatedAt", it.updatedAt).put("deleted", it.deleted).put("linkedOperationId", it.linkedOperationId).put("creditId", it.creditId).put("principalKopecks", it.principalKopecks).put("isPenalty", it.isPenalty)
    private fun operationOf(it: JSONObject) = OperationEntity(it.getString("id"), it.getString("householdId"), it.getString("type"), it.optLong("amountKopecks"), it.optString("direction").ifBlank { null }, it.optString("categoryId").ifBlank { null }, it.getString("accountId"), it.optString("toAccountId").ifBlank { null }, it.optString("memberId").ifBlank { null }, it.getString("date"), it.optString("comment"), it.optString("source", "MANUAL"), it.optString("status", "POSTED"), it.optString("fingerprint").ifBlank { null }, it.optString("altFingerprint").ifBlank { null }, it.optString("plannedOccurrenceId").ifBlank { null }, it.optLong("recordedAt"), it.optLong("updatedAt"), it.optBoolean("deleted"), it.optString("linkedOperationId").ifBlank { null }, it.optString("creditId").ifBlank { null }, if (it.has("principalKopecks") && !it.isNull("principalKopecks")) it.optLong("principalKopecks") else null, it.optBoolean("isPenalty", false))
    private fun limitJson(it: LimitEntity) = JSONObject().put("id", it.id).put("householdId", it.householdId).put("categoryId", it.categoryId).put("yearMonth", it.yearMonth).put("limitKopecks", it.limitKopecks).put("updatedAt", it.updatedAt).put("deleted", it.deleted)
    private fun plannedJson(it: PlannedEntity) = JSONObject().put("id", it.id).put("householdId", it.householdId).put("categoryId", it.categoryId).put("amountKopecks", it.amountKopecks).put("frequency", it.frequency).put("accountId", it.accountId).put("start", it.start).put("end", it.end).put("comment", it.comment).put("autoPost", it.autoPost).put("mandatory", it.mandatory).put("memberId", it.memberId).put("updatedAt", it.updatedAt).put("deleted", it.deleted)
    private fun plannedOf(it: JSONObject) = PlannedEntity(it.getString("id"), it.getString("householdId"), it.getString("categoryId"), it.optLong("amountKopecks"), it.getString("frequency"), it.getString("accountId"), it.getString("start"), it.optString("end").ifBlank { null }, it.optString("comment"), it.optBoolean("autoPost"), it.optBoolean("mandatory"), it.optString("memberId").ifBlank { null }, it.optLong("updatedAt"), it.optBoolean("deleted"))
    private fun occurrenceJson(it: OccurrenceEntity) = JSONObject().put("id", it.id).put("plannedPaymentId", it.plannedPaymentId).put("due", it.due).put("status", it.status).put("amountKopecks", it.amountKopecks).put("operationId", it.operationId).put("notified", it.notified).put("updatedAt", it.updatedAt)
    private fun creditJson(it: CreditEntity) = JSONObject().put("id", it.id).put("householdId", it.householdId).put("name", it.name).put("accountId", it.accountId).put("principalKopecks", it.principalKopecks).put("annualRateBp", it.annualRateBp).put("startDate", it.startDate).put("termMonths", it.termMonths).put("paymentKopecks", it.paymentKopecks).put("paymentDay", it.paymentDay).put("comment", it.comment).put("closed", it.closed).put("updatedAt", it.updatedAt).put("deleted", it.deleted)
    private fun creditOf(it: JSONObject) = CreditEntity(it.getString("id"), it.getString("householdId"), it.getString("name"), it.getString("accountId"), it.optLong("principalKopecks"), it.optInt("annualRateBp"), it.getString("startDate"), it.optInt("termMonths"), it.optLong("paymentKopecks"), it.optInt("paymentDay"), it.optString("comment"), it.optBoolean("closed"), it.optLong("updatedAt"), it.optBoolean("deleted"))

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
}
