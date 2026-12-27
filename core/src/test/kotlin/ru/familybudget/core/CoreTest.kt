package ru.familybudget.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.familybudget.core.balance.AccountPick
import ru.familybudget.core.balance.Balances
import ru.familybudget.core.balance.shareLabel
import ru.familybudget.core.exporting.CsvExport
import ru.familybudget.core.exporting.ExportRow
import ru.familybudget.core.importing.CategorySuggest
import ru.familybudget.core.importing.DraftDisposition
import ru.familybudget.core.importing.ExistingOpRef
import ru.familybudget.core.importing.ImportPipeline
import ru.familybudget.core.importing.OccurrenceRef
import ru.familybudget.core.importing.RowHint
import ru.familybudget.core.importing.StatementParsers
import ru.familybudget.core.importing.TBankCsvParser
import ru.familybudget.core.importing.TBankPdfParser
import ru.familybudget.core.importing.VtbPdfParser
import ru.familybudget.core.model.Account
import ru.familybudget.core.model.CapitalGroup
import ru.familybudget.core.model.CategoryRule
import ru.familybudget.core.model.Frequency
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.OperationSource
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.model.RuleKind
import ru.familybudget.core.model.Snapshot
import ru.familybudget.core.model.TransferDirection
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.money.computeSpendable
import ru.familybudget.core.money.formatRub
import ru.familybudget.core.money.parseAmount
import ru.familybudget.core.money.toCsvNumber
import ru.familybudget.core.recurrence.Recurrence
import java.time.LocalDate

class MoneyTest {
    @Test
    fun parsesBankAmounts() {
        assertEquals(234050L, parseAmount("2 340,50").value)
        assertEquals(-234050L, parseAmount("-2 340,50").value)
        assertEquals(-150000L, parseAmount("−1 500,00 ₽").value)
        assertEquals(6115000L, parseAmount("61 150").value)
        assertEquals(18500000L, parseAmount("185000.00").value)
        assertEquals(0L, parseAmount("0,00").value)
        assertEquals(123450L, parseAmount("1.234,50").value)
        assertEquals(123456700L, parseAmount("1.234.567").value)
        assertEquals(1050L, parseAmount("10,5").value)
        assertEquals(0L, parseAmount("").value)
        assertEquals(100L, Kopecks.rubles(1).value)
    }

    @Test
    fun formatsRubles() {
        assertEquals("61 150 ₽", Kopecks.rubles(61150).formatRub())
        assertEquals("−2 340,50 ₽", Kopecks(-234050).formatRub())
        assertEquals("+185 000 ₽", Kopecks.rubles(185000).formatRub(withSign = true))
        assertEquals("-2340,50", Kopecks(-234050).toCsvNumber())
    }

    @Test
    fun spendableUsesLimitThenPlanned() {
        val result = computeSpendable(
            limit = Kopecks.rubles(253_000),
            spent = Kopecks.rubles(191_850),
            income = Kopecks.rubles(312_000),
            pendingPlanned = Kopecks.ZERO,
            hasLimits = true,
        )
        assertEquals(Kopecks.rubles(61_150), result.amount)
        val withPlan = computeSpendable(
            limit = Kopecks.rubles(253_000),
            spent = Kopecks.rubles(191_850),
            income = Kopecks.rubles(312_000),
            pendingPlanned = Kopecks.rubles(10_000),
            hasLimits = true,
        )
        assertEquals(Kopecks.rubles(51_150), withPlan.amount)
        val byIncome = computeSpendable(
            limit = Kopecks.ZERO,
            spent = Kopecks.rubles(191_850),
            income = Kopecks.rubles(312_000),
            pendingPlanned = Kopecks.rubles(1_000),
            hasLimits = false,
        )
        assertEquals(Kopecks.rubles(119_150), byIncome.amount)
        assertTrue(!byIncome.basedOnLimit)
    }
}

