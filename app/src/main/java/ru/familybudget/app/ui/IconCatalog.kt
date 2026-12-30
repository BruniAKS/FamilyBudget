package ru.familybudget.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import ru.familybudget.app.R

data class IconItem(
    val key: String,
    val label: String,
    @DrawableRes val resId: Int,
    val section: String,
    val tags: String = "",
)

data class IconSection(
    val id: String,
    val title: String,
    val items: List<IconItem>,
)

object PaletteColors {
    // 0..15 retain their old values. Custom colors are opaque ARGB integers.
    val standard = listOf(
        Color(0xFFAF3048),
        Color(0xFFC34138),
        Color(0xFFBC5121),
        Color(0xFFA76210),
        Color(0xFF887418),
        Color(0xFF63802B),
        Color(0xFF307F4A),
        Color(0xFF08795E),
        Color(0xFF00777B),
        Color(0xFF086E91),
        Color(0xFF3066B0),
        Color(0xFF514EB7),
        Color(0xFF802248),
        Color(0xFF99352D),
        Color(0xFF924319),
        Color(0xFF82520E),
        Color(0xFF63611B),
        Color(0xFF426724),
        Color(0xFF136440),
        Color(0xFF005C50),
        Color(0xFF04596A),
        Color(0xFF144D74),
        Color(0xFF284885),
        Color(0xFF433680),
        Color(0xFF793EB9),
        Color(0xFF99409D),
        Color(0xFFB33179),
        Color(0xFFA4455D),
        Color(0xFF865443),
        Color(0xFF735A66),
        Color(0xFF455C78),
        Color(0xFF536C77),
        Color(0xFF4B7168),
        Color(0xFF37658C),
        Color(0xFF59569A),
        Color(0xFF313D52)
    )

    val darkColors: List<Color> = listOf(
        Color(0xFFF97316), // 0 Оранжевый
        Color(0xFF3B82F6), // 1 Синий
        Color(0xFF22C55E), // 2 Зелёный
        Color(0xFFEF4444), // 3 Красный
        Color(0xFFA855F7), // 4 Фиолетовый
        Color(0xFF14B8A6), // 5 Бирюзовый
        Color(0xFFF59E0B), // 6 Янтарный
        Color(0xFF94A3B8), // 7 Серебристый
        Color(0xFFEC4899), // 8 Розовый
        Color(0xFF6366F1), // 9 Индиго
        Color(0xFF06B6D4), // 10 Голубой
        Color(0xFF84CC16), // 11 Лайм
        Color(0xFFFB7185), // 12 Коралловый
        Color(0xFFEAB308), // 13 Золотой
        Color(0xFF10B981), // 14 Мятный
        Color(0xFFD946EF), // 15 Фуксия
    )

    val lightColors: List<Color> = listOf(
        Color(0xFFF97316), // 0 Оранжевый
        Color(0xFF3B82F6), // 1 Синий
        Color(0xFF22C55E), // 2 Зелёный
        Color(0xFFEF4444), // 3 Красный
        Color(0xFFA855F7), // 4 Фиолетовый
        Color(0xFF14B8A6), // 5 Бирюзовый
        Color(0xFFF59E0B), // 6 Янтарный
        Color(0xFF64748B), // 7 Серебристый
        Color(0xFFEC4899), // 8 Розовый
        Color(0xFF6366F1), // 9 Индиго
        Color(0xFF06B6D4), // 10 Голубой
        Color(0xFF65A30D), // 11 Лайм
        Color(0xFFFB7185), // 12 Коралловый
        Color(0xFFCA8A04), // 13 Золотой
        Color(0xFF10B981), // 14 Мятный
        Color(0xFFD946EF), // 15 Фуксия
    )

    val colors: List<Color> = darkColors

    val names: List<String> = listOf(
        "Оранжевый", "Синий", "Зелёный", "Красный", "Фиолетовый", "Бирюзовый", "Янтарный", "Серебристый",
        "Розовый", "Индиго", "Голубой", "Лайм", "Коралловый", "Золотой", "Мятный", "Фуксия",
    )

    fun colorFor(index: Int?, dark: Boolean = true): Color {
        if (index != null && index < 0) return Color(index)
        if (index != null && index >= 16) return standard.getOrElse(index - 16) { standard.first() }
        val idx = (index ?: 0).coerceIn(0, darkColors.lastIndex)
        return if (dark) darkColors[idx] else lightColors[idx]
    }

    fun colorFor(index: Int?): Color = colorFor(index, true)
}

