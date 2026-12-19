package ru.familybudget.app.ui

import ru.familybudget.app.data.Ledger
import ru.familybudget.core.category.Taxonomy
import ru.familybudget.core.model.Account
import ru.familybudget.core.model.CapitalGroup
import ru.familybudget.core.model.CategoryLimit
import ru.familybudget.core.model.Frequency
import ru.familybudget.core.model.Member
import ru.familybudget.core.model.MemberRole
import ru.familybudget.core.model.OccurrenceStatus
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.OperationSource
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.model.PlannedOccurrence
import ru.familybudget.core.model.PlannedPayment
import java.time.LocalDate

fun previewLedger(): Ledger {
    val food = Taxonomy.categories.first { it.id == "cat_food" }
    val auto = Taxonomy.categories.first { it.id == "cat_auto" }
    val salary = Taxonomy.categories.first { it.id == "cat_salary" }
    val pets = Taxonomy.categories.first { it.id == "cat_pets" }
    val card = Account("vtb", "Карта ВТБ", CapitalGroup.ACCOUNTS, "vtb", "4821", "RUB", 0, LocalDate.of(2027, 1, 1), null, false)
    val tbank = Account("tbank", "Карта Т-Банк", CapitalGroup.ACCOUNTS, "tbank", "4242", "RUB", 0, LocalDate.of(2027, 1, 1), null, false)
    val reserve = Account("res", "Резервный фонд", CapitalGroup.RESERVE, null, null, "RUB", 1_800_000_00, LocalDate.of(2027, 1, 1), null, false)
    val invest = Account("inv", "Инвестиции", CapitalGroup.INVESTMENTS, null, null, "RUB", 4_350_000_00, LocalDate.of(2027, 1, 1), null, false)
    val cash = Account("cash", "Наличные и валюта", CapitalGroup.CASH, null, null, "RUB", 250_000_00, LocalDate.of(2027, 1, 1), null, false)
    val june4 = LocalDate.of(2027, 6, 4)
    return Ledger(
        ready = true,
        householdName = "Семейный бюджет",
        members = listOf(
            Member("a", "Артём", MemberRole.OWNER, 0xFF6BC49A),
            Member("n", "Анна", MemberRole.MEMBER, 0xFFEE7AA0),
        ),
        accounts = listOf(card, tbank, reserve, invest, cash),
        categories = Taxonomy.categories,
        operations = listOf(
            Operation("1", OperationType.EXPENSE, 234_000, null, food.id, card.id, null, "a", june4, "Пятёрочка", OperationSource.MANUAL, OperationStatus.POSTED, null, null, null),
            Operation("2", OperationType.EXPENSE, 320_000, null, auto.id, tbank.id, null, "n", june4, "АЗС", OperationSource.MANUAL, OperationStatus.POSTED, null, null, null),
            Operation("3", OperationType.INCOME, 18_500_000, null, salary.id, tbank.id, null, "a", june4.minusDays(1), "", OperationSource.MANUAL, OperationStatus.POSTED, null, null, null),
            Operation("4", OperationType.EXPENSE, 410_000, null, pets.id, card.id, null, "n", LocalDate.of(2027, 6, 16), "Ветклиника", OperationSource.MANUAL, OperationStatus.POSTED, null, null, null),
        ),
        limits = listOf(
            CategoryLimit("cat_travel", "2027-06", 6_000_000),
            CategoryLimit("cat_food", "2027-06", 4_500_000),
            CategoryLimit("cat_auto", "2027-06", 2_000_000),
            CategoryLimit("cat_fun", "2027-06", 1_200_000),
            CategoryLimit("cat_home", "2027-06", 2_800_000),
            CategoryLimit("cat_kids", "2027-06", 3_500_000),
            CategoryLimit("cat_clothes", "2027-06", 1_500_000),
            CategoryLimit("cat_gifts", "2027-06", 1_000_000),
        ),
        planned = listOf(PlannedPayment("p", food.id, 450_000, Frequency.MONTHLY, card.id, LocalDate.of(2027, 1, 12), null, "", false, true, "a")),
        occurrences = listOf(PlannedOccurrence("o", "p", LocalDate.of(2027, 6, 12), OccurrenceStatus.PENDING, null, null)),
    )
}