class AccountPickTest {
    @Test
    fun expenseDoesNotDefaultToInvestmentsWhenThatNameSortsFirst() {
        val accounts = listOf(
            account("inv", "Инвестиции", CapitalGroup.INVESTMENTS),
            account("res", "Резервный фонд", CapitalGroup.RESERVE),
            account("card", "Карта ВТБ", CapitalGroup.ACCOUNTS),
            account("cash", "Наличные", CapitalGroup.CASH),
        )
        assertEquals("card", AccountPick.spendAccount(accounts, null)!!.id)
        assertEquals("card", AccountPick.spendAccount(accounts, "inv")!!.id)
        assertEquals("card", AccountPick.spendAccount(accounts, "missing")!!.id)
        assertTrue(AccountPick.wouldGoNegative(0, OperationType.EXPENSE, 2_500_00, outgoing = true))
        assertTrue(!AccountPick.wouldGoNegative(10_000_00, OperationType.EXPENSE, 2_500_00, outgoing = true))
    }

    @Test
    fun smallShareIsNotZeroPercent() {
        assertEquals("<1%", shareLabel(50_000_00, 9_750_000_00))
        assertEquals("0%", shareLabel(0, 1_000))
        assertEquals("−<1%", shareLabel(-2_500_00, 9_750_000_00))
        assertEquals("12%", shareLabel(1_200_000_00, 9_750_000_00))
    }

    private fun account(id: String, name: String, group: CapitalGroup) = Account(
        id, name, group, null, null, "RUB", 0, LocalDate.of(2027, 1, 1), null, false,
    )
}

class RecurrenceTest {
    @Test
    fun monthlyClampsShortMonthsFromOriginalStart() {
        val start = LocalDate.of(2027, 1, 31)
        val dates = Recurrence.occurrences(
            start, null, Frequency.MONTHLY,
            LocalDate.of(2027, 1, 1), LocalDate.of(2027, 4, 30),
        )
        assertEquals(
            listOf(
                LocalDate.of(2027, 1, 31),
                LocalDate.of(2027, 2, 28),
                LocalDate.of(2027, 3, 31),
                LocalDate.of(2027, 4, 30),
            ),
            dates,
        )
    }

    @Test
    fun weeklyQuarterlyYearlyAndEndDate() {
        val weekly = Recurrence.occurrences(
            LocalDate.of(2027, 6, 1),
            LocalDate.of(2027, 6, 15),
            Frequency.WEEKLY,
            LocalDate.of(2027, 6, 1),
            LocalDate.of(2027, 6, 30),
        )
        assertEquals(listOf(LocalDate.of(2027, 6, 1), LocalDate.of(2027, 6, 8), LocalDate.of(2027, 6, 15)), weekly)

        val quarter = Recurrence.occurrences(
            LocalDate.of(2027, 1, 15), null, Frequency.QUARTERLY,
            LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31),
        )
        assertEquals(
            listOf(
                LocalDate.of(2027, 1, 15),
                LocalDate.of(2027, 4, 15),
                LocalDate.of(2027, 7, 15),
                LocalDate.of(2027, 10, 15),
            ),
            quarter,
        )

        val yearly = Recurrence.advance(LocalDate.of(2028, 2, 29), Frequency.YEARLY, 1)
        assertEquals(LocalDate.of(2029, 2, 28), yearly)
    }
}

class BalanceTest {
    private val opening = LocalDate.of(2027, 1, 1)
    private val card = account("card", 0)
    private val cash = account("cash", 0)
    private val invest = account("invest", 0)

    @Test
    fun snapshotThenLaterOperations() {
        val ops = listOf(
            op("e1", OperationType.EXPENSE, 1_000_000, "card", LocalDate.of(2027, 1, 5)),
            op("i1", OperationType.INCOME, 5_000_000, "card", LocalDate.of(2027, 1, 10)),
            op("e2", OperationType.EXPENSE, 500_000, "card", LocalDate.of(2027, 2, 2)),
            op("r1", OperationType.EXPENSE, 999, "card", LocalDate.of(2027, 2, 2), OperationStatus.REVIEW),
        )
        val snapshot = Snapshot("s", LocalDate.of(2027, 1, 31), mapOf("card" to 4_000_000L), "")
        assertEquals(4_000_000L, Balances.balanceAt("card", LocalDate.of(2027, 1, 20), listOf(card), emptyList(), ops))
        assertEquals(4_000_000L, Balances.balanceAt("card", LocalDate.of(2027, 1, 31), listOf(card), listOf(snapshot), ops))
        assertEquals(3_500_000L, Balances.balanceAt("card", LocalDate.of(2027, 2, 2), listOf(card), listOf(snapshot), ops))
    }

