package ru.familybudget.core.importing

import ru.familybudget.core.model.CategoryRule
import ru.familybudget.core.model.RuleKind

data class Suggestion(val categoryId: String?, val reason: String, val confident: Boolean)

object CategorySuggest {
    private val bankCategories = mapOf(
        "супермаркеты" to "cat_food",
        "продукты" to "cat_food",
        "рестораны" to "cat_food",
        "фастфуд" to "cat_food",
        "кафе" to "cat_food",
        "транспорт" to "cat_auto",
        "такси" to "cat_auto",
        "заправки" to "cat_auto",
        "автомобиль" to "cat_auto",
        "жкх" to "cat_home",
        "дом и ремонт" to "cat_home",
        "связь" to "cat_telecom",
        "мобильная связь" to "cat_telecom",
        "аптеки" to "cat_health",
        "здоровье" to "cat_health",
        "медицина" to "cat_health",
        "одежда и обувь" to "cat_clothes",
        "одежда" to "cat_clothes",
        "развлечения" to "cat_fun",
        "кино" to "cat_fun",
        "путешествия" to "cat_travel",
        "отели" to "cat_travel",
        "авиабилеты" to "cat_travel",
        "образование" to "cat_kids",
        "дети" to "cat_kids",
        "животные" to "cat_pets",
        "питомцы" to "cat_pets",
        "подарки" to "cat_gifts",
        "хобби" to "cat_hobby",
        "зарплата" to "cat_salary",
        "проценты" to "cat_interest",
    )

    private val mcc = mapOf(
        "5411" to "cat_food",
        "5499" to "cat_food",
        "5812" to "cat_food",
        "5814" to "cat_food",
        "5541" to "cat_auto",
        "5542" to "cat_auto",
        "4111" to "cat_auto",
        "4121" to "cat_auto",
        "4900" to "cat_home",
        "4814" to "cat_telecom",
        "5912" to "cat_health",
        "5651" to "cat_clothes",
        "5691" to "cat_clothes",
        "7832" to "cat_fun",
        "7011" to "cat_travel",
        "4722" to "cat_travel",
        "4511" to "cat_travel",
        "8211" to "cat_kids",
        "5995" to "cat_pets",
    )

    private val keywords = listOf(
        "пятерочка" to "cat_food",
        "pyaterochka" to "cat_food",
        "магнит" to "cat_food",
        "перекресток" to "cat_food",
        "вкусвилл" to "cat_food",
        "vkusvill" to "cat_food",
        "лента" to "cat_food",
        "азс" to "cat_auto",
        "лукойл" to "cat_auto",
        "lukoil" to "cat_auto",
        "газпромнефть" to "cat_auto",
        "роснефть" to "cat_auto",
        "яндекс go" to "cat_auto",
        "yandex go" to "cat_auto",
        "аптека" to "cat_health",
        "горздрав" to "cat_health",
        "мтс" to "cat_telecom",
        "билайн" to "cat_telecom",
        "мегафон" to "cat_telecom",
        "теле2" to "cat_telecom",
        "tele2" to "cat_telecom",
        "жкх" to "cat_home",
        "мосэнерго" to "cat_home",
        "коммунал" to "cat_home",
        "детский мир" to "cat_kids",
        "зоомагазин" to "cat_pets",
        "ветклин" to "cat_pets",
        "кино" to "cat_fun",
        "отель" to "cat_travel",
        "hotel" to "cat_travel",
        "авиа" to "cat_travel",
        "заработ" to "cat_salary",
        "зарплат" to "cat_salary",
    )

    fun suggest(row: StatementRow, rules: List<CategoryRule>): Suggestion {
        val mccNorm = normalizeMcc(row.mcc)
        val merchant = normalizeMerchant(row.description)
        val bankCat = row.bankCategory?.lowercase()?.replace('ё', 'е')?.trim()?.takeIf { it.isNotEmpty() }

        rules.firstOrNull { it.kind == RuleKind.MCC && mccNorm != null && it.pattern == mccNorm }?.let {
            return Suggestion(it.categoryId, "ваше правило MCC", true)
        }
        rules.filter { it.kind == RuleKind.MERCHANT }.firstOrNull { rule ->
            val pattern = rule.pattern.lowercase()
            pattern.length >= 3 && merchant.contains(pattern)
        }?.let { return Suggestion(it.categoryId, "ваше правило", true) }
        if (bankCat != null) {
            rules.firstOrNull { it.kind == RuleKind.BANK_CATEGORY && it.pattern == bankCat }?.let {
                return Suggestion(it.categoryId, "ваше правило категории", true)
            }
            bankCategories[bankCat]?.let { return Suggestion(it, "категория банка", true) }
        }
        if (mccNorm != null) {
            mcc[mccNorm]?.let { return Suggestion(it, "MCC", true) }
        }
        keywords.firstOrNull { merchant.contains(it.first) }?.let {
            return Suggestion(it.second, "название", true)
        }
        return Suggestion(null, "нет совпадения", false)
    }

    fun normalizeMcc(raw: String?): String? {
        val digits = raw?.filter { it.isDigit() } ?: return null
        val trimmed = digits.trimStart('0')
        if (trimmed.isEmpty()) return null
        return trimmed.padStart(4, '0')
    }

    fun normalizeMerchant(description: String): String =
        description.lowercase()
            .replace('ё', 'е')
            .replace(Regex("[^a-zа-я0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun rulePattern(description: String): String? {
        val stop = setOf(
            "оплата", "покупка", "перевод", "сбп", "sbp", "moscow", "moskva", "spb",
            "card", "карте", "товара", "товаров", "услуг",
        )
        val tokens = normalizeMerchant(description).split(' ').filter { it.length >= 3 && it !in stop }
        if (tokens.isEmpty()) return null
        return tokens.take(3).joinToString(" ")
    }
}
