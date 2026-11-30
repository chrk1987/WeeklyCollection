package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AgentProfileEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.FinanceAccountEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.WeeklyCollectDatabase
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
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
    val isLoaded: Boolean = false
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

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val selectedAgendaDay: StateFlow<CollectionDay> = _selectedAgendaDay.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.initializeSampleDataIfNeeded()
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
        reportMetaFlow
    ) { base, filters, reportMeta ->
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
        )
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

    fun resetToSampleData() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.resetToSampleData()
            _snackbarEvents.emit("Restored sample prototype data")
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