    @Test
    fun transferAndCapitalDoNotChangeNetTheWrongWay() {
        val ops = listOf(
            Operation(
                "t", OperationType.TRANSFER, 100_000, null, null, "card", "cash", null,
                LocalDate.of(2027, 3, 1), "", OperationSource.MANUAL, OperationStatus.POSTED, null, null, null,
            ),
            Operation(
                "c", OperationType.CAPITAL, 500_000, TransferDirection.IN, null, "invest", null, null,
                LocalDate.of(2027, 3, 2), "", OperationSource.MANUAL, OperationStatus.POSTED, null, null, null,
            ),
        )
        val accounts = listOf(card, cash, invest)
        assertEquals(-100_000L, Balances.balanceAt("card", LocalDate.of(2027, 3, 2), accounts, emptyList(), ops))
        assertEquals(100_000L, Balances.balanceAt("cash", LocalDate.of(2027, 3, 2), accounts, emptyList(), ops))
        assertEquals(500_000L, Balances.balanceAt("invest", LocalDate.of(2027, 3, 2), accounts, emptyList(), ops))
        assertEquals(500_000L, Balances.netWorth(LocalDate.of(2027, 3, 2), accounts, emptyList(), ops))
    }

    private fun account(id: String, openingBalance: Long) = Account(
        id, id, CapitalGroup.ACCOUNTS, null, null, "RUB", openingBalance, opening, null, false,
    )

    private fun op(
        id: String,
        type: OperationType,
        amount: Long,
        account: String,
        date: LocalDate,
        status: OperationStatus = OperationStatus.POSTED,
    ) = Operation(
        id, type, amount, null, "cat_food", account, null, null, date, "",
        OperationSource.MANUAL, status, null, null, null,
    )
}

class ParserTest {
    @Test
    fun tbankCsvSeparatorQuotesDecimalAndTransfers() {
        val csv = """
            "Дата операции";"Дата платежа";"Номер карты";"Статус";"Сумма операции";"Валюта операции";"Сумма платежа";"Валюта платежа";"Кэшбэк";"Категория";"Категория по-умолчанию";"MCC";"Описание";"Учёт в аналитике"
            "04.06.2027";"04.06.2027";"*4242";"OK";"-2340,50";"RUB";"-2340,50";"RUB";"0";"Супермаркеты";"Супермаркеты";"5411";"Пятёрочка";"Да"
            "04.06.2027";"04.06.2027";"*4242";"OK";"-10000,00";"RUB";"-10000,00";"RUB";"0";"Переводы";"Переводы";"6012";"Между своими счетами";"Нет"
            "05.06.2027";"05.06.2027";"*4242";"OK";"1500,00";"RUB";"1500,00";"RUB";"0";"Переводы";"Переводы";"";"Перевод СБП Иванову И.";"Нет"
            "06.06.2027";"06.06.2027";"*7777";"OK";"-500,00";"RUB";"-500,00";"RUB";"0";"Фастфуд";"Фастфуд";"5814";"Кафе «Точка; центр»";"Да"
            "07.06.2027";"07.06.2027";"*4242";"Отменено";"-100,00";"RUB";"-100,00";"RUB";"0";"Супермаркеты";"Супермаркеты";"5411";"Отмена";"Да"
            "01.12.2026";"01.12.2026";"*4242";"OK";"-50,00";"RUB";"-50,00";"RUB";"0";"Супермаркеты";"Супермаркеты";"5411";"Старое";"Да"
        """.trimIndent()
        val parsed = TBankCsvParser.parse(csv, "ops.csv")
        assertEquals("tbank", parsed.bank)
        assertEquals(6, parsed.rows.size)
        val shop = parsed.rows[0]
        assertEquals(-234050L, shop.signedKopecks)
        assertEquals("4242", shop.mask)
        assertEquals("5411", shop.mcc)
        assertEquals("Супермаркеты", shop.bankCategory)
        assertEquals(true, shop.analyticsIncluded)
        assertEquals("Кафе «Точка; центр»", parsed.rows[3].description)
        assertEquals(false, parsed.rows[1].analyticsIncluded)
        assertTrue(parsed.rows[4].skippedReason!!.contains("Отменено"))

        val plan = ImportPipeline.prepare(listOf(parsed), emptyList(), setOf("tbank:7777"), emptyList(), emptyList())
        val posted = plan.lines.filter { it.disposition == DraftDisposition.POST }
        val transfers = plan.lines.filter { it.disposition == DraftDisposition.TRANSFER }
        val review = plan.lines.filter { it.disposition == DraftDisposition.REVIEW }
        assertEquals(1, posted.size)
        assertEquals("cat_food", posted.first().categoryId)
        assertEquals(1, transfers.size)
        assertEquals(TransferDirection.OUT, transfers.first().direction)
        assertEquals(1, review.size)
        assertTrue(review.first().description.contains("СБП"))
        assertTrue(plan.warnings.any { it.contains("Исключены") })
        assertTrue(plan.warnings.any { it.contains("2027") })
        assertTrue(plan.detectedAccounts.any { it.mask == "7777" && it.excluded })
    }

