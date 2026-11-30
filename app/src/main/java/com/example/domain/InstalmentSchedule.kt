package com.example.domain

import com.example.data.local.FinanceAccountEntity
import com.example.data.local.PaymentEntity

enum class WeekState(val label: String) {
    PAID("Paid"),
    PARTIAL("Part paid"),
    OVERDUE("Overdue"),
    DUE_TODAY("Due today"),
    UPCOMING("Upcoming")
}

/** Part of one payment applied to one instalment week. */
data class WeekCredit(
    val paymentId: Long,
    val paidOnEpochDay: Long,
    val amount: Long
)

data class InstalmentWeek(
    val weekNumber: Int,
    val dueEpochDay: Long,
    val amountDue: Long,
    val paidAmount: Long,
    val credits: List<WeekCredit>,
    val state: WeekState
) {
    val remaining: Long get() = (amountDue - paidAmount).coerceAtLeast(0L)
    val lastPaidOn: Long? get() = credits.maxOfOrNull { it.paidOnEpochDay }
    /** Fully/partly paid after its collection date. */
    val paidLate: Boolean get() = credits.any { it.paidOnEpochDay > dueEpochDay }
    /** Paid before its collection date (advance). */
    val paidInAdvance: Boolean get() = credits.isNotEmpty() && credits.all { it.paidOnEpochDay < dueEpochDay }
}

/** Which instalment weeks a single payment cleared. */
data class ClearedWeek(
    val weekNumber: Int,
    val dueEpochDay: Long,
    val amount: Long
)

data class AccountSchedule(
    val account: FinanceAccountEntity,
    val weeks: List<InstalmentWeek>,
    val clearedByPayment: Map<Long, List<ClearedWeek>>,
    val totalPaid: Long
) {
    val totalRepayable: Long get() = account.weeklyAmount * account.totalWeeks
    val remainingAmount: Long get() = (totalRepayable - totalPaid).coerceAtLeast(0L)
    /** Every instalment paid: the loan is finished (computed, never stored). */
    val isCompleted: Boolean get() = totalRepayable > 0L && totalPaid >= totalRepayable
    val weeksFullyPaid: Int get() = weeks.count { it.state == WeekState.PAID }
    val weeksRemaining: Int get() = weeks.size - weeksFullyPaid
    val overdueWeeks: List<InstalmentWeek> get() = weeks.filter { it.state == WeekState.OVERDUE }
    val overdueAmount: Long get() = overdueWeeks.sumOf { it.remaining }
    val nextDueWeek: InstalmentWeek?
        get() = weeks.firstOrNull { it.state != WeekState.PAID && it.state != WeekState.OVERDUE }
}

/**
 * Builds the week-by-week instalment schedule of an account. The collection day is fixed, and
 * payments are applied to the oldest unpaid week first regardless of the date they were paid,
 * so one payment can clear a late week and/or pay ahead for upcoming weeks.
 */
object InstalmentSchedule {

    fun build(
        account: FinanceAccountEntity,
        payments: List<PaymentEntity>,
        todayEpochDay: Long = DateHelper.todayEpochDay()
    ): AccountSchedule {
        val weekly = account.weeklyAmount
        val sorted = payments
            .filter { it.accountId == account.id && it.amount > 0L }
            .sortedWith(compareBy({ it.paymentDateEpochDay }, { it.paymentTimeMillis }, { it.id }))

        val paidPerWeek = LongArray(account.totalWeeks.coerceAtLeast(0))
        val creditsPerWeek = List(paidPerWeek.size) { mutableListOf<WeekCredit>() }
        val clearedByPayment = mutableMapOf<Long, List<ClearedWeek>>()

        var weekCursor = 0
        if (weekly > 0L) {
            for (payment in sorted) {
                var left = payment.amount
                val cleared = mutableListOf<ClearedWeek>()
                while (left > 0L && weekCursor < paidPerWeek.size) {
                    val take = minOf(left, weekly - paidPerWeek[weekCursor])
                    paidPerWeek[weekCursor] += take
                    creditsPerWeek[weekCursor].add(WeekCredit(payment.id, payment.paymentDateEpochDay, take))
                    cleared.add(ClearedWeek(weekCursor + 1, Instalments.dueDate(account, weekCursor), take))
                    left -= take
                    if (paidPerWeek[weekCursor] >= weekly) weekCursor++
                }
                clearedByPayment[payment.id] = cleared
            }
        }

        val weeks = paidPerWeek.indices.map { i ->
            val due = Instalments.dueDate(account, i)
            val paid = paidPerWeek[i]
            val state = when {
                weekly > 0L && paid >= weekly -> WeekState.PAID
                due < todayEpochDay -> WeekState.OVERDUE
                paid > 0L -> WeekState.PARTIAL
                due == todayEpochDay -> WeekState.DUE_TODAY
                else -> WeekState.UPCOMING
            }
            InstalmentWeek(
                weekNumber = i + 1,
                dueEpochDay = due,
                amountDue = weekly,
                paidAmount = paid,
                credits = creditsPerWeek[i].toList(),
                state = state
            )
        }

        return AccountSchedule(
            account = account,
            weeks = weeks,
            clearedByPayment = clearedByPayment,
            totalPaid = sorted.sumOf { it.amount }
        )
    }

    /** Preview of which weeks a new payment would clear, before it is saved. */
    fun previewNewPayment(
        account: FinanceAccountEntity,
        existingPayments: List<PaymentEntity>,
        amount: Long,
        paymentEpochDay: Long,
        todayEpochDay: Long = DateHelper.todayEpochDay()
    ): List<ClearedWeek> {
        if (amount <= 0L) return emptyList()
        val previewId = Long.MIN_VALUE
        val draft = PaymentEntity(
            id = previewId,
            accountId = account.id,
            customerId = account.customerId,
            amount = amount,
            paymentDateEpochDay = paymentEpochDay,
            paymentTimeMillis = Long.MAX_VALUE,
            method = ""
        )
        return build(account, existingPayments + draft, todayEpochDay).clearedByPayment[previewId].orEmpty()
    }

    /** e.g. "Wk 3 (18 Jun, late) + Wk 4 (25 Jun, advance)". */
    fun describeCleared(
        cleared: List<ClearedWeek>,
        paidOnEpochDay: Long,
        weeklyAmount: Long,
        prefix: String = "Wk"
    ): String {
        if (cleared.isEmpty()) return "Extra (all weeks already paid)"
        return cleared.joinToString(" + ") { c ->
            val timing = when {
                paidOnEpochDay > c.dueEpochDay -> ", late"
                paidOnEpochDay < c.dueEpochDay -> ", advance"
                else -> ""
            }
            val part = if (c.amount < weeklyAmount) " part ${FinanceCalculator.formatInr(c.amount)}" else ""
            "$prefix ${c.weekNumber} (${DateHelper.formatShortDate(c.dueEpochDay)}$timing)$part"
        }
    }
}
