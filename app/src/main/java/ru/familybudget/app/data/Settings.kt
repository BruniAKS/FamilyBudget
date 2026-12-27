package ru.familybudget.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class PanelMode { AUTO, SINGLE, DOUBLE }
enum class ButtonShape { ROUND, SQUARE }

enum class BudgetMode { PERSONAL, SHARED }

enum class AppLanguage { RU, EN }

data class CurrencyOption(val code: String, val symbol: String, val title: String)

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val fontScale: Float = 1f,
    val monthStartDay: Int = 1,
    val buttonShape: ButtonShape = ButtonShape.SQUARE,
    val amoledBlack: Boolean = false,
    val budgetMode: BudgetMode = BudgetMode.PERSONAL,
    val profileName: String = "Основной профиль",
    val soundsEnabled: Boolean = true,
    val currency: String = "RUB",
    val language: AppLanguage = AppLanguage.RU,
)

private val Context.settingsStore by preferencesDataStore("settings")
private val Context.secretStore by preferencesDataStore("secrets")

@Singleton
class SettingsStore @Inject constructor(@ApplicationContext private val context: Context) {
    companion object {
        const val BACKUP_FOLDER = "/Finance/Backups"
        val FONT_SCALES = listOf(0.9f, 1.0f, 1.15f)
        val CURRENCIES = listOf(
            CurrencyOption("RUB", "₽", "Российский рубль"),
            CurrencyOption("USD", "$", "Доллар США"),
            CurrencyOption("EUR", "€", "Евро"),
            CurrencyOption("UZS", "сўм", "Узбекский сум"),
            CurrencyOption("KZT", "₸", "Казахстанский тенге"),
            CurrencyOption("GBP", "£", "Фунт стерлингов"),
            CurrencyOption("CNY", "¥", "Китайский юань"),
            CurrencyOption("TRY", "₺", "Турецкая лира"),
        )
    }

    private val themeKey = stringPreferencesKey("theme")
    private val folderKey = stringPreferencesKey("yandex_folder")
    private val remindedKey = longPreferencesKey("property_reminded")
    private val clientKey = stringPreferencesKey("yandex_client")
    private val secretKey = stringPreferencesKey("yandex_secret")
    private val tokenKey = stringPreferencesKey("yandex_token")
    private val lastIncomeKey = stringPreferencesKey("last_income_account")
    suspend fun rememberEntryAccount(id: String, income: Boolean) {
        context.settingsStore.edit { it[if (income) lastIncomeKey else lastSpendKey] = id }
    }
    suspend fun entryAccount(income: Boolean): String? {
        val prefs = context.settingsStore.data.first()
        return if (income) prefs[lastIncomeKey] ?: prefs[incomeAccountKey] else prefs[lastSpendKey] ?: prefs[expenseAccountKey]
    }
    private val lastSpendKey = stringPreferencesKey("last_spend_account")
    private val fontKey = floatPreferencesKey("font_scale")
    private val expenseAccountKey = stringPreferencesKey("default_expense_account")
    private val incomeAccountKey = stringPreferencesKey("default_income_account")
    private val monthStartKey = intPreferencesKey("month_start_day")
    private val panelKey = stringPreferencesKey("panel_mode")
    val panelMode = context.settingsStore.data.map { prefs ->
        PanelMode.values().firstOrNull { it.name == prefs[panelKey] } ?: PanelMode.AUTO
    }
    suspend fun setPanelMode(mode: PanelMode) {
        context.settingsStore.edit { it[panelKey] = mode.name }
    }

    private val buttonShapeKey = stringPreferencesKey("button_shape")
    private val amoledBlackKey = booleanPreferencesKey("amoled_black")
    private val budgetModeKey = stringPreferencesKey("budget_mode")
    private val profileNameKey = stringPreferencesKey("profile_name")
    private val soundsEnabledKey = booleanPreferencesKey("sounds_enabled")
    private val currencyKey = stringPreferencesKey("currency")
    private val languageKey = stringPreferencesKey("language")

