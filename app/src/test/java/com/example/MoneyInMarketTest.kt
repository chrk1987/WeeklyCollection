package com.example

import com.example.data.local.CustomerEntity
import com.example.data.local.FinanceAccountEntity
import com.example.domain.CustomerWithAccounts
import com.example.data.local.PaymentEntity
import com.example.domain.InstalmentSchedule
import com.example.domain.MoneyInMarket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Home "Money in Market": invested, to collect and profit; fully paid loans move to completed. */
class MoneyInMarketTest {

    private val today = java.time.LocalDate.of(2026, 11, 30).toEpochDay()

    /** ₹10,000 → 20 × ₹600 = ₹12,000 repayable, ₹2,000 profit. */
    private fun loan(id: Long, principal: Long = 10_000L, given: Long = today - 200, active: Boolean = true) =
        FinanceAccountEntity(
            id = id, customerId = id, accountCode = "WC-$id", label = "L$id",
            principalAmount = principal, weeklyAmount = principal * 600 / 10_000,
            collectionDayNumber = 1, totalWeeks = 20, startDateEpochDay = given, isActive = active
        )

    private fun paid(account: FinanceAccountEntity, amount: Long) =
        if (amount == 0L) emptyList()
        else listOf(PaymentEntity(accountId = account.id, customerId = account.customerId, amount = amount,
            paymentDateEpochDay = today - 1, method = "Cash"))

    private fun money(vararg loans: Pair<FinanceAccountEntity, Long>) = MoneyInMarket.from(
        loans.map { (acct, amount) -> InstalmentSchedule.build(acct, paid(acct, amount), today) }, today
    )

    @Test
    fun runningLoanShowsInvestedToCollectAndProfit() {
        val m = money(loan(1) to 8 * 600L)
        assertEquals(1, m.runningLoans)
        assertEquals(10_000L, m.invested)
        assertEquals(7_200L, m.toCollect)
        assertEquals(4_800L, m.collected)
        assertEquals(2_000L, m.expectedProfit)
        assertEquals("each ₹600 instalment carries ₹100 profit", 800L, m.earnedProfit)
        assertEquals(40, m.collectedPercent)
        assertEquals(0, m.completedLoans)
    }

    @Test
    fun fullyPaidLoanMovesToCompleted() {
        val m = money(loan(1) to 12_000L, loan(2, principal = 20_000L) to 0L)
        assertEquals("only the unfinished loan is running", 1, m.runningLoans)
        assertEquals(20_000L, m.invested)
        assertEquals(24_000L, m.toCollect)
        assertEquals(1, m.completedLoans)
        assertEquals(10_000L, m.completedInvested)
        assertEquals(12_000L, m.completedReturned)
        assertEquals(2_000L, m.completedProfit)
        assertEquals(2_000L, m.totalProfitEarned)
    }

    @Test
    fun futureLoansAndPausedUnfinishedLoansAreNotRunning() {
        val m = money(
            loan(1, given = today + 7) to 0L,          // planned disbursement
            loan(2, active = false) to 600L,            // paused, unfinished
            loan(3, active = false) to 12_000L          // paused but fully paid: completed
        )
        assertEquals(0, m.runningLoans)
        assertEquals(0L, m.invested)
        assertEquals(1, m.completedLoans)
        assertTrue(m.collectedPercent == 0)
    }

    @Test
    fun overpaymentIsNotCountedTwice() {
        val m = money(loan(1) to 12_600L)
        assertEquals(1, m.completedLoans)
        assertEquals("extra ₹600 shows as returned", 12_600L, m.completedReturned)
        assertEquals(0L, m.toCollect)
    }

    @Test
    fun byAreaGroupsVillagesMostToCollectFirst() {
        fun customer(id: Long, area: String, vararg loans: Pair<FinanceAccountEntity, Long>) = CustomerWithAccounts(
            customer = CustomerEntity(id = id, firstName = "C$id", lastName = "", phoneNumber = "", aadhaarNumber = "", placeArea = area),
            accounts = loans.map { it.first }, payments = emptyList(),
            totalPrincipal = 0L, totalWeeklyDue = 0L, totalCollected = 0L,
            schedules = loans.associate { (acct, amount) -> acct.id to InstalmentSchedule.build(acct, paid(acct, amount), today) }
        )
        val areas = MoneyInMarket.byArea(
            listOf(
                customer(1, "Gollapudi", loan(1) to 0L),
                customer(2, "Someswaram ", loan(2, principal = 20_000L) to 0L),
                customer(3, "Someswaram", loan(3) to 12_000L),
                customer(4, "Kondapalli", loan(4, given = today + 7) to 0L) // planned only: left out
            ),
            today
        )
        assertEquals(listOf("Someswaram", "Gollapudi"), areas.map { it.first })
        val someswaram = areas.first().second
        assertEquals(1, someswaram.runningLoans)
        assertEquals(1, someswaram.completedLoans)
        assertEquals(24_000L, someswaram.toCollect)
        assertEquals(30_000L, someswaram.totalGiven)
    }
}
