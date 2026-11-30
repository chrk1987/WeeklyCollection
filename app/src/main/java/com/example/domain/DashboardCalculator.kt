package com.example.domain

import com.example.data.local.CustomerEntity
import com.example.data.local.FinanceAccountEntity
import com.example.data.local.PaymentEntity

data class PortfolioMetrics(
    val agendaItems: List<AgendaAccountItem>,
    val dashboard: DashboardSummary,
    val weeklyDashboard: WeeklyDashboardSummary,
    val monthlyReport: MonthlyReportSummary,
    val currentMonthDashboard: MonthlyReportSummary,
    val dayCounts: Map<CollectionDay, Int>,
    val agendaWeekStart: Long,
    val agendaWeekItems: List<AgendaAccountItem>,
    val agendaWeekDayCounts: Map<CollectionDay, Int>,
    val customersWithAccounts: List<CustomerWithAccounts>,
    val paymentHistory: List<PaymentWithContext>
)

object DashboardCalculator {

    fun calculate(
        customers: List<CustomerEntity>,
        accounts: List<FinanceAccountEntity>,
        payments: List<PaymentEntity>,
        monthOffset: Int = 0,
        referenceTodayEpochDay: Long = DateHelper.todayEpochDay(),
        agendaWeekOffset: Int = 0
    ): PortfolioMetrics {
        // Never count unpaid, zero, or negative amounts as collected
        val validPayments = payments.filter { it.amount > 0L }
        val customerMap = customers.associateBy { it.id }
        val accountMap = accounts.associateBy { it.id }
        val paymentsByAccount = validPayments.groupBy { it.accountId }
        val paymentsByCustomer = validPayments.groupBy { it.customerId }
        val accountsByCustomer = accounts.groupBy { it.customerId }
        val schedules = accounts.associate { acct ->
            acct.id to InstalmentSchedule.build(acct, paymentsByAccount[acct.id].orEmpty(), referenceTodayEpochDay)
        }

        val todayDay = DateHelper.collectionDayForEpochDay(referenceTodayEpochDay)
        val weekStart = referenceTodayEpochDay - (todayDay.dayNumber - 1)
        val weekEnd = weekStart + 6L

        val agendaItems = buildAgendaItems(
            accounts, customerMap, paymentsByAccount, schedules, weekStart, referenceTodayEpochDay
        )

        // Agenda for the week the user is browsing (0 = this week, -1 = last week, ...)
        val agendaWeekStart = weekStart + agendaWeekOffset * 7L
        val agendaWeekItems = if (agendaWeekOffset == 0) agendaItems else buildAgendaItems(
            accounts, customerMap, paymentsByAccount, schedules, agendaWeekStart, referenceTodayEpochDay
        )
        val agendaWeekDayCounts = CollectionDay.entries.associateWith { day ->
            agendaWeekItems.count { it.account.isActive && it.dueEpochDay == agendaWeekStart + (day.dayNumber - 1) }
        }

        // TODAY DASHBOARD
        val todayItems = agendaItems.filter {
            isAccountActiveOnWindow(it.account, weekStart, weekEnd) &&
                it.dueEpochDay == referenceTodayEpochDay
        }
        val todayScheduledCollected = todayItems.sumOf { it.paidThisWeek }
        val todayPayments = validPayments.filter { it.paymentDateEpochDay == referenceTodayEpochDay }
        val todayPaymentsTotal = todayPayments.sumOf { it.amount }
        val todayMethodBreakdown = PaymentMethod.entries.map { method ->
            val matching = todayPayments.filter { it.method.equals(method.label, ignoreCase = true) }
            MethodBreakdown(method = method, amount = matching.sumOf { it.amount }, count = matching.size)
        }

        // Accounts with a future given date are planned disbursements, not yet given.
        val (plannedAccounts, givenAccounts) = accounts
            .filter { it.isActive }
            .partition { it.startDateEpochDay > referenceTodayEpochDay }
        val plannedDisbursements = plannedAccounts
            .sortedBy { it.startDateEpochDay }
            .mapNotNull { acct -> customerMap[acct.customerId]?.let { PlannedDisbursement(acct, it) } }

        val dashboard = DashboardSummary(
            totalCustomers = customers.size,
            activeAccountsCount = givenAccounts.size,
            totalFinanceGiven = givenAccounts.sumOf { it.principalAmount },
            plannedDisbursements = plannedDisbursements,
            plannedTotal = plannedDisbursements.sumOf { it.account.principalAmount },
            weeklyInstalmentTotal = givenAccounts.filter { it.paymentFrequency == PaymentFrequency.WEEKLY }.sumOf { it.weeklyAmount },
            monthlyInstalmentTotal = givenAccounts.filter { it.paymentFrequency == PaymentFrequency.MONTHLY }.sumOf { it.weeklyAmount },
            moneyInMarket = MoneyInMarket.from(schedules.values, referenceTodayEpochDay),
            todayExpected = todayItems.sumOf { it.account.weeklyAmount },
            todayCollected = maxOf(todayScheduledCollected, todayPaymentsTotal),
            todayPending = todayItems.sumOf { it.remainingThisWeek },
            todayMethodBreakdown = todayMethodBreakdown
        )

        // WEEKLY DASHBOARD (Monday..Sunday of current week)
        val weeklyActiveItems = agendaItems.filter {
            isAccountActiveOnWindow(it.account, weekStart, weekEnd)
        }
        val weeklyExpected = weeklyActiveItems.sumOf { it.account.weeklyAmount }
        val weekPayments = validPayments.filter { it.paymentDateEpochDay in weekStart..weekEnd }
        val weeklyCollected = weekPayments.sumOf { it.amount }
        val weeklyPending = weeklyActiveItems.sumOf { it.remainingThisWeek }
        val weeklyRate = if (weeklyExpected > 0L) {
            ((weeklyCollected * 100L) / weeklyExpected).toInt().coerceIn(0, 100)
        } else 0
        val overdueItems = weeklyActiveItems.filter { it.status == PaymentStatus.OVERDUE }

        val dailyChartPoints = CollectionDay.entries.map { day ->
            val dayEpoch = weekStart + (day.dayNumber - 1)
            val dayAccounts = weeklyActiveItems.filter { it.dueEpochDay == dayEpoch }
            val dayExpected = dayAccounts.sumOf { it.account.weeklyAmount }
            val dayCollected = weekPayments
                .filter { it.paymentDateEpochDay == dayEpoch }
                .sumOf { it.amount }
            val dayPending = dayAccounts.sumOf { it.remainingThisWeek }
            CollectionChartPoint(
                label = day.shortLabel,
                fullLabel = "${day.fullLabel} (${DateHelper.formatShortDate(dayEpoch)})",
                expected = dayExpected,
                collected = dayCollected,
                pending = dayPending,
                isCurrent = day == todayDay
            )
        }

        val weeklyMethodBreakdown = PaymentMethod.entries.map { method ->
            val matching = weekPayments.filter { it.method.equals(method.label, ignoreCase = true) }
            MethodBreakdown(method = method, amount = matching.sumOf { it.amount }, count = matching.size)
        }

        val weeklyDashboard = WeeklyDashboardSummary(
            weekRangeLabel = "${DateHelper.formatShortDate(weekStart)} – ${DateHelper.formatShortDate(weekEnd)}",
            totalExpected = weeklyExpected,
            totalCollected = weeklyCollected,
            totalPending = weeklyPending,
            collectionRatePercent = weeklyRate,
            overdueAccountsCount = overdueItems.size,
            overdueAmount = overdueItems.sumOf { it.remainingThisWeek },
            transactionCount = weekPayments.size,
            methodBreakdown = weeklyMethodBreakdown,
            dailyChartPoints = dailyChartPoints
        )

        // MONTHLY DASHBOARDS (current month for Home + selected monthOffset for Reports)
        val currentMonthDashboard = computeMonthlySummary(
            accounts = accounts,
            validPayments = validPayments,
            customerMap = customerMap,
            overdueItems = overdueItems,
            monthOffset = 0,
            referenceTodayEpochDay = referenceTodayEpochDay
        )
        val selectedMonthlyReport = if (monthOffset == 0) {
            currentMonthDashboard
        } else {
            computeMonthlySummary(
                accounts = accounts,
                validPayments = validPayments,
                customerMap = customerMap,
                overdueItems = overdueItems,
                monthOffset = monthOffset,
                referenceTodayEpochDay = referenceTodayEpochDay
            )
        }

        val dayCounts = CollectionDay.entries.associateWith { day ->
            agendaItems.count { it.account.isActive && it.dueEpochDay == weekStart + (day.dayNumber - 1) }
        }

        val customerList = customers.map { customer ->
            val custAccounts = accountsByCustomer[customer.id].orEmpty()
            val custPayments = paymentsByCustomer[customer.id].orEmpty()
            CustomerWithAccounts(
                customer = customer,
                accounts = custAccounts,
                payments = custPayments,
                totalPrincipal = custAccounts.sumOf { it.principalAmount },
                totalWeeklyDue = custAccounts.filter { it.isActive }.sumOf { it.weeklyAmount },
                instalmentSummary = instalmentTotalsLabel(
                    custAccounts.filter { it.isActive && it.paymentFrequency == PaymentFrequency.WEEKLY }.sumOf { it.weeklyAmount },
                    custAccounts.filter { it.isActive && it.paymentFrequency == PaymentFrequency.MONTHLY }.sumOf { it.weeklyAmount }
                ),
                totalCollected = custPayments.sumOf { it.amount },
                schedules = custAccounts.associate { it.id to schedules.getValue(it.id) }
            )
        }

        val paymentHistory = validPayments.map { payment ->
            val customer = customerMap[payment.customerId]
            val account = accountMap[payment.accountId]
            PaymentWithContext(
                payment = payment,
                customerName = customer?.fullName ?: "Customer #${payment.customerId}",
                customerPlace = customer?.placeArea ?: "",
                accountCode = account?.accountCode ?: "WC",
                accountLabel = account?.label ?: "Finance Account",
                accountWeeklyAmount = account?.weeklyAmount ?: 0L,
                clearedWeeksLabel = schedules[payment.accountId]
                    ?.clearedByPayment?.get(payment.id)
                    ?.let {
                        InstalmentSchedule.describeCleared(
                            it, payment.paymentDateEpochDay, account?.weeklyAmount ?: 0L,
                            account?.paymentFrequency?.prefix ?: "Wk"
                        )
                    }
                    .orEmpty()
            )
        }

        return PortfolioMetrics(
            agendaItems = agendaItems,
            dashboard = dashboard,
            weeklyDashboard = weeklyDashboard,
            monthlyReport = selectedMonthlyReport,
            currentMonthDashboard = currentMonthDashboard,
            dayCounts = dayCounts,
            agendaWeekStart = agendaWeekStart,
            agendaWeekItems = agendaWeekItems,
            agendaWeekDayCounts = agendaWeekDayCounts,
            customersWithAccounts = customerList,
            paymentHistory = paymentHistory
        )
    }

