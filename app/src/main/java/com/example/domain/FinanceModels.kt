package com.example.domain

import com.example.data.local.CustomerEntity
import com.example.data.local.FinanceAccountEntity
import com.example.data.local.PaymentEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class CollectionDay(
    val dayNumber: Int,
    val shortLabel: String,
    val fullLabel: String,
    val calendarDayOfWeek: Int
) {
    MONDAY(1, "Mon", "Monday", Calendar.MONDAY),
    TUESDAY(2, "Tue", "Tuesday", Calendar.TUESDAY),
    WEDNESDAY(3, "Wed", "Wednesday", Calendar.WEDNESDAY),
    THURSDAY(4, "Thu", "Thursday", Calendar.THURSDAY),
    FRIDAY(5, "Fri", "Friday", Calendar.FRIDAY),
    SATURDAY(6, "Sat", "Saturday", Calendar.SATURDAY),
    SUNDAY(7, "Sun", "Sunday", Calendar.SUNDAY);

    companion object {
        fun fromDayNumber(dayNumber: Int): CollectionDay =
            entries.firstOrNull { it.dayNumber == dayNumber } ?: MONDAY

        fun fromCalendarDayOfWeek(calendarDay: Int): CollectionDay =
            entries.firstOrNull { it.calendarDayOfWeek == calendarDay } ?: MONDAY
    }
}

enum class PaymentStatus(val label: String) {
    PAID("Paid"),
    PARTIAL("Partial"),
    PENDING("Pending"),
    OVERDUE("Overdue"),
    /** Collection day is later this week: not yet due, so never counted as overdue. */
    UPCOMING("Upcoming")
}

enum class PaymentMethod(val label: String, val shortLabel: String) {
    CASH("Cash", "Cash"),
    UPI("UPI", "UPI"),
    BANK_TRANSFER("Bank Transfer", "Bank");

    companion object {
        fun fromLabel(label: String): PaymentMethod =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: CASH
    }
}

object FinanceCalculator {
    const val WEEKLY_RATE_PER_10K = 600L
    const val PRINCIPAL_UNIT = 10_000L

    /**
     * Business rule: Every ₹10,000 finance amount = ₹600 weekly payment.
     * ₹20,000 = ₹1,200 weekly, ₹30,000 = ₹1,800 weekly.
     */
    fun calculateWeeklyPayment(principalAmount: Long): Long {
        if (principalAmount <= 0L) return 0L
        return (principalAmount * WEEKLY_RATE_PER_10K) / PRINCIPAL_UNIT
    }

    fun formatInr(amount: Long): String {
        val isNegative = amount < 0
        val absValue = kotlin.math.abs(amount)
        val digits = absValue.toString()
        val formatted = if (digits.length <= 3) {
            digits
        } else {
            val lastThree = digits.takeLast(3)
            val rest = digits.dropLast(3)
            val restGrouped = rest.reversed().chunked(2).joinToString(",").reversed()
            "$restGrouped,$lastThree"
        }
        return if (isNegative) "-₹$formatted" else "₹$formatted"
    }

    fun formatAadhaar(raw: String): String {
        val digits = raw.filter { it.isDigit() }.take(12)
        return digits.chunked(4).joinToString(" ")
    }

    fun maskAadhaar(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length >= 4) {
            "XXXX XXXX ${digits.takeLast(4)}"
        } else {
            "XXXX XXXX XXXX"
        }
    }

    fun formatPhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length == 10) {
            "+91 ${digits.substring(0, 5)} ${digits.substring(5)}"
        } else {
            raw
        }
    }
}

object DateHelper {
    private val locale = Locale("en", "IN")

    fun todayEpochDay(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val offsetMillis = cal.timeZone.getOffset(cal.timeInMillis)
        return TimeUnit.MILLISECONDS.toDays(cal.timeInMillis + offsetMillis)
    }

