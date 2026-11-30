package com.example.domain

/**
 * Builds shareable exports from the computed portfolio: a customer-wise CSV report for a period
 * (opens in Excel / Google Sheets) and a plain-text statement for one customer (WhatsApp/SMS).
 */
object ReportExporter {

    /** UTF-8 byte-order mark so Excel shows ₹ and local-language village names correctly. */
    const val CSV_BOM = "\uFEFF"

    /** "Wednesday" for weekly accounts, "Monthly (date 05)" for monthly ones. */
    private fun scheduleLabel(account: com.example.data.local.FinanceAccountEntity): String =
        when (account.paymentFrequency) {
            PaymentFrequency.WEEKLY -> CollectionDay.fromDayNumber(account.collectionDayNumber).fullLabel
            PaymentFrequency.MONTHLY -> "Monthly (date ${DateHelper.formatShortDate(Instalments.firstDue(account)).substringBefore(' ')})"
        }

    /** e.g. "Weekly x 20" / "Monthly x 5". */
    private fun planLabel(account: com.example.data.local.FinanceAccountEntity): String =
        "${account.paymentFrequency.label} x ${account.totalWeeks}"

    private val customerOrder = compareBy<CustomerWithAccounts>(
        { it.customer.placeArea.lowercase() },
        { it.customer.customerCode.toLongOrNull() ?: Long.MAX_VALUE },
        { it.customer.customerCode },
        { it.customer.fullName.lowercase() }
    )

    fun periodReportCsv(
        customers: List<CustomerWithAccounts>,
        title: String,
        periodStart: Long,
        periodEnd: Long,
        todayEpochDay: Long = DateHelper.todayEpochDay()
    ): String {
        data class Row(
            val village: String,
            val cwa: CustomerWithAccounts,
            val cells: List<String>,
            val dueInPeriod: Long,
            val paidForPeriod: Long,
            val collectedInPeriod: Long,
            val overdueAmount: Long,
            val remainingAmount: Long
        )

        val rows = customers.flatMap { cwa ->
            cwa.accounts.mapNotNull { account ->
                val schedule = cwa.schedules[account.id] ?: return@mapNotNull null
                val collectedInPeriod = cwa.payments
                    .filter { it.accountId == account.id && it.amount > 0L && it.paymentDateEpochDay in periodStart..periodEnd }
                    .sumOf { it.amount }
                // Skip planned accounts and paused accounts with no activity in this period
                if (account.startDateEpochDay > periodEnd) return@mapNotNull null
                if (!account.isActive && collectedInPeriod == 0L) return@mapNotNull null

                val periodWeeks = schedule.weeks.filter { it.dueEpochDay in periodStart..periodEnd }
                val dueInPeriod = periodWeeks.sumOf { it.amountDue }
                val paidForPeriod = periodWeeks.sumOf { it.paidAmount }
                val overdue = schedule.overdueWeeks
                val status = when {
                    schedule.remainingAmount == 0L -> "Closed"
                    !account.isActive -> "Paused"
                    overdue.isNotEmpty() -> "Overdue ${overdue.size} wk"
                    else -> "Regular"
                }
                val village = cwa.customer.placeArea.ifBlank { "-" }
                Row(
                    village = village,
                    cwa = cwa,
                    cells = listOf(
                        village,
                        cwa.customer.customerCode,
                        cwa.customer.fullName,
                        cwa.customer.phoneNumber,
                        account.accountCode,
                        planLabel(account),
                        scheduleLabel(account),
                        DateHelper.formatFullDate(account.startDateEpochDay),
                        account.principalAmount.toString(),
                        account.weeklyAmount.toString(),
                        periodWeeks.size.toString(),
                        dueInPeriod.toString(),
                        paidForPeriod.toString(),
                        (dueInPeriod - paidForPeriod).coerceAtLeast(0L).toString(),
                        collectedInPeriod.toString(),
                        schedule.totalPaid.toString(),
                        schedule.remainingAmount.toString(),
                        "${schedule.weeksFullyPaid}/${account.totalWeeks}",
                        schedule.weeksRemaining.toString(),
                        overdue.size.toString(),
                        schedule.overdueAmount.toString(),
                        schedule.nextDueWeek?.let { DateHelper.formatFullDate(it.dueEpochDay) } ?: "-",
                        status
                    ),
                    dueInPeriod = dueInPeriod,
                    paidForPeriod = paidForPeriod,
                    collectedInPeriod = collectedInPeriod,
                    overdueAmount = schedule.overdueAmount,
                    remainingAmount = schedule.remainingAmount
                )
            }
        }.sortedWith(compareBy(customerOrder) { it.cwa })

        val sb = StringBuilder(CSV_BOM)
        sb.appendCsvLine(listOf("WeeklyCollect - $title"))
        sb.appendCsvLine(listOf("Period", "${DateHelper.formatFullDate(periodStart)} to ${DateHelper.formatFullDate(periodEnd)}"))
        sb.appendCsvLine(listOf("Generated", DateHelper.formatFullDate(todayEpochDay)))
        sb.appendLine()
        sb.appendCsvLine(
            listOf(
                "Village", "Customer ID", "Customer", "Phone", "Account", "Plan", "Collection Day", "Given Date",
                "Finance Amount", "Instalment", "Instalments Due In Period", "Due In Period",
                "Paid For Period Instalments", "Pending For Period", "Cash Collected In Period",
                "Total Paid", "Remaining Amount", "Instalments Paid", "Instalments Remaining",
                "Overdue Instalments", "Overdue Amount", "Next Due Date", "Status"
            )
        )
        rows.forEach { sb.appendCsvLine(it.cells) }
        sb.appendCsvLine(
            listOf(
                "TOTAL", "", "${rows.size} accounts", "", "", "", "", "", "", "", "",
                rows.sumOf { it.dueInPeriod }.toString(),
                rows.sumOf { it.paidForPeriod }.toString(),
                rows.sumOf { (it.dueInPeriod - it.paidForPeriod).coerceAtLeast(0L) }.toString(),
                rows.sumOf { it.collectedInPeriod }.toString(),
                "",
                rows.sumOf { it.remainingAmount }.toString(),
                "", "", "",
                rows.sumOf { it.overdueAmount }.toString(),
                "", ""
            )
        )

        sb.appendLine()
        sb.appendCsvLine(listOf("Village Summary"))
        sb.appendCsvLine(
            listOf(
                "Village", "Accounts", "Due In Period", "Paid For Period Instalments", "Pending For Period",
                "Cash Collected In Period", "Overdue Amount", "Remaining Amount"
            )
        )
        rows.groupBy { it.village }.forEach { (village, vRows) ->
            val due = vRows.sumOf { it.dueInPeriod }
            val paid = vRows.sumOf { it.paidForPeriod }
            sb.appendCsvLine(
                listOf(
                    village,
                    vRows.size.toString(),
                    due.toString(),
                    paid.toString(),
                    (due - paid).coerceAtLeast(0L).toString(),
                    vRows.sumOf { it.collectedInPeriod }.toString(),
                    vRows.sumOf { it.overdueAmount }.toString(),
                    vRows.sumOf { it.remainingAmount }.toString()
                )
            )
        }
        return sb.toString()
    }