    @Test
    fun webCsvDatetimeAccountAmountAndTransferPhrases() {
        val csv = """
            "Имя счёта";"Номер карты";"Дата операции";"Сумма операции";"Валюта операции";"Сумма в валюте счёта";"Валюта счёта";"Статус";"Категория по-умолчанию";"Ваша категория";"MCC";"Описание";"Учёт в аналитике"
            "Основной";"*4242";"04.06.2027 13:05:00";"-70,00";"RUB";"-70,00";"RUB";"Ок";"Супермаркеты";"";"5411";"Пятёрочка";"Да"
            "Копилка";"";"04.06.2027 18:00:00";"-1000,00";"RUB";"-1000,00";"RUB";"Ок";"Переводы";"";"";"Между своими счетами";"Нет"
            "Основной";"*4242";"05.06.2027 09:10:00";"-500,00";"RUB";"-500,00";"RUB";"Ок";"Переводы";"";"";"Себе в другой банк";"Да"
            "Основной";"*4242";"05.06.2027 11:00:00";"-40,00";"RUB";"-40,00";"RUB";"Ок";"Супермаркеты";"";"5411";"Магнит";"Нет"
        """.trimIndent()
        val parsed = TBankCsvParser.parse(csv, "web.csv")
        assertEquals(4, parsed.rows.size)
        assertEquals("Основной", parsed.rows[0].accountTitle)
        assertEquals(-7000L, parsed.rows[0].signedKopecks)
        assertEquals(null, parsed.rows[1].mask)
        assertEquals("Копилка", parsed.rows[1].accountTitle)
        assertEquals(
            RowHint.INTERNAL,
            ImportPipeline.hint(parsed.rows[2].description, parsed.rows[2].analyticsIncluded, parsed.rows[2].bankCategory, parsed.rows[2].mcc),
        )
        assertEquals(
            RowHint.NORMAL,
            ImportPipeline.hint(parsed.rows[3].description, parsed.rows[3].analyticsIncluded, parsed.rows[3].bankCategory, parsed.rows[3].mcc),
        )
    }

