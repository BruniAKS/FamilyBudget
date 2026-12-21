package ru.familybudget.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import ru.familybudget.app.R

data class IconItem(
    val key: String,
    val label: String,
    @DrawableRes val resId: Int,
    val sectionId: String,
)

data class IconSection(
    val id: String,
    val title: String,
    val icons: List<IconItem>,
)

data class PaletteColor(val idx: Int, val name: String, val color: Color)

object PaletteColors {
    val all: List<PaletteColor> = listOf(
        PaletteColor(0, "Оранжевый", Color(0xFFD9823B)),
        PaletteColor(1, "Жёлтый", Color(0xFFD4B23A)),
        PaletteColor(2, "Зелёный", Color(0xFF4CA86A)),
        PaletteColor(3, "Голубой", Color(0xFF3FA6C4)),
        PaletteColor(4, "Синий", Color(0xFF4D7EC7)),
        PaletteColor(5, "Фиолетовый", Color(0xFF8C5CC7)),
        PaletteColor(6, "Розовый", Color(0xFFC94F8C)),
        PaletteColor(7, "Красный", Color(0xFFD15454)),
    )

    fun colorFor(idx: Int?): Color {
        val safe = idx ?: 0
        return all.getOrElse(safe.mod(all.size)) { all[0] }.color
    }
}