    /**
     * Collection-register style sheet: one row per customer account (grouped by village) with a
     * column per instalment week showing its due date and whether it was paid, late, or is due.
     */
    fun customerLedgerCsv(
        customers: List<CustomerWithAccounts>,
        todayEpochDay: Long = DateHelper.todayEpochDay()
    ): String {
        val entries = customers.flatMap { cwa ->
            cwa.accounts.mapNotNull { account ->
                val schedule = cwa.schedules[account.id] ?: return@mapNotNull null
                if (account.startDateEpochDay > todayEpochDay) return@mapNotNull null // planned
                if (!account.isActive && schedule.totalPaid == 0L) return@mapNotNull null
                cwa to schedule
            }
        }.sortedWith(compareBy(customerOrder) { it.first })

        val maxWeeks = entries.maxOfOrNull { it.second.weeks.size } ?: 0
        val sb = StringBuilder(CSV_BOM)
        sb.appendCsvLine(listOf("WeeklyCollect - Customer Ledger (instalment-wise)"))
        sb.appendCsvLine(listOf("Generated", DateHelper.formatFullDate(todayEpochDay)))
        sb.appendCsvLine(listOf("Cells", "Due date + Paid / Paid late on date / Part paid / OVERDUE / Due today; blank status = upcoming"))
        sb.appendLine()
        sb.appendCsvLine(
            listOf(
                "Village", "Customer ID", "Customer", "Phone", "Account", "Plan", "Collection Day", "Given Date",
                "Finance Amount", "Instalment", "Total Paid", "Balance", "Instalments Paid", "Overdue Instalments", "Overdue Amount"
            ) + (1..maxWeeks).map { "#$it" }
        )
        entries.forEach { (cwa, schedule) ->
            val account = schedule.account
            val weekCells = schedule.weeks.map { ledgerCell(it) } + List(maxWeeks - schedule.weeks.size) { "" }
            sb.appendCsvLine(
                listOf(
                    cwa.customer.placeArea.ifBlank { "-" },
                    cwa.customer.customerCode,
                    cwa.customer.fullName,
                    cwa.customer.phoneNumber,
                    account.accountCode,
                    planLabel(account),
                    scheduleLabel(account),
                    DateHelper.formatFullDate(account.startDateEpochDay),
                    account.principalAmount.toString(),
                    account.weeklyAmount.toString(),
                    schedule.totalPaid.toString(),
                    schedule.remainingAmount.toString(),
                    "${schedule.weeksFullyPaid}/${account.totalWeeks}",
                    schedule.overdueWeeks.size.toString(),
                    schedule.overdueAmount.toString()
                ) + weekCells
            )
        }
        sb.appendCsvLine(
            listOf(
                "TOTAL", "", "${entries.size} accounts", "", "", "", "", "",
                entries.sumOf { it.second.account.principalAmount }.toString(),
                entries.sumOf { it.second.account.weeklyAmount }.toString(),
                entries.sumOf { it.second.totalPaid }.toString(),
                entries.sumOf { it.second.remainingAmount }.toString(),
                "",
                entries.sumOf { it.second.overdueWeeks.size }.toString(),
                entries.sumOf { it.second.overdueAmount }.toString()
            )
        )
        return sb.toString()
    }

