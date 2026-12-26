package ru.familybudget.app.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test
import ru.familybudget.app.ui.canSplit
import ru.familybudget.app.ui.gridColumns
import ru.familybudget.app.ui.theme.LightPalette
import ru.familybudget.app.ui.theme.DarkPalette

class Stage3Test {
    @Test fun panelWidths() {
        assertTrue(canSplit(540f, 1.3f, 600f))
        assertFalse(canSplit(540f, 1f, 600f, ru.familybudget.app.data.PanelMode.SINGLE))
        assertTrue(canSplit(520f, 1f, 850f, ru.familybudget.app.data.PanelMode.DOUBLE))
        assertFalse(canSplit(350f, 1f, 760f, ru.familybudget.app.data.PanelMode.DOUBLE))
        assertFalse(canSplit(390f, 1f))
        assertFalse(canSplit(599f, 1f))
        assertTrue(canSplit(600f, 1f))
        assertTrue(canSplit(720f, 1.15f))
        assertFalse(canSplit(720f, 2f))
        assertEquals(4, gridColumns(360f, 1f))
        assertEquals(2, gridColumns(360f, 2f))
    }

    @Test fun textContrast() {
        fun ratio(a: Color, b: Color): Float {
            val x = a.luminance()
            val y = b.luminance()
            return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
        }
        for (p in listOf(LightPalette, DarkPalette)) {
            val pairs = listOf(p.ink to p.page, p.ink to p.card, p.muted to p.page, p.muted to p.card,
                p.navSelectedInk to p.navSelected, p.buttonInk to p.button, p.ink to p.calcOpKey,
                p.ink to p.calcExpenseKey, p.ink to p.accountTile, p.negative to p.accountTile,
                p.positive to p.page)
            pairs.forEach { (text, bg) -> assertTrue("$text against $bg", ratio(text,bg) >= 4.5f) }
        }
    }
}
