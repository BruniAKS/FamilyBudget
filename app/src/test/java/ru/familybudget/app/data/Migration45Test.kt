package ru.familybudget.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.DriverManager

class Migration45Test {
    @Test fun v4DatabaseMigratesCapitalBucketsAndRestoresCategoryVisuals() {
        val connection = DriverManager.getConnection("jdbc:sqlite::memory:")
        connection.createStatement().use { st ->
            st.executeUpdate(
                """CREATE TABLE accounts (
                    id TEXT NOT NULL PRIMARY KEY,
                    householdId TEXT NOT NULL,
                    name TEXT NOT NULL,
                    groupName TEXT NOT NULL,
                    bank TEXT,
                    mask TEXT,
                    currency TEXT NOT NULL,
                    openingBalanceKopecks INTEGER NOT NULL,
                    openingDate TEXT NOT NULL,
                    valuationDate TEXT,
                    archived INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL,
                    deleted INTEGER NOT NULL,
                    showOnExpenses INTEGER NOT NULL DEFAULT 1,
                    sort INTEGER NOT NULL DEFAULT 0,
                    iconKey TEXT NOT NULL DEFAULT 'wallet',
                    colorIdx INTEGER NOT NULL DEFAULT 0,
                    isReserve INTEGER NOT NULL DEFAULT 0
                )""",
            )
            st.executeUpdate(
                """CREATE TABLE categories (
                    id TEXT NOT NULL PRIMARY KEY,
                    householdId TEXT NOT NULL,
                    name TEXT NOT NULL,
                    kind TEXT NOT NULL,
                    groupName TEXT NOT NULL,
                    icon TEXT NOT NULL,
                    color INTEGER NOT NULL,
                    container INTEGER NOT NULL,
                    archived INTEGER NOT NULL,
                    sort INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL,
                    deleted INTEGER NOT NULL,
                    groupId TEXT,
                    iconKey TEXT NOT NULL DEFAULT 'star',
                    colorIdx INTEGER NOT NULL DEFAULT 0
                )""",
            )
            st.executeUpdate(
                """CREATE TABLE category_groups (
                    id TEXT NOT NULL PRIMARY KEY,
                    householdId TEXT NOT NULL,
                    name TEXT NOT NULL,
                    kind TEXT NOT NULL,
                    iconKey TEXT NOT NULL DEFAULT 'folder',
                    colorIdx INTEGER NOT NULL DEFAULT 0,
                    sort INTEGER NOT NULL DEFAULT 0,
                    archived INTEGER NOT NULL DEFAULT 0,
                    updatedAt INTEGER NOT NULL,
                    deleted INTEGER NOT NULL DEFAULT 0
                )""",
            )

            // Seed v4 accounts
            fun insAcc(id: String, name: String, groupName: String, isReserve: Int, bal: Long) {
                st.executeUpdate(
                    "INSERT INTO accounts (id, householdId, name, groupName, currency, openingBalanceKopecks, openingDate, archived, updatedAt, deleted, isReserve) " +
                        "VALUES ('$id','h','$name','$groupName','RUB',$bal,'2026-01-01',0,1,0,$isReserve)",
                )
            }
            insAcc("a_res", "Инвестиции", "INVESTMENTS", 1, 900_000_000L)
            insAcc("a_prop", "Квартира", "PROPERTY", 1, 1_500_000_000L)
            insAcc("a_cash", "Т-Банк", "ACCOUNTS", 0, 50_000_000L)
            insAcc("a_custom_res", "Золото", "ACCOUNTS", 1, 20_000_000L)

            // Seed v4 categories all stuck on star + colorIdx=0 (broken 3->4 migration)
            fun insCat(id: String, name: String, legacyIcon: String, iconKey: String = "star", colorIdx: Int = 0) {
                st.executeUpdate(
                    "INSERT INTO categories (id, householdId, name, kind, groupName, icon, color, container, archived, sort, updatedAt, deleted, iconKey, colorIdx) " +
                        "VALUES ('$id','h','$name','EXPENSE','Обязательные','$legacyIcon',0,0,0,0,1,0,'$iconKey',$colorIdx)",
                )
            }
            insCat("cat_food", "Питание", "food")
            insCat("cat_home", "Жильё и ЖКХ", "home")
            insCat("cat_auto", "Авто", "car")
            insCat("cat_health", "Здоровье", "health")
            insCat("cat_salary", "Зарплата", "salary")
            insCat("cat_custom", "Кофе и кафе", "")
            insCat("cat_user_kept", "Моя статья", "", "diamond", 5)

            // Run v4 -> v5 SQL
            AppDatabase.MIGRATION_4_5_SQL.forEach { st.executeUpdate(it) }

            // Run visual resolution (same logic as MIGRATION_4_5.migrate)
            val updates = mutableListOf<Triple<String, String, Int>>()
            st.executeQuery("SELECT id, name, icon, iconKey, colorIdx FROM categories").use { rs ->
                while (rs.next()) {
                    val id = rs.getString(1)
                    val (ni, nc) = AppDatabase.resolveCategoryVisual(id, rs.getString(2), rs.getString(3), rs.getString(4), rs.getInt(5))
                    updates += Triple(id, ni, nc)
                }
            }
            updates.forEach { (id, ni, nc) ->
                st.executeUpdate("UPDATE categories SET iconKey = '$ni', colorIdx = $nc WHERE id = '$id'")
            }
        }

        connection.createStatement().use { st ->
            // Verify accounts preserved & mapped to 3 capital buckets
            val buckets = mutableMapOf<String, Pair<String, Long>>()
            st.executeQuery("SELECT id, capitalBucket, openingBalanceKopecks FROM accounts").use { rs ->
                while (rs.next()) buckets[rs.getString(1)] = rs.getString(2) to rs.getLong(3)
            }
            assertEquals(4, buckets.size)
            assertEquals("RESERVE" to 900_000_000L, buckets["a_res"])
            assertEquals("PROPERTY" to 1_500_000_000L, buckets["a_prop"])
            assertEquals("CASH" to 50_000_000L, buckets["a_cash"])
            assertEquals("RESERVE" to 20_000_000L, buckets["a_custom_res"])

            // Verify categories got diverse colors & meaningful icons without losing user's custom icon
            val cats = mutableMapOf<String, Pair<String, Int>>()
            st.executeQuery("SELECT id, iconKey, colorIdx FROM categories").use { rs ->
                while (rs.next()) cats[rs.getString(1)] = rs.getString(2) to rs.getInt(3)
            }
            assertEquals(7, cats.size)
            assertEquals("cart" to 0, cats["cat_food"])
            assertEquals("home" to 2, cats["cat_home"])
            assertEquals("car" to 1, cats["cat_auto"])
            assertEquals("medkit" to 3, cats["cat_health"])
            assertEquals("salary" to 2, cats["cat_salary"])
            assertEquals("restaurant", cats["cat_custom"]!!.first)
            assertEquals("diamond" to 5, cats["cat_user_kept"])
            val distinctColors = cats.values.map { it.second }.toSet()
            assertTrue("Expected diverse colors, got $distinctColors", distinctColors.size >= 4)
            cats.forEach { (id, pair) ->
                assertNotEquals("Category $id still has star icon", "star", pair.first)
            }
        }
        connection.close()
    }
}
