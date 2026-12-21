# Архитектура Family Budget 1.2.0

## Модули

### `:core` — чистый Kotlin
Бизнес-логика без зависимостей от Android, покрыта юнит-тестами (`core/src/test`).

| Пакет | Назначение |
|---|---|
| `money` | суммы в копейках, разбор ввода, выражения калькулятора (`AmountExpr`) |
| `period` | периоды отчётов: день, месяц, год |
| `balance` | остатки от снимков и операций, выбор счёта по умолчанию |
| `credit` | расчёт кредитов: график, тело долга и проценты |
| `recurrence` | расписание плановых платежей |
| `category` | справочник категорий и ранжирование частых |
| `importing` | парсеры выписок Т-Банка (CSV, PDF) и ВТБ (PDF), пайплайн импорта, дедупликация, подсказки категорий |
| `exporting` | CSV-экспорт |
| `model` | доменные модели |

### `:app` — Android
- **UI** (`ui/`): Jetpack Compose + Material 3. `Shell` — нижнее меню Расходы / Доходы / Счета / Капитал / Меню. Экраны: `MoneyTab` (Расходы и Доходы), `AccountsTab`, `Home`/капитал, `Credits`, `ReportsHub` (Отчёт и Бюджет), `Autopay`, `Charts`, `Menu`/`More` (настройки, бэкапы, интеграции), `Entry`. Тема и шрифт Nunito — `ui/theme/Theme.kt`. `PreviewData` и `DesignShots` — демо-данные и Paparazzi-снимки.
- **Данные** (`data/`): Room (`Db.kt`), `BudgetRepository`, настройки в DataStore (`Settings`), бэкапы (`Backup`), Яндекс Диск (`Yandex`), Firebase (`CloudSync`, `Session`).
- **DI**: Hilt (`di/AppModule.kt`).
- **Фоновые задачи**: `notify/Notify.kt` — `PlannedWorker` (WorkManager + Hilt) проверяет наступившие плановые платежи, шлёт уведомления и проводит автоплатежи.

## База данных (Room, версия 3)

Таблицы: `meta`, `members`, `accounts`, `categories`, `operations`, `limits`, `snapshots`, `snapshot_lines`, `planned`, `occurrences`, `rules`, `credits`, `attachments`, `excluded`.

- Схема экспортируется в `app/schemas/ru.familybudget.app.data.AppDatabase/3.json`.
- Миграции: `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4` (1.2.0: `category_groups`, иконки/цвета, `isReserve` для Резервного фонда, `isPenalty` для пеней по кредитам; проверяется `Migration34Test`)` (1.2.0: кредиты, фото к операциям, видимость плиток счетов и др.). Переход с 1.0.9 без потери данных проверяет `Migration23Test`.
- Доступ — через `BudgetDao`; `BudgetRepository` объединяет DAO, логику `:core` и отправку изменений в облако.

## Бэкапы и фото
Фото операций хранятся в приватной папке приложения и связаны с операцией через `attachments`. Бэкап — ZIP с JSON-снимком всех таблиц и файлами фото; восстановление поддерживает формат версии 3. Android Auto Backup настроен правилами в `res/xml`.

## Синхронизация и мультипользовательность
Каждая запись принадлежит домохозяйству (`householdId`), участники — в `members`. При наличии `google-services.json` (`BuildConfig.FIREBASE_ENABLED`) `CloudSync` отправляет изменения в Firestore `households/{id}/…` и поддерживает приглашения по email; без Firebase приложение работает только с Room. Модель готова к общему бюджету и будущей публикации в Google Play.

## Сборка и подпись
Release подписывается ключом из `app/signing/` (не в репозитории) и проверяется задачей `verifyReleaseCert` по `cert-sha256.txt`. Release собирается с R8 (`proguard-rules.pro`).
