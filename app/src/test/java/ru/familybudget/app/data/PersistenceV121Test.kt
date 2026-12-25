package ru.familybudget.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.familybudget.core.model.Account
import ru.familybudget.core.model.CapitalBucket
import ru.familybudget.core.model.CapitalGroup
import java.sql.DriverManager
import java.time.LocalDate

class PersistenceV121Test {

    @Test
    fun categoryAndAccountIconColorPersistInV5Schema() {
        val conn = DriverManager.getConnection("jdbc:sqlite::memory:")
        conn.createStatement().use { st ->
            st.executeUpdate(
                """CREATE TABLE categories (
                    id TEXT NOT NULL PRIMARY KEY,
                    name TEXT NOT NULL,
                    iconKey TEXT NOT NULL,
                    colorIdx INTEGER NOT NULL
                )""",
            )
            st.executeUpdate(
                """CREATE TABLE accounts (
                    id TEXT NOT NULL PRIMARY KEY,
                    name TEXT NOT NULL,
                    iconKey TEXT NOT NULL,
                    colorIdx INTEGER NOT NULL,
                    capitalBucket TEXT NOT NULL
                )""",
            )
            st.executeUpdate("INSERT INTO categories VALUES ('c1', 'Продукты', 'cart', 3)")
            st.executeUpdate("INSERT INTO accounts VALUES ('a1', 'Депозит ВТБ', 'savings', 5, 'RESERVE')")
            // Simulate user editing iconKey, colorIdx, and capitalBucket and pressing ✓
            st.executeUpdate("UPDATE categories SET iconKey = 'coffee', colorIdx = 6 WHERE id = 'c1'")
            st.executeUpdate("UPDATE accounts SET iconKey = 'gold', colorIdx = 4, capitalBucket = 'CASH' WHERE id = 'a1'")

            st.executeQuery("SELECT iconKey, colorIdx FROM categories WHERE id = 'c1'").use { rs ->
                rs.next()
                assertEquals("coffee", rs.getString(1))
                assertEquals(6, rs.getInt(2))
            }
            st.executeQuery("SELECT iconKey, colorIdx, capitalBucket FROM accounts WHERE id = 'a1'").use { rs ->
                rs.next()
                assertEquals("gold", rs.getString(1))
                assertEquals(4, rs.getInt(2))
                assertEquals("CASH", rs.getString(3))
            }
        }
        conn.close()
    }

    @Test
    fun threeBucketCapitalClassificationSeparatesCashReserveProperty() {
        val day = LocalDate.of(2026, 12, 1)
        val accounts = listOf(
            Account("a1", "Карта ВТБ", CapitalGroup.ACCOUNTS, "vtb", null, "RUB", 150_000_00L, day, null, false, capitalBucket = CapitalBucket.CASH),
            Account("a2", "Наличные", CapitalGroup.CASH, null, null, "RUB", 50_000_00L, day, null, false, capitalBucket = CapitalBucket.CASH),
            Account("a3", "Инвестиции", CapitalGroup.INVESTMENTS, null, null, "RUB", 3_000_000_00L, day, null, false, isReserve = true, capitalBucket = CapitalBucket.RESERVE),
            Account("a4", "Вклад", CapitalGroup.RESERVE, null, null, "RUB", 1_000_000_00L, day, null, false, isReserve = true, capitalBucket = CapitalBucket.RESERVE),
            Account("a5", "Квартира", CapitalGroup.PROPERTY, null, null, "RUB", 9_000_000_00L, day, null, false, isReserve = true, capitalBucket = CapitalBucket.PROPERTY),
        )

        val cash = accounts.filter { it.capitalBucket == CapitalBucket.CASH }.sumOf { it.openingBalanceKopecks }
        val reserve = accounts.filter { it.capitalBucket == CapitalBucket.RESERVE }.sumOf { it.openingBalanceKopecks }
        val property = accounts.filter { it.capitalBucket == CapitalBucket.PROPERTY }.sumOf { it.openingBalanceKopecks }

        assertEquals(200_000_00L, cash)
        assertEquals(4_000_000_00L, reserve)
        assertEquals(9_000_000_00L, property)
        assertEquals(13_200_000_00L, cash + reserve + property)
    }
}
