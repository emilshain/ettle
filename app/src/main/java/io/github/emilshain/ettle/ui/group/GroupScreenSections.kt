package io.github.emilshain.ettle.ui.group

// The rows a list draws, grouped by the day they belong to. Part of [GroupScreenModel].

import io.github.emilshain.ettle.data.model.Activity
import io.github.emilshain.ettle.data.model.ExpenseListItem
import io.github.emilshain.ettle.data.model.Participant
import io.github.emilshain.ettle.domain.CalendarDay
import io.github.emilshain.ettle.domain.DateHeading
import java.time.LocalDate

internal fun GroupScreenModel.sectionsOf(items: List<ExpenseListItem>): List<ExpenseSection> {
    val days = LinkedHashMap<LocalDate, MutableList<ExpenseListItem>>()
    for (expense in items) {
        val day = CalendarDay.dayOf(expense.expenseDate)
        days.getOrPut(day) { mutableListOf() } += expense
    }
    return days.entries
        .sortedByDescending { it.key }
        .map { ExpenseSection(it.key, it.value) }
}

/** One day's expenses, in the order the server sent them. */
data class ExpenseSection(
    val date: LocalDate,
    val expenses: List<ExpenseListItem>,
) {
    /** "NOV 25, 2026 WED". */
    val title: String get() = DateHeading.of(date)
}

/** What one person paid into the group, and what they carry of it. */
data class ParticipantTotal(
    val participant: Participant,
    /** Where they sit in the group's list, which is what their colour comes from. */
    val position: Int,
    /** Minor units of the expenses they paid. */
    val paid: Int,
    /** How many non-reimbursement expenses they paid, as the web app's Count column says. */
    val paidCount: Int,
    /** Minor units of the expenses they were part of, as the balances tab charges them. */
    val share: Int,
)

data class ActivitySection(
    val date: LocalDate,
    val activities: List<Activity>,
) {
    val title: String get() = DateHeading.of(date)
}