object IconCatalog {
    val sections: List<IconSection> = listOf(
        IconSection("basic", "Основные", listOf(
            IconItem("star", "Звезда", R.drawable.ic_cat_star, "basic"),
            IconItem("folder", "Папка", R.drawable.ic_cat_folder, "basic"),
            IconItem("tag", "Метка", R.drawable.ic_cat_tag, "basic"),
            IconItem("bookmark", "Закладка", R.drawable.ic_cat_bookmark, "basic"),
            IconItem("heart", "Сердце", R.drawable.ic_cat_heart, "basic"),
            IconItem("bolt", "Молния", R.drawable.ic_cat_bolt, "basic"),
            IconItem("flag", "Флаг", R.drawable.ic_cat_flag, "basic"),
            IconItem("bell", "Звонок", R.drawable.ic_cat_bell, "basic"),
            IconItem("check", "Галочка", R.drawable.ic_cat_check, "basic"),
            IconItem("grid", "Разное", R.drawable.ic_cat_grid, "basic"),
        )),
        IconSection("home", "Дом", listOf(
            IconItem("home", "Дом", R.drawable.ic_cat_home, "home"),
            IconItem("apartment", "Квартира", R.drawable.ic_cat_apartment, "home"),
            IconItem("bed", "Кровать", R.drawable.ic_cat_bed, "home"),
            IconItem("sofa", "Диван", R.drawable.ic_cat_sofa, "home"),
            IconItem("lamp", "Лампа", R.drawable.ic_cat_lamp, "home"),
            IconItem("water", "Вода", R.drawable.ic_cat_water, "home"),
            IconItem("flame", "Газ/Тепло", R.drawable.ic_cat_flame, "home"),
            IconItem("bulb", "Свет", R.drawable.ic_cat_bulb, "home"),
            IconItem("wrench", "Ремонт", R.drawable.ic_cat_wrench, "home"),
            IconItem("brush", "Покраска", R.drawable.ic_cat_brush, "home"),
            IconItem("clean", "Уборка", R.drawable.ic_cat_clean, "home"),
            IconItem("key", "Ключи", R.drawable.ic_cat_key, "home"),
        )),
        IconSection("food", "Питание", listOf(
            IconItem("restaurant", "Ресторан", R.drawable.ic_cat_restaurant, "food"),
            IconItem("cart", "Продукты", R.drawable.ic_cat_cart, "food"),
            IconItem("coffee", "Кофе", R.drawable.ic_cat_coffee, "food"),
            IconItem("pizza", "Пицца", R.drawable.ic_cat_pizza, "food"),
            IconItem("cake", "Десерт", R.drawable.ic_cat_cake, "food"),
            IconItem("drink", "Напитки", R.drawable.ic_cat_drink, "food"),
            IconItem("apple", "Фрукты", R.drawable.ic_cat_apple, "food"),
            IconItem("basket", "Корзина", R.drawable.ic_cat_basket, "food"),
            IconItem("delivery", "Доставка", R.drawable.ic_cat_delivery, "food"),
            IconItem("icecream", "Сладости", R.drawable.ic_cat_icecream, "food"),
        )),
        IconSection("auto", "Авто и транспорт", listOf(
            IconItem("car", "Авто", R.drawable.ic_cat_car, "auto"),
            IconItem("gas", "АЗС", R.drawable.ic_cat_gas, "auto"),
            IconItem("taxi", "Такси", R.drawable.ic_cat_taxi, "auto"),
            IconItem("bus", "Автобус", R.drawable.ic_cat_bus, "auto"),
            IconItem("train", "Поезд", R.drawable.ic_cat_train, "auto"),
            IconItem("parking", "Парковка", R.drawable.ic_cat_parking, "auto"),
            IconItem("bike", "Велосипед", R.drawable.ic_cat_bike, "auto"),
            IconItem("wash", "Мойка", R.drawable.ic_cat_wash, "auto"),
            IconItem("service", "Сервис", R.drawable.ic_cat_service, "auto"),
        )),
        IconSection("family", "Семья и дети", listOf(
            IconItem("family", "Семья", R.drawable.ic_cat_family, "family"),
            IconItem("child", "Дети", R.drawable.ic_cat_child, "family"),
            IconItem("school", "Учёба", R.drawable.ic_cat_school, "family"),
            IconItem("book", "Книги", R.drawable.ic_cat_book, "family"),
            IconItem("toy", "Игрушки", R.drawable.ic_cat_toy, "family"),
            IconItem("baby", "Коляска", R.drawable.ic_cat_baby, "family"),
            IconItem("person", "Человек", R.drawable.ic_cat_person, "family"),
        )),
        IconSection("health", "Здоровье и красота", listOf(
            IconItem("medkit", "Аптека", R.drawable.ic_cat_medkit, "health"),
            IconItem("hospital", "Врач", R.drawable.ic_cat_hospital, "health"),
            IconItem("pill", "Лекарства", R.drawable.ic_cat_pill, "health"),
            IconItem("tooth", "Стоматолог", R.drawable.ic_cat_tooth, "health"),
            IconItem("spa", "Красота", R.drawable.ic_cat_spa, "health"),
            IconItem("scissors", "Стрижка", R.drawable.ic_cat_scissors, "health"),
            IconItem("glasses", "Оптика", R.drawable.ic_cat_glasses, "health"),
        )),
        IconSection("sport", "Спорт и хобби", listOf(
            IconItem("fitness", "Фитнес", R.drawable.ic_cat_fitness, "sport"),
            IconItem("ball", "Спорт", R.drawable.ic_cat_ball, "sport"),
            IconItem("fish", "Рыбалка", R.drawable.ic_cat_fish, "sport"),
            IconItem("tent", "Походы", R.drawable.ic_cat_tent, "sport"),
            IconItem("ski", "Лыжи", R.drawable.ic_cat_ski, "sport"),
            IconItem("swim", "Бассейн", R.drawable.ic_cat_swim, "sport"),
            IconItem("camera", "Фото", R.drawable.ic_cat_camera, "sport"),
            IconItem("music", "Музыка", R.drawable.ic_cat_music, "sport"),
            IconItem("palette", "Творчество", R.drawable.ic_cat_palette, "sport"),
            IconItem("gamepad", "Игры", R.drawable.ic_cat_gamepad, "sport"),
        )),
        IconSection("travel", "Отдых и путешествия", listOf(
            IconItem("plane", "Самолёт", R.drawable.ic_cat_plane, "travel"),
            IconItem("beach", "Отдых", R.drawable.ic_cat_beach, "travel"),
            IconItem("hotel", "Отель", R.drawable.ic_cat_hotel, "travel"),
            IconItem("luggage", "Чемодан", R.drawable.ic_cat_luggage, "travel"),
            IconItem("map", "Карта", R.drawable.ic_cat_map, "travel"),
            IconItem("sun", "Солнце", R.drawable.ic_cat_sun, "travel"),
            IconItem("mountain", "Горы", R.drawable.ic_cat_mountain, "travel"),
        )),
        IconSection("finance", "Финансы и активы", listOf(
            IconItem("wallet", "Кошелёк", R.drawable.ic_cat_wallet, "finance"),
            IconItem("card", "Карта", R.drawable.ic_cat_card, "finance"),
            IconItem("bank", "Банк", R.drawable.ic_cat_bank, "finance"),
            IconItem("coins", "Монеты", R.drawable.ic_cat_coins, "finance"),
            IconItem("cash", "Наличные", R.drawable.ic_cat_cash, "finance"),
            IconItem("chart_up", "Инвестиции", R.drawable.ic_cat_chart_up, "finance"),
            IconItem("piggy", "Накопления", R.drawable.ic_cat_piggy, "finance"),
            IconItem("gold", "Золото", R.drawable.ic_cat_gold, "finance"),
            IconItem("currency", "Валюта", R.drawable.ic_cat_currency, "finance"),
            IconItem("safe", "Депозит", R.drawable.ic_cat_safe, "finance"),
            IconItem("percent", "Кредит/Процент", R.drawable.ic_cat_percent, "finance"),
            IconItem("receipt", "Налоги/Чеки", R.drawable.ic_cat_receipt, "finance"),
            IconItem("shield", "Страховка", R.drawable.ic_cat_shield, "finance"),
            IconItem("building", "Недвижимость", R.drawable.ic_cat_building, "finance"),
        )),
        IconSection("shopping", "Покупки и одежда", listOf(
            IconItem("bag", "Покупки", R.drawable.ic_cat_bag, "shopping"),
            IconItem("shirt", "Одежда", R.drawable.ic_cat_shirt, "shopping"),
            IconItem("shoe", "Обувь", R.drawable.ic_cat_shoe, "shopping"),
            IconItem("watch", "Часы", R.drawable.ic_cat_watch, "shopping"),
            IconItem("diamond", "Украшения", R.drawable.ic_cat_diamond, "shopping"),
            IconItem("store", "Магазин", R.drawable.ic_cat_store, "shopping"),
            IconItem("box", "Посылка", R.drawable.ic_cat_box, "shopping"),
        )),
        IconSection("pets", "Животные", listOf(
            IconItem("paw", "Питомцы", R.drawable.ic_cat_paw, "pets"),
            IconItem("bone", "Корм", R.drawable.ic_cat_bone, "pets"),
            IconItem("cat", "Кот", R.drawable.ic_cat_cat, "pets"),
        )),
        IconSection("tech", "Связь, техника и работа", listOf(
            IconItem("phone", "Телефон", R.drawable.ic_cat_phone, "tech"),
            IconItem("wifi", "Интернет", R.drawable.ic_cat_wifi, "tech"),
            IconItem("laptop", "Ноутбук", R.drawable.ic_cat_laptop, "tech"),
            IconItem("briefcase", "Работа", R.drawable.ic_cat_briefcase, "tech"),
            IconItem("cloud", "Подписки", R.drawable.ic_cat_cloud, "tech"),
            IconItem("code", "Софт/IT", R.drawable.ic_cat_code, "tech"),
            IconItem("tv", "ТВ/Кино", R.drawable.ic_cat_tv, "tech"),
            IconItem("headphones", "Аудио", R.drawable.ic_cat_headphones, "tech"),
        )),
        IconSection("fun", "Развлечения и подарки", listOf(
            IconItem("gift", "Подарок", R.drawable.ic_cat_gift, "fun"),
            IconItem("ticket", "Билеты", R.drawable.ic_cat_ticket, "fun"),
            IconItem("movie", "Кино", R.drawable.ic_cat_movie, "fun"),
            IconItem("flower", "Цветы", R.drawable.ic_cat_flower, "fun"),
            IconItem("party", "Праздник", R.drawable.ic_cat_party, "fun"),
            IconItem("trophy", "Награда", R.drawable.ic_cat_trophy, "fun"),
        )),
        IconSection("income", "Доходы", listOf(
            IconItem("salary", "Зарплата", R.drawable.ic_cat_salary, "income"),
            IconItem("bonus", "Премия", R.drawable.ic_cat_bonus, "income"),
            IconItem("refund", "Возврат", R.drawable.ic_cat_refund, "income"),
            IconItem("business", "Бизнес", R.drawable.ic_cat_business, "income"),
            IconItem("dividend", "Дивиденды", R.drawable.ic_cat_dividend, "income"),
            IconItem("transfer_in", "Поступление", R.drawable.ic_cat_transfer_in, "income"),
        )),
    )