    /**
     * Agenda for the calendar week starting [weekStart] (Monday). Works for past, current and
     * future weeks; status is judged against the real [referenceTodayEpochDay].
     */
    private fun buildAgendaItems(
        accounts: List<FinanceAccountEntity>,
        customerMap: Map<Long, CustomerEntity>,
        paymentsByAccount: Map<Long, List<PaymentEntity>>,
        schedules: Map<Long, AccountSchedule>,
        weekStart: Long,
        referenceTodayEpochDay: Long
    ): List<AgendaAccountItem> = accounts.mapNotNull { account ->
        val customer = customerMap[account.customerId] ?: return@mapNotNull null
        val currentWeekStart = DateHelper.weekStartOf(referenceTodayEpochDay)
        val dueEpochDay = when (account.paymentFrequency) {
            // Weekly: the fixed village day of this week
            PaymentFrequency.WEEKLY -> weekStart + (account.collectionDayNumber - 1)
            // Monthly: only in the week its monthly due date falls in
            PaymentFrequency.MONTHLY -> Instalments.dueIndexInRange(account, weekStart, weekStart + 6L)
                ?.let { Instalments.dueDate(account, it) } ?: return@mapNotNull null
        }
        // Finance not yet given by this week's collection date (planned / first due later)
        if (Instalments.firstDue(account) > dueEpochDay) return@mapNotNull null
        // When browsing other weeks, skip loans whose term had already ended by then
        if (weekStart != currentWeekStart && dueEpochDay > Instalments.lastDue(account)) return@mapNotNull null
        val acctPayments = paymentsByAccount[account.id].orEmpty()
        // The collection day is fixed (one village per day). Payments are credited to the
        // oldest unpaid week first, whatever date they were actually paid on, so a
        // Wednesday instalment paid on Thursday (or next Tuesday) still clears Wednesday.
        val totalPaidOverall = acctPayments.sumOf { it.amount }
        val weeksDueThroughThisWeek = Instalments.dueCountThrough(account, dueEpochDay)
        val expectedBeforeThisWeek = (weeksDueThroughThisWeek - 1).coerceAtLeast(0) * account.weeklyAmount
        val hasPriorOverdue = totalPaidOverall < expectedBeforeThisWeek
        val paidThisWeek = (totalPaidOverall - expectedBeforeThisWeek).coerceIn(0L, account.weeklyAmount)
        val remainingThisWeek = (account.weeklyAmount - paidThisWeek).coerceAtLeast(0L)

        // Date-wise status: a collection day later this week is never overdue, even with arrears.
        val status = when {
            paidThisWeek >= account.weeklyAmount -> PaymentStatus.PAID
            paidThisWeek > 0L -> PaymentStatus.PARTIAL
            dueEpochDay < referenceTodayEpochDay -> PaymentStatus.OVERDUE
            dueEpochDay > referenceTodayEpochDay -> PaymentStatus.UPCOMING
            hasPriorOverdue -> PaymentStatus.OVERDUE
            else -> PaymentStatus.PENDING
        }

        val totalRepayable = account.weeklyAmount * account.totalWeeks
        val scheduledWeek = schedules[account.id]?.weeks?.firstOrNull { it.dueEpochDay == dueEpochDay }
        val weeksPaid = if (account.weeklyAmount > 0) {
            (totalPaidOverall / account.weeklyAmount).toInt().coerceAtMost(account.totalWeeks)
        } else 0
        val currentWeekNumber = Instalments.instalmentNumber(account, maxOf(referenceTodayEpochDay, dueEpochDay))

        AgendaAccountItem(
            account = account,
            customer = customer,
            dueEpochDay = dueEpochDay,
            paidThisWeek = paidThisWeek,
            remainingThisWeek = remainingThisWeek,
            status = status,
            totalPaidOverall = totalPaidOverall,
            totalLoanRepayable = totalRepayable,
            weeksPaid = weeksPaid,
            currentWeekNumber = scheduledWeek?.weekNumber ?: currentWeekNumber,
            lastPaidOnEpochDay = scheduledWeek?.lastPaidOn,
            paidLate = scheduledWeek?.paidLate ?: false
        )
    }

