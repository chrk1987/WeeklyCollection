package com.example.data.repository

import android.content.Context
import com.example.data.local.AgentProfileEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.FinanceAccountEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.SampleDataSeeder
import com.example.data.local.WeeklyCollectDao
import com.example.domain.DateHelper
import com.example.domain.FinanceCalculator
import com.example.domain.Instalments
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class BackupPreview(
    val customerCount: Int,
    val accountCount: Int,
    val paymentCount: Int,
    val exportedAtMillis: Long
)

class WeeklyCollectRepository(
    private val dao: WeeklyCollectDao,
    private val appContext: Context
) {
    private val prefs = appContext.getSharedPreferences("weekly_collect_prefs", Context.MODE_PRIVATE)

    val customers: Flow<List<CustomerEntity>> = dao.observeAllCustomers()
    val accounts: Flow<List<FinanceAccountEntity>> = dao.observeAllAccounts()
    val payments: Flow<List<PaymentEntity>> = dao.observeAllPayments()
    val agentProfile: Flow<AgentProfileEntity> = dao.observeAgentProfile()
        .map { it ?: AgentProfileEntity() }

    suspend fun initializeSampleDataIfNeeded() {
        val alreadySeeded = prefs.getBoolean(KEY_INITIAL_SEED_DONE, false)
        if (!alreadySeeded) {
            val wasEmpty = dao.getAllCustomersOnce().isEmpty()
            SampleDataSeeder.seedIfEmpty(dao)
            prefs.edit().putBoolean(KEY_INITIAL_SEED_DONE, true).putBoolean(KEY_DEMO_MODE, wasEmpty).apply()
        } else if (dao.getAgentProfileOnce() == null) {
            dao.upsertAgentProfile(AgentProfileEntity())
        }
    }

    /**
     * True on a fresh install that has never been set up: no data and the user has not yet chosen
     * restore / start fresh / demo data. An older install with data (but no flag) is marked done.
     */
    suspend fun isFirstLaunch(): Boolean {
        if (prefs.getBoolean(KEY_INITIAL_SEED_DONE, false)) return false
        if (dao.getAllCustomersOnce().isNotEmpty()) {
            prefs.edit().putBoolean(KEY_INITIAL_SEED_DONE, true).apply()
            return false
        }
        return true
    }

    /** First launch: start with no customers (the agent's real book). */
    suspend fun startEmpty() {
        if (dao.getAgentProfileOnce() == null) dao.upsertAgentProfile(AgentProfileEntity())
        prefs.edit().putBoolean(KEY_INITIAL_SEED_DONE, true).putBoolean(KEY_DEMO_MODE, false).apply()
    }

    suspend fun resetToSampleData() {
        SampleDataSeeder.resetToSampleData(dao)
        prefs.edit().putBoolean(KEY_INITIAL_SEED_DONE, true).putBoolean(KEY_DEMO_MODE, true).apply()
    }

    /**
     * Exploring demo data: Google sign-in and Drive backup are off (demo data must never become an
     * account's backup); the agent exits the demo to start for real. Phones that chose demo data
     * before this flag existed are recognised once by the demo customers' phone numbers.
     */
    suspend fun isDemoMode(): Boolean {
        if (prefs.contains(KEY_DEMO_MODE)) return prefs.getBoolean(KEY_DEMO_MODE, false)
        val customers = dao.getAllCustomersOnce()
        val demo = customers.isNotEmpty() && customers.all { it.phoneNumber in SampleDataSeeder.DEMO_PHONE_NUMBERS }
        prefs.edit().putBoolean(KEY_DEMO_MODE, demo).apply()
        return demo
    }

    suspend fun saveCustomer(customer: CustomerEntity): Long {
        return if (customer.id == 0L) {
            dao.insertCustomer(customer)
        } else {
            dao.updateCustomer(customer)
            customer.id
        }
    }

    suspend fun isCustomerCodeTaken(code: String, exceptCustomerId: Long? = null): Boolean =
        dao.getAllCustomersOnce().any {
            it.id != exceptCustomerId && it.customerCode.equals(code, ignoreCase = true)
        }

    suspend fun deleteCustomer(customerId: Long) {
        dao.deleteCustomerById(customerId)
    }

    suspend fun saveAccount(account: FinanceAccountEntity): Long {
        // Instalment comes from the chosen loan plan; fall back to the ₹600 per ₹10,000 rule
        val instalment = if (account.weeklyAmount > 0L) account.weeklyAmount
        else FinanceCalculator.calculateWeeklyPayment(account.principalAmount)
        val normalized = account.copy(weeklyAmount = instalment)
        return if (normalized.id == 0L) {
            val existingAccounts = dao.getAllAccountsOnce()
            val maxSuffix = existingAccounts.mapNotNull {
                it.accountCode.removePrefix("WC-").toIntOrNull()
            }.maxOrNull() ?: 100
            val code = if (normalized.accountCode.isBlank()) {
                "WC-${maxOf(101 + existingAccounts.size, maxSuffix + 1)}"
            } else {
                normalized.accountCode
            }
            dao.insertAccount(normalized.copy(accountCode = code))
        } else {
            dao.updateAccount(normalized)
            normalized.id
        }
    }

    suspend fun deleteAccount(accountId: Long) {
        dao.deleteAccountById(accountId)
    }

    private fun nextReceiptSequenceStart(existingPayments: List<PaymentEntity>): Long {
        val maxExisting = existingPayments.mapNotNull {
            it.receiptNumber.removePrefix("RCP-").toLongOrNull()
        }.maxOrNull() ?: 1000L
        return maxOf(1001L + existingPayments.size, maxExisting + 1L)
    }

    suspend fun recordPayment(payment: PaymentEntity): Long {
        return recordPaymentWithReceipt(payment)?.id ?: 0L
    }

    suspend fun recordPaymentWithReceipt(payment: PaymentEntity): PaymentEntity? {
        if (payment.amount <= 0L) return null
        val existingPayments = dao.getAllPaymentsOnce()
        val receipt = if (payment.receiptNumber.isBlank()) {
            "RCP-${nextReceiptSequenceStart(existingPayments)}"
        } else {
            payment.receiptNumber
        }
        val toInsert = payment.copy(receiptNumber = receipt)
        val savedId = dao.insertPayment(toInsert)
        return toInsert.copy(id = savedId)
    }

    /**
     * Auto-creates weekly payment records for every instalment due before the current week
     * (or through the end of the current week when [includeCurrentWeek]) that doesn't already
     * have a payment logged in that calendar week.
     */
    suspend fun autoCreateWeeklyPaymentsForAccount(
        account: FinanceAccountEntity,
        method: String,
        includeCurrentWeek: Boolean
    ): Int {
        val currentWeekStart = DateHelper.currentWeekStartEpochDay()
        return createWeeklyPayments(
            account = account,
            method = method,
            lastDueEpochDay = if (includeCurrentWeek) currentWeekStart + 6L else currentWeekStart - 1L,
            maxWeeks = account.totalWeeks,
            notePrefix = "Auto-generated"
        )
    }

    /**
     * For an existing customer onboarded mid-loan: records exactly [weeksAlreadyPaid] weekly
     * payments, one on each collection date starting from the given date. Weeks not yet due
     * are never created; unpaid due weeks remain overdue.
     */
    suspend fun recordWeeksAlreadyPaid(
        account: FinanceAccountEntity,
        method: String,
        weeksAlreadyPaid: Int
    ): Int {
        if (weeksAlreadyPaid <= 0) return 0
        return createWeeklyPayments(
            account = account,
            method = method,
            lastDueEpochDay = DateHelper.todayEpochDay(),
            maxWeeks = weeksAlreadyPaid,
            notePrefix = "Opening balance"
        )
    }

    private suspend fun createWeeklyPayments(
        account: FinanceAccountEntity,
        method: String,
        lastDueEpochDay: Long,
        maxWeeks: Int,
        notePrefix: String
    ): Int {
        val weekly = FinanceCalculator.calculateWeeklyPayment(account.principalAmount)
        if (weekly <= 0L) return 0

        val today = DateHelper.todayEpochDay()
        val weekLimit = minOf(maxWeeks, account.totalWeeks)

        val allExistingPayments = dao.getAllPaymentsOnce()
        val existingPayments = allExistingPayments.filter { it.accountId == account.id }
        var nextReceiptNum = nextReceiptSequenceStart(allExistingPayments)
        val toInsert = mutableListOf<PaymentEntity>()

        // Weeks already covered by money received (credited oldest-first, any payment date)
        val coveredWeeks = (existingPayments.filter { it.amount > 0L }.sumOf { it.amount } / weekly).toInt()

        for (weekIndex in coveredWeeks until weekLimit) {
            val dueDay = Instalments.dueDate(account, weekIndex)
            if (dueDay > lastDueEpochDay) break
            val paymentDay = minOf(dueDay, today)
            toInsert.add(
                PaymentEntity(
                    accountId = account.id,
                    customerId = account.customerId,
                    amount = weekly,
                    paymentDateEpochDay = paymentDay,
                    paymentTimeMillis = DateHelper.epochDayToMillis(paymentDay),
                    method = method,
                    notes = "$notePrefix Week ${weekIndex + 1} payment",
                    receiptNumber = "RCP-${nextReceiptNum++}"
                )
            )
        }

        if (toInsert.isNotEmpty()) {
            dao.insertPayments(toInsert)
        }
        return toInsert.size
    }

    suspend fun deletePayment(paymentId: Long) {
        dao.deletePaymentById(paymentId)
    }

    /**
     * Uses [name] (the Google account name) as the agent name, but only while the profile still has
     * the demo placeholder or no name, so a name the agent typed is never overwritten.
     * Returns true if the name was changed.
     */
    suspend fun applyAgentNameIfUnset(name: String?): Boolean {
        val clean = name?.trim().orEmpty()
        if (clean.isEmpty()) return false
        val profile = dao.getAgentProfileOnce() ?: AgentProfileEntity()
        val current = profile.agentName.trim()
        if (current.isNotEmpty() && current != AgentProfileEntity.DEFAULT_AGENT_NAME) return false
        if (current == clean) return false
        dao.upsertAgentProfile(profile.copy(agentName = clean))
        return true
    }

    suspend fun updateAgentProfile(profile: AgentProfileEntity) {
        dao.upsertAgentProfile(profile)
    }

    suspend fun createBackupJson(): String {
        val profile = dao.getAgentProfileOnce() ?: AgentProfileEntity()
        val json = buildBackupRoot().toString(2)
        dao.upsertAgentProfile(profile.copy(lastBackupMillis = System.currentTimeMillis()))
        return json
    }

    /**
     * Identifies the data in a backup (customers, accounts, payments, profile) but not when it was
     * taken: equal fingerprints mean nothing changed. Compares the data on this phone with the
     * last backup on Google Drive.
     */
    fun fingerprintOf(backupJson: String): String? = runCatching {
        val root = JSONObject(backupJson.trim())
        root.remove("exportedAtMillis")
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(root.toString().toByteArray())
        digest.joinToString("") { "%02x".format(it) }
    }.getOrNull()

    /** Fingerprint of the data on this phone now; never writes (unlike [createBackupJson]). */
    suspend fun currentFingerprint(): String? = fingerprintOf(buildBackupRoot().toString())

    suspend fun hasAnyData(): Boolean =
        dao.getAllCustomersOnce().isNotEmpty() || dao.getAllAccountsOnce().isNotEmpty() ||
            dao.getAllPaymentsOnce().isNotEmpty()

    /**
     * Deletes all customers, accounts, payments, the profile and the local snapshot from this
     * phone. Only called once the data is safely on Google Drive (sign-out, or a phone that another
     * phone took over). With [showWelcome] the next start shows the welcome screen again.
     */
    suspend fun wipeLocalData(showWelcome: Boolean) {
        dao.replaceAllData(emptyList(), emptyList(), emptyList(), AgentProfileEntity())
        File(appContext.filesDir, SNAPSHOT_FILE_NAME).delete()
        prefs.edit().putBoolean(KEY_DEMO_MODE, false).apply {
            if (showWelcome) remove(KEY_INITIAL_SEED_DONE)
        }.commit()
    }

    private suspend fun buildBackupRoot(): JSONObject {
        val customers = dao.getAllCustomersOnce()
        val accounts = dao.getAllAccountsOnce()
        val payments = dao.getAllPaymentsOnce()
        val profile = dao.getAgentProfileOnce() ?: AgentProfileEntity()

        val root = JSONObject().apply {
            put("app", "WeeklyCollect")
            put("version", BACKUP_FORMAT_VERSION)
            put("exportedAtMillis", System.currentTimeMillis())

            put("profile", JSONObject().apply {
                put("agentName", profile.agentName)
                put("agentCode", profile.agentCode)
                put("phoneNumber", profile.phoneNumber)
                put("branchArea", profile.branchArea)
                put("defaultWeeks", profile.defaultWeeks)
                put("defaultPaymentMethod", profile.defaultPaymentMethod)
                put("maskAadhaarInLists", profile.maskAadhaarInLists)
                put("weeklyRemindersEnabled", profile.weeklyRemindersEnabled)
            })

            put("customers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("firstName", c.firstName)
                        put("lastName", c.lastName)
                        put("phoneNumber", c.phoneNumber)
                        put("aadhaarNumber", c.aadhaarNumber)
                        put("placeArea", c.placeArea)
                        put("createdAtMillis", c.createdAtMillis)
                        put("customerCode", c.customerCode)
                    })
                }
            })

            put("accounts", JSONArray().apply {
                accounts.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("customerId", a.customerId)
                        put("accountCode", a.accountCode)
                        put("label", a.label)
                        put("principalAmount", a.principalAmount)
                        put("weeklyAmount", a.weeklyAmount)
                        put("collectionDayNumber", a.collectionDayNumber)
                        put("totalWeeks", a.totalWeeks)
                        put("startDateEpochDay", a.startDateEpochDay)
                        put("isActive", a.isActive)
                        put("frequency", a.frequency)
                    })
                }
            })

            put("payments", JSONArray().apply {
                payments.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("accountId", p.accountId)
                        put("customerId", p.customerId)
                        put("amount", p.amount)
                        put("paymentDateEpochDay", p.paymentDateEpochDay)
                        put("paymentTimeMillis", p.paymentTimeMillis)
                        put("method", p.method)
                        put("notes", p.notes)
                        put("receiptNumber", p.receiptNumber)
                    })
                }
            })
        }
        return root
    }

    suspend fun saveLocalSnapshot(): String {
        val json = createBackupJson()
        val file = File(appContext.filesDir, SNAPSHOT_FILE_NAME)
        file.writeText(json)
        return file.absolutePath
    }

    fun hasLocalSnapshot(): Boolean {
        return File(appContext.filesDir, SNAPSHOT_FILE_NAME).exists()
    }

    suspend fun readLocalSnapshotJson(): String? {
        val file = File(appContext.filesDir, SNAPSHOT_FILE_NAME)
        if (!file.exists()) return null
        return file.readText()
    }

    suspend fun restoreFromLocalSnapshot(): Boolean {
        val file = File(appContext.filesDir, SNAPSHOT_FILE_NAME)
        if (!file.exists()) return false
        return restoreBackupJson(file.readText())
    }

    fun inspectBackupJson(jsonText: String): BackupPreview? {
        return runCatching {
            val root = JSONObject(jsonText.trim())
            if (root.optString("app") != "WeeklyCollect") return null
            if (root.optInt("version", 1) > BACKUP_FORMAT_VERSION) return null
            val customersArr = root.getJSONArray("customers")
            val accountsArr = root.getJSONArray("accounts")
            val paymentsArr = root.getJSONArray("payments")
            BackupPreview(
                customerCount = customersArr.length(),
                accountCount = accountsArr.length(),
                paymentCount = paymentsArr.length(),
                exportedAtMillis = root.optLong("exportedAtMillis", 0L)
            )
        }.getOrNull()
    }

    suspend fun restoreBackupJson(jsonText: String): Boolean {
        val parsed = runCatching {
            val root = JSONObject(jsonText.trim())
            if (root.optString("app") != "WeeklyCollect") return false
            // Made by a newer app version: fields we don't know about would be silently dropped
            if (root.optInt("version", 1) > BACKUP_FORMAT_VERSION) return false

            val customersArr = root.getJSONArray("customers")
            val customersList = buildList {
                for (i in 0 until customersArr.length()) {
                    val obj = customersArr.getJSONObject(i)
                    add(
                        CustomerEntity(
                            id = obj.getLong("id"),
                            firstName = obj.getString("firstName"),
                            lastName = obj.getString("lastName"),
                            phoneNumber = obj.getString("phoneNumber"),
                            aadhaarNumber = obj.getString("aadhaarNumber"),
                            placeArea = obj.getString("placeArea"),
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                            customerCode = obj.optString("customerCode", "")
                        )
                    )
                }
            }

            val accountsArr = root.getJSONArray("accounts")
            val accountsList = buildList {
                for (i in 0 until accountsArr.length()) {
                    val obj = accountsArr.getJSONObject(i)
                    val principal = obj.getLong("principalAmount")
                    val weekly = obj.optLong("weeklyAmount", 0L).let {
                        if (it > 0L) it else FinanceCalculator.calculateWeeklyPayment(principal)
                    }
                    add(
                        FinanceAccountEntity(
                            id = obj.getLong("id"),
                            customerId = obj.getLong("customerId"),
                            accountCode = obj.getString("accountCode"),
                            label = obj.getString("label"),
                            principalAmount = principal,
                            weeklyAmount = weekly,
                            collectionDayNumber = obj.getInt("collectionDayNumber").coerceIn(1, 7),
                            totalWeeks = obj.optInt("totalWeeks", 20).coerceIn(1, 104),
                            startDateEpochDay = obj.getLong("startDateEpochDay"),
                            isActive = obj.optBoolean("isActive", true),
                            frequency = obj.optString("frequency", "WEEKLY")
                        )
                    )
                }
            }

            val paymentsArr = root.getJSONArray("payments")
            val paymentsList = buildList {
                for (i in 0 until paymentsArr.length()) {
                    val obj = paymentsArr.getJSONObject(i)
                    val pid = obj.getLong("id")
                    val amt = obj.getLong("amount")
                    if (amt > 0L) {
                        add(
                            PaymentEntity(
                                id = pid,
                                accountId = obj.getLong("accountId"),
                                customerId = obj.getLong("customerId"),
                                amount = amt,
                                paymentDateEpochDay = obj.getLong("paymentDateEpochDay"),
                                paymentTimeMillis = obj.optLong("paymentTimeMillis", System.currentTimeMillis()),
                                method = obj.getString("method"),
                                notes = obj.optString("notes", ""),
                                receiptNumber = obj.optString("receiptNumber", "").ifBlank { "RCP-${1000 + pid}" }
                            )
                        )
                    }
                }
            }

            val restoredProfile = root.optJSONObject("profile")?.let { p ->
                AgentProfileEntity(
                    id = 1,
                    agentName = p.optString("agentName", AgentProfileEntity.DEFAULT_AGENT_NAME),
                    agentCode = p.optString("agentCode", "WC-AGT-042"),
                    phoneNumber = p.optString("phoneNumber", "9876501234"),
                    branchArea = p.optString("branchArea", ""),
                    defaultWeeks = p.optInt("defaultWeeks", 20),
                    defaultPaymentMethod = p.optString("defaultPaymentMethod", "Cash"),
                    maskAadhaarInLists = p.optBoolean("maskAadhaarInLists", true),
                    weeklyRemindersEnabled = p.optBoolean("weeklyRemindersEnabled", true),
                    lastBackupMillis = System.currentTimeMillis()
                )
            }

            Triple(customersList, accountsList, paymentsList) to restoredProfile
        }.getOrElse { return false }

        val (lists, restoredProfile) = parsed
        dao.replaceAllData(
            customers = lists.first,
            accounts = lists.second,
            payments = lists.third,
            profile = restoredProfile
        )
        prefs.edit().putBoolean(KEY_INITIAL_SEED_DONE, true).putBoolean(KEY_DEMO_MODE, false).apply()
        return true
    }

    companion object {
        /** Bump when the backup JSON changes incompatibly; newer backups are refused on restore. */
        const val BACKUP_FORMAT_VERSION = 1
        private const val KEY_INITIAL_SEED_DONE = "initial_seed_done"
        private const val KEY_DEMO_MODE = "demo_mode"
        private const val SNAPSHOT_FILE_NAME = "weeklycollect_backup_snapshot.json"
    }
}
