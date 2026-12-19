package ru.familybudget.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.sql.DriverManager

class Migration23Test {
    @Test fun v2DatabaseGainsColumnsAndRenamesCategories() {
        val connection = DriverManager.getConnection("jdbc:sqlite::memory:")
        connection.createStatement().use { statement ->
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
                    deleted INTEGER NOT NULL
                )""",
            )
            statement.executeUpdate("CREATE TABLE categories (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)")
            statement.executeUpdate("INSERT INTO accounts (id, householdId, name, groupName, currency, openingBalanceKopecks, openingDate, archived, updatedAt, deleted) VALUES ('inv','h','Инвестиции','INVESTMENTS','RUB',0,'2027-01-01',0,1,0)")
            statement.executeUpdate("INSERT INTO accounts (id, householdId, name, groupName, currency, openingBalanceKopecks, openingDate, archived, updatedAt, deleted) VALUES ('card','h','Карта','ACCOUNTS','RUB',0,'2027-01-01',0,1,0)")
            statement.executeUpdate("INSERT INTO categories (id, name) VALUES ('cat_credit','Кредиты'), ('cat_other_income','Прочий доход')")
            AppDatabase.MIGRATION_2_3_SQL.forEach { statement.executeUpdate(it) }
        }
        connection.createStatement().use { statement ->
            val invest = statement.executeQuery("SELECT showOnExpenses, sort FROM accounts WHERE id = 'inv'")
            invest.next()
            assertEquals(0, invest.getInt(1))
            assertEquals(0, invest.getInt(2))
            val card = statement.executeQuery("SELECT showOnExpenses FROM accounts WHERE id = 'card'")
            card.next()
            assertEquals(1, card.getInt(1))
            val names = statement.executeQuery("SELECT id, name FROM categories ORDER BY id")
            val found = mutableMapOf<String, String>()
            while (names.next()) found[names.getString(1)] = names.getString(2)
            assertEquals("Платежи по кредиту", found["cat_credit"])
            assertEquals("Прочие", found["cat_other_income"])
            statement.executeQuery("SELECT linkedOperationId, creditId, principalKopecks FROM operations").close()
            statement.executeQuery("SELECT COUNT(*) FROM credits").close()
            statement.executeQuery("SELECT COUNT(*) FROM attachments").close()
        }
        connection.close()
    }
}
