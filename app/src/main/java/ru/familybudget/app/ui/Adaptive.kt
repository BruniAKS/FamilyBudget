package ru.familybudget.app.ui

import ru.familybudget.app.data.PanelMode
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.ui.theme.LocalPalette

internal val LocalSplit = compositionLocalOf { false }
internal val LocalColumns = compositionLocalOf { 4 }

internal val LocalPanelMode = compositionLocalOf { PanelMode.AUTO }

// Keep at least 201 dp for four keys and gaps on compact folding displays.
internal fun canSplit(width: Float, scale: Float, height: Float = Float.POSITIVE_INFINITY,
                      mode: PanelMode = PanelMode.AUTO): Boolean {
    if (width < 432f || mode == PanelMode.SINGLE) return false
    if (mode == PanelMode.DOUBLE) return true
    val unfolded = height.isFinite() && height <= width * 1.35f && width <= height * 1.55f
    return if (unfolded) width >= 330f * scale else width >= 600f && width >= 500f * scale
}
internal fun gridColumns(width: Float, scale: Float) = (width / (76f * scale.coerceAtLeast(1f))).toInt().coerceIn(1, 4)

@Composable
internal fun WorkspacePanels(
    primary: @Composable ColumnScope.() -> Unit,
    secondary: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalPalette.current
    val left = rememberScrollState()
    val right = rememberScrollState()
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.page).imePadding(), contentAlignment = Alignment.TopCenter) {
        val width = maxWidth.value.coerceAtMost(1160f)
        val split = canSplit(width, scale, maxHeight.value, LocalPanelMode.current)
        val paneWidth = if (split) width / 2 else width
        CompositionLocalProvider(LocalSplit provides split, LocalColumns provides gridColumns(paneWidth - 24f, scale)) {
            Row(Modifier.widthIn(max = 1160.dp).fillMaxSize()) {
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(left).padding(horizontal = if (paneWidth < 242f) 6.dp else 12.dp, vertical = 6.dp)) {
                    primary()
                    if (!split) secondary()
                    Spacer(Modifier.height(20.dp))
                }
                if (split) {
                    VerticalDivider(color = colors.line, modifier = Modifier.padding(vertical = 18.dp))
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(right).padding(horizontal = if (paneWidth < 260f) 6.dp else 16.dp, vertical = 12.dp)) {
                        secondary()
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun StatusPane(error: Boolean, retry: () -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxSize().background(palette.page).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (error) {
            Text("Не удалось загрузить данные", color = palette.ink, fontSize = 18.sp)
            TextButton(onClick = retry) { Text("Повторить") }
        } else {
            CircularProgressIndicator()
            Text("Загружаем данные…", color = palette.muted, modifier = Modifier.padding(12.dp))
        }
    }
}