    @Test
    fun multilineStatementLayouts() {
        val tbank = """
            АО «ТБанк»
            Справка о движении средств
            Номер лицевого счета: 40817810000000000001
            04.06.2027
            12:01
            04.06.2027
            12:02
            -1 000.00 ₽ -1 000.00 ₽ Внутренний перевод на
            договор 1000000001
            4242
            05.06.2027
            09:00
            05.06.2027
            09:01
            -250.50 ₽ -250.50 ₽ Внешний перевод по
            номеру телефона
            +70000000000
            4242
            1 250,50 ₽Пополнения:
            1 250,50 ₽Расходы:
        """.trimIndent()
        val parsedT = TBankPdfParser.parse(tbank, "spravka.pdf")
        assertEquals(2, parsedT.rows.size)
        assertEquals(-100000L, parsedT.rows[0].signedKopecks)
        assertEquals("4242", parsedT.rows[0].mask)
        assertTrue(parsedT.rows[0].description.contains("Внутренний перевод"))
        assertEquals(RowHint.INTERNAL, ImportPipeline.hint(parsedT.rows[0].description, null))
        assertEquals(RowHint.PERSON, ImportPipeline.hint(parsedT.rows[1].description, null))
        assertTrue(parsedT.rows.none { it.description.contains("Пополнения") })

        val vtb = """
            Банк ВТБ (ПАО)
            Номер счёта 40817810000000000011
            Период выписки 01.06.2027 - 30.06.2027
            Баланс на начало периода 1000.00 RUB Поступления 5000.00 RUB
            Баланс на конец периода 2700.00 RUB Расходные операции 3300.00 RUB
            04.06.2027 04.06.2027 -300.00 RUB 0 RUB -300.00 RUB
            Оплата товаров и услуг.
            PYATEROCHKA. РОССИЯ.
            05.06.2027 06.06.2027 5000.00 RUB 5000.00 RUB 0.00 RUB
            Зачисление заработной платы
            06.06.2027 06.06.2027 -3000.00 RUB 0.00 RUB -3000.00 RUB
            Перевод между своими
            счетами
        """.trimIndent()
        val parsedV = VtbPdfParser.parse(vtb, "vtb.pdf")
        assertEquals(3, parsedV.rows.size)
        assertEquals(-30000L, parsedV.rows[0].signedKopecks)
        assertTrue(parsedV.rows[0].description.contains("PYATEROCHKA"))
        assertEquals(500000L, parsedV.rows[1].signedKopecks)
        assertEquals(LocalDate.of(2027, 6, 6), parsedV.rows[1].bookedOn)
        assertEquals(-300000L, parsedV.rows[2].signedKopecks)
        assertEquals(RowHint.INTERNAL, ImportPipeline.hint(parsedV.rows[2].description, null))
        assertTrue(parsedV.rows.none { it.description.contains("Поступления") })
    }

    @Test
    fun tbankPdfAndVtbPdfSynthetic() {
        val tbank = """
            Т-Банк
            Справка о движении средств
            Счёт 40817810000000004242
            Карта *4242
            04.06.2027 Пятёрочка -2 340,50 ₽
            05.06.2027 Между своими счетами -10 000,00 ₽
            06.06.2027 Зарплата 185 000,00 ₽
            07.06.2027 Перевод СБП Иванову -1 500,00 ₽
            Итого -something
        """.trimIndent()
        val parsedT = TBankPdfParser.parse(tbank, "spravka.pdf")
        assertEquals(4, parsedT.rows.size)
        assertEquals("4242", parsedT.rows.first().mask)
        assertEquals(-234050L, parsedT.rows.first().signedKopecks)
        assertEquals(18_500_000L, parsedT.rows[2].signedKopecks)

        val vtb = """
            Банк ВТБ (ПАО)
            Выписка по счету
            Номер счета: 40817810999900001111
            04.06.2027 Оплата PYATEROCHKA MOSCOW 2340,50 0,00
            05.06.2027 Зачисление заработной платы 0,00 185000,00
            06.06.2027 СБП перевод Петрову 1500,00 0,00
            08.06.2027 Оплата AZS LUKOIL 3200,00 0,00
            Входящий остаток 0,00
        """.trimIndent()
        val parsedV = VtbPdfParser.parse(vtb, "vtb.pdf")
        assertEquals(4, parsedV.rows.size)
        assertEquals("1111", parsedV.rows.first().mask)
        assertEquals(-234050L, parsedV.rows[0].signedKopecks)
        assertEquals(18_500_000L, parsedV.rows[1].signedKopecks)
        assertEquals(-320000L, parsedV.rows[3].signedKopecks)

        val plan = ImportPipeline.prepare(listOf(parsedV), emptyList(), emptySet(), emptyList(), emptyList())
        assertEquals("cat_food", plan.lines.first { it.description.contains("PYATEROCHKA") }.categoryId)
        assertEquals("cat_salary", plan.lines.first { it.description.contains("заработ") }.categoryId)
        assertEquals("cat_auto", plan.lines.first { it.description.contains("LUKOIL") }.categoryId)
        assertEquals(DraftDisposition.REVIEW, plan.lines.first { it.description.contains("СБП") }.disposition)
    }

