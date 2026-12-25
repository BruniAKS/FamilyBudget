package ru.familybudget.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import ru.familybudget.app.data.Ledger
import ru.familybudget.app.data.Session
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.balance.Balances
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.text.Ru
import java.time.YearMonth
import javax.inject.Inject
import kotlin.math.abs

@HiltViewModel
class ChartsViewModel @Inject constructor(session: Session) : ViewModel() {
    val ledger = session.ledger
}

@Composable
fun ChartsRoute(initialMode: Int = 0, onBack: () -> Unit) {
    val vm: ChartsViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    ChartsBody(ledger, initialMode, onBack)
}

@Composable
fun ChartsPreview() = ChartsBody(previewLedger(), 0, {})

@Composable
fun ChartsBody(ledger: Ledger, initialMode: Int = 0, onBack: () -> Unit) {
    val palette = LocalPalette.current
    var mode by remember(initialMode) { mutableIntStateOf(initialMode.coerceIn(0, 2)) }
    var months by remember { mutableIntStateOf(6) }
    var accountId by remember { mutableStateOf(ledger.accounts.firstOrNull()?.id) }
    val end = YearMonth.now()
    val labels = (months - 1 downTo 0).map { end.minusMonths(it.toLong()) }
    val expense = labels.map { month -> sum(ledger, OperationType.EXPENSE, month) }
    val income = labels.map { month -> sum(ledger, OperationType.INCOME, month) }
    val balance = labels.map { month ->
        val id = accountId ?: return@map 0L
        Balances.balanceAt(id, month.atEndOfMonth(), ledger.accounts, ledger.snapshots, ledger.operations)
    }
    Column(Modifier.fillMaxSize().background(palette.page).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("‹ Графики", color = palette.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack))
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Расходы", "Доходы", "Расходы vs. Доходы").forEachIndexed { index, label ->
                Text(
                    label,
                    color = if (mode == index) palette.buttonInk else palette.ink,
                    fontSize = 12.sp,
                    fontWeight = if (mode == index) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier
                        .background(if (mode == index) palette.button else palette.card, androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .clickable { mode = index }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(6, 12).forEach { value ->
                Text(
                    "$value мес",
                    color = if (months == value) palette.buttonInk else palette.ink,
                    fontSize = 13.sp,
                    fontWeight = if (months == value) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier
                        .background(if (months == value) palette.button else palette.card, androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .clickable { months = value }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        val series = if (mode == 1) income else expense
        if (mode == 2) OverlayChart(labels, income, expense) else BarOrLine(labels, series, false)
    }
}

@Composable
private fun BarOrLine(labels: List<YearMonth>, values: List<Long>, line: Boolean) {
    val palette = LocalPalette.current
    val max = values.maxOf { abs(it) }.coerceAtLeast(1L)
    Canvas(Modifier.fillMaxWidth().height(180.dp).padding(top = 12.dp)) {
        if (line) {
            val coords = values.mapIndexed { index, value ->
                Offset(size.width * index / (values.size - 1).coerceAtLeast(1), size.height * (1f - value.toFloat() / max))
            }
            for (i in 0 until coords.lastIndex) drawLine(palette.ink, coords[i], coords[i + 1], 4f, StrokeCap.Round)
        } else {
            val gap = size.width / values.size
            values.forEachIndexed { index, value ->
                val h = size.height * (value.toFloat() / max)
                drawRect(Color(0xFFE06A3A), Offset(gap * index + 8f, size.height - h), androidx.compose.ui.geometry.Size(gap - 16f, h))
            }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        labels.forEach { month ->
            Text(Ru.MONTHS_NOM[month.monthValue - 1].take(3), color = palette.muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
        }
    }
    values.forEachIndexed { index, value ->
        Text("${Ru.MONTHS_NOM[labels[index].monthValue - 1].take(3)} ${compact(value)}", color = palette.ink, fontSize = 12.sp)
    }
}

@Composable
private fun OverlayChart(labels: List<YearMonth>, income: List<Long>, expense: List<Long>) {
    val palette = LocalPalette.current
    val max = (income + expense).maxOf { abs(it) }.coerceAtLeast(1L)
    Canvas(Modifier.fillMaxWidth().height(180.dp).padding(top = 12.dp)) {
        val gap = size.width / income.size
        income.forEachIndexed { index, value ->
            val h = size.height * (value.toFloat() / max)
            drawRect(Color(0xFF1E8E4E), Offset(gap * index + 6f, size.height - h), androidx.compose.ui.geometry.Size(gap / 3, h))
            val exp = expense[index]
            val eh = size.height * (exp.toFloat() / max)
            drawRect(Color(0xFFE06A3A), Offset(gap * index + gap / 3 + 6f, size.height - eh), androidx.compose.ui.geometry.Size(gap / 3, eh))
        }
    }
    labels.forEachIndexed { index, month ->
        val diff = income[index] - expense[index]
        Text("${Ru.MONTHS_NOM[month.monthValue - 1].take(3)} ${compact(diff)}", color = palette.ink, fontSize = 12.sp)
    }
}

private fun sum(ledger: Ledger, type: OperationType, month: YearMonth) =
    ledger.operations.filter { it.status == OperationStatus.POSTED && it.type == type && java.time.YearMonth.from(it.date) == month }.sumOf { it.amountKopecks }

private fun compact(value: Long): String {
    val rub = value / 100
    return when {
        abs(rub) >= 1_000_000 -> "${rub / 1_000_000} млн"
        abs(rub) >= 1_000 -> "${rub / 1_000} тыс"
        else -> "$rub ₽"
    }
}