    private fun ledgerCell(week: InstalmentWeek): String {
        val due = DateHelper.formatShortDate(week.dueEpochDay)
        val paidOn = week.lastPaidOn?.let { DateHelper.formatShortDate(it) }
        return when (week.state) {
            WeekState.PAID -> when {
                week.paidLate -> "$due Paid late $paidOn"
                week.paidInAdvance -> "$due Paid early $paidOn"
                else -> "$due Paid"
            }
            WeekState.PARTIAL -> "$due Part ${week.paidAmount}"
            WeekState.OVERDUE -> if (week.paidAmount > 0L) "$due OVERDUE (part ${week.paidAmount})" else "$due OVERDUE"
            WeekState.DUE_TODAY -> "$due Due today"
            WeekState.UPCOMING -> due
        }
    }

    /** Week-by-week sheet for one customer (all their accounts), for saving or sharing. */
    fun customerSheetCsv(
        cwa: CustomerWithAccounts,
        todayEpochDay: Long = DateHelper.todayEpochDay()
    ): String {
        val c = cwa.customer
        val sb = StringBuilder(CSV_BOM)
        sb.appendCsvLine(listOf("WeeklyCollect - Customer Sheet"))
        sb.appendCsvLine(listOf("Customer ID", c.customerCode))
        sb.appendCsvLine(listOf("Customer", c.fullName))
        sb.appendCsvLine(listOf("Village", c.placeArea))
        sb.appendCsvLine(listOf("Phone", c.phoneNumber))
        sb.appendCsvLine(listOf("Generated", DateHelper.formatFullDate(todayEpochDay)))

        cwa.accounts.forEach { account ->
            val schedule = cwa.schedules[account.id] ?: return@forEach
            sb.appendLine()
            sb.appendCsvLine(listOf("Account", "${account.accountCode} (${account.label})"))
            sb.appendCsvLine(listOf("Finance Amount", account.principalAmount.toString()))
            sb.appendCsvLine(listOf("Given Date", DateHelper.formatFullDate(account.startDateEpochDay)))
            sb.appendCsvLine(listOf("Plan", planLabel(account)))
            sb.appendCsvLine(listOf("Collection Day", scheduleLabel(account)))
            sb.appendCsvLine(listOf("Instalment", account.weeklyAmount.toString()))
            sb.appendCsvLine(listOf("Total ${account.paymentFrequency.units.replaceFirstChar { it.uppercase() }}", account.totalWeeks.toString()))
            sb.appendCsvLine(listOf("Total Paid", schedule.totalPaid.toString()))
            sb.appendCsvLine(listOf("Balance", schedule.remainingAmount.toString()))
            val unit = account.paymentFrequency.unit
            sb.appendCsvLine(listOf("${unit.replaceFirstChar { it.uppercase() }}s Paid", "${schedule.weeksFullyPaid}/${account.totalWeeks}"))
            sb.appendCsvLine(listOf("Overdue", "${schedule.overdueWeeks.size} $unit(s) = ${schedule.overdueAmount}"))
            sb.appendLine()
            sb.appendCsvLine(
                listOf(unit.replaceFirstChar { it.uppercase() }, "Due Date", "Amount Due", "Paid Amount", "Paid On", "Timing", "Status", "Balance After")
            )
            var cumulativePaid = 0L
            schedule.weeks.forEach { w ->
                cumulativePaid += w.paidAmount
                val timing = when {
                    w.paidAmount == 0L -> ""
                    w.paidLate -> "Late"
                    w.paidInAdvance -> "Advance"
                    else -> "On time"
                }
                sb.appendCsvLine(
                    listOf(
                        "${account.paymentFrequency.prefix} ${w.weekNumber}",
                        DateHelper.formatFullDate(w.dueEpochDay),
                        w.amountDue.toString(),
                        w.paidAmount.toString(),
                        w.credits.map { it.paidOnEpochDay }.distinct().joinToString(" & ") { DateHelper.formatFullDate(it) },
                        timing,
                        w.state.label,
                        (schedule.totalRepayable - cumulativePaid).coerceAtLeast(0L).toString()
                    )
                )
            }
        }
        return sb.toString()
    }