    fun epochDayToMillis(epochDay: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = TimeUnit.DAYS.toMillis(epochDay)
        val offsetMillis = cal.timeZone.getOffset(cal.timeInMillis)
        cal.timeInMillis = TimeUnit.DAYS.toMillis(epochDay) - offsetMillis
        cal.set(Calendar.HOUR_OF_DAY, 10)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun millisToEpochDay(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        val offsetMillis = cal.timeZone.getOffset(millis)
        return TimeUnit.MILLISECONDS.toDays(millis + offsetMillis)
    }

    fun todayCollectionDay(): CollectionDay {
        val cal = Calendar.getInstance()
        return CollectionDay.fromCalendarDayOfWeek(cal.get(Calendar.DAY_OF_WEEK))
    }

    fun collectionDayForEpochDay(epochDay: Long): CollectionDay {
        val cal = Calendar.getInstance()
        cal.timeInMillis = epochDayToMillis(epochDay)
        return CollectionDay.fromCalendarDayOfWeek(cal.get(Calendar.DAY_OF_WEEK))
    }

    fun currentWeekNumberFromActiveDate(
        activeEpochDay: Long,
        referenceEpochDay: Long = todayEpochDay(),
        totalWeeks: Int = 20
    ): Int {
        if (referenceEpochDay < activeEpochDay) return 1
        val daysElapsed = referenceEpochDay - activeEpochDay
        return ((daysElapsed / 7L).toInt() + 1).coerceIn(1, totalWeeks.coerceAtLeast(1))
    }

    fun completedWeeksBeforeCurrentWeek(
        activeEpochDay: Long,
        currentWeekStartEpochDay: Long = currentWeekStartEpochDay()
    ): Int {
        if (activeEpochDay >= currentWeekStartEpochDay) return 0
        val days = currentWeekStartEpochDay - activeEpochDay
        return ((days + 6L) / 7L).toInt().coerceAtLeast(0)
    }

    /** Monday of the calendar week containing [epochDay]. */
    fun weekStartOf(epochDay: Long): Long =
        epochDay - (collectionDayForEpochDay(epochDay).dayNumber - 1)

    /**
     * First collection date of an account: the first [collectionDayNumber] weekday strictly
     * AFTER the date the finance was given (no instalment is collected on the given day).
     * Week N is due on firstDue + 7 * (N - 1).
     */
    fun firstDueEpochDay(givenEpochDay: Long, collectionDayNumber: Int): Long {
        val givenDay = collectionDayForEpochDay(givenEpochDay).dayNumber
        return givenEpochDay + ((collectionDayNumber - givenDay + 6) % 7) + 1
    }

    /** Due date of the final instalment. */
    fun lastDueEpochDay(givenEpochDay: Long, collectionDayNumber: Int, totalWeeks: Int): Long =
        firstDueEpochDay(givenEpochDay, collectionDayNumber) + (totalWeeks - 1).coerceAtLeast(0) * 7L

    /** Instalment week the account is on as of [referenceEpochDay] (1 until the first due date). */
    fun instalmentWeekNumber(
        givenEpochDay: Long,
        collectionDayNumber: Int,
        totalWeeks: Int,
        referenceEpochDay: Long = todayEpochDay()
    ): Int = dueWeeksThrough(givenEpochDay, collectionDayNumber, totalWeeks, referenceEpochDay)
        .coerceIn(1, totalWeeks.coerceAtLeast(1))

    /** Number of weekly instalments whose due date is on or before [throughEpochDay]. */
    fun dueWeeksThrough(
        givenEpochDay: Long,
        collectionDayNumber: Int,
        totalWeeks: Int,
        throughEpochDay: Long
    ): Int {
        val firstDue = firstDueEpochDay(givenEpochDay, collectionDayNumber)
        if (firstDue > throughEpochDay) return 0
        return ((throughEpochDay - firstDue) / 7L + 1L).toInt().coerceAtMost(totalWeeks.coerceAtLeast(0))
    }

    fun currentWeekStartEpochDay(): Long {
        val today = todayEpochDay()
        val todayDayNum = todayCollectionDay().dayNumber
        return today - (todayDayNum - 1)
    }

    fun dateForDayInCurrentWeek(day: CollectionDay): Long {
        return currentWeekStartEpochDay() + (day.dayNumber - 1)
    }

    fun formatFullDate(epochDay: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", locale)
        return sdf.format(epochDayToMillis(epochDay))
    }

    fun formatDayHeaderDate(epochDay: Long): String {
        val sdf = SimpleDateFormat("EEE, dd MMM", locale)
        return sdf.format(epochDayToMillis(epochDay))
    }

    fun formatShortDate(epochDay: Long): String {
        val sdf = SimpleDateFormat("dd MMM", locale)
        return sdf.format(epochDayToMillis(epochDay))
    }

    fun formatTime(millis: Long): String {
        val sdf = SimpleDateFormat("hh:mm a", locale)
        return sdf.format(millis)
    }

    fun monthLabel(monthOffset: Int, referenceEpochDay: Long = todayEpochDay()): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = epochDayToMillis(referenceEpochDay)
        cal.add(Calendar.MONTH, monthOffset)
        val sdf = SimpleDateFormat("MMMM yyyy", locale)
        return sdf.format(cal.time)
    }