    @Test
    fun pairsOwnTransfersDedupesAndMatchesPlan() {
        val outCsv = """
            Дата платежа;Номер карты;Статус;Сумма платежа;Валюта платежа;MCC;Описание;Учёт в аналитике;Категория
            10.06.2027;*4242;OK;-5000,00;RUB;;Между своими счетами;Нет;Переводы
        """.trimIndent()
        val inText = """
            Банк ВТБ (ПАО)
            Номер счета: 40817810000000001111
            10.06.2027 Зачисление между своими счетами 0,00 5000,00
        """.trimIndent()
        // VTB description must contain the internal marker. The amount columns make it income.
        val vtb = """
            Банк ВТБ (ПАО)
            Номер счета: 40817810000000001111
            10.06.2027 Между своими счетами 0,00 5000,00
            11.06.2027 Оплата PYATEROCHKA 4500,00 0,00
        """.trimIndent()
        val plan = ImportPipeline.prepare(
            listOf(
                TBankCsvParser.parse(outCsv, "a.csv"),
                VtbPdfParser.parse(vtb, "b.pdf"),
            ),
            existing = emptyList(),
            excludedKeys = emptySet(),
            rules = emptyList(),
            occurrences = listOf(
                OccurrenceRef("occ1", LocalDate.of(2027, 6, 12), 450_000L, "cat_food", "pending"),
            ),
        )
        val transfer = plan.lines.single { it.disposition == DraftDisposition.TRANSFER }
        assertEquals("4242", transfer.mask)
        assertEquals("1111", transfer.counterMask)
        assertNull(transfer.direction)
        val food = plan.lines.single { it.description.contains("PYATEROCHKA") }
        assertEquals("occ1", food.plannedOccurrenceId)
        assertEquals(DraftDisposition.POST, food.disposition)

        val again = ImportPipeline.prepare(
            listOf(TBankCsvParser.parse(outCsv, "a.csv")),
            existing = listOf(
                ExistingOpRef(transfer.key, transfer.fingerprint, transfer.altFingerprint, "transfer", transfer.date, transfer.amountKopecks, "acc-b", null),
            ),
            excludedKeys = emptySet(),
            rules = emptyList(),
            occurrences = emptyList(),
        )
        assertTrue(again.lines.all { it.disposition == DraftDisposition.DUPLICATE })
    }

    @Test
    fun learnsMerchantRuleOverDefault() {
        val row = StatementParsers.parse(
            "ops.csv",
            """
            Дата платежа;Номер карты;Сумма платежа;Валюта платежа;MCC;Описание;Категория;Статус
            02.03.2027;*4242;-100,00;RUB;5411;Кофейня Угол;Супермаркеты;OK
            """.trimIndent(),
        ).rows.single()
        val suggestion = CategorySuggest.suggest(
            row,
            listOf(CategoryRule("r", RuleKind.MERCHANT, "кофейня угол", "cat_fun")),
        )
        assertEquals("cat_fun", suggestion.categoryId)
        assertEquals(RowHint.INTERNAL, ImportPipeline.hint("Между своими счетами", true))
        assertEquals(RowHint.INTERNAL, ImportPipeline.hint("Пополнение", false))
        assertEquals(RowHint.INTERNAL, ImportPipeline.hint("Себе в другой банк", true))
        assertEquals(RowHint.INTERNAL, ImportPipeline.hint("Внутренний перевод на договор 1000000001", null))
        assertEquals(RowHint.NORMAL, ImportPipeline.hint("Пятёрочка", false, "Супермаркеты", "5411"))
        assertEquals(RowHint.PERSON, ImportPipeline.hint("Перевод СБП Анне", false))
        assertEquals(RowHint.PERSON, ImportPipeline.hint("Внешний перевод по номеру телефона", null))
        assertEquals(RowHint.NORMAL, ImportPipeline.hint("Пополнение. Система быстрых платежей", null))
    }
}

class ExportTest {
    @Test
    fun csvHasBomSemicolonAndSignedComma() {
        val text = CsvExport.render(
            listOf(
                ExportRow(
                    LocalDate.of(2027, 6, 4),
                    OperationType.EXPENSE,
                    -234050,
                    "RUB",
                    "Питание",
                    "Карта",
                    "",
                    "",
                    "Пятёрочка; дом",
                    "проведена",
                    "вручную",
                ),
            ),
        )
        assertTrue(text.startsWith("\uFEFF"))
        assertTrue(text.contains(CsvExport.HEADER))
        assertTrue(text.contains("04.06.2027;Расход;-2340,50;RUB;Питание;Карта;;"))
        assertTrue(text.contains("\"Пятёрочка; дом\""))
    }
}

