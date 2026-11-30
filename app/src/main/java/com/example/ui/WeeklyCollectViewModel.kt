package com.example.ui

import android.app.Application
import android.content.Intent
import android.content.IntentSender
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AgentProfileEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.FinanceAccountEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.WeeklyCollectDatabase
import com.example.data.backup.BackupFrequency
import com.example.data.backup.CloudBackupManager
import com.example.data.backup.CloudBackupSettings
import com.example.data.backup.DeviceLock
import com.example.data.backup.DeviceLoggedOutException
import com.example.data.backup.DriveApiException
import com.example.data.backup.DriveAuthOutcome
import com.example.data.backup.DriveAuthorizer
import com.example.data.backup.GoogleDriveClient
import com.example.data.backup.GoogleSignInRequiredException
import com.example.data.backup.RemoteBackupFile
import com.example.data.backup.SignOutBackupException
import com.example.data.repository.BackupPreview
import com.example.data.repository.WeeklyCollectRepository
import com.example.domain.AgendaAccountItem
import com.example.domain.CollectionDay
import com.example.domain.CustomerWithAccounts
import com.example.domain.DashboardCalculator
import com.example.domain.DashboardPeriod
import com.example.domain.DashboardSummary
import com.example.domain.DateHelper
import com.example.domain.FinanceCalculator
import com.example.domain.MonthlyReportSummary
import com.example.domain.PaymentFrequency
import com.example.domain.PaymentMethod
import com.example.domain.paymentFrequency
import com.example.domain.PaymentStatus
import com.example.domain.PaymentWithContext
import com.example.domain.WeeklyDashboardSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class WeeklyCollectUiState(
    val dashboard: DashboardSummary = DashboardSummary(),
    val weeklyDashboard: WeeklyDashboardSummary = WeeklyDashboardSummary(),
    val currentMonthDashboard: MonthlyReportSummary = MonthlyReportSummary(),
    val selectedDashboardPeriod: DashboardPeriod = DashboardPeriod.TODAY,
    val selectedAgendaDay: CollectionDay = DateHelper.todayCollectionDay(),
    val agendaStatusFilter: PaymentStatus? = null,
    val allAgendaItems: List<AgendaAccountItem> = emptyList(),
    val dayCounts: Map<CollectionDay, Int> = emptyMap(),
    val customers: List<CustomerWithAccounts> = emptyList(),
    val customerSearchQuery: String = "",
    val payments: List<PaymentWithContext> = emptyList(),
    val collectionMethodFilter: PaymentMethod? = null,
    val collectionSearchQuery: String = "",
    val monthlyReport: MonthlyReportSummary = MonthlyReportSummary(),
    val reportMonthOffset: Int = 0,
    /** Week shown in Agenda: 0 = this week, -1 = last week, +1 = next week. */
    val agendaWeekOffset: Int = 0,
    val agendaWeekStart: Long = DateHelper.currentWeekStartEpochDay(),
    val agendaWeekItems: List<AgendaAccountItem> = emptyList(),
    val agendaWeekDayCounts: Map<CollectionDay, Int> = emptyMap(),
    val agentProfile: AgentProfileEntity = AgentProfileEntity(),
    val hasLocalSnapshot: Boolean = false,
    val cloudBackup: CloudBackupUiState = CloudBackupUiState(),
    val isLoaded: Boolean = false
)

/** What the app shows at start-up. */
enum class LaunchState {
    /** Checking whether this is a fresh install. */
    LOADING,

    /** Fresh install: offer Restore from Google Drive / Start fresh / demo data (like WhatsApp). */
    WELCOME,

    /** Another phone signed in with this Google account and took over; this phone is locked. */
    LOGGED_OUT,
    READY
}

/** Google Drive backup card state (settings come from [com.example.data.backup.CloudBackupPrefs]). */
data class CloudBackupUiState(
    val settings: CloudBackupSettings = CloudBackupSettings(),
    /** Non-null while a Drive action runs, e.g. "Backing up…". */
    val busyMessage: String? = null,
    /** Google access expired or was revoked; the user must sign in again. */
    val needsSignIn: Boolean = false,
    /** Latest backup found on Drive (filled after sign-in / backup / restore check). */
    val remoteBackup: RemoteBackupFile? = null,
    /** Downloaded backup waiting for the user to confirm the restore. */
    val pendingRestore: PendingDriveRestore? = null,
    /** "Choose a backup" list (backups and rescue copies), shown instead of [pendingRestore]. */
    val restoreChoices: RestoreChoices? = null,
    /** Data on this phone that is not on Google Drive yet (would be lost if the phone broke). */
    val hasUnsyncedChanges: Boolean = false,
    /** Another phone uploaded changes after this phone took over; the user may want to restore them. */
    val rescueNotice: RemoteBackupFile? = null,
    /** Exploring demo data: no Google sign-in or backup, only "Exit demo". */
    val isDemoMode: Boolean = false
)

data class RestoreChoices(
    val files: List<RemoteBackupFile>,
    val isHandoff: Boolean = false,
    val takeoverFrom: DeviceLock? = null,
    val askedOnSignIn: Boolean = false
)

data class PendingDriveRestore(
    val preview: BackupPreview,
    val json: String,
    /** The Drive file being restored (device and time are shown); null for older callers. */
    val file: RemoteBackupFile? = null,
    /** More than one backup / rescue copy exists, so "Choose another backup" is offered. */
    val hasOtherChoices: Boolean = false,
    /**
     * Restoring moves the account to this phone (sign-in on a new / logged-out phone). Confirming
     * claims the account, which logs out [takeoverFrom] if another phone was active.
     */
    val isHandoff: Boolean = false,
    val takeoverFrom: DeviceLock? = null,
    /**
     * Signed in on a phone whose data differs from the account's Drive backup: the user chooses to
     * restore it or keep this phone's data. Backups start only after that choice, so a phone's
     * other data (e.g. demo data) never silently becomes the newest backup.
     */
    val askedOnSignIn: Boolean = false
)