    private fun computeMonthlySummary(
        accounts: List<FinanceAccountEntity>,
        validPayments: List<PaymentEntity>,
        customerMap: Map<Long, CustomerEntity>,
        overdueItems: List<AgendaAccountItem>,
        monthOffset: Int,
        referenceTodayEpochDay: Long
    ): MonthlyReportSummary {
        val (monthStart, monthEnd) = DateHelper.monthEpochBounds(monthOffset, referenceTodayEpochDay)
        val activeAccounts = accounts.filter { it.isActive }
        val monthPayments = validPayments.filter { it.paymentDateEpochDay in monthStart..monthEnd }
        val totalCollectedMonth = monthPayments.sumOf { it.amount }
        val paymentsByAcctInMonth = monthPayments.groupBy { it.accountId }

        var expectedMonth = 0L
        var pendingMonth = 0L
        activeAccounts.forEach { account ->
            val occurrences = countScheduledOccurrencesInRange(account, monthStart, monthEnd)
            val acctExpected = occurrences * account.weeklyAmount
            val acctPaid = paymentsByAcctInMonth[account.id].orEmpty().sumOf { it.amount }
            expectedMonth += acctExpected
            pendingMonth += (acctExpected - acctPaid).coerceAtLeast(0L)
        }

        val collectionRate = if (expectedMonth > 0L) {
            ((totalCollectedMonth * 100L) / expectedMonth).toInt().coerceIn(0, 100)
        } else 0

        // Build Week 1..Week 4/5 chart buckets inside the selected month
        val weeklyChartPoints = mutableListOf<CollectionChartPoint>()
        var bucketStart = monthStart
        var weekIdx = 1
        while (bucketStart <= monthEnd) {
            val bucketEnd = minOf(bucketStart + 6L, monthEnd)
            val bucketExpected = activeAccounts.sumOf { account ->
                countScheduledOccurrencesInRange(account, bucketStart, bucketEnd) * account.weeklyAmount
            }
            val bucketCollected = monthPayments
                .filter { it.paymentDateEpochDay in bucketStart..bucketEnd }
                .sumOf { it.amount }
            val bucketPending = (bucketExpected - bucketCollected).coerceAtLeast(0L)
            weeklyChartPoints.add(
                CollectionChartPoint(
                    label = "Wk $weekIdx",
                    fullLabel = "Week $weekIdx (${DateHelper.formatShortDate(bucketStart)} – ${DateHelper.formatShortDate(bucketEnd)})",
                    expected = bucketExpected,
                    collected = bucketCollected,
                    pending = bucketPending,
                    isCurrent = referenceTodayEpochDay in bucketStart..bucketEnd
                )
            )
            bucketStart = bucketEnd + 1L
            weekIdx++
        }

        val methodBreakdown = PaymentMethod.entries.map { method ->
            val matching = monthPayments.filter { it.method.equals(method.label, ignoreCase = true) }
            MethodBreakdown(
                method = method,
                amount = matching.sumOf { it.amount },
                count = matching.size
            )
        }

        val areaBreakdown = monthPayments
            .groupBy { customerMap[it.customerId]?.placeArea ?: "Other" }
            .map { (area, list) ->
                AreaBreakdown(
                    area = area,
                    amount = list.sumOf { it.amount },
                    customerCount = list.map { it.customerId }.distinct().size
                )
            }
            .sortedByDescending { it.amount }

        return MonthlyReportSummary(
            monthLabel = DateHelper.monthLabel(monthOffset, referenceTodayEpochDay),
            totalExpected = expectedMonth,
            totalCollected = totalCollectedMonth,
            totalPending = pendingMonth,
            collectionRatePercent = collectionRate,
            transactionCount = monthPayments.size,
            methodBreakdown = methodBreakdown,
            areaBreakdown = areaBreakdown,
            overdueAccountsCount = overdueItems.size,
            overdueAmount = overdueItems.sumOf { it.remainingThisWeek },
            weeklyChartPoints = weeklyChartPoints
        )
    }

    private fun isAccountActiveOnWindow(
        account: FinanceAccountEntity,
        windowStart: Long,
        windowEnd: Long
    ): Boolean {
        if (!account.isActive) return false
        return Instalments.firstDue(account) <= windowEnd && Instalments.lastDue(account) >= windowStart
    }

    private fun countScheduledOccurrencesInRange(
        account: FinanceAccountEntity,
        rangeStart: Long,
        rangeEnd: Long
    ): Long {
        if (!account.isActive || account.totalWeeks <= 0) return 0L
        // Instalment due dates (first due is the collection day after the given date)
        return Instalments.dueCountInRange(account, rangeStart, rangeEnd).toLong()
    }
}
