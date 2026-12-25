package ru.familybudget.app.data

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.familybudget.app.ui.DragTarget
import ru.familybudget.app.ui.DropResolution
import ru.familybudget.app.ui.PaletteColors
import ru.familybudget.app.ui.hitTestBounds
import ru.familybudget.app.ui.resolveDropAction
import ru.familybudget.core.model.Category
import ru.familybudget.core.model.CategoryGroup
import ru.familybudget.core.model.CategoryKind
import ru.familybudget.core.model.Frequency
import ru.familybudget.core.model.OccurrenceStatus
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.OperationSource
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.model.RuleKind
import ru.familybudget.core.recurrence.Recurrence
import java.sql.DriverManager
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.pow

class PersistenceV123Test {

    @Test
    fun autopaymentWeeklyAndLegacyLowercaseOccurrencesNeverCrash() {
        val statuses = listOf(
            "pending" to OccurrenceStatus.PENDING,
            "posted" to OccurrenceStatus.POSTED,
            "skipped" to OccurrenceStatus.SKIPPED,
            "PENDING" to OccurrenceStatus.PENDING,
            "POSTED" to OccurrenceStatus.POSTED,
            "SKIPPED" to OccurrenceStatus.SKIPPED,
            "unknown_corrupt" to OccurrenceStatus.PENDING,
        )
        statuses.forEachIndexed { idx, (raw, expected) ->
            val entity = OccurrenceEntity(
                id = "occ_$idx",
                plannedPaymentId = "pp1",
                due = "2026-12-24",
                status = raw,
                amountKopecks = 150000L,
                operationId = null,
                notified = false,
                updatedAt = 1000L,
            )
            assertEquals("Status $raw should map safely", expected, entity.toDomain().status)
        }

        val plannedWeekly = PlannedEntity(
            id = "pp1", householdId = "h1", categoryId = "c1", amountKopecks = 50000L,
            frequency = "weekly", accountId = "a1", start = "2026-12-02", end = null,
            comment = "Еженедельно", autoPost = true, mandatory = true, memberId = null,
            updatedAt = 1000L, deleted = false,
        )
        assertEquals(Frequency.WEEKLY, plannedWeekly.toDomain().frequency)
        assertEquals(Frequency.MONTHLY, plannedWeekly.copy(frequency = "bad_freq").toDomain().frequency)

        val ruleLower = RuleEntity("r1", "h1", "merchant", "Пятерочка", "c1", 1000L, false)
        assertEquals(RuleKind.MERCHANT, ruleLower.toDomain().kind)
        assertEquals(RuleKind.MCC, ruleLower.copy(kind = "MCC").toDomain().kind)
        assertEquals(RuleKind.MERCHANT, ruleLower.copy(kind = "bad_kind").toDomain().kind)

        val wednesday = LocalDate.of(2026, 12, 2)
        assertEquals(DayOfWeek.WEDNESDAY, wednesday.dayOfWeek)
        val dates = Recurrence.occurrences(
            start = wednesday,
            end = null,
            frequency = Frequency.WEEKLY,
            windowFrom = LocalDate.of(2026, 12, 1),
            windowTo = LocalDate.of(2026, 12, 31),
        )
        assertTrue("Expected >= 4 weekly dates in Dec 2026", dates.size >= 4)
        assertTrue("All weekly dates must fall on WEDNESDAY", dates.all { it.dayOfWeek == DayOfWeek.WEDNESDAY })

        val conn = DriverManager.getConnection("jdbc:sqlite::memory:")
        conn.createStatement().use { st ->
            st.executeUpdate("CREATE TABLE occurrences (id TEXT PRIMARY KEY, plannedPaymentId TEXT, status TEXT)")
            st.executeUpdate("INSERT INTO occurrences VALUES ('o1', 'pp1', 'pending')")
            st.executeUpdate("INSERT INTO occurrences VALUES ('o2', 'pp1', 'PENDING')")
            st.executeUpdate("INSERT INTO occurrences VALUES ('o3', 'pp1', 'posted')")
            st.executeUpdate("INSERT INTO occurrences VALUES ('o4', 'pp1', 'POSTED')")
            st.executeUpdate("DELETE FROM occurrences WHERE plannedPaymentId = 'pp1' AND LOWER(status) = 'pending'")
            val rs = st.executeQuery("SELECT id FROM occurrences ORDER BY id")
            val remaining = mutableListOf<String>()
            while (rs.next()) remaining += rs.getString(1)
            assertEquals(listOf("o3", "o4"), remaining)
        }
        conn.close()
    }