class AmountExprTest {
    @Test fun stage4ExpressionAndOverflow() {
        val calc = ru.familybudget.core.money.AmountExpr
        val keys = "1250+350+80+1490+620+240+175"
        val expression = keys.fold("") { input, key -> calc.push(input, key.toString()) }
        assertEquals(keys, expression.replace(" ", ""))
        assertEquals(420500L, calc.evaluateKopecks(expression))
        assertNull(calc.evaluateKopecks("999999999 × 999999999"))
        assertEquals(75L, calc.evaluateKopecks("0,75"))
    }

    @Test
    fun additionShowsBothPartsAndTheSum() {
        var expr = ""
        "500".forEach { expr = ru.familybudget.core.money.AmountExpr.push(expr, it.toString()) }
        expr = ru.familybudget.core.money.AmountExpr.push(expr, "+")
        "250".forEach { expr = ru.familybudget.core.money.AmountExpr.push(expr, it.toString()) }
        assertEquals("500 + 250", expr)
        assertEquals(75_000L, ru.familybudget.core.money.AmountExpr.evaluateKopecks(expr))
    }

    @Test
    fun multiplyBeforeAddAndCommaKopecks() {
        val expr = ru.familybudget.core.money.AmountExpr.pretty("10+2×3")
        assertEquals(1_100L, ru.familybudget.core.money.AmountExpr.evaluateKopecks("10,50 + 0,5"))
        assertEquals(1_600L, ru.familybudget.core.money.AmountExpr.evaluateKopecks(expr))
    }

    @Test
    fun backspaceCommaAndDivideByZero() {
        val expr = ru.familybudget.core.money.AmountExpr
        assertEquals("12,", expr.push("12,5", "⌫"))
        assertEquals("12", expr.push("12,", "⌫"))
        assertEquals("12,5", expr.push(expr.push("12,", ","), "5"))
        assertEquals("5", expr.push("50", "⌫"))
        assertNull(expr.evaluateKopecks("10 ÷ 0"))
        assertNull(expr.evaluateKopecks(""))
    }
}

class CategoryRankTest {
    @Test
    fun frequentThenRecentThenSortOrder() {
        val food = ru.familybudget.core.category.Taxonomy.categories.first { it.id == "cat_food" }
        val auto = ru.familybudget.core.category.Taxonomy.categories.first { it.id == "cat_auto" }
        val home = ru.familybudget.core.category.Taxonomy.categories.first { it.id == "cat_home" }
        fun spent(id: String, category: String, day: Int) = ru.familybudget.core.model.Operation(
            id, ru.familybudget.core.model.OperationType.EXPENSE, 100, null, category, "card", null, null,
            java.time.LocalDate.of(2027, 6, day), "", ru.familybudget.core.model.OperationSource.MANUAL,
            ru.familybudget.core.model.OperationStatus.POSTED, null, null, null,
        )
        val ranked = ru.familybudget.core.category.CategoryRank.quick(
            ru.familybudget.core.category.Taxonomy.categories,
            listOf(spent("a", "cat_food", 1), spent("b", "cat_food", 2), spent("c", "cat_auto", 20)),
            ru.familybudget.core.model.CategoryKind.EXPENSE,
        )
        assertEquals(food.id, ranked[0].id)
        assertEquals(auto.id, ranked[1].id)
        assertEquals(home.id, ranked[2].id)
        assertEquals(7, ranked.size)
    }
}

class NetWorthSeriesTest {
    @Test
    fun oneDayIsOnePointAndAWeekIsDaily() {
        val card = ru.familybudget.core.model.Account(
            "card", "Карта", ru.familybudget.core.model.CapitalGroup.ACCOUNTS, null, null, "RUB",
            1_000_00, java.time.LocalDate.of(2026, 12, 1), null, false,
        )
        val day = java.time.LocalDate.of(2026, 12, 5)
        val one = ru.familybudget.core.balance.Balances.netWorthSeries(day, day, listOf(card), emptyList(), emptyList())
        assertEquals(listOf(1_000_00L), one)
        val week = ru.familybudget.core.balance.Balances.netWorthSeries(
            java.time.LocalDate.of(2026, 12, 1),
            day,
            listOf(card),
            emptyList(),
            emptyList(),
        )
        assertEquals(5, week.size)
        assertTrue(week.all { it == 1_000_00L })
    }
}