    val byKey: Map<String, IconItem> = sections.flatMap { it.icons }.associateBy { it.key }

    @DrawableRes
    fun resFor(key: String?): Int = byKey[key]?.resId ?: R.drawable.ic_cat_star

    fun defaultIconFor(name: String): String {
        val n = name.lowercase()
        return when {
            "продукт" in n || "еда" in n || "питан" in n -> "cart"
            "кафе" in n || "ресторан" in n -> "restaurant"
            "кофе" in n -> "coffee"
            "дом" in n || "жкх" in n || "кварт" in n -> "home"
            "ремонт" in n -> "wrench"
            "авто" in n || "машин" in n -> "car"
            "азс" in n || "бензин" in n || "топлив" in n -> "gas"
            "такси" in n || "каршер" in n -> "taxi"
            "транспорт" in n || "метро" in n || "автобус" in n -> "bus"
            "дет" in n || "ребён" in n || "ребен" in n -> "child"
            "учёб" in n || "учеб" in n || "образ" in n || "школ" in n -> "school"
            "здоров" in n || "врач" in n || "мед" in n -> "hospital"
            "аптек" in n || "лекарств" in n -> "medkit"
            "красот" in n || "спа" in n -> "spa"
            "спорт" in n || "фитнес" in n -> "fitness"
            "рыбалк" in n -> "fish"
            "хобби" in n -> "palette"
            "отдых" in n || "путеш" in n || "отпуск" in n -> "beach"
            "одежд" in n -> "shirt"
            "покуп" in n || "товар" in n -> "bag"
            "животн" in n || "питом" in n -> "paw"
            "связ" in n || "телефон" in n -> "phone"
            "интернет" in n -> "wifi"
            "подпис" in n || "софт" in n -> "cloud"
            "подар" in n -> "gift"
            "развлеч" in n || "кино" in n -> "movie"
            "кредит" in n || "ипотек" in n -> "percent"
            "налог" in n || "штраф" in n || "пени" in n -> "receipt"
            "инвест" in n -> "chart_up"
            "депозит" in n || "вклад" in n -> "safe"
            "резерв" in n || "сбереж" in n || "накоп" in n -> "piggy"
            "золот" in n -> "gold"
            "валют" in n -> "currency"
            "недвиж" in n -> "building"
            "налич" in n -> "cash"
            "карт" in n -> "card"
            "зарплат" in n -> "salary"
            "преми" in n -> "bonus"
            "возврат" in n -> "refund"
            "бизнес" in n -> "business"
            else -> "star"
        }
    }
}