    fun monthEpochBounds(monthOffset: Int, referenceEpochDay: Long = todayEpochDay()): Pair<Long, Long> {
        val startCal = Calendar.getInstance()
        startCal.timeInMillis = epochDayToMillis(referenceEpochDay)
        startCal.add(Calendar.MONTH, monthOffset)
        startCal.set(Calendar.DAY_OF_MONTH, 1)
        startCal.set(Calendar.HOUR_OF_DAY, 0)
        startCal.set(Calendar.MINUTE, 0)
        startCal.set(Calendar.SECOND, 0)
        startCal.set(Calendar.MILLISECOND, 0)

        val endCal = startCal.clone() as Calendar
        endCal.set(Calendar.DAY_OF_MONTH, endCal.getActualMaximum(Calendar.DAY_OF_MONTH))
        return millisToEpochDay(startCal.timeInMillis) to millisToEpochDay(endCal.timeInMillis)
    }
}

data class AgendaAccountItem(
    val account: FinanceAccountEntity,
    val customer: CustomerEntity,
    val dueEpochDay: Long,
    val paidThisWeek: Long,
    val remainingThisWeek: Long,
    val status: PaymentStatus,
    val totalPaidOverall: Long,
    val totalLoanRepayable: Long,
    val weeksPaid: Int,
    val currentWeekNumber: Int = 1,
    /** Date the instalment for [dueEpochDay] was (last) paid, if any. */
    val lastPaidOnEpochDay: Long? = null,
    val paidLate: Boolean = false
)

data class CustomerWithAccounts(
    val customer: CustomerEntity,
    val accounts: List<FinanceAccountEntity>,
    val payments: List<PaymentEntity>,
    val totalPrincipal: Long,
    val totalWeeklyDue: Long,
    val totalCollected: Long,
    val schedules: Map<Long, AccountSchedule> = emptyMap(),
    /** e.g. "₹600/wk + ₹2,400/mo" across active accounts. */
    val instalmentSummary: String = ""
)

data class PaymentWithContext(
    val payment: PaymentEntity,
    val customerName: String,
    val customerPlace: String,
    val accountCode: String,
    val accountLabel: String,
    val accountWeeklyAmount: Long = 0L,
    /** Which instalment week(s) this payment cleared, e.g. "Wk 3 (18 Jun, late)". */
    val clearedWeeksLabel: String = ""
)

