package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CustomerEntity
import com.example.data.local.FinanceAccountEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.SampleDataSeeder
import com.example.data.local.WeeklyCollectDatabase
import com.example.data.repository.WeeklyCollectRepository
import com.example.domain.CollectionDay
import com.example.domain.DashboardCalculator
import com.example.domain.DateHelper
import com.example.domain.FinanceCalculator
import com.example.domain.PaymentMethod
import java.util.Calendar
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: WeeklyCollectDatabase
    private lateinit var repository: WeeklyCollectRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, WeeklyCollectDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = WeeklyCollectRepository(db.weeklyCollectDao(), context)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun appName_isWeeklyCollect() {
        val appName = context.getString(R.string.app_name)
        assertEquals("WeeklyCollect", appName)
    }

    @Test
    fun sampleDataSeeder_populatesAllDaysAndMultipleAccounts() = runTest {
        SampleDataSeeder.seedIfEmpty(db.weeklyCollectDao())
        val customers = db.weeklyCollectDao().getAllCustomersOnce()
        val accounts = db.weeklyCollectDao().getAllAccountsOnce()
        val payments = db.weeklyCollectDao().getAllPaymentsOnce()

        assertEquals(10, customers.size)
        assertEquals(14, accounts.size)
        assertTrue(payments.isNotEmpty())

        // Verify all 7 collection days (Mon=1..Sun=7) have at least one account
        val scheduledDays = accounts.map { it.collectionDayNumber }.toSet()
        assertEquals((1..7).toSet(), scheduledDays)

        // Verify multiple finance accounts per customer
        val maxAccountsPerCustomer = accounts.groupBy { it.customerId }.maxOf { it.value.size }
        assertTrue(maxAccountsPerCustomer >= 2)
    }

    @Test
    fun autoCreateWeeklyPayments_generatesElapsedWeeksWithoutDuplicates() = runTest {
        val custId = repository.saveCustomer(
            CustomerEntity(
                firstName = "Test",
                lastName = "User",
                phoneNumber = "9999999999",
                aadhaarNumber = "123456789012",
                placeArea = "Market"
            )
        )
        val activeDate = DateHelper.todayEpochDay() - 28L // given 4 weeks ago -> first due 3 weeks ago, 3 due before this week
        val acctId = repository.saveAccount(
            FinanceAccountEntity(
                customerId = custId,
                accountCode = "WC-999",
                label = "Existing Loan",
                principalAmount = 20_000L,
                weeklyAmount = 1200L,
                collectionDayNumber = DateHelper.collectionDayForEpochDay(activeDate).dayNumber,
                totalWeeks = 20,
                startDateEpochDay = activeDate
            )
        )
        val savedAcct = db.weeklyCollectDao().getAllAccountsOnce().first { it.id == acctId }
        val firstRunCount = repository.autoCreateWeeklyPaymentsForAccount(
            account = savedAcct,
            method = "Cash",
            includeCurrentWeek = false
        )
        assertEquals(3, firstRunCount)

        // Running again should not create duplicate entries for the same weeks
        val secondRunCount = repository.autoCreateWeeklyPaymentsForAccount(
            account = savedAcct,
            method = "Cash",
            includeCurrentWeek = false
        )
        assertEquals(0, secondRunCount)
        assertEquals(3, db.weeklyCollectDao().getAllPaymentsOnce().count { it.accountId == acctId })
    }

    @Test
    fun customerCrud_persistsAddEditAndDelete() = runTest {
        val id = repository.saveCustomer(
            CustomerEntity(
                firstName = "Kiran",
                lastName = "Rao",
                phoneNumber = "9876543210",
                aadhaarNumber = "112233445566",
                placeArea = "Gandhi Nagar"
            )
        )
        val created = db.weeklyCollectDao().getAllCustomersOnce().first { it.id == id }
        assertEquals("Kiran", created.firstName)
        assertEquals("Rao", created.lastName)
        assertEquals("9876543210", created.phoneNumber)
        assertEquals("112233445566", created.aadhaarNumber)
        assertEquals("Gandhi Nagar", created.placeArea)

        repository.saveCustomer(
            created.copy(
                firstName = "Kiran Kumar",
                lastName = "Rao",
                phoneNumber = "9123456789",
                aadhaarNumber = "665544332211",
                placeArea = "MG Road Market"
            )
        )
        val updated = db.weeklyCollectDao().getAllCustomersOnce().first { it.id == id }
        assertEquals("Kiran Kumar", updated.firstName)
        assertEquals("9123456789", updated.phoneNumber)
        assertEquals("665544332211", updated.aadhaarNumber)
        assertEquals("MG Road Market", updated.placeArea)

        repository.deleteCustomer(id)
        assertTrue(db.weeklyCollectDao().getAllCustomersOnce().none { it.id == id })
    }

    @Test
    fun backupJson_roundTripPreservesData() = runTest {
        SampleDataSeeder.seedIfEmpty(db.weeklyCollectDao())
        val json = repository.createBackupJson()
        db.weeklyCollectDao().clearPayments()
        db.weeklyCollectDao().clearAccounts()
        db.weeklyCollectDao().clearCustomers()

        val restored = repository.restoreBackupJson(json)
        assertTrue(restored)
        assertEquals(10, db.weeklyCollectDao().getAllCustomersOnce().size)
        assertEquals(14, db.weeklyCollectDao().getAllAccountsOnce().size)
    }

    @Test
    fun multipleFinanceAccounts_calculateWeeklyAndSupportEditingAndDifferentDays() = runTest {
        assertEquals(600L, FinanceCalculator.calculateWeeklyPayment(10_000L))
        assertEquals(1_200L, FinanceCalculator.calculateWeeklyPayment(20_000L))
        assertEquals(1_800L, FinanceCalculator.calculateWeeklyPayment(30_000L))

        val customerId = repository.saveCustomer(
            CustomerEntity(
                firstName = "Meena",
                lastName = "Devi",
                phoneNumber = "9888777666",
                aadhaarNumber = "223344556677",
                placeArea = "Anna Colony"
            )
        )

        val today = DateHelper.todayEpochDay()
        val acct1Id = repository.saveAccount(
            FinanceAccountEntity(
                customerId = customerId,
                accountCode = "",
                label = "Shop Stock",
                principalAmount = 10_000L,
                weeklyAmount = 0L, // repository must auto-calculate ₹600
                collectionDayNumber = CollectionDay.MONDAY.dayNumber,
                totalWeeks = 20,
                startDateEpochDay = today
            )
        )
        val acct2Id = repository.saveAccount(
            FinanceAccountEntity(
                customerId = customerId,
                accountCode = "",
                label = "Cart Expansion",
                principalAmount = 20_000L,
                weeklyAmount = 0L, // repository must auto-calculate ₹1,200
                collectionDayNumber = CollectionDay.FRIDAY.dayNumber,
                totalWeeks = 24,
                startDateEpochDay = today
            )
        )

        val initialAccounts = db.weeklyCollectDao().getAllAccountsOnce().filter { it.customerId == customerId }
        assertEquals(2, initialAccounts.size)
        val acct1 = initialAccounts.first { it.id == acct1Id }
        val acct2 = initialAccounts.first { it.id == acct2Id }
        assertEquals(600L, acct1.weeklyAmount)
        assertEquals(CollectionDay.MONDAY.dayNumber, acct1.collectionDayNumber)
        assertEquals(1_200L, acct2.weeklyAmount)
        assertEquals(CollectionDay.FRIDAY.dayNumber, acct2.collectionDayNumber)
        assertNotEquals(acct1.accountCode, acct2.accountCode)

        // Edit first account: upgrade to ₹30,000 (₹1,800/wk from the chosen plan) and move to Wednesday
        repository.saveAccount(
            acct1.copy(
                label = "Main Store Upgrade",
                principalAmount = 30_000L,
                weeklyAmount = 1_800L,
                collectionDayNumber = CollectionDay.WEDNESDAY.dayNumber,
                totalWeeks = 30,
                isActive = false
            )
        )

        val updatedAccounts = db.weeklyCollectDao().getAllAccountsOnce().filter { it.customerId == customerId }
        val updatedAcct1 = updatedAccounts.first { it.id == acct1Id }
        assertEquals("Main Store Upgrade", updatedAcct1.label)
        assertEquals(30_000L, updatedAcct1.principalAmount)
        assertEquals(1_800L, updatedAcct1.weeklyAmount)
        assertEquals(CollectionDay.WEDNESDAY.dayNumber, updatedAcct1.collectionDayNumber)
        assertEquals(30, updatedAcct1.totalWeeks)
        assertFalse(updatedAcct1.isActive)

        // Delete acct1 and create acct3 -> ensure unique accountCode doesn't collide with acct2
        repository.deleteAccount(acct1Id)
        val acct3Id = repository.saveAccount(
            FinanceAccountEntity(
                customerId = customerId,
                accountCode = "",
                label = "Seasonal Stock",
                principalAmount = 10_000L,
                weeklyAmount = 600L,
                collectionDayNumber = CollectionDay.SUNDAY.dayNumber,
                totalWeeks = 16,
                startDateEpochDay = today
            )
        )
        val acct3 = db.weeklyCollectDao().getAllAccountsOnce().first { it.id == acct3Id }
        assertNotEquals(acct2.accountCode, acct3.accountCode)
    }

    @Test
    fun paymentRecording_supportsMethodsPartialPaymentsReceiptsAndRejectsUnpaid() = runTest {
        val customerId = repository.saveCustomer(
            CustomerEntity(
                firstName = "Ravi",
                lastName = "Verma",
                phoneNumber = "9876543210",
                aadhaarNumber = "445566778899",
                placeArea = "Station Bazaar"
            )
        )
        val today = DateHelper.todayEpochDay()
        val acctId = repository.saveAccount(
            FinanceAccountEntity(
                customerId = customerId,
                accountCode = "",
                label = "Spice Counter",
                principalAmount = 20_000L,
                weeklyAmount = 1_200L,
                collectionDayNumber = DateHelper.todayCollectionDay().dayNumber,
                totalWeeks = 20,
                startDateEpochDay = today
            )
        )

        // Zero / unpaid amounts must NEVER be saved or counted as collected
        val zeroAttempt = repository.recordPaymentWithReceipt(
            PaymentEntity(
                accountId = acctId,
                customerId = customerId,
                amount = 0L,
                paymentDateEpochDay = today,
                method = PaymentMethod.CASH.label
            )
        )
        assertNull(zeroAttempt)
        assertTrue(db.weeklyCollectDao().getAllPaymentsOnce().isEmpty())

        // Record partial payment via Cash (₹500 of ₹1,200 due -> ₹700 remains unpaid)
        val p1 = repository.recordPaymentWithReceipt(
            PaymentEntity(
                accountId = acctId,
                customerId = customerId,
                amount = 500L,
                paymentDateEpochDay = today,
                method = PaymentMethod.CASH.label,
                notes = "Morning cash part payment"
            )
        )!!
        assertTrue(p1.receiptNumber.startsWith("RCP-"))

        // Record second partial payment via UPI (₹400 -> total ₹900 collected, ₹300 unpaid)
        val p2 = repository.recordPaymentWithReceipt(
            PaymentEntity(
                accountId = acctId,
                customerId = customerId,
                amount = 400L,
                paymentDateEpochDay = today,
                method = PaymentMethod.UPI.label,
                notes = "Afternoon UPI"
            )
        )!!
        assertTrue(p2.receiptNumber.startsWith("RCP-"))
        assertNotEquals(p1.receiptNumber, p2.receiptNumber)

        // Record final balance via Bank Transfer (₹300 -> full ₹1,200 collected, ₹0 pending)
        val p3 = repository.recordPaymentWithReceipt(
            PaymentEntity(
                accountId = acctId,
                customerId = customerId,
                amount = 300L,
                paymentDateEpochDay = today,
                method = PaymentMethod.BANK_TRANSFER.label,
                notes = "NEFT balance"
            )
        )!!
        assertTrue(p3.receiptNumber.startsWith("RCP-"))
        assertNotEquals(p2.receiptNumber, p3.receiptNumber)

        val history = db.weeklyCollectDao().getAllPaymentsOnce().filter { it.accountId == acctId }
        assertEquals(3, history.size)
        assertEquals(1_200L, history.sumOf { it.amount })
        assertEquals(
            setOf(PaymentMethod.CASH.label, PaymentMethod.UPI.label, PaymentMethod.BANK_TRANSFER.label),
            history.map { it.method }.toSet()
        )

        // Verify backup round-trip preserves receiptNumber
        val json = repository.createBackupJson()
        db.weeklyCollectDao().clearPayments()
        assertTrue(repository.restoreBackupJson(json))
        val restoredReceipts = db.weeklyCollectDao().getAllPaymentsOnce().map { it.receiptNumber }.toSet()
        assertEquals(setOf(p1.receiptNumber, p2.receiptNumber, p3.receiptNumber), restoredReceipts)
    }

    @Test
    fun dashboardCalculator_computesAccurateTodayWeeklyMonthlyAndCharts() {
        fun epochDayFor(year: Int, monthZeroBased: Int, dayOfMonth: Int): Long {
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, monthZeroBased)
                set(Calendar.DAY_OF_MONTH, dayOfMonth)
                set(Calendar.HOUR_OF_DAY, 10)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return DateHelper.millisToEpochDay(cal.timeInMillis)
        }

        // Wednesday, June 18, 2025
        val june2 = epochDayFor(2025, Calendar.JUNE, 2)
        val june4 = epochDayFor(2025, Calendar.JUNE, 4)
        val june6 = epochDayFor(2025, Calendar.JUNE, 6)
        val june9 = epochDayFor(2025, Calendar.JUNE, 9)
        val june11 = epochDayFor(2025, Calendar.JUNE, 11)
        val june16 = epochDayFor(2025, Calendar.JUNE, 16)
        val june18 = epochDayFor(2025, Calendar.JUNE, 18)

        val customers = listOf(
            CustomerEntity(
                id = 1L,
                firstName = "Arun",
                lastName = "Sharma",
                phoneNumber = "9000000001",
                aadhaarNumber = "111122223333",
                placeArea = "Market"
            ),
            CustomerEntity(
                id = 2L,
                firstName = "Lakshmi",
                lastName = "Nair",
                phoneNumber = "9000000002",
                aadhaarNumber = "444455556666",
                placeArea = "Temple Street"
            )
        )

        val accounts = listOf(
            // Mon active from June 2 (5 Mondays in June -> 3,000 expected in June)
            FinanceAccountEntity(
                id = 10L,
                customerId = 1L,
                accountCode = "WC-101",
                label = "Dairy",
                principalAmount = 10_000L,
                weeklyAmount = 600L,
                collectionDayNumber = CollectionDay.MONDAY.dayNumber,
                totalWeeks = 20,
                startDateEpochDay = june2 - 7L, // given a week before first collection
                isActive = true
            ),
            // Wed active from June 4 (4 Wednesdays in June -> 4,800 expected in June)
            FinanceAccountEntity(
                id = 11L,
                customerId = 2L,
                accountCode = "WC-102",
                label = "Textiles",
                principalAmount = 20_000L,
                weeklyAmount = 1_200L,
                collectionDayNumber = CollectionDay.WEDNESDAY.dayNumber,
                totalWeeks = 20,
                startDateEpochDay = june4 - 7L, // given a week before first collection
                isActive = true
            ),
            // Wed active from June 18 (2 Wednesdays in June: June 18 & 25 -> 1,200 expected in June)
            FinanceAccountEntity(
                id = 12L,
                customerId = 1L,
                accountCode = "WC-103",
                label = "Hardware",
                principalAmount = 10_000L,
                weeklyAmount = 600L,
                collectionDayNumber = CollectionDay.WEDNESDAY.dayNumber,
                totalWeeks = 20,
                startDateEpochDay = june18 - 7L, // given a week before first collection
                isActive = true
            ),
            // Paused account must NOT count toward active finance, expected, or pending
            FinanceAccountEntity(
                id = 13L,
                customerId = 2L,
                accountCode = "WC-104",
                label = "Paused Account",
                principalAmount = 30_000L,
                weeklyAmount = 1_800L,
                collectionDayNumber = CollectionDay.FRIDAY.dayNumber,
                totalWeeks = 20,
                startDateEpochDay = june6 - 7L, // given a week before first collection
                isActive = false
            )
        )

        val payments = listOf(
            PaymentEntity(id = 1L, accountId = 10L, customerId = 1L, amount = 600L, paymentDateEpochDay = june2, method = "UPI"),
            PaymentEntity(id = 2L, accountId = 10L, customerId = 1L, amount = 600L, paymentDateEpochDay = june9, method = "UPI"),
            PaymentEntity(id = 3L, accountId = 10L, customerId = 1L, amount = 600L, paymentDateEpochDay = june16, method = "Cash"),
            PaymentEntity(id = 4L, accountId = 11L, customerId = 2L, amount = 1_200L, paymentDateEpochDay = june4, method = "Bank Transfer"),
            PaymentEntity(id = 5L, accountId = 11L, customerId = 2L, amount = 1_200L, paymentDateEpochDay = june11, method = "Cash"),
            PaymentEntity(id = 6L, accountId = 11L, customerId = 2L, amount = 500L, paymentDateEpochDay = june18, method = "UPI"),
            // Invalid unpaid/zero entry must be strictly ignored
            PaymentEntity(id = 7L, accountId = 12L, customerId = 1L, amount = 0L, paymentDateEpochDay = june18, method = "Cash")
        )

        val metrics = DashboardCalculator.calculate(
            customers = customers,
            accounts = accounts,
            payments = payments,
            monthOffset = 0,
            referenceTodayEpochDay = june18
        )

        // Portfolio KPIs
        assertEquals(2, metrics.dashboard.totalCustomers)
        assertEquals(3, metrics.dashboard.activeAccountsCount)
        assertEquals(40_000L, metrics.dashboard.totalFinanceGiven)

        // Today Dashboard (Wed June 18: acct 11 = 1,200 + acct 12 = 600; 500 collected)
        assertEquals(1_800L, metrics.dashboard.todayExpected)
        assertEquals(500L, metrics.dashboard.todayCollected)
        assertEquals(1_300L, metrics.dashboard.todayPending)
        val todayUpi = metrics.dashboard.todayMethodBreakdown.first { it.method == PaymentMethod.UPI }
        assertEquals(500L, todayUpi.amount)
        assertEquals(1, todayUpi.count)

        // Weekly Dashboard (Mon June 16 .. Sun June 22)
        assertEquals(2_400L, metrics.weeklyDashboard.totalExpected)
        assertEquals(1_100L, metrics.weeklyDashboard.totalCollected)
        assertEquals(1_300L, metrics.weeklyDashboard.totalPending)
        assertEquals(2, metrics.weeklyDashboard.transactionCount)
        assertEquals(7, metrics.weeklyDashboard.dailyChartPoints.size)
        assertEquals(2_400L, metrics.weeklyDashboard.dailyChartPoints.sumOf { it.expected })
        assertEquals(1_100L, metrics.weeklyDashboard.dailyChartPoints.sumOf { it.collected })
        assertEquals(1_300L, metrics.weeklyDashboard.dailyChartPoints.sumOf { it.pending })
        val wedPoint = metrics.weeklyDashboard.dailyChartPoints.first { it.isCurrent }
        assertEquals("Wed", wedPoint.label)
        assertEquals(1_800L, wedPoint.expected)
        assertEquals(500L, wedPoint.collected)
        assertEquals(1_300L, wedPoint.pending)

        // Monthly Dashboard (June 2025 exact scheduled occurrences)
        assertEquals(9_000L, metrics.monthlyReport.totalExpected)
        assertEquals(4_700L, metrics.monthlyReport.totalCollected)
        assertEquals(4_300L, metrics.monthlyReport.totalPending)
        assertEquals(6, metrics.monthlyReport.transactionCount) // zero-amount payment excluded
        assertEquals(9_000L, metrics.monthlyReport.weeklyChartPoints.sumOf { it.expected })
        assertEquals(4_700L, metrics.monthlyReport.weeklyChartPoints.sumOf { it.collected })
    }

    @Test
    fun recordWeeksAlreadyPaid_createsExactWeeksOnCollectionDayWithoutDuplicates() = runTest {
        val custId = repository.saveCustomer(
            CustomerEntity(firstName = "Old", lastName = "Customer", phoneNumber = "9888888888", aadhaarNumber = "", placeArea = "Market")
        )
        val today = DateHelper.todayEpochDay()
        val givenDate = today - 50L
        // Collection weekday differs from the given weekday: first due is 3 days after given date
        val collectionDay = DateHelper.collectionDayForEpochDay(givenDate + 3L)
        val firstDue = givenDate + 3L
        val acctId = repository.saveAccount(
            FinanceAccountEntity(
                customerId = custId,
                accountCode = "",
                label = "Existing Loan",
                principalAmount = 10_000L,
                weeklyAmount = 600L,
                collectionDayNumber = collectionDay.dayNumber,
                totalWeeks = 20,
                startDateEpochDay = givenDate
            )
        )
        val account = db.weeklyCollectDao().getAllAccountsOnce().first { it.id == acctId }

        // 7 instalments are due so far (firstDue .. firstDue + 42 <= today); customer paid 5
        assertEquals(7, DateHelper.dueWeeksThrough(givenDate, collectionDay.dayNumber, 20, today))
        assertEquals(5, repository.recordWeeksAlreadyPaid(account, "Cash", weeksAlreadyPaid = 5))

        val paymentDates = db.weeklyCollectDao().getAllPaymentsOnce()
            .filter { it.accountId == acctId }
            .map { it.paymentDateEpochDay }
            .sorted()
        assertEquals((0 until 5).map { firstDue + it * 7L }, paymentDates)
        assertTrue(paymentDates.all { DateHelper.collectionDayForEpochDay(it) == collectionDay })

        // Re-running never duplicates; asking for more than is due caps at the due count
        assertEquals(0, repository.recordWeeksAlreadyPaid(account, "Cash", weeksAlreadyPaid = 5))
        assertEquals(2, repository.recordWeeksAlreadyPaid(account, "Cash", weeksAlreadyPaid = 20))
        assertEquals(7, db.weeklyCollectDao().getAllPaymentsOnce().count { it.accountId == acctId })
    }

    @Test
    fun agendaStatus_isDateWise_andFutureGivenDateIsPlanned() {
        val mon16 = java.time.LocalDate.of(2025, 6, 16).toEpochDay()
        val wed18 = mon16 + 2L
        val customers = listOf(
            CustomerEntity(id = 1L, firstName = "A", lastName = "One", phoneNumber = "9000000001", aadhaarNumber = "", placeArea = "X"),
            CustomerEntity(id = 2L, firstName = "B", lastName = "Two", phoneNumber = "9000000002", aadhaarNumber = "", placeArea = "X")
        )
        fun acct(id: Long, day: CollectionDay, given: Long, principal: Long = 10_000L) = FinanceAccountEntity(
            id = id,
            customerId = if (id % 2L == 0L) 2L else 1L,
            accountCode = "WC-$id",
            label = "L$id",
            principalAmount = principal,
            weeklyAmount = FinanceCalculator.calculateWeeklyPayment(principal),
            collectionDayNumber = day.dayNumber,
            totalWeeks = 20,
            startDateEpochDay = given
        )
        val accounts = listOf(
            acct(1L, CollectionDay.MONDAY, mon16 - 14L),          // Monday already passed unpaid
            acct(2L, CollectionDay.FRIDAY, mon16 - 17L),          // has arrears, but Friday is later this week
            acct(3L, CollectionDay.WEDNESDAY, wed18 - 7L),       // given last Wed, Wk 1 due today
            acct(4L, CollectionDay.MONDAY, mon16 + 7L, 50_000L)   // planned for next Monday
        )

        val metrics = DashboardCalculator.calculate(
            customers = customers,
            accounts = accounts,
            payments = emptyList(),
            referenceTodayEpochDay = wed18
        )
        val statusById = metrics.agendaItems.associate { it.account.id to it.status }

        assertEquals(com.example.domain.PaymentStatus.OVERDUE, statusById[1L])
        assertEquals(com.example.domain.PaymentStatus.UPCOMING, statusById[2L])
        assertEquals(com.example.domain.PaymentStatus.PENDING, statusById[3L])
        assertFalse(statusById.containsKey(4L)) // planned account is not in this week's agenda

        assertEquals(30_000L, metrics.dashboard.totalFinanceGiven)
        assertEquals(3, metrics.dashboard.activeAccountsCount)
        assertEquals(listOf(4L), metrics.dashboard.plannedDisbursements.map { it.account.id })
        assertEquals(50_000L, metrics.dashboard.plannedTotal)
        assertEquals(1, metrics.weeklyDashboard.overdueAccountsCount)
    }

    @Test
    fun latePayment_isCreditedToItsFixedCollectionDayWeek() {
        val wed4 = java.time.LocalDate.of(2025, 6, 4).toEpochDay()
        val customers = listOf(
            CustomerEntity(id = 1L, firstName = "W", lastName = "Village", phoneNumber = "9000000003", aadhaarNumber = "", placeArea = "X")
        )
        // Wednesday village: given Wed June 4 -> dues June 4, 11, 18, 25 ...
        val account = FinanceAccountEntity(
            id = 1L, customerId = 1L, accountCode = "WC-1", label = "L",
            principalAmount = 10_000L, weeklyAmount = 600L,
            collectionDayNumber = CollectionDay.WEDNESDAY.dayNumber,
            totalWeeks = 20, startDateEpochDay = wed4 - 7L // given Wed 28 May -> Wk 1 due Wed 4 Jun
        )
        fun pay(id: Long, day: Long) = PaymentEntity(id = id, accountId = 1L, customerId = 1L, amount = 600L, paymentDateEpochDay = day, method = "Cash")

        // Wed June 18 instalment paid one day late on Thursday June 19 -> that week is PAID
        val thu19 = wed4 + 15L
        val paidThursday = DashboardCalculator.calculate(
            customers, listOf(account), listOf(pay(1, wed4), pay(2, wed4 + 7L), pay(3, thu19)),
            referenceTodayEpochDay = thu19
        ).agendaItems.single()
        assertEquals(com.example.domain.PaymentStatus.PAID, paidThursday.status)

        // June 18 instalment paid late on Tue June 24: clears June 18 arrears; Wed June 25 stays
        // on Wednesday and is just Upcoming (not pre-paid, not overdue)
        val tue24 = wed4 + 20L
        val paidNextTuesday = DashboardCalculator.calculate(
            customers, listOf(account), listOf(pay(1, wed4), pay(2, wed4 + 7L), pay(3, tue24)),
            referenceTodayEpochDay = tue24
        ).agendaItems.single()
        assertEquals(wed4 + 21L, paidNextTuesday.dueEpochDay)
        assertEquals(com.example.domain.PaymentStatus.UPCOMING, paidNextTuesday.status)
        assertEquals(0L, paidNextTuesday.paidThisWeek)
    }

    @Test
    fun doublePaymentOnTuesday_clearsLateWeekAndNextWeek_andFeedsReports() {
        val wed4 = java.time.LocalDate.of(2025, 6, 4).toEpochDay()
        val tue24 = wed4 + 20L
        val customer = CustomerEntity(id = 1L, firstName = "Ravi", lastName = "K", phoneNumber = "9000000004", aadhaarNumber = "", placeArea = "Anna Colony", customerCode = "201")
        val account = FinanceAccountEntity(
            id = 1L, customerId = 1L, accountCode = "WC-1", label = "Shop",
            principalAmount = 10_000L, weeklyAmount = 600L,
            collectionDayNumber = CollectionDay.WEDNESDAY.dayNumber,
            totalWeeks = 20, startDateEpochDay = wed4 - 7L // given Wed 28 May -> Wk 1 due Wed 4 Jun
        )
        // Paid Wk1, Wk2 on time; missed Wed 18; paid ₹1,200 on Tue 24 for 18th + 25th
        val payments = listOf(
            PaymentEntity(id = 1L, accountId = 1L, customerId = 1L, amount = 600L, paymentDateEpochDay = wed4, method = "Cash"),
            PaymentEntity(id = 2L, accountId = 1L, customerId = 1L, amount = 600L, paymentDateEpochDay = wed4 + 7L, method = "Cash"),
            PaymentEntity(id = 3L, accountId = 1L, customerId = 1L, amount = 1_200L, paymentDateEpochDay = tue24, method = "UPI")
        )

        val schedule = com.example.domain.InstalmentSchedule.build(account, payments, tue24)
        assertEquals(listOf(3, 4), schedule.clearedByPayment.getValue(3L).map { it.weekNumber })
        assertTrue(schedule.weeks[2].paidLate)
        assertTrue(schedule.weeks[3].paidInAdvance)
        assertEquals(4, schedule.weeksFullyPaid)
        assertEquals(0, schedule.overdueWeeks.size)
        assertEquals(9_600L, schedule.remainingAmount)

        val metrics = DashboardCalculator.calculate(listOf(customer), listOf(account), payments, referenceTodayEpochDay = tue24)
        // Wed 25 already paid in advance, and the ₹1,200 counts as this week's cash collection
        assertEquals(com.example.domain.PaymentStatus.PAID, metrics.agendaItems.single().status)
        assertEquals(1_200L, metrics.weeklyDashboard.totalCollected)
        assertTrue(metrics.paymentHistory.first { it.payment.id == 3L }.clearedWeeksLabel.contains("Wk 3"))

        val cwa = metrics.customersWithAccounts.single()
        val csv = com.example.domain.ReportExporter.periodReportCsv(listOf(cwa), "Weekly Report", tue24 - 1L, tue24 + 5L, tue24)
        assertTrue(csv.contains("Anna Colony,201,Ravi K,9000000004,WC-1,Weekly x 20,Wednesday"))
        assertTrue(csv.contains("Village Summary"))

        val text = com.example.domain.ReportExporter.customerStatementText(cwa, "Agent", tue24)
        assertTrue(text.contains("Customer ID: 201"))
        assertTrue(text.contains("Village: Anna Colony"))
        assertTrue(text.contains("(late)"))
        assertTrue(text.contains("(advance)"))
        assertTrue(text.contains("Balance: ₹9,600 (16 weeks)"))

        val ledger = com.example.domain.ReportExporter.customerLedgerCsv(listOf(cwa), tue24)
        val ledgerRow = ledger.lines().first { it.startsWith("Anna Colony,201,Ravi K") }
        assertTrue(ledgerRow.contains("18 Jun Paid late 24 Jun"))
        assertTrue(ledgerRow.contains("25 Jun Paid early 24 Jun"))
        assertTrue(ledger.contains("#20"))

        val sheet = com.example.domain.ReportExporter.customerSheetCsv(cwa, tue24)
        assertTrue(sheet.lines().any { it.startsWith("Wk 3,18 Jun 2025,600,600,24 Jun 2025,Late,Paid,10200") })
        assertTrue(sheet.lines().any { it.startsWith("Wk 5,02 Jul 2025,600,0,,,Upcoming,9600") })
    }

    @Test
    fun agenda_canBrowsePastAndNextWeeks() {
        val wed4 = java.time.LocalDate.of(2025, 6, 4).toEpochDay()
        val tue24 = wed4 + 20L
        val customer = CustomerEntity(id = 1L, firstName = "P", lastName = "Q", phoneNumber = "9000000005", aadhaarNumber = "", placeArea = "X")
        val account = FinanceAccountEntity(
            id = 1L, customerId = 1L, accountCode = "WC-1", label = "L",
            principalAmount = 10_000L, weeklyAmount = 600L,
            collectionDayNumber = CollectionDay.WEDNESDAY.dayNumber,
            totalWeeks = 20, startDateEpochDay = wed4 - 7L // given Wed 28 May -> Wk 1 due Wed 4 Jun
        )
        val payments = listOf(
            PaymentEntity(id = 1L, accountId = 1L, customerId = 1L, amount = 600L, paymentDateEpochDay = wed4, method = "Cash"),
            PaymentEntity(id = 2L, accountId = 1L, customerId = 1L, amount = 600L, paymentDateEpochDay = wed4 + 7L, method = "Cash"),
            PaymentEntity(id = 3L, accountId = 1L, customerId = 1L, amount = 600L, paymentDateEpochDay = tue24, method = "Cash")
        )
        fun weekItem(offset: Int) = DashboardCalculator.calculate(
            listOf(customer), listOf(account), payments, referenceTodayEpochDay = tue24, agendaWeekOffset = offset
        ).agendaWeekItems.single()

        // Last week (Wed 18): paid late on Tue 24
        val lastWeek = weekItem(-1)
        assertEquals(wed4 + 14L, lastWeek.dueEpochDay)
        assertEquals(com.example.domain.PaymentStatus.PAID, lastWeek.status)
        assertEquals(3, lastWeek.currentWeekNumber)
        assertEquals(tue24, lastWeek.lastPaidOnEpochDay)
        assertTrue(lastWeek.paidLate)

        // 3 weeks ago (Wed 4): paid on time
        val firstWeek = weekItem(-3)
        assertEquals(1, firstWeek.currentWeekNumber)
        assertFalse(firstWeek.paidLate)

        // Next week (Wed Jul 2) is upcoming; before the loan started there is nothing
        assertEquals(com.example.domain.PaymentStatus.UPCOMING, weekItem(1).status)
        assertTrue(
            DashboardCalculator.calculate(listOf(customer), listOf(account), payments, referenceTodayEpochDay = tue24, agendaWeekOffset = -4)
                .agendaWeekItems.isEmpty()
        )
    }

    @Test
    fun firstInstalment_isNextCollectionDayAfterGivenDate_neverTheGivenDay() {
        val wed4 = java.time.LocalDate.of(2025, 6, 4).toEpochDay()
        val wed = CollectionDay.WEDNESDAY.dayNumber
        assertEquals(wed4 + 7L, DateHelper.firstDueEpochDay(wed4, wed))       // given Wed -> next Wed
        assertEquals(wed4 + 7L, DateHelper.firstDueEpochDay(wed4 + 1L, wed))  // given Thu -> next Wed
        assertEquals(wed4, DateHelper.firstDueEpochDay(wed4 - 1L, wed))       // given Tue -> next day (Wed)
        assertEquals(0, DateHelper.dueWeeksThrough(wed4, wed, 20, wed4))      // nothing due on given day
        assertEquals(wed4 + 7L + 19 * 7L, DateHelper.lastDueEpochDay(wed4, wed, 20))
    }

    @Test
    fun loanPlans_scaleInstalmentWithAmount() {
        val plans = com.example.domain.LoanPlan.PRESETS.associateBy { it.id }
        assertEquals(600L, plans.getValue("W20").instalmentFor(10_000L))
        assertEquals(500L, plans.getValue("W25").instalmentFor(10_000L))
        assertEquals(1_000L, plans.getValue("W25").instalmentFor(20_000L))
        assertEquals(300L, plans.getValue("W21").instalmentFor(5_000L))
        assertEquals(6_000L, plans.getValue("M5").instalmentFor(25_000L))
        assertEquals(2_400L, plans.getValue("M5").instalmentFor(10_000L))
        assertEquals(
            "M5",
            com.example.domain.LoanPlan.matching(com.example.domain.PaymentFrequency.MONTHLY, 5, 25_000L, 6_000L)?.id
        )
    }

    @Test
    fun monthlyLoan_dueSameDateEachMonth_inAgendaScheduleAndReports() {
        val jan5 = java.time.LocalDate.of(2026, 1, 5).toEpochDay()
        val feb5 = java.time.LocalDate.of(2026, 2, 5).toEpochDay()
        val customer = CustomerEntity(id = 1L, firstName = "M", lastName = "Loan", phoneNumber = "9000000006", aadhaarNumber = "", placeArea = "Town", customerCode = "305")
        val account = FinanceAccountEntity(
            id = 1L, customerId = 1L, accountCode = "WC-1", label = "Monthly",
            principalAmount = 25_000L, weeklyAmount = 6_000L,
            collectionDayNumber = DateHelper.collectionDayForEpochDay(jan5).dayNumber,
            totalWeeks = 5, startDateEpochDay = jan5, frequency = "MONTHLY"
        )
        // Dues: 5 Feb, 5 Mar, 5 Apr, 5 May, 5 Jun (never on the given day)
        val dues = (0 until 5).map { com.example.domain.Instalments.dueDate(account, it) }
        assertEquals(
            listOf(2, 3, 4, 5, 6).map { java.time.LocalDate.of(2026, it, 5).toEpochDay() },
            dues
        )
        // Month-end clamp: given 31 Jan -> 28 Feb, 31 Mar
        val jan31 = java.time.LocalDate.of(2026, 1, 31).toEpochDay()
        assertEquals(java.time.LocalDate.of(2026, 2, 28).toEpochDay(), com.example.domain.Instalments.addMonths(jan31, 1))
        assertEquals(java.time.LocalDate.of(2026, 3, 31).toEpochDay(), com.example.domain.Instalments.addMonths(jan31, 2))

        // Week of 5 Feb: monthly item appears on that date; other weeks it does not
        val payments = listOf(PaymentEntity(id = 1L, accountId = 1L, customerId = 1L, amount = 6_000L, paymentDateEpochDay = feb5 + 2L, method = "Cash"))
        val metrics = DashboardCalculator.calculate(listOf(customer), listOf(account), payments, referenceTodayEpochDay = feb5 + 3L)
        val item = metrics.agendaItems.single()
        assertEquals(feb5, item.dueEpochDay)
        assertEquals(com.example.domain.PaymentStatus.PAID, item.status)
        assertTrue(item.paidLate)
        val nextWeek = DashboardCalculator.calculate(listOf(customer), listOf(account), payments, referenceTodayEpochDay = feb5 + 3L, agendaWeekOffset = 1)
        assertTrue(nextWeek.agendaWeekItems.isEmpty())

        // Monthly expected in February = one instalment
        val febReport = DashboardCalculator.calculate(listOf(customer), listOf(account), payments, referenceTodayEpochDay = feb5 + 3L).monthlyReport
        assertEquals(6_000L, febReport.totalExpected)

        val cwa = metrics.customersWithAccounts.single()
        assertEquals("₹6,000/mo", cwa.instalmentSummary)
        val text = com.example.domain.ReportExporter.customerStatementText(cwa, "Agent", feb5 + 3L)
        assertTrue(text.contains("Monthly: ₹6,000 on date 05 every month (5 months)"))
        assertTrue(text.contains("Mo 1"))
        val csv = com.example.domain.ReportExporter.periodReportCsv(listOf(cwa), "Monthly", feb5 - 4L, feb5 + 23L, feb5 + 3L)
        assertTrue(csv.contains("Town,305,M Loan,9000000006,WC-1,Monthly x 5,Monthly (date 05)"))
    }
}
