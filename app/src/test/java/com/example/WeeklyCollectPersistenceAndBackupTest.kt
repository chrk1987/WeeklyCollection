package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AgentProfileEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.FinanceAccountEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.WeeklyCollectDatabase
import com.example.data.repository.WeeklyCollectRepository
import com.example.domain.CollectionDay
import com.example.domain.DateHelper
import com.example.domain.PaymentMethod
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeeklyCollectPersistenceAndBackupTest {

    private lateinit var context: Context
    private val testDbName = "weekly_collect_restart_test.db"

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(testDbName)
        context.getSharedPreferences("weekly_collect_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @After
    fun teardown() {
        context.deleteDatabase(testDbName)
    }

    private fun openDb(): WeeklyCollectDatabase {
        return Room.databaseBuilder(context, WeeklyCollectDatabase::class.java, testDbName)
            .allowMainThreadQueries()
            .build()
    }

    @Test
    fun fileBackedDatabase_persistsAdditionsEditsPaymentsProfileAndEmptyDeletionsAcrossAppRestart() = runTest {
        // Session 1: Initial launch seeds sample data, then user adds, edits, pays, updates profile
        val db1 = openDb()
        val repo1 = WeeklyCollectRepository(db1.weeklyCollectDao(), context)
        repo1.initializeSampleDataIfNeeded()
        assertEquals(10, db1.weeklyCollectDao().getAllCustomersOnce().size)

        val today = DateHelper.todayEpochDay()
        val customerId = repo1.saveCustomer(
            CustomerEntity(
                firstName = "Vikram",
                lastName = "Joshi",
                phoneNumber = "9988776655",
                aadhaarNumber = "123412341234",
                placeArea = "Silk Market"
            )
        )
        val acct1Id = repo1.saveAccount(
            FinanceAccountEntity(
                customerId = customerId,
                accountCode = "",
                label = "Silk Loom",
                principalAmount = 10_000L,
                weeklyAmount = 0L,
                collectionDayNumber = CollectionDay.TUESDAY.dayNumber,
                totalWeeks = 24,
                startDateEpochDay = today
            )
        )
        val acct2Id = repo1.saveAccount(
            FinanceAccountEntity(
                customerId = customerId,
                accountCode = "",
                label = "Thread Stock",
                principalAmount = 30_000L,
                weeklyAmount = 0L,
                collectionDayNumber = CollectionDay.SATURDAY.dayNumber,
                totalWeeks = 24,
                startDateEpochDay = today
            )
        )
        val recordedPayment = repo1.recordPaymentWithReceipt(
            PaymentEntity(
                accountId = acct2Id,
                customerId = customerId,
                amount = 900L,
                paymentDateEpochDay = today,
                method = PaymentMethod.UPI.label,
                notes = "Restart check partial"
            )
        )!!
        repo1.updateAgentProfile(
            AgentProfileEntity(
                id = 1,
                agentName = "Suresh Nair",
                agentCode = "WC-AGT-909",
                phoneNumber = "9000112233",
                branchArea = "South Textile Hub",
                defaultWeeks = 24,
                defaultPaymentMethod = PaymentMethod.UPI.label,
                maskAadhaarInLists = false,
                weeklyRemindersEnabled = false
            )
        )
        db1.close()

        // Session 2: Simulated full app restart on same SQLite file + prefs
        val db2 = openDb()
        val repo2 = WeeklyCollectRepository(db2.weeklyCollectDao(), context)
        repo2.initializeSampleDataIfNeeded()

        val customersAfterRestart = db2.weeklyCollectDao().getAllCustomersOnce()
        val accountsAfterRestart = db2.weeklyCollectDao().getAllAccountsOnce()
        val paymentsAfterRestart = db2.weeklyCollectDao().getAllPaymentsOnce()
        val profileAfterRestart = db2.weeklyCollectDao().getAgentProfileOnce()!!

        assertEquals(11, customersAfterRestart.size)
        val restoredCustomer = customersAfterRestart.first { it.id == customerId }
        assertEquals("Vikram", restoredCustomer.firstName)
        assertEquals("Silk Market", restoredCustomer.placeArea)

        assertEquals(16, accountsAfterRestart.size)
        val restoredAcct1 = accountsAfterRestart.first { it.id == acct1Id }
        val restoredAcct2 = accountsAfterRestart.first { it.id == acct2Id }
        assertEquals(600L, restoredAcct1.weeklyAmount)
        assertEquals(1_800L, restoredAcct2.weeklyAmount)

        val restoredPayment = paymentsAfterRestart.first { it.id == recordedPayment.id }
        assertEquals(900L, restoredPayment.amount)
        assertEquals(recordedPayment.receiptNumber, restoredPayment.receiptNumber)
        assertEquals("Suresh Nair", profileAfterRestart.agentName)
        assertEquals(24, profileAfterRestart.defaultWeeks)
        assertEquals(PaymentMethod.UPI.label, profileAfterRestart.defaultPaymentMethod)
        assertFalse(profileAfterRestart.maskAadhaarInLists)

        // Delete ALL customers and verify empty state is preserved across another restart (no re-seeding!)
        customersAfterRestart.forEach { repo2.deleteCustomer(it.id) }
        assertTrue(db2.weeklyCollectDao().getAllCustomersOnce().isEmpty())
        db2.close()

        val db3 = openDb()
        val repo3 = WeeklyCollectRepository(db3.weeklyCollectDao(), context)
        repo3.initializeSampleDataIfNeeded()
        assertTrue(db3.weeklyCollectDao().getAllCustomersOnce().isEmpty())
        assertTrue(db3.weeklyCollectDao().getAllAccountsOnce().isEmpty())
        assertTrue(db3.weeklyCollectDao().getAllPaymentsOnce().isEmpty())
        // Profile still persists
        assertEquals("Suresh Nair", db3.weeklyCollectDao().getAgentProfileOnce()?.agentName)
        db3.close()
    }

    @Test
    fun jsonBackupAndRestore_validatesRejectsCorruptPayloadsAndRestoresFullState() = runTest {
        val db = openDb()
        val repo = WeeklyCollectRepository(db.weeklyCollectDao(), context)
        repo.initializeSampleDataIfNeeded()

        val today = DateHelper.todayEpochDay()
        val customCustomerId = repo.saveCustomer(
            CustomerEntity(
                firstName = "Kavita",
                lastName = "Menon",
                phoneNumber = "9111222333",
                aadhaarNumber = "556677889900",
                placeArea = "Bazaar Circle"
            )
        )
        val customAcctId = repo.saveAccount(
            FinanceAccountEntity(
                customerId = customCustomerId,
                accountCode = "",
                label = "Tailoring Unit",
                principalAmount = 20_000L,
                weeklyAmount = 1_200L,
                collectionDayNumber = CollectionDay.THURSDAY.dayNumber,
                totalWeeks = 20,
                startDateEpochDay = today
            )
        )
        val customPay = repo.recordPaymentWithReceipt(
            PaymentEntity(
                accountId = customAcctId,
                customerId = customCustomerId,
                amount = 600L,
                paymentDateEpochDay = today,
                method = PaymentMethod.BANK_TRANSFER.label,
                notes = "IMPS part payment"
            )
        )!!

        val exportedJson = repo.createBackupJson()
        val preview = repo.inspectBackupJson(exportedJson)
        assertNotNull(preview)
        assertEquals(11, preview!!.customerCount)
        assertEquals(15, preview.accountCount)

        // Snapshot save & read verification
        repo.saveLocalSnapshot()
        assertTrue(repo.hasLocalSnapshot())
        assertNotNull(repo.readLocalSnapshotJson())

        // Invalid payloads must fail cleanly and NOT wipe existing records
        assertNull(repo.inspectBackupJson("not json at all"))
        assertNull(repo.inspectBackupJson("""{"app":"SomeOtherApp","customers":[],"accounts":[],"payments":[]}"""))
        assertFalse(repo.restoreBackupJson("{bad json"))
        assertFalse(repo.restoreBackupJson("""{"app":"WrongApp","customers":[],"accounts":[],"payments":[]}"""))
        assertEquals(11, db.weeklyCollectDao().getAllCustomersOnce().size)

        // Wipe local DB and restore from JSON
        db.weeklyCollectDao().getAllCustomersOnce().forEach { repo.deleteCustomer(it.id) }
        assertTrue(db.weeklyCollectDao().getAllCustomersOnce().isEmpty())

        assertTrue(repo.restoreBackupJson(exportedJson))
        assertEquals(11, db.weeklyCollectDao().getAllCustomersOnce().size)
        assertEquals(15, db.weeklyCollectDao().getAllAccountsOnce().size)
        val restoredPayment = db.weeklyCollectDao().getAllPaymentsOnce().first { it.id == customPay.id }
        assertEquals(600L, restoredPayment.amount)
        assertEquals(customPay.receiptNumber, restoredPayment.receiptNumber)
        assertEquals(PaymentMethod.BANK_TRANSFER.label, restoredPayment.method)

        // Restore JSON where weeklyAmount is omitted (must auto-calc ₹1,800 for ₹30,000) and 0-amount payment is ignored
        val craftedJson = """
            {
              "app": "WeeklyCollect",
              "version": 1,
              "exportedAtMillis": 1700000000000,
              "profile": {
                "agentName": "Deepak Rao",
                "agentCode": "WC-AGT-100",
                "phoneNumber": "9888001122",
                "branchArea": "West Zone",
                "defaultWeeks": 30,
                "defaultPaymentMethod": "UPI",
                "maskAadhaarInLists": false,
                "weeklyRemindersEnabled": true
              },
              "customers": [
                {
                  "id": 50,
                  "firstName": "Manoj",
                  "lastName": "Tiwari",
                  "phoneNumber": "9777666555",
                  "aadhaarNumber": "998877665544",
                  "placeArea": "Temple Road"
                }
              ],
              "accounts": [
                {
                  "id": 70,
                  "customerId": 50,
                  "accountCode": "WC-550",
                  "label": "Dairy Expansion",
                  "principalAmount": 30000,
                  "collectionDayNumber": 1,
                  "startDateEpochDay": $today
                }
              ],
              "payments": [
                {
                  "id": 90,
                  "accountId": 70,
                  "customerId": 50,
                  "amount": 1800,
                  "paymentDateEpochDay": $today,
                  "method": "UPI"
                },
                {
                  "id": 91,
                  "accountId": 70,
                  "customerId": 50,
                  "amount": 0,
                  "paymentDateEpochDay": $today,
                  "method": "Cash"
                }
              ]
            }
        """.trimIndent()

        assertTrue(repo.restoreBackupJson(craftedJson))
        assertEquals(1, db.weeklyCollectDao().getAllCustomersOnce().size)
        val restoredAcct = db.weeklyCollectDao().getAllAccountsOnce().single()
        assertEquals(1_800L, restoredAcct.weeklyAmount)
        val restoredPayments = db.weeklyCollectDao().getAllPaymentsOnce()
        assertEquals(1, restoredPayments.size)
        assertEquals(1_800L, restoredPayments.single().amount)
        assertEquals("Deepak Rao", db.weeklyCollectDao().getAgentProfileOnce()?.agentName)

        db.close()
    }
}
