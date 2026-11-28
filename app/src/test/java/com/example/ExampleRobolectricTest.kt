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
        val activeDate = DateHelper.todayEpochDay() - 21L // 3 weeks ago -> Week 4 now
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

        // Edit first account: upgrade to ₹30,000 (₹1,800/wk) and move to Wednesday
        repository.saveAccount(
            acct1.copy(
                label = "Main Store Upgrade",
                principalAmount = 30_000L,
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
                startDateEpochDay = june2,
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
                startDateEpochDay = june4,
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
                startDateEpochDay = june18,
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
                startDateEpochDay = june6,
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
}
