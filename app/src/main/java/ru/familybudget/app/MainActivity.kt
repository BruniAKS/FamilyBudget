package ru.familybudget.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import ru.familybudget.app.data.ButtonShape
import ru.familybudget.app.data.SettingsStore
import ru.familybudget.app.data.ThemeMode
import ru.familybudget.app.ui.BudgetRoot
import ru.familybudget.app.ui.theme.BudgetTheme
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val occurrence = intent?.getStringExtra(EXTRA_OCCURRENCE)
        setContent {
            val vm: ThemeViewModel = hiltViewModel()
            val mode by vm.settings.theme.collectAsState(ThemeMode.SYSTEM)
            val fontScale by vm.settings.fontScale.collectAsState(1f)
            val amoledBlack by vm.settings.amoledBlack.collectAsState(false)
            val buttonShape by vm.settings.buttonShape.collectAsState(ButtonShape.ROUND)
            BudgetTheme(mode, fontScale, amoledBlack, buttonShape) {
                BudgetRoot(occurrence)
            }
        }
    }

    companion object {
        const val EXTRA_OCCURRENCE = "open_occurrence"
    }
}

@HiltViewModel
class ThemeViewModel @Inject constructor(val settings: SettingsStore) : ViewModel()
