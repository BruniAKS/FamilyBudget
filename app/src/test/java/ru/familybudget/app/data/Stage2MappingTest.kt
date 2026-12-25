package ru.familybudget.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.familybudget.core.model.CapitalBucket

class Stage2MappingTest {
    @Test fun v5SeedAndExplicitChoice() {
        val row = AccountEntity("r", "h", "Депозит", "INVESTMENTS", null, null, "RUB",
            23, "2026-01-01", null, false, 1, false, isReserve = true)
        assertEquals(CapitalBucket.RESERVE, row.toDomain().capitalBucket)
        assertEquals(CapitalBucket.CASH, row.copy(groupName = "ACCOUNTS", isReserve = false).toDomain().capitalBucket)
        assertEquals(CapitalBucket.MOVABLE, row.copy(groupName = "PROPERTY", capitalBucket = "MOVABLE").toDomain().capitalBucket)
    }
}