enum class DashboardPeriod(val label: String) {
    TODAY("Today"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

data class CollectionChartPoint(
    val label: String,
    val fullLabel: String,
    val expected: Long,
    val collected: Long,
    val pending: Long,
    val isCurrent: Boolean = false
)

data class DashboardSummary(
    val totalCustomers: Int = 0,
    val activeAccountsCount: Int = 0,
    val totalFinanceGiven: Long = 0L,
    val todayExpected: Long = 0L,
    val todayCollected: Long = 0L,
    val todayPending: Long = 0L,
    val todayMethodBreakdown: List<MethodBreakdown> = emptyList(),
    /** Active accounts whose given date is in the future (planned disbursements). */
    val plannedDisbursements: List<PlannedDisbursement> = emptyList(),
    val plannedTotal: Long = 0L,
    val weeklyInstalmentTotal: Long = 0L,
    val monthlyInstalmentTotal: Long = 0L,
    val moneyInMarket: MoneyInMarket = MoneyInMarket()
)

/**
 * The agent's money: what is invested in running loans, what customers still owe, and the profit.
 * A loan is running from its given date until every instalment is paid; then it is completed and
 * moves out of the running numbers into the completed ones. Profit is earned in proportion to what
 * was repaid (each instalment carries its share of profit).
 */
data class MoneyInMarket(
    val runningLoans: Int = 0,
    /** Principal given on running loans. */
    val invested: Long = 0L,
    /** Instalments still to be paid on running loans. */
    val toCollect: Long = 0L,
    /** Already repaid on running loans. */
    val collected: Long = 0L,
    /** Profit when every running loan is fully repaid. */
    val expectedProfit: Long = 0L,
    /** Profit share of what was repaid so far on running loans. */
    val earnedProfit: Long = 0L,
    val completedLoans: Int = 0,
    val completedInvested: Long = 0L,
    val completedReturned: Long = 0L
) {
    val completedProfit: Long get() = completedReturned - completedInvested
    /** All profit made so far: completed loans plus the earned share of running loans. */
    val totalProfitEarned: Long get() = completedProfit + earnedProfit
    /** Share of the running loans' repayable amount already collected, 0..100. */
    val collectedPercent: Int
        get() = (collected + toCollect).let { total -> if (total <= 0L) 0 else (collected * 100 / total).toInt() }
    /** Every loan given so far, running and completed. */
    val totalGiven: Long get() = invested + completedInvested
    /** Everything customers have repaid so far, running and completed. */
    val totalCollected: Long get() = collected + completedReturned

    companion object {
        /**
         * Loans given on or before [todayEpochDay] (future-dated ones are planned disbursements).
         * Completed loans count whether or not they were paused; paused unfinished loans are left
         * out of the running numbers, as before.
         */
        fun from(schedules: Collection<AccountSchedule>, todayEpochDay: Long): MoneyInMarket {
            return fromGiven(schedules, todayEpochDay)
        }

        /**
         * The same numbers per Place / Area (village), largest amount still to collect first.
         * Areas with no running or completed loans are left out.
         */
        fun byArea(customers: List<CustomerWithAccounts>, todayEpochDay: Long): List<Pair<String, MoneyInMarket>> =
            customers
                .groupBy { it.customer.placeArea.trim().ifEmpty { "No area" } }
                .map { (area, list) -> area to fromGiven(list.flatMap { it.schedules.values }, todayEpochDay) }
                .filter { (_, m) -> m.runningLoans + m.completedLoans > 0 }
                .sortedWith(compareByDescending<Pair<String, MoneyInMarket>> { it.second.toCollect }.thenBy { it.first })

        private fun fromGiven(schedules: Collection<AccountSchedule>, todayEpochDay: Long): MoneyInMarket {
            val given = schedules.filter { it.account.startDateEpochDay <= todayEpochDay }
            val (completed, notCompleted) = given.partition { it.isCompleted }
            val running = notCompleted.filter { it.account.isActive }
            fun profitOf(s: AccountSchedule) = s.totalRepayable - s.account.principalAmount
            return MoneyInMarket(
                runningLoans = running.size,
                invested = running.sumOf { it.account.principalAmount },
                toCollect = running.sumOf { it.remainingAmount },
                collected = running.sumOf { it.totalPaid.coerceAtMost(it.totalRepayable) },
                expectedProfit = running.sumOf { profitOf(it) },
                earnedProfit = running.sumOf { s ->
                    if (s.totalRepayable <= 0L) 0L
                    else s.totalPaid.coerceAtMost(s.totalRepayable) * profitOf(s) / s.totalRepayable
                },
                completedLoans = completed.size,
                completedInvested = completed.sumOf { it.account.principalAmount },
                completedReturned = completed.sumOf { it.totalPaid }
            )
        }
    }
}

data class PlannedDisbursement(
    val account: FinanceAccountEntity,
    val customer: CustomerEntity
)

data class WeeklyDashboardSummary(
    val weekRangeLabel: String = "",
    val totalExpected: Long = 0L,
    val totalCollected: Long = 0L,
    val totalPending: Long = 0L,
    val collectionRatePercent: Int = 0,
    val overdueAccountsCount: Int = 0,
    val overdueAmount: Long = 0L,
    val transactionCount: Int = 0,
    val methodBreakdown: List<MethodBreakdown> = emptyList(),
    val dailyChartPoints: List<CollectionChartPoint> = emptyList()
)

data class MethodBreakdown(
    val method: PaymentMethod,
    val amount: Long,
    val count: Int
)

data class AreaBreakdown(
    val area: String,
    val amount: Long,
    val customerCount: Int
)

data class MonthlyReportSummary(
    val monthLabel: String = "",
    val totalExpected: Long = 0L,
    val totalCollected: Long = 0L,
    val totalPending: Long = 0L,
    val collectionRatePercent: Int = 0,
    val transactionCount: Int = 0,
    val methodBreakdown: List<MethodBreakdown> = emptyList(),
    val areaBreakdown: List<AreaBreakdown> = emptyList(),
    val overdueAccountsCount: Int = 0,
    val overdueAmount: Long = 0L,
    val weeklyChartPoints: List<CollectionChartPoint> = emptyList()
)
