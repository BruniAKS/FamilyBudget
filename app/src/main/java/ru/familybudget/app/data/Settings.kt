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

enum class ButtonShape { ROUND, SQUARE }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val fontScale: Float = 1f,
    val monthStartDay: Int = 1,
    val buttonShape: ButtonShape = ButtonShape.ROUND,
    val amoledBlack: Boolean = false,
)

private val Context.settingsStore by preferencesDataStore("settings")
private val Context.secretStore by preferencesDataStore("secrets")

@Singleton
class SettingsStore @Inject constructor(@ApplicationContext private val context: Context) {
    companion object {
        const val BACKUP_FOLDER = "/Finance/Backups"
        val FONT_SCALES = listOf(0.9f, 1.0f, 1.15f, 1.3f)
    }
    private val themeKey = stringPreferencesKey("theme")
    private val folderKey = stringPreferencesKey("yandex_folder")
    private val remindedKey = longPreferencesKey("property_reminded")
    private val clientKey = stringPreferencesKey("yandex_client")
    private val secretKey = stringPreferencesKey("yandex_secret")
    private val tokenKey = stringPreferencesKey("yandex_token")
    private val lastSpendKey = stringPreferencesKey("last_spend_account")
    private val fontKey = floatPreferencesKey("font_scale")
    private val expenseAccountKey = stringPreferencesKey("default_expense_account")
    private val incomeAccountKey = stringPreferencesKey("default_income_account")
    private val monthStartKey = intPreferencesKey("month_start_day")
    private val buttonShapeKey = stringPreferencesKey("button_shape")
    private val amoledBlackKey = booleanPreferencesKey("amoled_black")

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
        prefs[fontKey]?.takeIf { it in FONT_SCALES } ?: 1f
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

    val monthStartDay: Flow<Int> = context.settingsStore.data.map { (it[monthStartKey] ?: 1).coerceIn(1, 28) }

    suspend fun setMonthStartDay(day: Int) {
        context.settingsStore.edit { it[monthStartKey] = day.coerceIn(1, 28) }
    }

    suspend fun monthStartDayNow(): Int = context.settingsStore.data.first()[monthStartKey]?.coerceIn(1, 28) ?: 1

    val buttonShape: Flow<ButtonShape> = context.settingsStore.data.map { prefs ->
        when (prefs[buttonShapeKey]) {
            "square" -> ButtonShape.SQUARE
            else -> ButtonShape.ROUND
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
}
