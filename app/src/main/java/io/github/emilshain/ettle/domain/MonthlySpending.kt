package io.github.emilshain.ettle.domain

import io.github.emilshain.ettle.data.model.ExpenseListItem
import kotlinx.serialization.Serializable
import java.time.YearMonth
import java.time.ZoneOffset

/**
 * What a group spent in each month, broken down by category.
 *
 * The same fold as the web app's `getMonthlyCategorySpending`: reimbursements are not spending,
 * spending is the sum of positive amounts, and each month's categories are ordered biggest first.
 * Months between the first and last month with spending are kept, so a gap reads as a gap.
 */
@Serializable
data class MonthlySpendingCategory(
    val categoryId: Int,
    val grouping: String,
    val name: String,
    /** Signed minor units: a refund lowers the category's total. */
    val amount: Int,
    /** Positive spending only, which is what the chart stacks. */
    val expenseAmount: Int,
)

@Serializable
data class MonthlySpendingMonth(
    /** `YYYY-MM`, in UTC, like the date the server stores. */
    val month: String,
    val expenseAmount: Int,
    val categories: List<MonthlySpendingCategory> = emptyList(),
)

@Serializable
data class MonthlySpending(
    val months: List<MonthlySpendingMonth> = emptyList(),
) {
    /**
     * The chart is only worth drawing when spending lands in more than one month. Months with
     * no entries between two active months are in [months], so any list longer than one month
     * means more than one month has entries.
     */
    val hasMultipleMonths: Boolean get() = months.size > 1

    val maxExpenseAmount: Int get() = months.maxOfOrNull { it.expenseAmount } ?: 0

    /** Rolls categories up by their heading, or leaves the detailed categories as they are. */
    fun groupedBy(grouping: Grouping): MonthlySpending {
        if (grouping == Grouping.Category) return this
        return MonthlySpending(
            months = months.map { month ->
                val groups = LinkedHashMap<String, MonthlySpendingCategory>()
                for (category in month.categories) {
                    val existing = groups[category.grouping]
                    groups[category.grouping] = if (existing == null) {
                        MonthlySpendingCategory(
                            categoryId = -1,
                            grouping = category.grouping,
                            name = category.grouping,
                            amount = category.amount,
                            expenseAmount = category.expenseAmount,
                        )
                    } else {
                        existing.copy(
                            amount = existing.amount + category.amount,
                            expenseAmount = existing.expenseAmount + category.expenseAmount,
                        )
                    }
                }
                month.copy(categories = groups.values.sortedWith(categoryOrder))
            },
        )
    }

    enum class Grouping { CategoryGroup, Category }

    /**
     * Accumulates month and category totals one page of expenses at a time, so the chart does
     * not need every expense held in memory.
     */
    class Fold {

        private data class Bucket(
            val month: YearMonth,
            var entries: Int = 0,
            val categories: MutableMap<Int, MonthlySpendingCategory> = LinkedHashMap(),
        )

        private val buckets = LinkedHashMap<YearMonth, Bucket>()

        fun add(expenses: List<ExpenseListItem>) = apply(expenses, 1)

        /** Takes back a waiting edit or delete before the new version is added. */
        fun subtract(expenses: List<ExpenseListItem>) = apply(expenses, -1)

        private fun apply(expenses: List<ExpenseListItem>, sign: Int) {
            for (expense in expenses) {
                if (expense.isReimbursement) continue
                val month = YearMonth.from(
                    expense.expenseDate.atZone(ZoneOffset.UTC).toLocalDate(),
                )
                val bucket = buckets.getOrPut(month) { Bucket(month) }
                bucket.entries += sign
                val category = expense.category
                val id = category?.id ?: 0
                val existing = bucket.categories[id]
                val grouping = category?.grouping ?: "Uncategorized"
                val name = category?.name ?: "General"
                bucket.categories[id] = if (existing == null) {
                    MonthlySpendingCategory(
                        categoryId = id,
                        grouping = grouping,
                        name = name,
                        amount = sign * expense.amount,
                        expenseAmount = sign * maxOf(expense.amount, 0),
                    )
                } else {
                    existing.copy(
                        grouping = grouping,
                        name = name,
                        amount = existing.amount + sign * expense.amount,
                        expenseAmount = existing.expenseAmount + sign * maxOf(expense.amount, 0),
                    )
                }
            }
        }

        val spending: MonthlySpending
            get() {
                val active = buckets.values.filter { it.entries > 0 }.sortedBy { it.month }
                if (active.isEmpty()) return MonthlySpending()
                val first = active.first().month
                val last = active.last().month
                val months = mutableListOf<MonthlySpendingMonth>()
                var cursor = first
                while (!cursor.isAfter(last)) {
                    val bucket = buckets[cursor]?.takeIf { it.entries > 0 }
                    val categories = bucket?.categories?.values
                        ?.filter { it.amount != 0 || it.expenseAmount != 0 }
                        ?.sortedWith(categoryOrder)
                        .orEmpty()
                    months += MonthlySpendingMonth(
                        month = cursor.toString(),
                        expenseAmount = categories.sumOf { it.expenseAmount },
                        categories = categories,
                    )
                    cursor = cursor.plusMonths(1)
                }
                return MonthlySpending(months)
            }
    }

    companion object {

        private val categoryOrder: Comparator<MonthlySpendingCategory> =
            compareByDescending<MonthlySpendingCategory> { it.expenseAmount }
                .thenBy { it.name }
                .thenBy { it.categoryId }

        fun breakdownOf(expenses: List<ExpenseListItem>): MonthlySpending =
            Fold().apply { add(expenses) }.spending
    }
}