private data class CloudOpsState(
    val busyMessage: String? = null,
    val needsSignIn: Boolean = false,
    val remoteBackup: RemoteBackupFile? = null,
    val pendingRestore: PendingDriveRestore? = null,
    val restoreChoices: RestoreChoices? = null,
    val rescueNotice: RemoteBackupFile? = null
)

class WeeklyCollectViewModel(application: Application) : AndroidViewModel(application) {

    private val database = WeeklyCollectDatabase.getInstance(application)
    private val repository = WeeklyCollectRepository(database.weeklyCollectDao(), application)

    private val _selectedDashboardPeriod = MutableStateFlow(DashboardPeriod.TODAY)
    private val _selectedAgendaDay = MutableStateFlow(DateHelper.todayCollectionDay())
    private val _agendaStatusFilter = MutableStateFlow<PaymentStatus?>(null)
    private val _customerSearchQuery = MutableStateFlow("")
    private val _collectionMethodFilter = MutableStateFlow<PaymentMethod?>(null)
    private val _collectionSearchQuery = MutableStateFlow("")
    private val _reportMonthOffset = MutableStateFlow(0)
    private val _agendaWeekOffset = MutableStateFlow(0)
    private val _hasLocalSnapshot = MutableStateFlow(repository.hasLocalSnapshot())
    private val cloudBackupManager = CloudBackupManager(application, repository)
    private val _cloudOps = MutableStateFlow(CloudOpsState())
    private val _hasUnsyncedChanges = MutableStateFlow(false)
    private val _isDemoMode = MutableStateFlow(false)
    private val cloudBackupFlow = combine(
        cloudBackupManager.prefs.observe(),
        _cloudOps,
        _hasUnsyncedChanges,
        _isDemoMode
    ) { settings, ops, unsynced, demo ->
        CloudBackupUiState(
            settings = settings,
            busyMessage = ops.busyMessage,
            needsSignIn = ops.needsSignIn,
            remoteBackup = ops.remoteBackup,
            pendingRestore = ops.pendingRestore,
            restoreChoices = ops.restoreChoices,
            hasUnsyncedChanges = unsynced && settings.isSignedIn,
            rescueNotice = ops.rescueNotice,
            isDemoMode = demo
        )
    }

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val selectedAgendaDay: StateFlow<CollectionDay> = _selectedAgendaDay.asStateFlow()