    /** Readable statement for one customer, suitable for WhatsApp or SMS. */
    fun customerStatementText(
        cwa: CustomerWithAccounts,
        agentName: String,
        todayEpochDay: Long = DateHelper.todayEpochDay(),
        upcomingWeeksToShow: Int = 4
    ): String {
        val c = cwa.customer
        val inr = FinanceCalculator::formatInr
        return buildString {
            appendLine("*WeeklyCollect - Payment Statement*")
            if (c.customerCode.isNotBlank()) appendLine("Customer ID: ${c.customerCode}")
            appendLine("Name: ${c.fullName}")
            if (c.placeArea.isNotBlank()) appendLine("Village: ${c.placeArea}")
            appendLine("Date: ${DateHelper.formatFullDate(todayEpochDay)}")

            val accounts = cwa.accounts.filter { it.isActive || (cwa.schedules[it.id]?.totalPaid ?: 0L) > 0L }
            accounts.forEach { account ->
                val schedule = cwa.schedules[account.id] ?: return@forEach
                val day = CollectionDay.fromDayNumber(account.collectionDayNumber)
                appendLine()
                appendLine("*${account.accountCode}* (${account.label})")
                appendLine("Finance: ${inr(account.principalAmount)} given ${DateHelper.formatFullDate(account.startDateEpochDay)}")
                val freq = account.paymentFrequency
                val p = freq.prefix
                when (freq) {
                    PaymentFrequency.WEEKLY ->
                        appendLine("Weekly: ${inr(account.weeklyAmount)} every ${day.fullLabel} (${account.totalWeeks} weeks)")
                    PaymentFrequency.MONTHLY ->
                        appendLine("Monthly: ${inr(account.weeklyAmount)} on date ${DateHelper.formatShortDate(Instalments.firstDue(account)).substringBefore(' ')} every month (${account.totalWeeks} months)")
                }
                appendLine("Paid: ${inr(schedule.totalPaid)} (${schedule.weeksFullyPaid} ${freq.units})")
                appendLine("Balance: ${inr(schedule.remainingAmount)} (${schedule.weeksRemaining} ${freq.units})")
                if (schedule.overdueWeeks.isNotEmpty()) {
                    appendLine("Overdue: ${schedule.overdueWeeks.size} ${freq.unit}(s) = ${inr(schedule.overdueAmount)}")
                }

                val paidWeeks = schedule.weeks.filter { it.paidAmount > 0L }
                if (paidWeeks.isNotEmpty()) {
                    appendLine("Paid ${freq.units}:")
                    paidWeeks.forEach { w ->
                        val paidOn = w.lastPaidOn?.let { DateHelper.formatShortDate(it) } ?: "-"
                        val timing = when {
                            w.paidLate -> " (late)"
                            w.paidInAdvance -> " (advance)"
                            else -> ""
                        }
                        val amount = if (w.state == WeekState.PAID) inr(w.paidAmount)
                        else "${inr(w.paidAmount)} of ${inr(w.amountDue)}"
                        appendLine("  $p ${w.weekNumber} ${DateHelper.formatShortDate(w.dueEpochDay)} - $amount paid on $paidOn$timing")
                    }
                }

                val unpaid = schedule.weeks.filter { it.state != WeekState.PAID }
                val overdue = unpaid.filter { it.state == WeekState.OVERDUE }
                val upcoming = unpaid.filter { it.state != WeekState.OVERDUE }
                if (unpaid.isNotEmpty()) {
                    appendLine("To pay:")
                    (overdue + upcoming.take(upcomingWeeksToShow)).forEach { w ->
                        appendLine("  $p ${w.weekNumber} ${DateHelper.formatDayHeaderDate(w.dueEpochDay)} - ${inr(w.remaining)} (${w.state.label})")
                    }
                    val more = upcoming.size - upcomingWeeksToShow
                    if (more > 0) appendLine("  ...and $more more ${freq.unit}(s)")
                }
            }
            appendLine()
            append("Collected by: $agentName")
        }
    }

    private fun StringBuilder.appendCsvLine(cells: List<String>) {
        appendLine(cells.joinToString(",") { csvEscape(it) })
    }

    private fun csvEscape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else value
}
