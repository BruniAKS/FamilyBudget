package ru.familybudget.core.category

import ru.familybudget.core.model.Category
import ru.familybudget.core.model.CategoryKind

object Taxonomy {
    val categories: List<Category> = listOf(
        expense("cat_food", "Питание", "Обязательные", "food", 0xFF8A4B12, 0xFFF8E3CF, 10),
        expense("cat_home", "Жильё и ЖКХ", "Обязательные", "home", 0xFF1B6B42, 0xFFD7F0E2, 20),
        expense("cat_telecom", "Связь", "Обязательные", "phone", 0xFF243E86, 0xFFDDE4F8, 30),
        expense("cat_auto", "Авто", "Обязательные", "car", 0xFF7A5610, 0xFFF8E8B8, 40),
        expense("cat_kids", "Дети", "Обязательные", "child", 0xFF8C2C60, 0xFFF8D4E6, 50),
        expense("cat_health", "Здоровье", "Обязательные", "health", 0xFF0E6A58, 0xFFD4F1EB, 60),
        expense("cat_pets", "Животные", "Обязательные", "pets", 0xFF1E4E86, 0xFFD6E6F8, 70),
        expense("cat_credit", "Платежи по кредиту", "Обязательные", "credit", 0xFF6E2E28, 0xFFF6D9D4, 80),
        expense("cat_tax", "Мат. помощь и налоги", "Обязательные", "tax", 0xFF5C3D20, 0xFFF3E4D2, 90),
        expense("cat_travel", "Отдых", "Образ жизни", "travel", 0xFF9B3040, 0xFFFAD6D6, 100),
        expense("cat_fun", "Развлечения", "Образ жизни", "fun", 0xFF8A3E22, 0xFFF8D8C8, 110),
        expense("cat_hobby", "Хобби", "Образ жизни", "hobby", 0xFF7A4A12, 0xFFF8E2C4, 120),
        expense("cat_gifts", "Подарки", "Образ жизни", "gift", 0xFF5C3D8A, 0xFFE6DCF8, 130),
        expense("cat_clothes", "Одежда", "Образ жизни", "clothes", 0xFF5A3A86, 0xFFE8DCF6, 140),
        expense("cat_unplanned", "Внеплановые", "Прочее", "alert", 0xFF8A3030, 0xFFF8D8D8, 150),
        expense("cat_work", "Расходы на работу", "Прочее", "work", 0xFF3E4A32, 0xFFE4ECD8, 160),
        expense("cat_other", "Прочее", "Прочее", "other", 0xFF4E4944, 0xFFECE7E0, 170),
        income("cat_salary", "Зарплата", "salary", 0xFF0E6B3C, 0xFFD7F3E4, 200),
        income("cat_bonus", "Премия", "bonus", 0xFF0E6B3C, 0xFFD7F3E4, 210),
        income("cat_invest_withdraw", "Вывод с инвест.счета", "invest", 0xFF1B5E4A, 0xFFD5F0E6, 215),
        income("cat_savings", "Сбережения", "savings", 0xFF0E6B3C, 0xFFD7F3E4, 216),
        income("cat_refund", "Возврат средств", "refund", 0xFF1B5E4A, 0xFFD5F0E6, 217),
        income("cat_business", "Бизнес", "business", 0xFF243E86, 0xFFDDE4F8, 218),
        income("cat_gift_income", "Подарок", "gift", 0xFF8C2C60, 0xFFF8D4E6, 219),
        income("cat_credit_income", "Кредит", "loan", 0xFF6E2E28, 0xFFF6D9D4, 221),
        income("cat_interest", "Проценты", "interest", 0xFF1B5E4A, 0xFFD5F0E6, 222),
        income("cat_other_income", "Прочие", "income", 0xFF1B5E4A, 0xFFD5F0E6, 230),
    )

    const val INVEST_WITHDRAW = "cat_invest_withdraw"
    const val CREDIT_INCOME = "cat_credit_income"
    const val CREDIT_PAYMENT = "cat_credit"

    fun byId(id: String?): Category? = categories.firstOrNull { it.id == id }

    private fun expense(
        id: String,
        name: String,
        group: String,
        icon: String,
        color: Long,
        container: Long,
        sort: Int,
    ) = Category(id, name, CategoryKind.EXPENSE, group, icon, color, container, false, sort)

    private fun income(
        id: String,
        name: String,
        icon: String,
        color: Long,
        container: Long,
        sort: Int,
    ) = Category(id, name, CategoryKind.INCOME, "Доходы", icon, color, container, false, sort)
}
