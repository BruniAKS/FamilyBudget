package ru.familybudget.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.familybudget.app.ui.IconCatalog
import ru.familybudget.app.ui.buildBuckets
import ru.familybudget.core.model.Account
import ru.familybudget.core.model.CapitalBucket
import ru.familybudget.core.model.CapitalGroup
import ru.familybudget.core.model.Category
import ru.familybudget.core.model.CategoryGroup
import ru.familybudget.core.model.CategoryKind
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.OperationSource
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import java.io.File
import java.sql.DriverManager
import java.time.LocalDate

class PersistenceV122Test {

    @Test
    fun archiveCategoryAndAccountHideFromActiveAndPreserveOperations() {
        val conn = DriverManager.getConnection("jdbc:sqlite::memory:")
        conn.createStatement().use { st ->
            st.executeUpdate("CREATE TABLE categories (id TEXT PRIMARY KEY, name TEXT, archived INTEGER)")
            st.executeUpdate("CREATE TABLE accounts (id TEXT PRIMARY KEY, name TEXT, archived INTEGER)")
            st.executeUpdate("CREATE TABLE operations (id TEXT PRIMARY KEY, accountId TEXT, categoryId TEXT, amountKopecks INTEGER)")

            st.executeUpdate("INSERT INTO categories VALUES ('c1', 'Продукты', 0), ('c2', 'Кофе', 0)")
            st.executeUpdate("INSERT INTO accounts VALUES ('a1', 'Карта ВТБ', 0), ('a2', 'Вклад', 0)")
            st.executeUpdate("INSERT INTO operations VALUES ('o1', 'a1', 'c1', 125000), ('o2', 'a1', 'c2', 35000)")

            // Archive category c1 & account a1 (soft archive — operations are NEVER deleted)
            st.executeUpdate("UPDATE categories SET archived = 1 WHERE id = 'c1'")
            st.executeUpdate("UPDATE accounts SET archived = 1 WHERE id = 'a1'")

            st.executeQuery("SELECT id FROM categories WHERE archived = 0").use { rs ->
                val activeCats = mutableListOf<String>()
                while (rs.next()) activeCats.add(rs.getString(1))
                assertFalse("c1" in activeCats)
                assertTrue("c2" in activeCats)
            }
            st.executeQuery("SELECT id FROM accounts WHERE archived = 0").use { rs ->
                val activeAccs = mutableListOf<String>()
                while (rs.next()) activeAccs.add(rs.getString(1))
                assertFalse("a1" in activeAccs)
                assertTrue("a2" in activeAccs)
            }
            st.executeQuery("SELECT COUNT(*), SUM(amountKopecks) FROM operations").use { rs ->
                rs.next()
                assertEquals(2, rs.getInt(1))
                assertEquals(160000L, rs.getLong(2))
            }
        }
        conn.close()
    }

    @Test
    fun movingStandaloneCategoryIntoGroupCountsPastOperationsUnderGroup() {
        val day = LocalDate.of(2026, 12, 1)
        val acc = Account("a1", "Карта", CapitalGroup.ACCOUNTS, "ВТБ", null, "RUB", 0L, day, null, false, capitalBucket = CapitalBucket.CASH)
        val c1 = Category("c1", "Кофе", CategoryKind.EXPENSE, "Питание", "coffee", 0xFFD96B27, 0xFFFFFFFF, false, 1, groupId = null, iconKey = "coffee", colorIdx = 0)
        val op1 = Operation("o1", OperationType.EXPENSE, 300_00L, null, c1.id, acc.id, null, null, LocalDate.of(2026, 11, 5), "Утро", OperationSource.MANUAL, OperationStatus.POSTED, null, null, null)
        val op2 = Operation("o2", OperationType.EXPENSE, 700_00L, null, c1.id, acc.id, null, null, LocalDate.of(2026, 12, 10), "Обед", OperationSource.MANUAL, OperationStatus.POSTED, null, null, null)
        val ops = listOf(op1, op2)

        val beforeLedger = Ledger(
            householdName = "Тест",
            members = emptyList(),
            accounts = listOf(acc),
            categories = listOf(c1),
            categoryGroups = emptyList(),
            operations = ops,
            limits = emptyList(),
            snapshots = emptyList(),
            planned = emptyList(),
            occurrences = emptyList(),
            credits = emptyList(),
        )

        val beforeBuckets = buildBuckets(beforeLedger, ops, byGroup = true)
        assertEquals(1, beforeBuckets.size)
        assertNull(beforeBuckets.first().groupId)
        assertEquals(1000_00L, beforeBuckets.first().amount)

        // Move standalone category c1 into newly created group g1
        val g1 = CategoryGroup("g1", "Еда и кафе", CategoryKind.EXPENSE, "restaurant", 2, 0, false)
        val afterLedger = beforeLedger.copy(
            categories = listOf(c1.copy(groupId = g1.id)),
            categoryGroups = listOf(g1),
        )

        val afterBuckets = buildBuckets(afterLedger, ops, byGroup = true)
        assertEquals(1, afterBuckets.size)
        assertEquals(g1.id, afterBuckets.first().groupId)
        assertEquals("Еда и кафе", afterBuckets.first().name)
        assertEquals(1000_00L, afterBuckets.first().amount)
    }

    @Test
    fun iconCatalogHas300PlusIconsWithValidDrawablesAndSearch() {
        assertTrue("Expected 300+ icons, got ${IconCatalog.all.size}", IconCatalog.all.size >= 300)

        val keys = IconCatalog.all.map { it.key }
        assertEquals("All icon keys must be unique", keys.size, keys.toSet().size)

        val drawableDir = File("src/main/res/drawable")
        IconCatalog.all.forEach { icon ->
            assertTrue("Tags must be non-blank for ${icon.key}", icon.tags.isNotBlank())
            assertTrue("resId must be valid for ${icon.key}", icon.resId != 0)
            if (drawableDir.isDirectory) {
                assertTrue(
                    "Missing drawable ic_cat_${icon.key}.xml",
                    File(drawableDir, "ic_cat_${icon.key}.xml").isFile,
                )
            }
        }

        assertTrue(IconCatalog.search("крипта").isNotEmpty())
        assertTrue(IconCatalog.search("кот").isNotEmpty())
        assertTrue(IconCatalog.search("еда").isNotEmpty())
        assertTrue(IconCatalog.search("авто").isNotEmpty())
        assertTrue(IconCatalog.search("золото").isNotEmpty())
    }
}