object IconCatalog {
    val sections: List<IconSection> = listOf(
        IconSection("finance", "Финансы", listOf(
            IconItem("wallet", "Кошелёк", R.drawable.ic_cat_wallet, "finance", "кошелёк деньги наличные счёт"),
            IconItem("card", "Карта", R.drawable.ic_cat_card, "finance", "карта банковская дебетовая кредитка"),
            IconItem("bank", "Банк", R.drawable.ic_cat_bank, "finance", "банк счёт втб сбер тинькофф альфа"),
            IconItem("coins", "Монеты", R.drawable.ic_cat_coins, "finance", "монеты мелочь деньги кэш"),
            IconItem("cash", "Наличные", R.drawable.ic_cat_cash, "finance", "наличные купюры деньги кэш"),
            IconItem("chart_up", "Инвестиции", R.drawable.ic_cat_chart_up, "finance", "инвестиции акции брокер рост рынок"),
            IconItem("piggy", "Накопления", R.drawable.ic_cat_piggy, "finance", "накопления копилка резерв сбережения"),
            IconItem("gold", "Золото", R.drawable.ic_cat_gold, "finance", "золото слиток металл актив резерв"),
            IconItem("currency", "Валюта", R.drawable.ic_cat_currency, "finance", "валюта доллар евро юань обмен"),
            IconItem("safe", "Депозит", R.drawable.ic_cat_safe, "finance", "депозит вклад сейф резерв сбережения"),
            IconItem("percent", "Кредит/Процент", R.drawable.ic_cat_percent, "finance", "кредит ипотека процент долг заём"),
            IconItem("receipt", "Налоги/Чеки", R.drawable.ic_cat_receipt, "finance", "налоги чеки штрафы пени квитанция"),
            IconItem("shield", "Страховка", R.drawable.ic_cat_shield, "finance", "страховка осаго каско дмс защита"),
            IconItem("building", "Недвижимость", R.drawable.ic_cat_building, "finance", "недвижимость коммерция здание актив"),
            IconItem("bitcoin", "Крипта", R.drawable.ic_cat_bitcoin, "finance", "крипта биткоин btc криптовалюта актив"),
            IconItem("dollar", "Доллар", R.drawable.ic_cat_dollar, "finance", "доллар usd валюта деньги"),
            IconItem("euro", "Евро", R.drawable.ic_cat_euro, "finance", "евро eur валюта деньги"),
            IconItem("ruble", "Рубль", R.drawable.ic_cat_ruble, "finance", "рубль rub валюта деньги"),
            IconItem("yuan", "Юань", R.drawable.ic_cat_yuan, "finance", "юань cny иена валюта"),
            IconItem("pound", "Фунт", R.drawable.ic_cat_pound, "finance", "фунт gbp валюта"),
            IconItem("bond", "Облигации", R.drawable.ic_cat_bond, "finance", "облигации офз купон бумаги инвестиции"),
            IconItem("stocks", "Акции", R.drawable.ic_cat_stocks, "finance", "акции биржа свечи трейдинг инвестиции"),
            IconItem("chart_pie", "Диаграмма", R.drawable.ic_cat_chart_pie, "finance", "диаграмма доля портфель аналитика"),
            IconItem("chart_bar", "График", R.drawable.ic_cat_chart_bar, "finance", "график столбцы отчёт аналитика"),
            IconItem("chart_down", "Убыток", R.drawable.ic_cat_chart_down, "finance", "убыток падение расход график"),
            IconItem("calculator", "Калькулятор", R.drawable.ic_cat_calculator, "finance", "калькулятор расчёт учёт бюджет"),
            IconItem("atm", "Банкомат", R.drawable.ic_cat_atm, "finance", "банкомат снятие наличные карта"),
            IconItem("qr_pay", "СБП / QR", R.drawable.ic_cat_qr_pay, "finance", "сбп qr оплата перевод телефон"),
            IconItem("invoice", "Счёт-фактура", R.drawable.ic_cat_invoice, "finance", "счёт квитанция оплата жкх документ"),
            IconItem("tax", "Налоги", R.drawable.ic_cat_tax, "finance", "налоги фнс декларация государство"),
            IconItem("fine", "Штрафы", R.drawable.ic_cat_fine, "finance", "штрафы гибдд пени комиссия"),
            IconItem("mortgage", "Ипотека", R.drawable.ic_cat_mortgage, "finance", "ипотека кредит жильё квартира"),
            IconItem("loan", "Кредит", R.drawable.ic_cat_loan, "finance", "кредит займ долг банк"),
            IconItem("charity", "Благотворит.", R.drawable.ic_cat_charity, "finance", "благотворительность помощь пожертвование"),
            IconItem("vault", "Сейф", R.drawable.ic_cat_vault, "finance", "сейф хранение резерв золото"),
            IconItem("silver", "Серебро", R.drawable.ic_cat_silver, "finance", "серебро металл слиток актив"),
            IconItem("exchange", "Обмен", R.drawable.ic_cat_exchange, "finance", "обмен валют конвертация перевод"),
            IconItem("cashback", "Кэшбэк", R.drawable.ic_cat_cashback, "finance", "кэшбэк возврат бонус баллы"),
            IconItem("alimony", "Алименты", R.drawable.ic_cat_alimony, "finance", "алименты помощь семья перевод"),
            IconItem("pension", "Пенсия", R.drawable.ic_cat_pension, "finance", "пенсия фонд нпф старость"),
            IconItem("commission", "Комиссия", R.drawable.ic_cat_commission, "finance", "комиссия банк сбор плата"),
            IconItem("debt_out", "Долг отдал", R.drawable.ic_cat_debt_out, "finance", "долг возврат заём перевод"),
            IconItem("debt_in", "Долг вернули", R.drawable.ic_cat_debt_in, "finance", "долг вернули возврат поступление"),
            IconItem("land", "Земля", R.drawable.ic_cat_land, "finance", "земля участок дача недвижимость актив"),
        )),
        IconSection("food", "Еда", listOf(
            IconItem("restaurant", "Ресторан", R.drawable.ic_cat_restaurant, "food", "ресторан кафе еда обед ужин"),
            IconItem("cart", "Продукты", R.drawable.ic_cat_cart, "food", "продукты еда супермаркет магазин тележка"),
            IconItem("coffee", "Кофе", R.drawable.ic_cat_coffee, "food", "кофе кофейня чай напиток чашка"),
            IconItem("pizza", "Пицца", R.drawable.ic_cat_pizza, "food", "пицца фастфуд еда доставка"),
            IconItem("cake", "Десерт", R.drawable.ic_cat_cake, "food", "десерт торт выпечка сладкое кондитерская"),
            IconItem("drink", "Напитки", R.drawable.ic_cat_drink, "food", "напитки бар алкоголь сок коктейль"),
            IconItem("apple", "Фрукты", R.drawable.ic_cat_apple, "food", "фрукты овощи яблоко рынок еда"),
            IconItem("basket", "Корзина", R.drawable.ic_cat_basket, "food", "корзина продукты рынок магазин еда"),
            IconItem("delivery", "Доставка", R.drawable.ic_cat_delivery, "food", "доставка еда курьер заказ"),
            IconItem("icecream", "Сладости", R.drawable.ic_cat_icecream, "food", "сладости мороженое десерт еда"),
            IconItem("burger", "Бургер", R.drawable.ic_cat_burger, "food", "бургер фастфуд еда кафе"),
            IconItem("sushi", "Суши", R.drawable.ic_cat_sushi, "food", "суши роллы японская еда доставка"),
            IconItem("bread", "Выпечка", R.drawable.ic_cat_bread, "food", "выпечка хлеб пекарня булочная еда"),
            IconItem("meat", "Мясо", R.drawable.ic_cat_meat, "food", "мясо стейк шашлык продукты еда"),
            IconItem("seafood", "Рыба", R.drawable.ic_cat_seafood, "food", "рыба морепродукты еда продукты"),
            IconItem("milk", "Молочка", R.drawable.ic_cat_milk, "food", "молоко сыр творог продукты еда"),
            IconItem("egg", "Яйца", R.drawable.ic_cat_egg, "food", "яйца завтрак продукты еда"),
            IconItem("vegetable", "Овощи", R.drawable.ic_cat_vegetable, "food", "овощи зелень салат морковь продукты"),
            IconItem("tea", "Чай", R.drawable.ic_cat_tea, "food", "чай кофейня напиток кружка"),
            IconItem("wine", "Вино", R.drawable.ic_cat_wine, "food", "вино алкоголь бар ресторан напитки"),
            IconItem("beer", "Пиво", R.drawable.ic_cat_beer, "food", "пиво бар паб алкоголь напитки"),
            IconItem("cocktail", "Коктейль", R.drawable.ic_cat_cocktail, "food", "коктейль бар напитки вечеринка"),
            IconItem("soup", "Суп", R.drawable.ic_cat_soup, "food", "суп обед столовая еда"),
            IconItem("salad", "Салат", R.drawable.ic_cat_salad, "food", "салат зож пп овощи еда"),
            IconItem("breakfast", "Завтрак", R.drawable.ic_cat_breakfast, "food", "завтрак яичница утро еда кафе"),
            IconItem("lunch", "Обед", R.drawable.ic_cat_lunch, "food", "обед бизнес-ланч столовая еда"),
            IconItem("snack", "Перекус", R.drawable.ic_cat_snack, "food", "перекус снеки чипсы еда"),
            IconItem("water_bottle", "Вода бут.", R.drawable.ic_cat_water_bottle, "food", "вода бутылка напитки спорт"),
            IconItem("cheese", "Сыр", R.drawable.ic_cat_cheese, "food", "сыр молочка деликатес продукты"),
            IconItem("chocolate", "Шоколад", R.drawable.ic_cat_chocolate, "food", "шоколад конфеты сладости десерт"),
            IconItem("donut", "Пончик", R.drawable.ic_cat_donut, "food", "пончик выпечка десерт кофе"),
            IconItem("bbq", "Гриль", R.drawable.ic_cat_bbq, "food", "гриль шашлык мангал пикник еда"),
            IconItem("market", "Рынок", R.drawable.ic_cat_market, "food", "рынок ферма продукты овощи фрукты"),
            IconItem("canteen", "Столовая", R.drawable.ic_cat_canteen, "food", "столовая обед работа еда"),
        )),
        IconSection("home", "Дом", listOf(
            IconItem("home", "Дом", R.drawable.ic_cat_home, "home", "дом жильё жкх коммуналка квартплата"),
            IconItem("apartment", "Квартира", R.drawable.ic_cat_apartment, "home", "квартира дом этаж жкх аренда"),
            IconItem("bed", "Кровать", R.drawable.ic_cat_bed, "home", "кровать спальня мебель сон"),
            IconItem("sofa", "Диван", R.drawable.ic_cat_sofa, "home", "диван мебель гостиная интерьер"),
            IconItem("lamp", "Лампа", R.drawable.ic_cat_lamp, "home", "лампа свет светильник интерьер"),
            IconItem("water", "Вода", R.drawable.ic_cat_water, "home", "вода водоканал жкх капля"),
            IconItem("flame", "Газ/Тепло", R.drawable.ic_cat_flame, "home", "газ тепло отопление жкх огонь"),
            IconItem("bulb", "Свет", R.drawable.ic_cat_bulb, "home", "свет электричество лампочка жкх"),
            IconItem("wrench", "Ремонт", R.drawable.ic_cat_wrench, "home", "ремонт инструмент мастер сантехник"),
            IconItem("brush", "Покраска", R.drawable.ic_cat_brush, "home", "покраска ремонт кисть отделка"),
            IconItem("clean", "Уборка", R.drawable.ic_cat_clean, "home", "уборка клининг чистота химия"),
            IconItem("key", "Ключи", R.drawable.ic_cat_key, "home", "ключи аренда замок квартира"),
            IconItem("rent", "Аренда", R.drawable.ic_cat_rent, "home", "аренда съём квартира жильё дом"),
            IconItem("utilities", "ЖКХ", R.drawable.ic_cat_utilities, "home", "жкх коммуналка квитанция дом"),
            IconItem("heating", "Отопление", R.drawable.ic_cat_heating, "home", "отопление батарея радиатор жкх"),
            IconItem("trash", "Вывоз мусора", R.drawable.ic_cat_trash, "home", "мусор вывоз тко жкх уборка"),
            IconItem("intercom", "Домофон", R.drawable.ic_cat_intercom, "home", "домофон охрана подъезд жкх"),
            IconItem("security", "Охрана", R.drawable.ic_cat_security, "home", "охрана сигнализация дом защита"),
            IconItem("fridge", "Техника", R.drawable.ic_cat_fridge, "home", "холодильник бытовая техника кухня дом"),
            IconItem("washer", "Стирка", R.drawable.ic_cat_washer, "home", "стиральная машина стирка прачечная дом"),
            IconItem("vacuum", "Пылесос", R.drawable.ic_cat_vacuum, "home", "пылесос робот уборка техника дом"),
            IconItem("plant", "Растения", R.drawable.ic_cat_plant, "home", "растения цветы горшок сад дом"),
            IconItem("garden", "Дача / Сад", R.drawable.ic_cat_garden, "home", "дача сад огород участок дом"),
            IconItem("hammer", "Инструмент", R.drawable.ic_cat_hammer, "home", "инструмент молоток ремонт стройка"),
            IconItem("drill", "Стройка", R.drawable.ic_cat_drill, "home", "стройка дрель ремонт материалы"),
            IconItem("paint", "Отделка", R.drawable.ic_cat_paint, "home", "отделка валик обои ремонт дом"),
            IconItem("furniture", "Мебель", R.drawable.ic_cat_furniture, "home", "мебель шкаф комод интерьер дом"),
            IconItem("kitchen", "Кухня", R.drawable.ic_cat_kitchen, "home", "кухня посуда готовка дом"),
            IconItem("bath", "Ванная", R.drawable.ic_cat_bath, "home", "ванная душ сантехника дом"),
            IconItem("towel", "Текстиль", R.drawable.ic_cat_towel, "home", "текстиль бельё полотенце шторы дом"),
            IconItem("lock", "Замок", R.drawable.ic_cat_lock, "home", "замок безопасность ключи дом"),
            IconItem("plug", "Розетка", R.drawable.ic_cat_plug, "home", "розетка электрика кабель свет"),
            IconItem("door", "Дверь", R.drawable.ic_cat_door, "home", "дверь ремонт квартира вход"),
            IconItem("window", "Окна", R.drawable.ic_cat_window, "home", "окна балкон ремонт квартира"),
        )),
        IconSection("auto", "Транспорт", listOf(
            IconItem("car", "Авто", R.drawable.ic_cat_car, "auto", "авто машина автомобиль транспорт"),
            IconItem("gas", "АЗС", R.drawable.ic_cat_gas, "auto", "азс бензин топливо заправка авто"),
            IconItem("taxi", "Такси", R.drawable.ic_cat_taxi, "auto", "такси поездка яндекс убер авто"),
            IconItem("bus", "Автобус", R.drawable.ic_cat_bus, "auto", "автобус транспорт проезд общественный"),
            IconItem("train", "Поезд", R.drawable.ic_cat_train, "auto", "поезд электричка ржд метро транспорт"),
            IconItem("parking", "Парковка", R.drawable.ic_cat_parking, "auto", "парковка стоянка авто штраф"),
            IconItem("bike", "Велосипед", R.drawable.ic_cat_bike, "auto", "велосипед самокат транспорт спорт"),
            IconItem("wash", "Мойка", R.drawable.ic_cat_wash, "auto", "мойка автомойка чистка авто"),
            IconItem("service", "Сервис", R.drawable.ic_cat_service, "auto", "сервис сто ремонт авто техосмотр"),
            IconItem("metro", "Метро", R.drawable.ic_cat_metro, "auto", "метро подземка транспорт проезд"),
            IconItem("tram", "Трамвай", R.drawable.ic_cat_tram, "auto", "трамвай транспорт проезд город"),
            IconItem("scooter", "Самокат", R.drawable.ic_cat_scooter, "auto", "самокат кикшеринг транспорт город"),
            IconItem("moto", "Мотоцикл", R.drawable.ic_cat_moto, "auto", "мотоцикл байк транспорт авто"),
            IconItem("truck", "Грузовик", R.drawable.ic_cat_truck, "auto", "грузовик переезд доставка транспорт"),
            IconItem("tire", "Шины", R.drawable.ic_cat_tire, "auto", "шины резина шиномонтаж авто"),
            IconItem("oil", "Масло", R.drawable.ic_cat_oil, "auto", "масло то жидкость сервис авто"),
            IconItem("ev_charge", "Электрокар", R.drawable.ic_cat_ev_charge, "auto", "электрокар зарядка электромобиль авто"),
            IconItem("toll", "Платная дор.", R.drawable.ic_cat_toll, "auto", "платная дорога трасса транспондер авто"),
            IconItem("car_ins", "ОСАГО/КАСКО", R.drawable.ic_cat_car_ins, "auto", "осаго каско страховка авто"),
            IconItem("carshare", "Каршеринг", R.drawable.ic_cat_carshare, "auto", "каршеринг аренда авто машина"),
            IconItem("parts", "Запчасти", R.drawable.ic_cat_parts, "auto", "запчасти детали ремонт авто"),
            IconItem("garage", "Гараж", R.drawable.ic_cat_garage, "auto", "гараж паркинг машиноместо авто"),
            IconItem("ship", "Корабль", R.drawable.ic_cat_ship, "auto", "корабль паром катер яхта транспорт"),
            IconItem("helicopter", "Вертолёт", R.drawable.ic_cat_helicopter, "auto", "вертолёт авиация полёт транспорт"),
            IconItem("steering", "Вождение", R.drawable.ic_cat_steering, "auto", "вождение автошкола права авто"),
            IconItem("speed", "Штраф ГИБДД", R.drawable.ic_cat_speed, "auto", "штраф гибдд скорость камера авто"),
            IconItem("pass_card", "Проездной", R.drawable.ic_cat_pass_card, "auto", "проездной тройка подорожник транспорт"),
        )),
        IconSection("health", "Здоровье", listOf(
            IconItem("medkit", "Аптека", R.drawable.ic_cat_medkit, "health", "аптека лекарства здоровье медицина"),
            IconItem("hospital", "Врач", R.drawable.ic_cat_hospital, "health", "врач клиника больница медицина здоровье"),
            IconItem("pill", "Лекарства", R.drawable.ic_cat_pill, "health", "лекарства таблетки витамины аптека"),
            IconItem("tooth", "Стоматолог", R.drawable.ic_cat_tooth, "health", "стоматолог зубы дантист врач"),
            IconItem("spa", "Красота", R.drawable.ic_cat_spa, "health", "красота спа салон уход косметика"),
            IconItem("scissors", "Стрижка", R.drawable.ic_cat_scissors, "health", "стрижка парикмахер барбершоп салон"),
            IconItem("glasses", "Оптика", R.drawable.ic_cat_glasses, "health", "оптика очки линзы зрение"),
            IconItem("stethoscope", "Терапевт", R.drawable.ic_cat_stethoscope, "health", "терапевт врач поликлиника здоровье"),
            IconItem("syringe", "Анализы", R.drawable.ic_cat_syringe, "health", "анализы прививка укол клиника врач"),
            IconItem("lab", "Лаборатория", R.drawable.ic_cat_lab, "health", "лаборатория анализы кровь тесты врач"),
            IconItem("ambulance", "Скорая", R.drawable.ic_cat_ambulance, "health", "скорая помощь медицина врач"),
            IconItem("vitamins", "Витамины", R.drawable.ic_cat_vitamins, "health", "витамины бады аптека здоровье"),
            IconItem("eye", "Офтальмолог", R.drawable.ic_cat_eye, "health", "офтальмолог зрение глаза линзы врач"),
            IconItem("brain", "Психолог", R.drawable.ic_cat_brain, "health", "психолог психотерапия мозг здоровье"),
            IconItem("massage", "Массаж", R.drawable.ic_cat_massage, "health", "массаж спа остеопат здоровье отдых"),
            IconItem("manicure", "Маникюр", R.drawable.ic_cat_manicure, "health", "маникюр ногти салон красота"),
            IconItem("cosmetics", "Косметика", R.drawable.ic_cat_cosmetics, "health", "косметика уход крем красота"),
            IconItem("perfume", "Парфюм", R.drawable.ic_cat_perfume, "health", "парфюм духи аромат красота подарок"),
            IconItem("barber", "Барбершоп", R.drawable.ic_cat_barber, "health", "барбершоп борода стрижка салон"),
            IconItem("sauna", "Баня / Сауна", R.drawable.ic_cat_sauna, "health", "баня сауна хамам спа отдых"),
            IconItem("heartbeat", "Кардиолог", R.drawable.ic_cat_heartbeat, "health", "кардиолог пульс сердце врач здоровье"),
            IconItem("bandage", "Травма", R.drawable.ic_cat_bandage, "health", "травма пластырь аптечка медицина"),
            IconItem("thermometer", "Болезнь", R.drawable.ic_cat_thermometer, "health", "болезнь температура градусник врач"),
            IconItem("dms", "ДМС", R.drawable.ic_cat_dms, "health", "дмс полис страховка медицина"),
            IconItem("diet", "Диета / ЗОЖ", R.drawable.ic_cat_diet, "health", "диета зож питание весы здоровье"),
        )),
        IconSection("sport", "Спорт", listOf(
            IconItem("fitness", "Фитнес", R.drawable.ic_cat_fitness, "sport", "фитнес зал тренировка спорт гантели"),
            IconItem("ball", "Спорт", R.drawable.ic_cat_ball, "sport", "спорт мяч футбол волейбол баскетбол"),
            IconItem("fish", "Рыбалка", R.drawable.ic_cat_fish, "sport", "рыбалка охота хобби природа"),
            IconItem("tent", "Походы", R.drawable.ic_cat_tent, "sport", "походы палатка туризм кемпинг природа"),
            IconItem("ski", "Лыжи", R.drawable.ic_cat_ski, "sport", "лыжи сноуборд зима спорт горы"),
            IconItem("swim", "Бассейн", R.drawable.ic_cat_swim, "sport", "бассейн плавание спорт вода"),
            IconItem("camera", "Фото", R.drawable.ic_cat_camera, "sport", "фото камера съёмка хобби"),
            IconItem("music", "Музыка", R.drawable.ic_cat_music, "sport", "музыка концерт инструменты хобби"),
            IconItem("palette", "Творчество", R.drawable.ic_cat_palette, "sport", "творчество рисование хобби искусство"),
            IconItem("gamepad", "Игры", R.drawable.ic_cat_gamepad, "sport", "игры приставка компьютер хобби"),
            IconItem("run", "Бег", R.drawable.ic_cat_run, "sport", "бег марафон пробежка спорт"),
            IconItem("yoga", "Йога", R.drawable.ic_cat_yoga, "sport", "йога пилатес растяжка спорт"),
            IconItem("tennis", "Теннис", R.drawable.ic_cat_tennis, "sport", "теннис падел бадминтон спорт"),
            IconItem("football", "Футбол", R.drawable.ic_cat_football, "sport", "футбол мяч спорт игра"),
            IconItem("hockey", "Хоккей", R.drawable.ic_cat_hockey, "sport", "хоккей коньки лёд спорт"),
            IconItem("boxing", "Бокс", R.drawable.ic_cat_boxing, "sport", "бокс единоборства спорт зал"),
            IconItem("golf", "Гольф", R.drawable.ic_cat_golf, "sport", "гольф спорт клуб хобби"),
            IconItem("chess", "Шахматы", R.drawable.ic_cat_chess, "sport", "шахматы настолки игры хобби"),
            IconItem("guitar", "Гитара", R.drawable.ic_cat_guitar, "sport", "гитара музыка уроки хобби"),
            IconItem("piano", "Пианино", R.drawable.ic_cat_piano, "sport", "пианино музыка уроки хобби"),
            IconItem("mic", "Вокал", R.drawable.ic_cat_mic, "sport", "вокал караоке микрофон музыка"),
            IconItem("sewing", "Рукоделие", R.drawable.ic_cat_sewing, "sport", "рукоделие шитьё вязание хобби"),
            IconItem("bowling", "Боулинг", R.drawable.ic_cat_bowling, "sport", "боулинг развлечения спорт игра"),
            IconItem("dice", "Настолки", R.drawable.ic_cat_dice, "sport", "настолки игры кубик развлечения"),
            IconItem("diving", "Дайвинг", R.drawable.ic_cat_diving, "sport", "дайвинг море плавание спорт"),
            IconItem("climbing", "Скалолаз", R.drawable.ic_cat_climbing, "sport", "скалолазание горы спорт туризм"),
            IconItem("skates", "Коньки", R.drawable.ic_cat_skates, "sport", "коньки каток зима спорт"),
            IconItem("hunt", "Охота", R.drawable.ic_cat_hunt, "sport", "охота природа хобби лес"),
            IconItem("drone", "Дрон", R.drawable.ic_cat_drone, "sport", "дрон квадрокоптер съёмка хобби"),
            IconItem("book_club", "Курсы", R.drawable.ic_cat_book_club, "sport", "курсы мастер-класс хобби обучение"),
        )),
        IconSection("travel", "Поездки", listOf(
            IconItem("plane", "Самолёт", R.drawable.ic_cat_plane, "travel", "самолёт авиабилеты перелёт путешествия"),
            IconItem("beach", "Отдых", R.drawable.ic_cat_beach, "travel", "отдых пляж море отпуск путешествия"),
            IconItem("hotel", "Отель", R.drawable.ic_cat_hotel, "travel", "отель гостиница жильё путешествия"),
            IconItem("luggage", "Чемодан", R.drawable.ic_cat_luggage, "travel", "чемодан багаж поездка путешествия"),
            IconItem("map", "Карта", R.drawable.ic_cat_map, "travel", "карта маршрут навигация путешествия"),
            IconItem("sun", "Солнце", R.drawable.ic_cat_sun, "travel", "солнце лето отпуск погода"),
            IconItem("mountain", "Горы", R.drawable.ic_cat_mountain, "travel", "горы природа туризм путешествия"),
            IconItem("passport", "Виза/Паспорт", R.drawable.ic_cat_passport, "travel", "виза паспорт загран путешествия документы"),
            IconItem("compass", "Навигация", R.drawable.ic_cat_compass, "travel", "компас навигация поход путешествия"),
            IconItem("globe", "Заграница", R.drawable.ic_cat_globe, "travel", "заграница мир путешествия отпуск"),
            IconItem("cruise", "Круиз", R.drawable.ic_cat_cruise, "travel", "круиз лайнер море путешествия"),
            IconItem("resort", "Курорт", R.drawable.ic_cat_resort, "travel", "курорт пальма пляж море отпуск"),
            IconItem("excursion", "Экскурсии", R.drawable.ic_cat_excursion, "travel", "экскурсии музей гид путешествия"),
            IconItem("souvenir", "Сувениры", R.drawable.ic_cat_souvenir, "travel", "сувениры магниты подарки путешествия"),
            IconItem("campfire", "Кемпинг", R.drawable.ic_cat_campfire, "travel", "кемпинг костёр природа отдых"),
            IconItem("dutyfree", "Duty Free", R.drawable.ic_cat_dutyfree, "travel", "дьюти фри аэропорт покупки путешествия"),
            IconItem("airbnb", "Жильё в по.", R.drawable.ic_cat_airbnb, "travel", "жильё апартаменты бронь отель путешествия"),
            IconItem("insurance_tr", "Страх. выезд", R.drawable.ic_cat_insurance_tr, "travel", "страховка путешествия вэр защита"),
            IconItem("backpack", "Рюкзак", R.drawable.ic_cat_backpack, "travel", "рюкзак поход багаж путешествия"),
            IconItem("umbrella_tr", "Зонт", R.drawable.ic_cat_umbrella_tr, "travel", "зонт пляж погода отдых"),
            IconItem("map_pin", "Поездка", R.drawable.ic_cat_map_pin, "travel", "поездка локация маршрут путешествия"),
        )),
        IconSection("family", "Семья", listOf(
            IconItem("family", "Семья", R.drawable.ic_cat_family, "family", "семья родители родственники близкие"),
            IconItem("child", "Дети", R.drawable.ic_cat_child, "family", "дети ребёнок садик кружки"),
            IconItem("school", "Учёба", R.drawable.ic_cat_school, "family", "учёба школа университет курсы образование"),
            IconItem("book", "Книги", R.drawable.ic_cat_book, "family", "книги чтение учебники литература"),
            IconItem("toy", "Игрушки", R.drawable.ic_cat_toy, "family", "игрушки дети игры подарки"),
            IconItem("baby", "Коляска", R.drawable.ic_cat_baby, "family", "коляска малыш младенец дети"),
            IconItem("person", "Человек", R.drawable.ic_cat_person, "family", "человек личное персона профиль"),
            IconItem("kindergarten", "Детский сад", R.drawable.ic_cat_kindergarten, "family", "детский сад садик ребёнок дети"),
            IconItem("tutor", "Репетитор", R.drawable.ic_cat_tutor, "family", "репетитор занятия учёба дети"),
            IconItem("university", "ВУЗ", R.drawable.ic_cat_university, "family", "вуз институт университет учёба"),
            IconItem("stationery", "Канцтовары", R.drawable.ic_cat_stationery, "family", "канцтовары тетради ручки школа"),
            IconItem("parents", "Родители", R.drawable.ic_cat_parents, "family", "родители мама папа помощь семья"),
            IconItem("couple", "Пара", R.drawable.ic_cat_couple, "family", "пара жена муж свидание семья"),
            IconItem("wedding", "Свадьба", R.drawable.ic_cat_wedding, "family", "свадьба кольца праздник семья"),
            IconItem("nanny", "Няня", R.drawable.ic_cat_nanny, "family", "няня уход дети помощь семья"),
            IconItem("pocket_money", "Карманные", R.drawable.ic_cat_pocket_money, "family", "карманные деньги дети семья"),
            IconItem("language", "Языки", R.drawable.ic_cat_language, "family", "языки английский курсы учёба"),
            IconItem("section", "Кружки", R.drawable.ic_cat_section, "family", "кружки секция дети спорт учёба"),
            IconItem("camp", "Лагерь", R.drawable.ic_cat_camp, "family", "лагерь дети отдых лето"),
            IconItem("library", "Библиотека", R.drawable.ic_cat_library, "family", "библиотека книги подписка чтение"),
            IconItem("diapers", "Подгузники", R.drawable.ic_cat_diapers, "family", "подгузники малыш дети уход"),
            IconItem("birthday", "День рожд.", R.drawable.ic_cat_birthday, "family", "день рождения торт праздник семья"),
            IconItem("relatives", "Родственники", R.drawable.ic_cat_relatives, "family", "родственники помощь семья перевод"),
        )),
        IconSection("shopping", "Покупки", listOf(
            IconItem("bag", "Покупки", R.drawable.ic_cat_bag, "shopping", "покупки шопинг пакет магазин маркетплейс"),
            IconItem("shirt", "Одежда", R.drawable.ic_cat_shirt, "shopping", "одежда гардероб вещи магазин"),
            IconItem("shoe", "Обувь", R.drawable.ic_cat_shoe, "shopping", "обувь кроссовки ботинки магазин"),
            IconItem("watch", "Часы", R.drawable.ic_cat_watch, "shopping", "часы аксессуары гаджеты"),
            IconItem("diamond", "Украшения", R.drawable.ic_cat_diamond, "shopping", "украшения ювелирка бриллиант подарок"),
            IconItem("store", "Магазин", R.drawable.ic_cat_store, "shopping", "магазин лавка торговля покупки"),
            IconItem("box", "Посылка", R.drawable.ic_cat_box, "shopping", "посылка доставка озон вайлдберриз коробка"),
            IconItem("marketplace", "Маркетплейс", R.drawable.ic_cat_marketplace, "shopping", "маркетплейс озон вб wildberries ozon покупки"),
            IconItem("dress", "Платье", R.drawable.ic_cat_dress, "shopping", "платье одежда мода шопинг"),
            IconItem("jacket", "Верх. одежда", R.drawable.ic_cat_jacket, "shopping", "куртка пальто одежда зима покупки"),
            IconItem("jeans", "Джинсы", R.drawable.ic_cat_jeans, "shopping", "джинсы брюки одежда покупки"),
            IconItem("hat", "Голов. убор", R.drawable.ic_cat_hat, "shopping", "шапка шляпа кепка одежда"),
            IconItem("handbag", "Сумка", R.drawable.ic_cat_handbag, "shopping", "сумка аксессуары покупки шопинг"),
            IconItem("glasses_sun", "Аксессуары", R.drawable.ic_cat_glasses_sun, "shopping", "аксессуары очки ремень покупки"),
            IconItem("ring", "Кольцо", R.drawable.ic_cat_ring, "shopping", "кольцо ювелирка украшения подарок"),
            IconItem("tailor", "Ателье", R.drawable.ic_cat_tailor, "shopping", "ателье химчистка ремонт одежда"),
            IconItem("laundry", "Химчистка", R.drawable.ic_cat_laundry, "shopping", "химчистка прачечная одежда уход"),
            IconItem("discount", "Скидки", R.drawable.ic_cat_discount, "shopping", "скидки акции распродажа покупки"),
            IconItem("barcode", "Чек / Товар", R.drawable.ic_cat_barcode, "shopping", "чек товар штрихкод покупки"),
            IconItem("electronics", "Гаджеты", R.drawable.ic_cat_electronics, "shopping", "гаджеты электроника техника покупки"),
            IconItem("toys_shop", "Детский мир", R.drawable.ic_cat_toys_shop, "shopping", "детский мир игрушки одежда покупки"),
            IconItem("sport_shop", "Спорттовары", R.drawable.ic_cat_sport_shop, "shopping", "спорттовары экипировка покупки"),
            IconItem("zoo_shop", "Зоомагазин", R.drawable.ic_cat_zoo_shop, "shopping", "зоомагазин питомцы корм покупки"),
            IconItem("hardware", "Хозтовары", R.drawable.ic_cat_hardware, "shopping", "хозтовары леруа стройматериалы покупки"),
            IconItem("books_shop", "Книжный", R.drawable.ic_cat_books_shop, "shopping", "книжный магазин книги канцтовары"),
        )),
        IconSection("tech", "Техника", listOf(
            IconItem("phone", "Телефон", R.drawable.ic_cat_phone, "tech", "телефон связь мобильный смартфон"),
            IconItem("wifi", "Интернет", R.drawable.ic_cat_wifi, "tech", "интернет вайфай связь роутер"),
            IconItem("laptop", "Ноутбук", R.drawable.ic_cat_laptop, "tech", "ноутбук компьютер техника работа"),
            IconItem("briefcase", "Работа", R.drawable.ic_cat_briefcase, "tech", "работа офис дело бизнес портфель"),
            IconItem("cloud", "Подписки", R.drawable.ic_cat_cloud, "tech", "подписки облако сервисы ит"),
            IconItem("code", "Софт/IT", R.drawable.ic_cat_code, "tech", "софт программирование ит приложения"),
            IconItem("tv", "ТВ/Кино", R.drawable.ic_cat_tv, "tech", "тв телевизор кино стриминг"),
            IconItem("headphones", "Аудио", R.drawable.ic_cat_headphones, "tech", "аудио наушники музыка подкасты"),
            IconItem("desktop", "Компьютер", R.drawable.ic_cat_desktop, "tech", "компьютер пк монитор техника"),
            IconItem("tablet", "Планшет", R.drawable.ic_cat_tablet, "tech", "планшет ipad техника гаджет"),
            IconItem("smartwatch", "Смарт-часы", R.drawable.ic_cat_smartwatch, "tech", "смарт-часы часы гаджет техника"),
            IconItem("printer", "Принтер", R.drawable.ic_cat_printer, "tech", "принтер печать офис документы"),
            IconItem("server", "Хостинг", R.drawable.ic_cat_server, "tech", "хостинг сервер vps домен it"),
            IconItem("ai_bot", "ИИ / Сервисы", R.drawable.ic_cat_ai_bot, "tech", "ии ai подписка нейросеть сервисы"),
            IconItem("sim", "Мобильная св.", R.drawable.ic_cat_sim, "tech", "мобильная связь симка тариф телефон"),
            IconItem("mail", "Почта", R.drawable.ic_cat_mail, "tech", "почта email рассылка письма"),
            IconItem("chat", "Мессенджер", R.drawable.ic_cat_chat, "tech", "мессенджер телеграм подписка связь"),
            IconItem("vpn", "VPN / Сеть", R.drawable.ic_cat_vpn, "tech", "vpn впн сеть безопасность подписка"),
            IconItem("streaming", "Стриминг", R.drawable.ic_cat_streaming, "tech", "стриминг кинопоиск нетфликс подписка"),
            IconItem("music_sub", "Муз. подписка", R.drawable.ic_cat_music_sub, "tech", "музыка яндекс спотифай подписка"),
            IconItem("office", "Офис", R.drawable.ic_cat_office, "tech", "офис коворкинг работа бизнес"),
            IconItem("lawyer", "Юрист", R.drawable.ic_cat_lawyer, "tech", "юрист нотариус закон услуги"),
            IconItem("accountant", "Бухгалтер", R.drawable.ic_cat_accountant, "tech", "бухгалтер налоги учёт услуги"),
            IconItem("docs", "Документы", R.drawable.ic_cat_docs, "tech", "документы справки госуслуги"),
            IconItem("post", "Почта РФ", R.drawable.ic_cat_post, "tech", "почта посылка доставка курьер"),
            IconItem("repair_tech", "Ремонт техн.", R.drawable.ic_cat_repair_tech, "tech", "ремонт телефон ноутбук сервис"),
            IconItem("battery", "Энергия", R.drawable.ic_cat_battery, "tech", "батарея зарядка техника"),
            IconItem("usb", "Аксесс. ПК", R.drawable.ic_cat_usb, "tech", "флешка кабель мышь клавиатура техника"),
            IconItem("speaker", "Колонка", R.drawable.ic_cat_speaker, "tech", "колонка алиса аудио техника"),
            IconItem("camera_sec", "Камера", R.drawable.ic_cat_camera_sec, "tech", "видеонаблюдение камера охрана техника"),
        )),
        IconSection("pets", "Питомцы", listOf(
            IconItem("paw", "Питомцы", R.drawable.ic_cat_paw, "pets", "питомцы животные лапа ветеринар"),
            IconItem("bone", "Корм", R.drawable.ic_cat_bone, "pets", "корм собака питомцы зоомагазин"),
            IconItem("cat", "Кот", R.drawable.ic_cat_cat, "pets", "кот кошка питомец животное"),
            IconItem("dog", "Собака", R.drawable.ic_cat_dog, "pets", "собака пёс питомец животное"),
            IconItem("vet", "Ветеринар", R.drawable.ic_cat_vet, "pets", "ветеринар клиника питомец врач"),
            IconItem("bird", "Птица", R.drawable.ic_cat_bird, "pets", "птица попугай питомец"),
            IconItem("aquarium", "Аквариум", R.drawable.ic_cat_aquarium, "pets", "аквариум рыбки питомец"),
            IconItem("grooming", "Груминг", R.drawable.ic_cat_grooming, "pets", "груминг стрижка питомец уход"),
            IconItem("leash", "Поводок", R.drawable.ic_cat_leash, "pets", "поводок ошейник прогулка собака"),
            IconItem("litter", "Наполнитель", R.drawable.ic_cat_litter, "pets", "наполнитель лоток кот питомец"),
            IconItem("pet_toy", "Игрушка пит.", R.drawable.ic_cat_pet_toy, "pets", "игрушка питомец мяч кошка собака"),
        )),
        IconSection("fun", "Отдых", listOf(
            IconItem("gift", "Подарок", R.drawable.ic_cat_gift, "fun", "подарок праздник день рождения сюрприз"),
            IconItem("ticket", "Билеты", R.drawable.ic_cat_ticket, "fun", "билеты театр концерт кино события"),
            IconItem("movie", "Кино", R.drawable.ic_cat_movie, "fun", "кино театр фильм развлечения"),
            IconItem("flower", "Цветы", R.drawable.ic_cat_flower, "fun", "цветы букет подарок сад"),
            IconItem("party", "Праздник", R.drawable.ic_cat_party, "fun", "праздник вечеринка банкет развлечения"),
            IconItem("trophy", "Награда", R.drawable.ic_cat_trophy, "fun", "награда победа кубок достижение"),
            IconItem("theater", "Театр", R.drawable.ic_cat_theater, "fun", "театр спектакль опера культура билеты"),
            IconItem("concert", "Концерт", R.drawable.ic_cat_concert, "fun", "концерт музыка шоу билеты развлечения"),
            IconItem("museum", "Музей", R.drawable.ic_cat_museum, "fun", "музей выставка галерея культура"),
            IconItem("park", "Парк", R.drawable.ic_cat_park, "fun", "парк аттракционы прогулка отдых"),
            IconItem("zoo", "Зоопарк", R.drawable.ic_cat_zoo, "fun", "зоопарк дети прогулка развлечения"),
            IconItem("circus", "Цирк", R.drawable.ic_cat_circus, "fun", "цирк шоу дети развлечения"),
            IconItem("club", "Клуб / Бар", R.drawable.ic_cat_club, "fun", "клуб бар вечеринка развлечения"),
            IconItem("quest", "Квест", R.drawable.ic_cat_quest, "fun", "квест игра компания развлечения"),
            IconItem("billiards", "Бильярд", R.drawable.ic_cat_billiards, "fun", "бильярд пул игра развлечения"),
            IconItem("karaoke", "Караоке", R.drawable.ic_cat_karaoke, "fun", "караоке песни вечеринка развлечения"),
            IconItem("balloon", "Шарики", R.drawable.ic_cat_balloon, "fun", "шарики праздник день рождения декор"),
            IconItem("fireworks", "Салют", R.drawable.ic_cat_fireworks, "fun", "салют новый год праздник развлечения"),
            IconItem("photo_print", "Фотопечать", R.drawable.ic_cat_photo_print, "fun", "фотопечать альбом фото развлечения"),
            IconItem("lotto", "Лотерея", R.drawable.ic_cat_lotto, "fun", "лотерея билет розыгрыш развлечения"),
        )),
        IconSection("income", "Доходы", listOf(
            IconItem("salary", "Зарплата", R.drawable.ic_cat_salary, "income", "зарплата оклад доход работа"),
            IconItem("bonus", "Премия", R.drawable.ic_cat_bonus, "income", "премия бонус доход награда"),
            IconItem("refund", "Возврат", R.drawable.ic_cat_refund, "income", "возврат кэшбэк доход"),
            IconItem("business", "Бизнес", R.drawable.ic_cat_business, "income", "бизнес ип самозанятый доход"),
            IconItem("dividend", "Дивиденды", R.drawable.ic_cat_dividend, "income", "дивиденды купоны проценты доход"),
            IconItem("transfer_in", "Поступление", R.drawable.ic_cat_transfer_in, "income", "поступление перевод доход деньги"),
            IconItem("freelance", "Фриланс", R.drawable.ic_cat_freelance, "income", "фриланс подработка заказ доход"),
            IconItem("rent_in", "Сдача аренды", R.drawable.ic_cat_rent_in, "income", "сдача аренда квартира доход недвижимость"),
            IconItem("interest", "Проценты", R.drawable.ic_cat_interest, "income", "проценты вклад депозит доход"),
            IconItem("gift_in", "Подарили", R.drawable.ic_cat_gift_in, "income", "подарок деньги поступление доход"),
            IconItem("sale", "Продажа", R.drawable.ic_cat_sale, "income", "продажа авито б/у вещи доход"),
            IconItem("tax_refund", "Налог. вычет", R.drawable.ic_cat_tax_refund, "income", "налоговый вычет фнс возврат доход"),
            IconItem("stipend", "Стипендия", R.drawable.ic_cat_stipend, "income", "стипендия грант учёба доход"),
            IconItem("benefit", "Пособие", R.drawable.ic_cat_benefit, "income", "пособие выплата государство доход"),
            IconItem("royalty", "Роялти", R.drawable.ic_cat_royalty, "income", "роялти авторские патент доход"),
            IconItem("consulting", "Консалтинг", R.drawable.ic_cat_consulting, "income", "консалтинг консультации услуги доход"),
            IconItem("crypto_in", "Криптодоход", R.drawable.ic_cat_crypto_in, "income", "крипта стейкинг доход инвестиции"),
            IconItem("advance", "Аванс", R.drawable.ic_cat_advance, "income", "аванс зарплата работа доход"),
            IconItem("prize", "Выигрыш", R.drawable.ic_cat_prize, "income", "выигрыш приз конкурс доход"),
            IconItem("side_job", "Подработка", R.drawable.ic_cat_side_job, "income", "подработка шабашка доход"),
            IconItem("coupon", "Купоны ОФЗ", R.drawable.ic_cat_coupon, "income", "купоны облигации офз доход"),
            IconItem("other_in", "Прочий доход", R.drawable.ic_cat_other_in, "income", "прочий доход поступление деньги"),
        )),
        IconSection("basic", "Базовые", listOf(
            IconItem("star", "Звезда", R.drawable.ic_cat_star, "basic", "звезда избранное важное базовое"),
            IconItem("folder", "Папка", R.drawable.ic_cat_folder, "basic", "папка группа категория файл"),
            IconItem("tag", "Метка", R.drawable.ic_cat_tag, "basic", "метка тег ярлык цена"),
            IconItem("bookmark", "Закладка", R.drawable.ic_cat_bookmark, "basic", "закладка сохранить важное"),
            IconItem("heart", "Сердце", R.drawable.ic_cat_heart, "basic", "сердце любовь здоровье благотворительность"),
            IconItem("bolt", "Молния", R.drawable.ic_cat_bolt, "basic", "молния электричество энергия быстро"),
            IconItem("flag", "Флаг", R.drawable.ic_cat_flag, "basic", "флаг цель задача маршрут"),
            IconItem("bell", "Звонок", R.drawable.ic_cat_bell, "basic", "звонок уведомление напоминание"),
            IconItem("check", "Галочка", R.drawable.ic_cat_check, "basic", "галочка выполнено готово ок"),
            IconItem("grid", "Разное", R.drawable.ic_cat_grid, "basic", "разное прочее категории сетка"),
            IconItem("calendar", "Календарь", R.drawable.ic_cat_calendar, "basic", "календарь дата месяц срок план"),
            IconItem("clock", "Время", R.drawable.ic_cat_clock, "basic", "время часы ожидание срок"),
            IconItem("target", "Цель", R.drawable.ic_cat_target, "basic", "цель мечта накопление план"),
            IconItem("crown", "VIP / Премиум", R.drawable.ic_cat_crown, "basic", "вип премиум корона статус"),
            IconItem("fire", "Срочное", R.drawable.ic_cat_fire, "basic", "срочное огонь важное горящее"),
            IconItem("leaf", "Эко / Природа", R.drawable.ic_cat_leaf, "basic", "эко природа лист зелень"),
            IconItem("snowflake", "Зима", R.drawable.ic_cat_snowflake, "basic", "зима снег холод сезон"),
            IconItem("moon", "Ночь", R.drawable.ic_cat_moon, "basic", "ночь луна сон отдых"),
            IconItem("rain", "Погода", R.drawable.ic_cat_rain, "basic", "погода дождь облако зонт"),
            IconItem("rocket", "Стартап", R.drawable.ic_cat_rocket, "basic", "стартап ракета рост проект"),
            IconItem("anchor", "Якорь", R.drawable.ic_cat_anchor, "basic", "якорь море стабильность надёжность"),
            IconItem("compass_b", "Ориентир", R.drawable.ic_cat_compass_b, "basic", "ориентир путь выбор"),
            IconItem("puzzle", "Хобби / Разн.", R.drawable.ic_cat_puzzle, "basic", "пазл решение задача разное"),
            IconItem("megaphone", "Реклама", R.drawable.ic_cat_megaphone, "basic", "реклама продвижение маркетинг"),
            IconItem("handshake", "Сделка", R.drawable.ic_cat_handshake, "basic", "сделка договор партнёр бизнес"),
            IconItem("scale", "Баланс", R.drawable.ic_cat_scale, "basic", "баланс весы равенство учёт"),
            IconItem("pin", "Закреплено", R.drawable.ic_cat_pin, "basic", "закреплено важное метка"),
            IconItem("infinity", "Постоянное", R.drawable.ic_cat_infinity, "basic", "постоянное регулярное бесконечность"),
        )),
    )

    val all: List<IconItem> by lazy { sections.flatMap { it.items } }
    private val byKey: Map<String, IconItem> by lazy { all.associateBy { it.key } }

    @DrawableRes
    fun resFor(key: String?): Int = byKey[key]?.resId ?: R.drawable.ic_cat_star

    fun search(query: String, sectionId: String? = null): List<IconItem> {
        val q = query.trim().lowercase()
        val pool = if (sectionId == null) all else sections.firstOrNull { it.id == sectionId }?.items ?: all
        if (q.isEmpty()) return pool
        val words = q.split(Regex("\\s+")).filter { it.isNotBlank() }
        return pool.filter { item ->
            val hay = "${item.label} ${item.tags} ${item.key}".lowercase()
            words.all { it in hay }
        }
    }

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
            "крипт" in n || "биткоин" in n -> "bitcoin"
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
