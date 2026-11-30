package com.example.domain

import com.example.data.local.FinanceAccountEntity
import java.util.Calendar

enum class PaymentFrequency(
    val key: String,
    val label: String,
    val unitShort: String,
    val unit: String,
    val units: String
) {
    WEEKLY("WEEKLY", "Weekly", "wk", "week", "weeks"),
    MONTHLY("MONTHLY", "Monthly", "mo", "month", "months");

    /** Instalment prefix: "Wk 3" / "Mo 3". */
    val prefix: String get() = unitShort.replaceFirstChar { it.uppercase() }

    companion object {
        fun fromKey(key: String): PaymentFrequency =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: WEEKLY
    }
}

val FinanceAccountEntity.paymentFrequency: PaymentFrequency
    get() = PaymentFrequency.fromKey(frequency)

/** e.g. "₹600/wk" or "₹6,000/mo". */
fun FinanceAccountEntity.instalmentLabel(): String =
    "${FinanceCalculator.formatInr(weeklyAmount)}/${paymentFrequency.unitShort}"

/** e.g. "₹1,200/wk + ₹2,400/mo" for the given instalment totals. */
fun instalmentTotalsLabel(weeklyTotal: Long, monthlyTotal: Long): String = listOfNotNull(
    weeklyTotal.takeIf { it > 0L }?.let { "${FinanceCalculator.formatInr(it)}/wk" },
    monthlyTotal.takeIf { it > 0L }?.let { "${FinanceCalculator.formatInr(it)}/mo" }
).joinToString(" + ").ifEmpty { "${FinanceCalculator.formatInr(0L)}/wk" }

/**
 * A loan scheme. The instalment scales with the amount at the plan's rate
 * (e.g. ₹600 per ₹10,000 → ₹20,000 pays ₹1,200), and can be overridden per account.
 */
data class LoanPlan(
    val id: String,
    val frequency: PaymentFrequency,
    val instalments: Int,
    val basePrincipal: Long,
    val baseInstalment: Long
) {
    fun instalmentFor(principal: Long): Long =
        if (principal <= 0L) 0L else (principal * baseInstalment) / basePrincipal

    /** e.g. "20 wk • ₹600 per ₹10,000". */
    val title: String
        get() = "$instalments ${frequency.unitShort} • ${FinanceCalculator.formatInr(baseInstalment)} per ${FinanceCalculator.formatInr(basePrincipal)}"

    companion object {
        val PRESETS = listOf(
            LoanPlan("W20", PaymentFrequency.WEEKLY, 20, 10_000L, 600L),   // 10,000 → 600 × 20 wk
            LoanPlan("W25", PaymentFrequency.WEEKLY, 25, 10_000L, 500L),   // 10,000 → 500 × 25 wk
            LoanPlan("W21", PaymentFrequency.WEEKLY, 21, 5_000L, 300L),    // 5,000 → 300 × 21 wk
            LoanPlan("M5", PaymentFrequency.MONTHLY, 5, 10_000L, 2_400L)   // 10,000 → 2,400; 25,000 → 6,000 × 5 mo
        )
        val DEFAULT = PRESETS.first()

        /** Preset matching an account's terms, or null when the terms are custom. */
        fun matching(frequency: PaymentFrequency, instalments: Int, principal: Long, instalment: Long): LoanPlan? =
            PRESETS.firstOrNull {
                it.frequency == frequency && it.instalments == instalments && it.instalmentFor(principal) == instalment
            }
    }
}

/**
 * Instalment due dates. Nothing is collected on the day the money is given:
 *  - WEEKLY: on the fixed village day, from the first such day after the given date.
 *  - MONTHLY: on the same date every month, from the month after the given date
 *    (clamped to month end, e.g. given 31 Jan → 28/29 Feb, 31 Mar, ...).
 */
object Instalments {

    fun dueDate(
        givenEpochDay: Long,
        collectionDayNumber: Int,
        frequency: PaymentFrequency,
        index: Int
    ): Long = when (frequency) {
        PaymentFrequency.WEEKLY -> DateHelper.firstDueEpochDay(givenEpochDay, collectionDayNumber) + index * 7L
        PaymentFrequency.MONTHLY -> addMonths(givenEpochDay, index + 1)
    }

    fun dueDate(account: FinanceAccountEntity, index: Int): Long =
        dueDate(account.startDateEpochDay, account.collectionDayNumber, account.paymentFrequency, index)

    fun firstDue(account: FinanceAccountEntity): Long = dueDate(account, 0)

    fun lastDue(account: FinanceAccountEntity): Long = dueDate(account, (account.totalWeeks - 1).coerceAtLeast(0))

    /** Number of instalments due on or before [throughEpochDay]. */
    fun dueCountThrough(
        givenEpochDay: Long,
        collectionDayNumber: Int,
        frequency: PaymentFrequency,
        totalInstalments: Int,
        throughEpochDay: Long
    ): Int = when (frequency) {
        PaymentFrequency.WEEKLY ->
            DateHelper.dueWeeksThrough(givenEpochDay, collectionDayNumber, totalInstalments, throughEpochDay)
        PaymentFrequency.MONTHLY -> {
            var count = 0
            while (count < totalInstalments && addMonths(givenEpochDay, count + 1) <= throughEpochDay) count++
            count
        }
    }

    fun dueCountThrough(account: FinanceAccountEntity, throughEpochDay: Long): Int =
        dueCountThrough(
            account.startDateEpochDay, account.collectionDayNumber, account.paymentFrequency,
            account.totalWeeks, throughEpochDay
        )

    /** Instalment number the account is on as of [referenceEpochDay] (1 before the first due date). */
    fun instalmentNumber(account: FinanceAccountEntity, referenceEpochDay: Long = DateHelper.todayEpochDay()): Int =
        dueCountThrough(account, referenceEpochDay).coerceIn(1, account.totalWeeks.coerceAtLeast(1))

    /** Index of the instalment due within [rangeStart]..[rangeEnd], if any (first one). */
    fun dueIndexInRange(account: FinanceAccountEntity, rangeStart: Long, rangeEnd: Long): Int? =
        (0 until account.totalWeeks).firstOrNull { dueDate(account, it) in rangeStart..rangeEnd }

    fun dueCountInRange(account: FinanceAccountEntity, rangeStart: Long, rangeEnd: Long): Int =
        (0 until account.totalWeeks).count { dueDate(account, it) in rangeStart..rangeEnd }

    fun addMonths(epochDay: Long, months: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = DateHelper.epochDayToMillis(epochDay)
        cal.add(Calendar.MONTH, months)
        return DateHelper.millisToEpochDay(cal.timeInMillis)
    }
}
