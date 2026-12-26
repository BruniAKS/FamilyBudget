package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import ru.familybudget.app.data.ButtonShape
import ru.familybudget.app.data.SettingsStore
import ru.familybudget.app.data.ThemeMode
import ru.familybudget.app.ui.theme.LocalPalette
import javax.inject.Inject

@HiltViewModel
class StyleViewModel @Inject constructor(val settings: SettingsStore) : ViewModel()

@Composable
fun StyleRoute(onBack: () -> Unit) {
    val vm: StyleViewModel = hiltViewModel()
    val shape by vm.settings.buttonShape.collectAsState(ButtonShape.SQUARE)
    val theme by vm.settings.theme.collectAsState(ThemeMode.SYSTEM)
    val amoled by vm.settings.amoledBlack.collectAsState(false)
    val scope = rememberCoroutineScope()
    StyleBody(
        shape = shape,
        theme = theme,
        amoledBlack = amoled,
        onBack = onBack,
        onShape = { scope.launch { vm.settings.setButtonShape(it) } },
        onTheme = { scope.launch { vm.settings.setTheme(it) } },
        onAmoled = { scope.launch { vm.settings.setAmoledBlack(it) } },
    )
}

@Composable
fun StylePreview() = StyleBody(
    shape = ButtonShape.ROUND,
    theme = ThemeMode.SYSTEM,
    amoledBlack = false,
    onBack = {},
    onShape = {},
    onTheme = {},
    onAmoled = {},
)

@Composable
fun StyleBody(
    shape: ButtonShape,
    theme: ThemeMode,
    amoledBlack: Boolean,
    onBack: () -> Unit,
    onShape: (ButtonShape) -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onAmoled: (Boolean) -> Unit,
) {
    val palette = LocalPalette.current
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.page)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(palette.card)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад", tint = palette.ink)
            }
            Spacer(Modifier.width(12.dp))
            Text("Стиль", color = palette.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(20.dp))

        Text(
            "Кнопки",
            color = palette.muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.card),
        ) {
            SelectableRow("Скруглённые", shape == ButtonShape.SQUARE) { onShape(ButtonShape.SQUARE) }
            HorizontalDivider(color = palette.line, modifier = Modifier.padding(horizontal = 16.dp))
            SelectableRow("Круглые", shape == ButtonShape.ROUND) { onShape(ButtonShape.ROUND) }
        }

        Spacer(Modifier.height(20.dp))
        Text(
            "Цвета",
            color = palette.muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.card)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(
                ThemeMode.SYSTEM to "Авто",
                ThemeMode.LIGHT to "Светлые",
                ThemeMode.DARK to "Тёмные",
            ).forEach { (mode, label) ->
                val selected = theme == mode
                Text(
                    label,
                    color = if (selected) palette.buttonInk else palette.ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) palette.button else Color.Transparent)
                        .clickable { onTheme(mode) }
                        .padding(vertical = 10.dp),
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.card)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Чёрный (AMOLED)", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("Глубокий чёрный фон в тёмной теме", color = palette.muted, fontSize = 12.sp)
            }
            Switch(
                checked = amoledBlack,
                onCheckedChange = { onAmoled(!amoledBlack) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.buttonInk,
                    checkedTrackColor = palette.button,
                ),
            )
        }
    }
}

@Composable
private fun SelectableRow(title: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = palette.ink, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (selected) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = palette.positive)
        }
    }
}
