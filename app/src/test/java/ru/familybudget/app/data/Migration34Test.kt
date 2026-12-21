package ru.familybudget.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.DriverManager

class Migration34Test {
    @Test fun v3DatabaseGainsGroupsIconsColorsAndReserveFlags() {
        val connection = DriverManager.getConnection("jdbc:sqlite::memory:")
        connection.createStatement().use { statement ->
            // --- Схема версии 3 (после MIGRATION_2_3) ---
            statement.executeUpdate(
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
                    sort INTEGER NOT NULL DEFAULT 0
                )""",
            )
            statement.executeUpdate(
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
                    deleted INTEGER NOT NULL
                )""",
            )
            statement.executeUpdate(
                """CREATE TABLE operations (
                    id TEXT NOT NULL PRIMARY KEY,
                    householdId TEXT NOT NULL,
                    type TEXT NOT NULL,
                    amountKopecks INTEGER NOT NULL,
                    direction TEXT,
                    categoryId TEXT,
                    accountId TEXT NOT NULL,
                    toAccountId TEXT,
                    memberId TEXT,
                    date TEXT NOT NULL,
                    comment TEXT NOT NULL,
                    source TEXT NOT NULL,
                    status TEXT NOT NULL,
                    fingerprint TEXT,
                    altFingerprint TEXT,
                    plannedOccurrenceId TEXT,
                    recordedAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL,
                    deleted INTEGER NOT NULL,
                    linkedOperationId TEXT,
                    creditId TEXT,
                    principalKopecks INTEGER
                )""",
            )
            statement.executeUpdate(
                """CREATE TABLE credits (
                    id TEXT NOT NULL PRIMARY KEY,
                    householdId TEXT NOT NULL,
                    name TEXT NOT NULL,
                    accountId TEXT NOT NULL,
                    principalKopecks INTEGER NOT NULL,
                    annualRateBp INTEGER NOT NULL,
                    startDate TEXT NOT NULL,
                    termMonths INTEGER NOT NULL,
                    paymentKopecks INTEGER NOT NULL,
                    paymentDay INTEGER NOT NULL,
                    comment TEXT NOT NULL,
                    closed INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL,
                    deleted INTEGER NOT NULL
                )""",
            )

            // --- Данные версии 3 ---
            fun insertAccount(id: String, name: String, groupName: String) {
                statement.executeUpdate(
                    "INSERT INTO accounts (id, householdId, name, groupName, currency, openingBalanceKopecks, openingDate, archived, updatedAt, deleted) " +
                        "VALUES ('$id','h','$name','$groupName','RUB',0,'2027-01-01',0,1,0)",
                )
            }
            insertAccount("res", "Резерв", "RESERVE")
            insertAccount("inv", "Инвестиции", "INVESTMENTS")
            insertAccount("prop", "Недвижимость", "PROPERTY")
            insertAccount("card", "Карта", "ACCOUNTS")

            statement.executeUpdate(
                "INSERT INTO categories (id, householdId, name, kind, groupName, icon, color, container, archived, sort, updatedAt, deleted) " +
                    "VALUES ('cat_food','h','Продукты','EXPENSE','Расходы','star',1,0,0,0,1,0)",
            )
            statement.executeUpdate(
                "INSERT INTO categories (id, householdId, name, kind, groupName, icon, color, container, archived, sort, updatedAt, deleted) " +
                    "VALUES ('cat_credit','h','Платежи по кредиту','EXPENSE','Расходы','star',2,0,0,1,1,0)",
            )

            statement.executeUpdate(
                "INSERT INTO operations (id, householdId, type, amountKopecks, direction, categoryId, accountId, toAccountId, memberId, date, comment, source, status, fingerprint, altFingerprint, plannedOccurrenceId, recordedAt, updatedAt, deleted, linkedOperationId, creditId, principalKopecks) " +
                    "VALUES ('op1','h','EXPENSE',123456,null,'cat_food','card',null,null,'2027-01-10','Хлеб','manual','posted',null,null,null,0,1,0,null,null,null)",
            )
            statement.executeUpdate(
                "INSERT INTO operations (id, householdId, type, amountKopecks, direction, categoryId, accountId, toAccountId, memberId, date, comment, source, status, fingerprint, altFingerprint, plannedOccurrenceId, recordedAt, updatedAt, deleted, linkedOperationId, creditId, principalKopecks) " +
                    "VALUES ('op2','h','INCOME',500000,null,null,'card',null,null,'2027-01-15','Зарплата','import','posted',null,null,null,0,1,0,null,null,null)",
            )

            // --- Миграция 3 -> 4 ---
            AppDatabase.MIGRATION_3_4_SQL.forEach { statement.executeUpdate(it) }
        }

