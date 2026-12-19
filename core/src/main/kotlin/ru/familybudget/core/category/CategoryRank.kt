package ru.familybudget.core.category

import ru.familybudget.core.model.Category
import ru.familybudget.core.model.CategoryKind
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.OperationStatus

object CategoryRank {
    /** Семь самых частых и недавних статей этого типа. Остальные открываются из «Все статьи». */
    fun quick(
        categories: List<Category>,
        operations: List<Operation>,
        kind: CategoryKind,
        limit: Int = 7,
    ): List<Category> {
        val pool = categories.filter { !it.archived && it.kind == kind }
        val ids = pool.map { it.id }.toSet()
        val used = operations.filter { it.status == OperationStatus.POSTED && it.categoryId in ids }
        val counts = used.groupingBy { it.categoryId }.eachCount()
        val recency = mutableMapOf<String?, Int>()
        used.sortedWith(compareBy({ it.date }, { it.id })).forEachIndexed { index, op ->
            recency[op.categoryId] = index
        }
        return pool.sortedWith(
            compareByDescending<Category> { counts[it.id] ?: 0 }
                .thenByDescending { recency[it.id] ?: -1 }
                .thenBy { it.sort },
        ).take(limit)
    }
}