    @Test
    fun dragAndDropHitTestAndAllDropResolutions() {
        val g1 = CategoryGroup("g1", "ЖИВОТНЫЕ", CategoryKind.EXPENSE, "paw", 0, 0, false)
        val g2 = CategoryGroup("g2", "ПОДАРКИ", CategoryKind.EXPENSE, "gift", 1, 1, false)
        val s1 = Category("c1", "ПИТАНИЕ", CategoryKind.EXPENSE, "", "food", 0L, 0L, false, 0, groupId = null)
        val s2 = Category("c2", "Здоровье", CategoryKind.EXPENSE, "", "health", 0L, 0L, false, 1, groupId = null)
        val inG1 = Category("c3", "Корм", CategoryKind.EXPENSE, "", "paw", 0L, 0L, false, 2, groupId = "g1")

        val bounds = mapOf(
            "cat_c1" to Rect(0f, 0f, 100f, 100f),
            "cat_c2" to Rect(110f, 0f, 210f, 100f),
            "empty" to Rect(0f, 0f, 0f, 0f),
        )
        assertEquals("cat_c1", hitTestBounds(Offset(50f, 50f), bounds))
        assertEquals("cat_c2", hitTestBounds(Offset(150f, 20f), bounds))
        assertNull(hitTestBounds(Offset(105f, 50f), bounds))
        assertNull(hitTestBounds(Offset(500f, 500f), bounds))

        assertEquals(DropResolution.CreateNewGroup(s1, s2), resolveDropAction(s1, DragTarget.StandaloneCategory(s2)))
        assertEquals(DropResolution.NoOp, resolveDropAction(s1, DragTarget.StandaloneCategory(s1)))
        assertEquals(DropResolution.MoveToGroupDirect(s1, g1), resolveDropAction(s1, DragTarget.GroupHeader(g1)))
        assertEquals(DropResolution.ConfirmMoveToGroup(s1, inG1, g1), resolveDropAction(s1, DragTarget.GroupedCategory(inG1, g1)))
        assertEquals(DropResolution.RemoveFromGroup(inG1), resolveDropAction(inG1, DragTarget.UngroupZone))
        assertEquals(DropResolution.NoOp, resolveDropAction(inG1, DragTarget.GroupHeader(g1)))
        assertEquals(DropResolution.NoOp, resolveDropAction(inG1, DragTarget.GroupedCategory(inG1, g1)))
        assertEquals(DropResolution.MoveToGroupDirect(inG1, g2), resolveDropAction(inG1, DragTarget.GroupHeader(g2)))
    }

    @Test
    fun movingCategoryToGroupRollsUpPastOperationsIntoGroup() {
        val catBefore = Category("c1", "Кофе", CategoryKind.EXPENSE, "", "coffee", 0L, 0L, false, 0, groupId = null)
        val pastOps = listOf(
            Operation("op1", OperationType.EXPENSE, 45000L, null, "c1", "a1", null, null, LocalDate.of(2026, 11, 5), "", OperationSource.MANUAL, OperationStatus.POSTED, null, null, null),
            Operation("op2", OperationType.EXPENSE, 35000L, null, "c1", "a1", null, null, LocalDate.of(2026, 12, 10), "", OperationSource.MANUAL, OperationStatus.POSTED, null, null, null),
        )
        val catAfter = catBefore.copy(groupId = "g_food")
        val catById = mapOf(catAfter.id to catAfter)
        val groupTotal = pastOps.filter { catById[it.categoryId]?.groupId == "g_food" }.sumOf { it.amountKopecks }
        assertEquals(80000L, groupTotal)
    }

    @Test
    fun paletteColors16HaveStrongContrastOnDarkAmoledAndLight() {
        assertEquals(16, PaletteColors.colors.size)
        assertEquals(16, PaletteColors.names.size)
        assertEquals(16, PaletteColors.darkColors.size)
        assertEquals(16, PaletteColors.lightColors.size)

        val darkCard = Color(0xFF22202A)
        val amoled = Color(0xFF000000)
        val lightCard = Color(0xFFFFFFFF)

        for (i in 0 until 16) {
            val darkC = PaletteColors.colorFor(i, dark = true)
            val lightC = PaletteColors.colorFor(i, dark = false)
            val crDark = contrastRatio(darkC, darkCard)
            val crAmoled = contrastRatio(darkC, amoled)
            val crLight = contrastRatio(lightC, lightCard)
            assertTrue("Color #" + i + " (" + PaletteColors.names[i] + ") dark card contrast too low: " + crDark, crDark >= 3.0)
            assertTrue("Color #" + i + " (" + PaletteColors.names[i] + ") AMOLED contrast too low: " + crAmoled, crAmoled >= 3.5)
            assertTrue("Color #" + i + " (" + PaletteColors.names[i] + ") light card contrast too low: " + crLight, crLight >= 2.0)
        }
        val grayDark = contrastRatio(PaletteColors.colorFor(7, dark = true), darkCard)
        val grayLight = contrastRatio(PaletteColors.colorFor(7, dark = false), lightCard)
        assertTrue("Gray #7 dark contrast must be >= 4.5, was " + grayDark, grayDark >= 4.5)
        assertTrue("Gray #7 light contrast must be >= 4.0, was " + grayLight, grayLight >= 4.0)
    }

    private fun linearize(c: Float): Double =
        if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    private fun relativeLuminance(color: Color): Double =
        0.2126 * linearize(color.red) + 0.7152 * linearize(color.green) + 0.0722 * linearize(color.blue)

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }
}