    val theme: Flow<ThemeMode> = context.settingsStore.data.map { prefs ->
        when (prefs[themeKey]) {
            "light" -> ThemeMode.LIGHT
            "dark" -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }

    val folder: Flow<String> = context.settingsStore.data.map { it[folderKey] ?: "/Finance" }

    suspend fun setTheme(mode: ThemeMode) {
        context.settingsStore.edit { prefs ->
            prefs[themeKey] = when (mode) {
                ThemeMode.LIGHT -> "light"
                ThemeMode.DARK -> "dark"
                ThemeMode.SYSTEM -> "system"
            }
        }
    }

    suspend fun setFolder(value: String) {
        context.settingsStore.edit { it[folderKey] = value.ifBlank { "/Finance" } }
    }

    suspend fun folderNow(): String = context.settingsStore.data.first()[folderKey] ?: "/Finance"

    suspend fun propertyRemindedAt(): Long = context.settingsStore.data.first()[remindedKey] ?: 0L

    suspend fun markPropertyReminded(at: Long) {
        context.settingsStore.edit { it[remindedKey] = at }
    }

    suspend fun clientId(): String = context.secretStore.data.first()[clientKey].orEmpty()
    suspend fun clientSecret(): String = context.secretStore.data.first()[secretKey].orEmpty()
    suspend fun token(): String? = context.secretStore.data.first()[tokenKey]?.takeIf { it.isNotBlank() }

    suspend fun setClient(id: String, secret: String) {
        context.secretStore.edit {
            it[clientKey] = id.trim()
            it[secretKey] = secret.trim()
        }
    }

    suspend fun setToken(token: String) {
        context.secretStore.edit { it[tokenKey] = token }
    }

    suspend fun clearToken() {
        context.secretStore.edit { it.remove(tokenKey) }
    }

    suspend fun lastSpendAccount(): String? = context.settingsStore.data.first()[lastSpendKey]

    suspend fun setLastSpendAccount(id: String) {
        context.settingsStore.edit { it[lastSpendKey] = id }
    }

    val fontScale: Flow<Float> = context.settingsStore.data.map { prefs ->
        val raw = prefs[fontKey] ?: 1f
        FONT_SCALES.minBy { kotlin.math.abs(it - raw) }
    }

    suspend fun setFontScale(value: Float) {
        context.settingsStore.edit { it[fontKey] = FONT_SCALES.minBy { scale -> kotlin.math.abs(scale - value) } }
    }

    val defaultExpenseAccount: Flow<String?> = context.settingsStore.data.map { it[expenseAccountKey] }
    val defaultIncomeAccount: Flow<String?> = context.settingsStore.data.map { it[incomeAccountKey] }

    suspend fun setDefaultExpenseAccount(id: String?) {
        context.settingsStore.edit { prefs -> if (id.isNullOrBlank()) prefs.remove(expenseAccountKey) else prefs[expenseAccountKey] = id }
    }

    suspend fun setDefaultIncomeAccount(id: String?) {
        context.settingsStore.edit { prefs -> if (id.isNullOrBlank()) prefs.remove(incomeAccountKey) else prefs[incomeAccountKey] = id }
    }

    // День начала бюджетного месяца всегда 1-е число
    val monthStartDay: Flow<Int> = context.settingsStore.data.map { 1 }

    suspend fun setMonthStartDay(day: Int) {
        context.settingsStore.edit { it[monthStartKey] = 1 }
    }

    suspend fun monthStartDayNow(): Int = 1

    val buttonShape: Flow<ButtonShape> = context.settingsStore.data.map { prefs ->
        when (prefs[buttonShapeKey]) {
            "round" -> ButtonShape.ROUND
            else -> ButtonShape.SQUARE
        }
    }

    val amoledBlack: Flow<Boolean> = context.settingsStore.data.map { it[amoledBlackKey] ?: false }

    suspend fun setButtonShape(shape: ButtonShape) {
        context.settingsStore.edit { prefs ->
            prefs[buttonShapeKey] = when (shape) {
                ButtonShape.ROUND -> "round"
                ButtonShape.SQUARE -> "square"
            }
        }
    }

    suspend fun setAmoledBlack(enabled: Boolean) {
        context.settingsStore.edit { it[amoledBlackKey] = enabled }
    }

    suspend fun buttonShapeNow(): ButtonShape = buttonShape.first()
    suspend fun amoledBlackNow(): Boolean = context.settingsStore.data.first()[amoledBlackKey] ?: false

    val budgetMode: Flow<BudgetMode> = context.settingsStore.data.map { prefs ->
        when (prefs[budgetModeKey]) {
            "shared" -> BudgetMode.SHARED
            else -> BudgetMode.PERSONAL
        }
    }

    suspend fun setBudgetMode(mode: BudgetMode) {
        context.settingsStore.edit { prefs ->
            prefs[budgetModeKey] = if (mode == BudgetMode.SHARED) "shared" else "personal"
        }
    }

    val profileName: Flow<String> = context.settingsStore.data.map { it[profileNameKey]?.takeIf { s -> s.isNotBlank() } ?: "Основной профиль" }

    suspend fun setProfileName(name: String) {
        context.settingsStore.edit { it[profileNameKey] = name.trim().ifBlank { "Основной профиль" } }
    }

    val soundsEnabled: Flow<Boolean> = context.settingsStore.data.map { it[soundsEnabledKey] ?: true }

    suspend fun setSoundsEnabled(enabled: Boolean) {
        context.settingsStore.edit { it[soundsEnabledKey] = enabled }
    }

    val currency: Flow<String> = context.settingsStore.data.map { it[currencyKey] ?: "RUB" }

    suspend fun setCurrency(code: String) {
        context.settingsStore.edit { it[currencyKey] = code.ifBlank { "RUB" } }
    }

    val language: Flow<AppLanguage> = context.settingsStore.data.map { prefs ->
        when (prefs[languageKey]) {
            "en" -> AppLanguage.EN
            else -> AppLanguage.RU
        }
    }

    suspend fun setLanguage(lang: AppLanguage) {
        context.settingsStore.edit { prefs ->
            prefs[languageKey] = if (lang == AppLanguage.EN) "en" else "ru"
        }
    }
}