        connection.createStatement().use { statement ->
            // category_groups существует и принимает INSERT/SELECT
            statement.executeUpdate(
                "INSERT INTO category_groups (id, householdId, name, kind, iconKey, colorIdx, sort, archived, updatedAt, deleted) " +
                    "VALUES ('grp_food','h','Продукты','EXPENSE','folder',3,0,0,1,0)",
            )
            val group = statement.executeQuery("SELECT id, name, kind, iconKey, colorIdx FROM category_groups WHERE id = 'grp_food'")
            assertTrue(group.next())
            assertEquals("grp_food", group.getString(1))
            assertEquals("Продукты", group.getString(2))
            assertEquals("EXPENSE", group.getString(3))
            assertEquals("folder", group.getString(4))
            assertEquals(3, group.getInt(5))
            group.close()

            // categories: новые колонки и сохранность строк
            val food = statement.executeQuery("SELECT name, groupId, iconKey, colorIdx FROM categories WHERE id = 'cat_food'")
            assertTrue(food.next())
            assertEquals("Продукты", food.getString(1))
            assertTrue(food.wasNull() || food.getString(2) == null || food.getString(2).isEmpty())
            assertEquals("star", food.getString(3))
            assertEquals(0, food.getInt(4))
            food.close()
            val credit = statement.executeQuery("SELECT name, iconKey, colorIdx FROM categories WHERE id = 'cat_credit'")
            assertTrue(credit.next())
            assertEquals("Платежи по кредиту", credit.getString(1))
            assertEquals("star", credit.getString(2))
            assertEquals(0, credit.getInt(3))
            credit.close()
            val count = statement.executeQuery("SELECT COUNT(*) FROM categories")
            count.next()
            assertEquals(2, count.getInt(1))
            count.close()

            // accounts: иконка, цвет и признак резерва
            val reserveExpected = mapOf("res" to 1, "inv" to 1, "prop" to 1, "card" to 0)
            val accounts = statement.executeQuery("SELECT id, iconKey, colorIdx, isReserve FROM accounts")
            val found = mutableMapOf<String, Triple<String, Int, Int>>()
            while (accounts.next()) {
                found[accounts.getString(1)] = Triple(accounts.getString(2), accounts.getInt(3), accounts.getInt(4))
            }
            accounts.close()
            assertEquals(4, found.size)
            reserveExpected.forEach { (id, reserve) ->
                val (iconKey, colorIdx, isReserve) = requireNotNull(found[id]) { "account $id missing" }
                assertEquals("wallet", iconKey)
                assertEquals(0, colorIdx)
                assertEquals(reserve, isReserve)
            }

            // operations: isPenalty и сохранность сумм
            val op1 = statement.executeQuery("SELECT amountKopecks, isPenalty FROM operations WHERE id = 'op1'")
            assertTrue(op1.next())
            assertEquals(123456L, op1.getLong(1))
            assertEquals(0, op1.getInt(2))
            op1.close()
            val op2 = statement.executeQuery("SELECT amountKopecks, isPenalty FROM operations WHERE id = 'op2'")
            assertTrue(op2.next())
            assertEquals(500000L, op2.getLong(1))
            assertEquals(0, op2.getInt(2))
            op2.close()
        }
        connection.close()
    }
}