    private val _launchState = MutableStateFlow(LaunchState.LOADING)
    val launchState: StateFlow<LaunchState> = _launchState.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            when {
                cloudBackupManager.prefs.read().isLoggedOutByOtherDevice -> {
                    _launchState.value = LaunchState.LOGGED_OUT
                    retryPendingRescue()
                }
                repository.isFirstLaunch() -> _launchState.value = LaunchState.WELCOME
                else -> {
                    repository.initializeSampleDataIfNeeded()
                    _isDemoMode.value = repository.isDemoMode()
                    _launchState.value = LaunchState.READY
                    checkActiveDevice()
                }
            }
        }
        // Back up shortly after every change to customers, accounts or payments (when signed in)
        viewModelScope.launch {
            combine(repository.customers, repository.accounts, repository.payments) { c, a, p -> Triple(c, a, p) }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    // Demo data is never backed up
                    if (_launchState.value == LaunchState.READY && !_isDemoMode.value) {
                        runCatching { cloudBackupManager.scheduleBackupSoon() }
                    }
                }
        }
        // "All changes backed up" / "not backed up yet": data on this phone vs the last Drive backup
        viewModelScope.launch {
            @OptIn(ExperimentalCoroutinesApi::class)
            combine(
                repository.customers, repository.accounts, repository.payments,
                repository.agentProfile, cloudBackupManager.prefs.observe()
            ) { _, _, _, _, settings -> settings.isSignedIn }
                .mapLatest { signedIn ->
                    signedIn && withContext(Dispatchers.IO) {
                        runCatching { cloudBackupManager.hasUnsyncedChanges() }.getOrDefault(false)
                    }
                }
                .collect { _hasUnsyncedChanges.value = it }
        }
        // The background worker found that another phone took over: lock the app right away
        viewModelScope.launch {
            cloudBackupManager.prefs.observe().collect { settings ->
                if (settings.isLoggedOutByOtherDevice && _launchState.value == LaunchState.READY) {
                    _launchState.value = LaunchState.LOGGED_OUT
                }
            }
        }
    }

    /** Logged out with changes not on Drive yet: try uploading them (the rescue copy) now. */
    private suspend fun retryPendingRescue() {
        if (!cloudBackupManager.prefs.read().rescuePending) return
        if (runCatching { cloudBackupManager.retryRescue() }.getOrDefault(false)) {
            _snackbarEvents.emit("This phone's last changes were saved to Google Drive")
        }
    }

    private var lastDeviceCheckMillis = 0L

    /**
     * Called when the app comes to the foreground: if another phone signed in with this Google
     * account, lock this one ("logged out"). At most once a minute; offline is ignored.
     */
    fun checkActiveDevice() {
        val now = System.currentTimeMillis()
        if (now - lastDeviceCheckMillis < 60_000L) return
        if (!cloudBackupManager.prefs.read().isSignedIn) return
        if (_launchState.value == LaunchState.LOGGED_OUT) {
            lastDeviceCheckMillis = now
            viewModelScope.launch(Dispatchers.IO) { retryPendingRescue() }
            return
        }
        if (_launchState.value != LaunchState.READY) return
        lastDeviceCheckMillis = now
        viewModelScope.launch(Dispatchers.IO) {
            val other = runCatching { cloudBackupManager.checkStillActive() }.getOrNull()
            if (other != null) {
                _launchState.value = LaunchState.LOGGED_OUT
                _snackbarEvents.emit("Logged out: WeeklyCollect is now active on ${other.deviceName}")
                return@launch
            }
            // An old phone came online after the move and saved changes that were not in the backup
            val rescue = runCatching { cloudBackupManager.unseenRescues() }.getOrNull()?.firstOrNull()
            if (rescue != null && _cloudOps.value.rescueNotice?.id != rescue.id) {
                _cloudOps.update { it.copy(rescueNotice = rescue) }
                _snackbarEvents.emit("${rescue.deviceName ?: "Your old phone"} saved changes to Google Drive. Open More → Backup to review")
            }
        }
    }

    /** Welcome screen: begin without restoring, either empty or with the demo customers. */
    fun startFresh(withDemoData: Boolean) {
        if (_cloudOps.value.busyMessage != null) {
            notifyMessage("Please wait for the current Google Drive task to finish")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = cloudBackupManager.prefs
            if (withDemoData) {
                // Demo data never goes to a Google account: leave it first (nothing is uploaded)
                if (prefs.read().isSignedIn) runCatching { cloudBackupManager.forgetAccountWithoutBackup() }
                repository.resetToSampleData()
                _isDemoMode.value = true
                _launchState.value = LaunchState.READY
                return@launch
            }
            repository.startEmpty()
            _isDemoMode.value = false
            // Signed in on the welcome screen but had no backup: this phone owns the account now
            if (prefs.read().isSignedIn) {
                runCatching { cloudBackupManager.claimThisDevice() }
                if (!prefs.isFrequencyChosen()) prefs.setFrequency(BackupFrequency.DAILY)
                cloudBackupManager.applySchedule(prefs.read().frequency)
            }
            _launchState.value = LaunchState.READY
        }
    }

    private val baseDataFlow = combine(
        repository.customers,
        repository.accounts,
        repository.payments,
        repository.agentProfile
    ) { customers, accounts, payments, profile ->
        Quad(customers, accounts, payments, profile)
    }

    private val filterFlow = combine(
        _selectedAgendaDay,
        _agendaStatusFilter,
        _customerSearchQuery,
        _collectionMethodFilter,
        _collectionSearchQuery
    ) { day, statusFilter, custQuery, methodFilter, payQuery ->
        FilterParams(day, statusFilter, custQuery, methodFilter, payQuery)
    }

    private val reportMetaFlow = combine(
        _selectedDashboardPeriod,
        _reportMonthOffset,
        _hasLocalSnapshot,
        _agendaWeekOffset
    ) { dashboardPeriod, monthOffset, hasSnapshot, weekOffset ->
        ReportMetaParams(dashboardPeriod, monthOffset, hasSnapshot, weekOffset)
    }

    val uiState: StateFlow<WeeklyCollectUiState> = combine(
        baseDataFlow,
        filterFlow,
        reportMetaFlow,
        cloudBackupFlow
    ) { base, filters, reportMeta, cloudBackup ->
        buildUiState(
            customers = base.customers,
            accounts = base.accounts,
            payments = base.payments,
            profile = base.profile,
            filters = filters,
            dashboardPeriod = reportMeta.dashboardPeriod,
            monthOffset = reportMeta.monthOffset,
            hasSnapshot = reportMeta.hasSnapshot,
            agendaWeekOffset = reportMeta.agendaWeekOffset
        ).copy(cloudBackup = cloudBackup)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WeeklyCollectUiState()
    )

    private fun buildUiState(
        customers: List<CustomerEntity>,
        accounts: List<FinanceAccountEntity>,
        payments: List<PaymentEntity>,
        profile: AgentProfileEntity,
        filters: FilterParams,
        dashboardPeriod: DashboardPeriod,
        monthOffset: Int,
        hasSnapshot: Boolean,
        agendaWeekOffset: Int
    ): WeeklyCollectUiState {
        val metrics = DashboardCalculator.calculate(
            customers = customers,
            accounts = accounts,
            payments = payments,
            monthOffset = monthOffset,
            agendaWeekOffset = agendaWeekOffset
        )

        return WeeklyCollectUiState(
            dashboard = metrics.dashboard,
            weeklyDashboard = metrics.weeklyDashboard,
            currentMonthDashboard = metrics.currentMonthDashboard,
            selectedDashboardPeriod = dashboardPeriod,
            selectedAgendaDay = filters.day,
            agendaStatusFilter = filters.statusFilter,
            allAgendaItems = metrics.agendaItems,
            dayCounts = metrics.dayCounts,
            agendaWeekOffset = agendaWeekOffset,
            agendaWeekStart = metrics.agendaWeekStart,
            agendaWeekItems = metrics.agendaWeekItems,
            agendaWeekDayCounts = metrics.agendaWeekDayCounts,
            customers = metrics.customersWithAccounts,
            customerSearchQuery = filters.customerQuery,
            payments = metrics.paymentHistory,
            collectionMethodFilter = filters.methodFilter,
            collectionSearchQuery = filters.paymentQuery,
            monthlyReport = metrics.monthlyReport,
            reportMonthOffset = monthOffset,
            agentProfile = profile,
            hasLocalSnapshot = hasSnapshot,
            isLoaded = true
        )
    }

    fun selectDashboardPeriod(period: DashboardPeriod) {
        _selectedDashboardPeriod.value = period
    }

    fun selectAgendaDay(day: CollectionDay) {
        _selectedAgendaDay.value = day
    }

    fun selectAgendaStatusFilter(status: PaymentStatus?) {
        _agendaStatusFilter.value = if (_agendaStatusFilter.value == status) null else status
    }

    fun updateCustomerSearch(query: String) {
        _customerSearchQuery.value = query
    }

    fun selectCollectionMethodFilter(method: PaymentMethod?) {
        _collectionMethodFilter.value = if (_collectionMethodFilter.value == method) null else method
    }

    fun updateCollectionSearch(query: String) {
        _collectionSearchQuery.value = query
    }

    /** Browse Agenda weeks: back up to a year, ahead up to 4 weeks. 0 resets to this week. */
    fun shiftAgendaWeek(delta: Int) {
        _agendaWeekOffset.value = if (delta == 0) 0 else (_agendaWeekOffset.value + delta).coerceIn(-52, 4)
    }

    fun shiftReportMonth(delta: Int) {
        val next = (_reportMonthOffset.value + delta).coerceIn(-12, 0)
        _reportMonthOffset.value = next
    }

    fun saveCustomer(
        existingCustomer: CustomerEntity?,
        customerCode: String = existingCustomer?.customerCode ?: "",
        firstName: String,
        lastName: String,
        phoneNumber: String,
        aadhaarNumber: String,
        placeArea: String,
        initialAccountPrincipal: Long? = null,
        initialAccountLabel: String = "",
        initialCollectionDay: CollectionDay = DateHelper.todayCollectionDay(),
        initialTotalWeeks: Int = 20,
        initialActiveDateEpochDay: Long = DateHelper.todayEpochDay(),
        weeksAlreadyPaid: Int = 0,
        autoPaymentMethod: PaymentMethod = PaymentMethod.CASH,
        initialFrequency: PaymentFrequency = PaymentFrequency.WEEKLY,
        initialInstalment: Long = 0L
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val code = customerCode.trim().uppercase()
            if (code.isNotEmpty() && repository.isCustomerCodeTaken(code, exceptCustomerId = existingCustomer?.id)) {
                _snackbarEvents.emit("Customer ID $code is already used")
                return@launch
            }
            val cleanPhone = phoneNumber.filter { it.isDigit() }.take(10)
            val cleanAadhaar = aadhaarNumber.filter { it.isDigit() }.take(12)
            val entity = CustomerEntity(
                id = existingCustomer?.id ?: 0L,
                firstName = firstName.trim(),
                lastName = lastName.trim(),
                phoneNumber = cleanPhone,
                aadhaarNumber = cleanAadhaar,
                placeArea = placeArea.trim(),
                createdAtMillis = existingCustomer?.createdAtMillis ?: System.currentTimeMillis(),
                customerCode = code
            )
            val savedCustomerId = repository.saveCustomer(entity)
            var createdPayments = 0
            var plannedDate: Long? = null
            if (existingCustomer == null && initialAccountPrincipal != null && initialAccountPrincipal > 0L) {
                val weekly = if (initialInstalment > 0L) initialInstalment
                else FinanceCalculator.calculateWeeklyPayment(initialAccountPrincipal)
                val newAccount = FinanceAccountEntity(
                    customerId = savedCustomerId,
                    accountCode = "",
                    label = initialAccountLabel.ifBlank { "Weekly Finance" },
                    principalAmount = initialAccountPrincipal,
                    weeklyAmount = weekly,
                    collectionDayNumber = initialCollectionDay.dayNumber,
                    totalWeeks = initialTotalWeeks,
                    startDateEpochDay = initialActiveDateEpochDay,
                    frequency = initialFrequency.key
                )
                val savedAccountId = repository.saveAccount(newAccount)
                if (initialActiveDateEpochDay > DateHelper.todayEpochDay()) {
                    plannedDate = initialActiveDateEpochDay
                } else if (weeksAlreadyPaid > 0) {
                    createdPayments = repository.recordWeeksAlreadyPaid(
                        account = newAccount.copy(id = savedAccountId),
                        method = autoPaymentMethod.label,
                        weeksAlreadyPaid = weeksAlreadyPaid
                    )
                }
            }
            val msg = when {
                existingCustomer != null -> "Customer ${entity.fullName} updated"
                plannedDate != null ->
                    "Added ${entity.fullName} • finance planned for ${DateHelper.formatFullDate(plannedDate)}"
                createdPayments > 0 -> "Added ${entity.fullName} with $createdPayments paid week(s) recorded"
                else -> "Customer ${entity.fullName} added"
            }
            _snackbarEvents.emit(msg)
        }
    }

    fun deleteCustomer(customer: CustomerEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteCustomer(customer.id)
            _snackbarEvents.emit("Deleted ${customer.fullName}")
        }
    }

    fun saveFinanceAccount(
        existingAccount: FinanceAccountEntity?,
        customerId: Long,
        label: String,
        principalAmount: Long,
        collectionDay: CollectionDay,
        totalWeeks: Int,
        activeDateEpochDay: Long = existingAccount?.startDateEpochDay ?: DateHelper.todayEpochDay(),
        isActive: Boolean = existingAccount?.isActive ?: true,
        weeksAlreadyPaid: Int = 0,
        autoPaymentMethod: PaymentMethod = PaymentMethod.CASH,
        frequency: PaymentFrequency = existingAccount?.paymentFrequency ?: PaymentFrequency.WEEKLY,
        instalmentAmount: Long = 0L
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val weekly = if (instalmentAmount > 0L) instalmentAmount
            else FinanceCalculator.calculateWeeklyPayment(principalAmount)
            val account = FinanceAccountEntity(
                id = existingAccount?.id ?: 0L,
                customerId = customerId,
                accountCode = existingAccount?.accountCode ?: "",
                label = label.trim().ifBlank { "Business Finance" },
                principalAmount = principalAmount,
                weeklyAmount = weekly,
                collectionDayNumber = collectionDay.dayNumber,
                totalWeeks = totalWeeks.coerceIn(1, 104),
                startDateEpochDay = activeDateEpochDay,
                isActive = isActive,
                frequency = frequency.key
            )
            val savedId = repository.saveAccount(account)
            val isPlanned = activeDateEpochDay > DateHelper.todayEpochDay()
            val createdCount = if (!isPlanned && weeksAlreadyPaid > 0) {
                repository.recordWeeksAlreadyPaid(
                    account = account.copy(id = savedId),
                    method = autoPaymentMethod.label,
                    weeksAlreadyPaid = weeksAlreadyPaid
                )
            } else 0

            val msg = when {
                isPlanned && existingAccount == null ->
                    "Finance of ${FinanceCalculator.formatInr(principalAmount)} planned for ${DateHelper.formatFullDate(activeDateEpochDay)}"
                createdCount > 0 && existingAccount == null ->
                    "Account created with $createdCount paid week(s) recorded"
                createdCount > 0 ->
                    "Updated account & recorded $createdCount paid week(s)"
                existingAccount == null ->
                    "Finance account added (${FinanceCalculator.formatInr(weekly)}/${frequency.unitShort})"
                else ->
                    "Finance account updated (${FinanceCalculator.formatInr(weekly)}/${frequency.unitShort})"
            }
            _snackbarEvents.emit(msg)
        }
    }

    fun updateAccountCollectionDay(account: FinanceAccountEntity, newDay: CollectionDay) {
        if (account.collectionDayNumber == newDay.dayNumber) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveAccount(account.copy(collectionDayNumber = newDay.dayNumber))
            _snackbarEvents.emit("${account.accountCode} moved to ${newDay.fullLabel}")
        }
    }

    fun autoGenerateWeeklyPaymentsForAccount(
        account: FinanceAccountEntity,
        method: PaymentMethod,
        includeCurrentWeek: Boolean = false
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val count = repository.autoCreateWeeklyPaymentsForAccount(
                account = account,
                method = method.label,
                includeCurrentWeek = includeCurrentWeek
            )
            _snackbarEvents.emit(
                if (count > 0) "Auto-created $count weekly payment(s) for ${account.accountCode}"
                else "All elapsed weeks for ${account.accountCode} are already recorded"
            )
        }
    }

    fun deleteFinanceAccount(account: FinanceAccountEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteAccount(account.id)
            _snackbarEvents.emit("Removed account ${account.accountCode}")
        }
    }

    fun recordPayment(
        account: FinanceAccountEntity,
        amount: Long,
        dateEpochDay: Long,
        method: PaymentMethod,
        notes: String
    ) {
        if (amount <= 0L) {
            notifyMessage("Payment amount must be greater than ₹0")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val payment = PaymentEntity(
                accountId = account.id,
                customerId = account.customerId,
                amount = amount,
                paymentDateEpochDay = dateEpochDay,
                paymentTimeMillis = System.currentTimeMillis(),
                method = method.label,
                notes = notes.trim()
            )
            val saved = repository.recordPaymentWithReceipt(payment)
            if (saved != null) {
                val partialTag = if (amount < account.weeklyAmount) " (Partial)" else ""
                _snackbarEvents.emit(
                    "Recorded ${FinanceCalculator.formatInr(amount)}$partialTag via ${method.label} • ${saved.receiptNumber}"
                )
            }
        }
    }

    fun deletePayment(payment: PaymentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deletePayment(payment.id)
            _snackbarEvents.emit("Payment entry removed")
        }
    }

    fun updateProfileAndSettings(profile: AgentProfileEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateAgentProfile(profile)
            _snackbarEvents.emit("Saved settings")
        }
    }

    suspend fun generateBackupJson(): String = withContext(Dispatchers.IO) {
        repository.createBackupJson()
    }

    fun saveLocalSnapshot() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveLocalSnapshot()
            _hasLocalSnapshot.value = true
            _snackbarEvents.emit("Local backup snapshot saved")
        }
    }

    fun restoreFromLocalSnapshot() {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = repository.restoreFromLocalSnapshot()
            _snackbarEvents.emit(
                if (ok) "Restored from local snapshot" else "No local snapshot found"
            )
        }
    }

    fun inspectBackupJson(json: String): BackupPreview? {
        return repository.inspectBackupJson(json)
    }

    fun restoreFromJsonText(json: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = runCatching { repository.restoreBackupJson(json) }.getOrDefault(false)
            _snackbarEvents.emit(
                if (ok) "Backup restored successfully" else "Invalid WeeklyCollect backup file"
            )
        }
    }

    // ---- Google Drive backup (WhatsApp-style) ----

    /**
     * Starts Google sign-in for Drive backup. Returns the consent/account-picker screen to launch,
     * or null when access was granted without UI (then sign-in is already being completed).
     */
    suspend fun startDriveSignIn(): IntentSender? {
        if (_isDemoMode.value && _launchState.value == LaunchState.READY) {
            _snackbarEvents.emit("Exit the demo first, then sign in with Google")
            return null
        }
        val email = cloudBackupManager.prefs.read().accountEmail
        return try {
            when (val outcome = DriveAuthorizer.authorize(getApplication(), email)) {
                is DriveAuthOutcome.NeedsUserConsent -> outcome.intentSender
                is DriveAuthOutcome.Authorized -> {
                    finishDriveSignIn(outcome)
                    null
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _snackbarEvents.emit(signInErrorMessage(e))
            null
        }
    }

    /** Google's sign-in errors are bare codes ("10: "); say what is wrong and how to fix it. */
    private fun signInErrorMessage(e: Throwable): String {
        val code = (e as? com.google.android.gms.common.api.ApiException)?.statusCode
        // Google reports a missing/mismatched Android OAuth client as error 8 with this text
        if (e.message.orEmpty().contains("UNREGISTERED_ON_API_CONSOLE")) {
            return "Google sign-in is not set up for this app yet: no Android OAuth client in Google Cloud " +
                "matches this app's package name and SHA-1 (see README, section 5)"
        }
        return when (code) {
            com.google.android.gms.common.api.CommonStatusCodes.DEVELOPER_ERROR ->
                "Google sign-in is not set up for this app yet (error 10). In Google Cloud, add an Android " +
                    "OAuth client with this app's package name and SHA-1 (see README, section 5)"
            com.google.android.gms.common.api.CommonStatusCodes.NETWORK_ERROR ->
                "Google sign-in failed: no internet connection"
            com.google.android.gms.common.api.CommonStatusCodes.CANCELED, 12501 ->
                "Google sign-in cancelled"
            null -> "Google sign-in failed: ${e.message ?: e.javaClass.simpleName}"
            else -> "Google sign-in failed (error $code): ${e.message.orEmpty()}"
        }
    }

    /** Completes sign-in with the result of the screen returned by [startDriveSignIn]. */
    fun completeDriveSignIn(data: Intent?) {
        viewModelScope.launch {
            val outcome = runCatching { DriveAuthorizer.resultFromIntent(getApplication(), data) }
                .getOrElse {
                    _snackbarEvents.emit(signInErrorMessage(it))
                    return@launch
                }
            when (outcome) {
                is DriveAuthOutcome.Authorized -> finishDriveSignIn(outcome)
                is DriveAuthOutcome.NeedsUserConsent -> _snackbarEvents.emit("Google Drive access was not granted")
            }
        }
    }

    /**
     * Saves the account. Like WhatsApp: if this account already has a backup, offer to restore it
     * and do NOT start automatic backups yet (a new phone's demo data must never replace the real
     * backup); if it has none, take the first backup now and back up daily.
     */
    private fun finishDriveSignIn(outcome: DriveAuthOutcome.Authorized) {
        runDriveOp("Connecting to Google Drive…") {
            val drive = GoogleDriveClient(outcome.accessToken)
            val info = when {
                outcome.email == null -> withContext(Dispatchers.IO) { drive.accountInfo() }
                outcome.displayName == null -> runCatching { withContext(Dispatchers.IO) { drive.accountInfo() } }.getOrNull()
                else -> null
            }
            val email = outcome.email ?: info?.email
                ?: throw IllegalStateException("Could not read the Google account email")
            val prefs = cloudBackupManager.prefs
            prefs.setAccount(email)
            _cloudOps.update { it.copy(needsSignIn = false) }

            // Agent name from the Google account, unless the agent already typed their own
            val googleName = outcome.displayName ?: info?.displayName
            val nameNote = if (repository.applyAgentNameIfUnset(googleName)) ". Agent name set to $googleName" else ""

            // Logged-out phone with changes not on Drive yet: save them before anything is replaced
            if (_launchState.value == LaunchState.LOGGED_OUT && prefs.read().rescuePending &&
                !cloudBackupManager.retryRescue()
            ) {
                return@runDriveOp "Could not save this phone's last changes to Google Drive. Check the internet and try again"
            }

            val otherDevice = cloudBackupManager.activeDeviceElsewhere()
            val restorable = cloudBackupManager.listRestorable()
            val remote = defaultRestore(restorable)
            _cloudOps.update { it.copy(remoteBackup = cloudBackupManager.latestRemoteBackup()) }

            // One active phone per account (like WhatsApp). Signing in on a new or logged-out phone,
            // or while another phone is active, moves the account here: restore its latest backup,
            // then this phone claims the account and the other phone is logged out.
            val state = _launchState.value
            if (state != LaunchState.READY || otherDevice != null) {
                if (remote != null) {
                    _cloudOps.update { it.copy(busyMessage = "Downloading backup…") }
                    return@runDriveOp offerRestore(remote, restorable.size > 1, isHandoff = true, takeoverFrom = otherDevice)
                }
                when (state) {
                    // Fresh install, account without a backup: start as a new user on this account.
                    // Nothing is uploaded until the first customer is added.
                    LaunchState.WELCOME -> {
                        repository.startEmpty()
                        _isDemoMode.value = false
                        cloudBackupManager.claimThisDevice()
                        if (!prefs.isFrequencyChosen()) prefs.setFrequency(BackupFrequency.DAILY)
                        cloudBackupManager.applySchedule(prefs.read().frequency)
                        _launchState.value = LaunchState.READY
                        return@runDriveOp "Signed in as $email$nameNote. No backup yet, so you start as a new user; " +
                            "your customers will be backed up to Google Drive automatically"
                    }
                    LaunchState.LOGGED_OUT -> {
                        cloudBackupManager.claimThisDevice()
                        _launchState.value = LaunchState.READY
                        cloudBackupManager.applySchedule(prefs.read().frequency)
                        return@runDriveOp "Signed in as $email. WeeklyCollect is active on this phone again"
                    }
                    else -> cloudBackupManager.claimThisDevice() // READY, other phone had no backup
                }
            }
            when {
                remote == null -> {
                    _cloudOps.update { it.copy(busyMessage = "Backing up…") }
                    val uploaded = cloudBackupManager.backupNow()
                    _cloudOps.update { it.copy(remoteBackup = uploaded) }
                    if (!prefs.isFrequencyChosen()) prefs.setFrequency(BackupFrequency.DAILY)
                    cloudBackupManager.applySchedule(prefs.read().frequency)
                    "Signed in as $email$nameNote. First backup saved to Google Drive"
                }
                // This phone already has the data in the backup: nothing to decide
                repository.fingerprintOf(cloudBackupManager.download(remote)) == repository.currentFingerprint() -> {
                    prefs.setSyncedFingerprint(repository.currentFingerprint())
                    if (!prefs.isFrequencyChosen()) prefs.setFrequency(BackupFrequency.DAILY)
                    cloudBackupManager.applySchedule(prefs.read().frequency)
                    "Signed in as $email$nameNote"
                }
                // Different data on Drive: ask before anything is backed up over it
                else -> offerRestore(remote, restorable.size > 1, isHandoff = false, takeoverFrom = null, askedOnSignIn = true)
            }
        }
    }

    fun setDriveBackupFrequency(frequency: BackupFrequency) {
        viewModelScope.launch(Dispatchers.IO) {
            cloudBackupManager.prefs.setFrequency(frequency)
            cloudBackupManager.applySchedule(frequency)
            _snackbarEvents.emit(
                if (frequency == BackupFrequency.OFF) "Automatic backup turned off"
                else "Google Drive backup: ${frequency.label.lowercase()}"
            )
        }
    }

    fun backupToDriveNow() {
        runDriveOp("Backing up…") {
            val uploaded = cloudBackupManager.backupNow()
            _cloudOps.update { it.copy(remoteBackup = uploaded) }
            "Backed up to Google Drive"
        }
    }

    /**
     * Downloads the newest backup or rescue copy and asks the user to confirm before replacing
     * data; "Choose another backup" in that dialog lists the older ones.
     */
    fun prepareDriveRestore() {
        runDriveOp("Checking Google Drive…") {
            val restorable = cloudBackupManager.listRestorable()
            val newest = defaultRestore(restorable)
                ?: return@runDriveOp "No backup found on Google Drive for this account"
            offerRestore(newest, restorable.size > 1, isHandoff = false, takeoverFrom = null)
        }
    }

    /**
     * What a restore offers first: the newest normal backup (the active phone's data). A rescue copy
     * is newer by time but holds an old phone's data, so it is only restored when the user picks it
     * (Choose another backup / the rescue notice). Only rescue copies on Drive → the newest one.
     */
    private fun defaultRestore(files: List<RemoteBackupFile>): RemoteBackupFile? =
        files.firstOrNull { !it.isRescue } ?: files.firstOrNull()

    /** Downloads [file] and shows the confirm dialog. Returns the snackbar message (null = none). */
    private suspend fun offerRestore(
        file: RemoteBackupFile,
        hasOtherChoices: Boolean,
        isHandoff: Boolean,
        takeoverFrom: DeviceLock?,
        askedOnSignIn: Boolean = false
    ): String? {
        val json = cloudBackupManager.download(file)
        val preview = repository.inspectBackupJson(json)
            ?: return "This backup can't be read. Update the app and try again"
        _cloudOps.update {
            it.copy(
                restoreChoices = null,
                pendingRestore = PendingDriveRestore(
                    preview, json, file = file, hasOtherChoices = hasOtherChoices,
                    isHandoff = isHandoff, takeoverFrom = takeoverFrom, askedOnSignIn = askedOnSignIn
                )
            )
        }
        return null
    }

    /** "Choose another backup": lists every backup and rescue copy on Drive. */
    fun showDriveRestoreChoices() {
        val pending = _cloudOps.value.pendingRestore
        val notice = _cloudOps.value.rescueNotice
        _cloudOps.update { it.copy(pendingRestore = null) }
        runDriveOp("Checking Google Drive…") {
            val files = cloudBackupManager.listRestorable()
            if (files.isEmpty()) return@runDriveOp "No backup found on Google Drive for this account"
            _cloudOps.update {
                it.copy(
                    restoreChoices = RestoreChoices(
                        files,
                        isHandoff = pending?.isHandoff == true,
                        takeoverFrom = pending?.takeoverFrom,
                        askedOnSignIn = pending?.askedOnSignIn == true
                    ),
                    rescueNotice = if (notice != null) null else it.rescueNotice
                )
            }
            null
        }
    }

    fun chooseDriveRestore(file: RemoteBackupFile) {
        val choices = _cloudOps.value.restoreChoices ?: return
        _cloudOps.update { it.copy(restoreChoices = null) }
        runDriveOp("Downloading backup…") {
            offerRestore(file, choices.files.size > 1, choices.isHandoff, choices.takeoverFrom, choices.askedOnSignIn)
        }
    }

    fun dismissDriveRestoreChoices() {
        val choices = _cloudOps.value.restoreChoices ?: return
        _cloudOps.update { it.copy(restoreChoices = null) }
        if (choices.isHandoff) declineHandoff(choices.takeoverFrom)
        if (choices.askedOnSignIn) keepPhoneDataAfterSignIn()
    }

    /** Rescue notice: keep the current data; the rescue copy stays on Drive (Restore → Choose). */
    fun dismissRescueNotice() {
        _cloudOps.update { it.copy(rescueNotice = null) }
        viewModelScope.launch(Dispatchers.IO) { runCatching { cloudBackupManager.markRescuesSeen() } }
    }

    /**
     * Restores the confirmed backup. Current data is saved as the local snapshot first. For a
     * handoff, this phone claims the account first, so the old phone stops backing up before the
     * data lands here.
     */
    fun confirmDriveRestore() {
        val pending = _cloudOps.value.pendingRestore ?: return
        _cloudOps.update { it.copy(pendingRestore = null) }
        runDriveOp("Restoring…") {
            if (pending.isHandoff) cloudBackupManager.claimThisDevice()
            if (!cloudBackupManager.restore(pending.json)) {
                return@runDriveOp "Could not restore the Google Drive backup. Your data was not changed"
            }
            _launchState.value = LaunchState.READY
            _isDemoMode.value = false
            runCatching { cloudBackupManager.markRescuesSeen() }
            _cloudOps.update { it.copy(rescueNotice = null) }
            _hasLocalSnapshot.value = true
            _launchState.value = LaunchState.READY
            val prefs = cloudBackupManager.prefs
            if (!prefs.isFrequencyChosen()) prefs.setFrequency(BackupFrequency.DAILY)
            cloudBackupManager.applySchedule(prefs.read().frequency)
            pending.takeoverFrom?.let { "Restored. WeeklyCollect is now active on this phone; ${it.deviceName} is logged out" }
                ?: "Restored from Google Drive. Previous data saved as local snapshot"
        }
    }

    fun dismissDriveRestore() {
        val pending = _cloudOps.value.pendingRestore
        _cloudOps.update { it.copy(pendingRestore = null) }
        if (pending?.isHandoff == true) declineHandoff(pending.takeoverFrom)
        if (pending?.askedOnSignIn == true) keepPhoneDataAfterSignIn()
    }

    /**
     * Signed in and chose to keep this phone's data instead of the Drive backup: start backing up.
     * The earlier Drive backups are kept (Restore → Choose another backup).
     */
    private fun keepPhoneDataAfterSignIn() {
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = cloudBackupManager.prefs
            if (!prefs.read().isSignedIn) return@launch
            if (!prefs.isFrequencyChosen()) prefs.setFrequency(BackupFrequency.DAILY)
            cloudBackupManager.applySchedule(prefs.read().frequency)
            _snackbarEvents.emit(
                "Kept this phone's data. It will be the newest Google Drive backup; " +
                    "earlier backups stay under Restore → Choose another backup"
            )
        }
    }

    /**
     * Declined to move the account here from the app's Backup screen: don't stay signed in, or
     * this phone and the active one would overwrite each other's backups.
     */
    private fun declineHandoff(takeoverFrom: DeviceLock?) {
        if (_launchState.value != LaunchState.READY) return
        viewModelScope.launch(Dispatchers.IO) {
            cloudBackupManager.prefs.setAccount(null)
            cloudBackupManager.applySchedule(BackupFrequency.OFF)
            _snackbarEvents.emit(
                "Not signed in. The account stays active on ${takeoverFrom?.deviceName ?: "the other phone"}"
            )
        }
    }

    /**
     * Signs out like WhatsApp: saves every change to Google Drive (checked by reading it back),
     * frees the account for another phone, then clears this phone and shows the welcome screen.
     * If the backup fails, nothing is deleted and the user stays signed in.
     */
    fun signOutDrive() {
        runDriveOp("Saving all changes to Google Drive…") {
            try {
                cloudBackupManager.signOut()
            } catch (e: SignOutBackupException) {
                return@runDriveOp "Not signed out: ${e.message}. Nothing was deleted. Try again when online"
            } catch (e: java.io.IOException) {
                return@runDriveOp "Not signed out: could not reach Google Drive. Nothing was deleted. Try again when online"
            }
            _cloudOps.value = CloudOpsState(busyMessage = _cloudOps.value.busyMessage)
            _hasLocalSnapshot.value = false
            _isDemoMode.value = false
            _launchState.value = LaunchState.WELCOME
            "Signed out. All data is saved on Google Drive; sign in on any phone to restore it"
        }
    }

    /** Runs one Drive action at a time with a busy label; [block] returns the snackbar message (or null). */
    private fun runDriveOp(busyMessage: String, block: suspend () -> String?) {
        var started = false
        _cloudOps.update { current ->
            if (current.busyMessage != null) {
                started = false
                current
            } else {
                started = true
                current.copy(busyMessage = busyMessage)
            }
        }
        if (!started) {
            notifyMessage("Please wait for the current Google Drive task to finish")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val message = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: DeviceLoggedOutException) {
                _launchState.value = LaunchState.LOGGED_OUT
                "Logged out: WeeklyCollect is now active on ${e.activeDevice.deviceName}"
            } catch (e: GoogleSignInRequiredException) {
                _cloudOps.update { it.copy(needsSignIn = true) }
                "Google access expired. Sign in again"
            } catch (e: DriveApiException) {
                val hint = if (e.code == 403) " (is the Google Drive API enabled for this app?)" else ""
                cloudBackupManager.prefs.recordError("Google Drive error ${e.code}$hint")
                "Google Drive error ${e.code}$hint"
            } catch (e: java.io.IOException) {
                "Could not reach Google Drive. Check your internet connection"
            } catch (e: Exception) {
                "Google Drive backup failed: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                _cloudOps.update { it.copy(busyMessage = null) }
            }
            message?.let { _snackbarEvents.emit(it) }
        }
    }

    fun resetToSampleData() {
        if (cloudBackupManager.prefs.read().isSignedIn) {
            notifyMessage("Sign out of Google first. Demo data is never mixed with a Google account")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.resetToSampleData()
            _isDemoMode.value = true
            _snackbarEvents.emit("Restored sample prototype data")
        }
    }

    /**
     * Leaves the demo: deletes the demo data and returns to the welcome screen (restore from Google
     * Drive, sign in as a new user, or start fresh). Nothing is uploaded; if the demo was signed in
     * to Google (older versions allowed it), that account is left without backing up demo data.
     */
    fun exitDemo() {
        if (_cloudOps.value.busyMessage != null) {
            notifyMessage("Please wait for the current Google Drive task to finish")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (cloudBackupManager.prefs.read().isSignedIn) {
                runCatching { cloudBackupManager.forgetAccountWithoutBackup() }
            }
            repository.wipeLocalData(showWelcome = true)
            _isDemoMode.value = false
            _hasLocalSnapshot.value = false
            _cloudOps.value = CloudOpsState()
            _launchState.value = LaunchState.WELCOME
            _snackbarEvents.emit("Demo closed. Restore from Google Drive, sign in as a new user, or start fresh")
        }
    }

    fun notifyMessage(message: String) {
        viewModelScope.launch {
            _snackbarEvents.emit(message)
        }
    }

    private data class Quad(
        val customers: List<CustomerEntity>,
        val accounts: List<FinanceAccountEntity>,
        val payments: List<PaymentEntity>,
        val profile: AgentProfileEntity
    )

    private data class FilterParams(
        val day: CollectionDay,
        val statusFilter: PaymentStatus?,
        val customerQuery: String,
        val methodFilter: PaymentMethod?,
        val paymentQuery: String
    )

    private data class ReportMetaParams(
        val dashboardPeriod: DashboardPeriod,
        val monthOffset: Int,
        val hasSnapshot: Boolean,
        val agendaWeekOffset: Int
    )
}
