package com.example.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.CustomerEntity
import com.example.data.local.FinanceAccountEntity
import com.example.domain.DateHelper
import com.example.domain.PaymentMethod
import com.example.ui.components.CollectPaymentSheet
import com.example.ui.components.CustomerFormSheet
import com.example.ui.components.FinanceAccountFormSheet
import com.example.ui.components.PlanFinanceCustomerPicker
import com.example.ui.screens.AgendaScreen
import com.example.ui.screens.CollectionsScreen
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.components.DriveBackupActions
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.LoggedOutScreen
import com.example.ui.screens.WelcomeScreen
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.ui.screens.MoreSection
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DualEmeraldSoft
import com.example.ui.theme.DualEmeraldText
import com.example.ui.theme.TextMuted

object WeeklyCollectRoutes {
    const val HOME = "home"
    const val AGENDA = "agenda"
    const val CUSTOMERS = "customers"
    const val CUSTOMER_DETAIL = "customer_detail/{customerId}"
    const val COLLECTIONS = "collections"
    const val MORE = "more"

    fun customerDetail(customerId: Long): String = "customer_detail/$customerId"
}

private enum class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(
        route = WeeklyCollectRoutes.HOME,
        label = "Home",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    AGENDA(
        route = WeeklyCollectRoutes.AGENDA,
        label = "Agenda",
        selectedIcon = Icons.Rounded.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        testTag = "nav_agenda"
    ),
    CUSTOMERS(
        route = WeeklyCollectRoutes.CUSTOMERS,
        label = "Customers",
        selectedIcon = Icons.Rounded.Groups,
        unselectedIcon = Icons.Outlined.Groups,
        testTag = "nav_customers"
    ),
    COLLECTIONS(
        route = WeeklyCollectRoutes.COLLECTIONS,
        label = "Collections",
        selectedIcon = Icons.Rounded.Payments,
        unselectedIcon = Icons.Outlined.Payments,
        testTag = "nav_collections"
    ),
    MORE(
        route = WeeklyCollectRoutes.MORE,
        label = "More",
        selectedIcon = Icons.Rounded.Menu,
        unselectedIcon = Icons.Outlined.Menu,
        testTag = "nav_more"
    )
}

@Composable
fun WeeklyCollectApp(
    viewModel: WeeklyCollectViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    // Shared Modal Sheet States
    var showCustomerSheet by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

    var accountSheetCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var editingAccount by remember { mutableStateOf<FinanceAccountEntity?>(null) }

    var showCollectPaymentSheet by remember { mutableStateOf(false) }

    // "Plan Finance" flow: pick a customer, then open a form pre-set to a future given date
    var showPlanCustomerPicker by remember { mutableStateOf(false) }
    var planGivenEpochDay by remember { mutableStateOf<Long?>(null) }
    var preselectedPaymentAccount by remember { mutableStateOf<FinanceAccountEntity?>(null) }
    var requestedMoreSection by remember { mutableStateOf<MoreSection?>(null) }
    var moreHubResetCounter by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val driveActions = remember(viewModel) {
        DriveBackupActions(
            startSignIn = viewModel::startDriveSignIn,
            completeSignIn = viewModel::completeDriveSignIn,
            setFrequency = viewModel::setDriveBackupFrequency,
            backupNow = viewModel::backupToDriveNow,
            prepareRestore = viewModel::prepareDriveRestore,
            confirmRestore = viewModel::confirmDriveRestore,
            dismissRestore = viewModel::dismissDriveRestore,
            signOut = viewModel::signOutDrive,
            showRestoreChoices = viewModel::showDriveRestoreChoices,
            chooseRestore = viewModel::chooseDriveRestore,
            dismissRestoreChoices = viewModel::dismissDriveRestoreChoices,
            dismissRescueNotice = viewModel::dismissRescueNotice,
            exitDemo = viewModel::exitDemo
        )
    }

    // Each time the app comes to the front, check that no other phone took over this Google account
    LifecycleResumeEffect(viewModel) {
        viewModel.checkActiveDevice()
        onPauseOrDispose { }
    }

    // Fresh install: WhatsApp-style "Restore from Google Drive" before anything else
    val launchState by viewModel.launchState.collectAsStateWithLifecycle()
    if (launchState != LaunchState.READY) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = DarkBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { padding ->
            when (launchState) {
                LaunchState.WELCOME -> WelcomeScreen(
                    cloudBackup = uiState.cloudBackup,
                    driveActions = driveActions,
                    onStartFresh = viewModel::startFresh,
                    onNotify = viewModel::notifyMessage,
                    modifier = Modifier.padding(padding)
                )
                LaunchState.LOGGED_OUT -> LoggedOutScreen(
                    cloudBackup = uiState.cloudBackup,
                    driveActions = driveActions,
                    onNotify = viewModel::notifyMessage,
                    modifier = Modifier.padding(padding)
                )
                else -> Unit
            }
        }
        return
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in BottomNavTab.entries.map { it.route }

    fun navigateToTab(route: String) {
        if (route == WeeklyCollectRoutes.MORE && currentRoute == WeeklyCollectRoutes.MORE) {
            moreHubResetCounter++
            return
        }
        if (currentRoute == route) return
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }

    fun navigateBackSafely() {
        if (navController.previousBackStackEntry != null) {
            navController.popBackStack()
        } else {
            navigateToTab(WeeklyCollectRoutes.CUSTOMERS)
        }
    }

    val scaffoldInsets = if (showBottomBar) {
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    } else {
        WindowInsets.safeDrawing
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DarkBackground,
        contentWindowInsets = scaffoldInsets,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(color = DarkBorder)
                    NavigationBar(
                        containerColor = DarkSurface,
                        windowInsets = NavigationBarDefaults.windowInsets
                    ) {
                        BottomNavTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                alwaysShowLabel = true,
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = DualEmeraldText,
                                    selectedTextColor = DualEmeraldText,
                                    indicatorColor = DualEmeraldSoft,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = WeeklyCollectRoutes.HOME,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(WeeklyCollectRoutes.HOME) {
                HomeScreen(
                    uiState = uiState,
                    onSelectDashboardPeriod = viewModel::selectDashboardPeriod,
                    onQuickAddCustomer = {
                        editingCustomer = null
                        showCustomerSheet = true
                    },
                    onQuickCollectPayment = { acct ->
                        preselectedPaymentAccount = acct
                        showCollectPaymentSheet = true
                    },
                    onNavigateToAgendaToday = {
                        viewModel.selectAgendaDay(DateHelper.todayCollectionDay())
                        viewModel.shiftAgendaWeek(0)
                        navigateToTab(WeeklyCollectRoutes.AGENDA)
                    },
                    onNavigateToCustomers = {
                        navigateToTab(WeeklyCollectRoutes.CUSTOMERS)
                    },
                    onOpenCustomerDetail = { customerId ->
                        navController.navigate(WeeklyCollectRoutes.customerDetail(customerId))
                    },
                    onOpenMonthlyReport = {
                        requestedMoreSection = MoreSection.MONTHLY_REPORT
                        navigateToTab(WeeklyCollectRoutes.MORE)
                    },
                    onPlanFinance = { showPlanCustomerPicker = true },
                    onOpenMyBusiness = {
                        requestedMoreSection = MoreSection.PROFILE
                        navigateToTab(WeeklyCollectRoutes.MORE)
                    }
                )
            }

            composable(WeeklyCollectRoutes.AGENDA) {
                AgendaScreen(
                    uiState = uiState,
                    onSelectDay = viewModel::selectAgendaDay,
                    onSelectStatusFilter = viewModel::selectAgendaStatusFilter,
                    onShiftWeek = viewModel::shiftAgendaWeek,
                    onCollectPayment = { acct ->
                        preselectedPaymentAccount = acct
                        showCollectPaymentSheet = true
                    },
                    onOpenCustomerDetail = { customerId ->
                        navController.navigate(WeeklyCollectRoutes.customerDetail(customerId))
                    }
                )
            }

            composable(WeeklyCollectRoutes.CUSTOMERS) {
                CustomersScreen(
                    uiState = uiState,
                    onSearchQueryChange = viewModel::updateCustomerSearch,
                    onAddCustomer = {
                        editingCustomer = null
                        showCustomerSheet = true
                    },
                    onEditCustomer = { customer ->
                        editingCustomer = customer
                        showCustomerSheet = true
                    },
                    onDeleteCustomer = viewModel::deleteCustomer,
                    onOpenCustomerDetail = { customerId ->
                        navController.navigate(WeeklyCollectRoutes.customerDetail(customerId))
                    }
                )
            }

            composable(
                route = WeeklyCollectRoutes.CUSTOMER_DETAIL,
                arguments = listOf(navArgument("customerId") { type = NavType.LongType })
            ) { backStackEntry ->
                val customerId = backStackEntry.arguments?.getLong("customerId") ?: 0L
                CustomerDetailScreen(
                    customerId = customerId,
                    uiState = uiState,
                    onBack = ::navigateBackSafely,
                    onEditCustomer = { customer ->
                        editingCustomer = customer
                        showCustomerSheet = true
                    },
                    onDeleteCustomer = viewModel::deleteCustomer,
                    onAddAccount = { customer ->
                        editingAccount = null
                        accountSheetCustomer = customer
                    },
                    onEditAccount = { account, customer ->
                        editingAccount = account
                        accountSheetCustomer = customer
                    },
                    onDeleteAccount = viewModel::deleteFinanceAccount,
                    onChangeAccountDay = viewModel::updateAccountCollectionDay,
                    onCollectPayment = { account ->
                        preselectedPaymentAccount = account
                        showCollectPaymentSheet = true
                    },
                    onAutoGenerateWeeklyPayments = { account ->
                        viewModel.autoGenerateWeeklyPaymentsForAccount(
                            account = account,
                            method = PaymentMethod.fromLabel(uiState.agentProfile.defaultPaymentMethod),
                            includeCurrentWeek = false
                        )
                    }
                )
            }

            composable(WeeklyCollectRoutes.COLLECTIONS) {
                CollectionsScreen(
                    uiState = uiState,
                    onMethodFilterChange = viewModel::selectCollectionMethodFilter,
                    onSearchQueryChange = viewModel::updateCollectionSearch,
                    onRecordPayment = viewModel::recordPayment,
                    onDeletePayment = viewModel::deletePayment,
                    onOpenCustomerDetail = { customerId ->
                        navController.navigate(WeeklyCollectRoutes.customerDetail(customerId))
                    }
                )
            }

            composable(WeeklyCollectRoutes.MORE) {
                MoreScreen(
                    uiState = uiState,
                    onShiftReportMonth = viewModel::shiftReportMonth,
                    onUpdateProfileAndSettings = viewModel::updateProfileAndSettings,
                    onGenerateBackupJson = viewModel::generateBackupJson,
                    onInspectBackupJson = viewModel::inspectBackupJson,
                    onRestoreBackupJson = viewModel::restoreFromJsonText,
                    onSaveLocalSnapshot = viewModel::saveLocalSnapshot,
                    onRestoreLocalSnapshot = viewModel::restoreFromLocalSnapshot,
                    onResetSampleData = viewModel::resetToSampleData,
                    onNotify = viewModel::notifyMessage,
                    driveBackupActions = driveActions,
                    requestedSection = requestedMoreSection,
                    onConsumeRequestedSection = { requestedMoreSection = null },
                    hubResetTrigger = moreHubResetCounter
                )
            }
        }
    }

    if (showCustomerSheet) {
        CustomerFormSheet(
            existingCustomer = editingCustomer,
            defaultWeeks = uiState.agentProfile.defaultWeeks,
            defaultMethod = PaymentMethod.fromLabel(uiState.agentProfile.defaultPaymentMethod),
            initialGivenEpochDay = planGivenEpochDay,
            existingCustomerCodes = uiState.customers.mapNotNull { it.customer.customerCode.takeIf(String::isNotBlank) }.toSet(),
            knownAreas = uiState.customers.map { it.customer.placeArea },
            onDismiss = {
                showCustomerSheet = false
                planGivenEpochDay = null
            },
            onSave = { code, first, last, phone, aadhaar, place, initialPrincipal, initialLabel, initialDay, initialWeeks, initialActiveDate, weeksPaid, autoMethod, frequency, instalment ->
                viewModel.saveCustomer(
                    existingCustomer = editingCustomer,
                    customerCode = code,
                    initialFrequency = frequency,
                    initialInstalment = instalment,
                    firstName = first,
                    lastName = last,
                    phoneNumber = phone,
                    aadhaarNumber = aadhaar,
                    placeArea = place,
                    initialAccountPrincipal = initialPrincipal,
                    initialAccountLabel = initialLabel,
                    initialCollectionDay = initialDay,
                    initialTotalWeeks = initialWeeks,
                    initialActiveDateEpochDay = initialActiveDate,
                    weeksAlreadyPaid = weeksPaid,
                    autoPaymentMethod = autoMethod
                )
                showCustomerSheet = false
                planGivenEpochDay = null
            }
        )
    }

    if (accountSheetCustomer != null) {
        val targetCustomer = accountSheetCustomer!!
        FinanceAccountFormSheet(
            customerName = targetCustomer.fullName,
            existingAccount = editingAccount,
            defaultWeeks = uiState.agentProfile.defaultWeeks,
            defaultMethod = PaymentMethod.fromLabel(uiState.agentProfile.defaultPaymentMethod),
            initialGivenEpochDay = planGivenEpochDay,
            onDismiss = {
                accountSheetCustomer = null
                planGivenEpochDay = null
            },
            onSave = { label, principal, day, totalWeeks, activeDateEpochDay, isActive, weeksPaid, autoMethod, frequency, instalment ->
                viewModel.saveFinanceAccount(
                    frequency = frequency,
                    instalmentAmount = instalment,
                    existingAccount = editingAccount,
                    customerId = targetCustomer.id,
                    label = label,
                    principalAmount = principal,
                    collectionDay = day,
                    totalWeeks = totalWeeks,
                    activeDateEpochDay = activeDateEpochDay,
                    isActive = isActive,
                    weeksAlreadyPaid = weeksPaid,
                    autoPaymentMethod = autoMethod
                )
                accountSheetCustomer = null
                planGivenEpochDay = null
            }
        )
    }

    if (showPlanCustomerPicker) {
        PlanFinanceCustomerPicker(
            customers = uiState.customers.map { it.customer },
            onPick = { customer ->
                showPlanCustomerPicker = false
                planGivenEpochDay = DateHelper.todayEpochDay() + 7L
                editingAccount = null
                accountSheetCustomer = customer
            },
            onNewCustomer = {
                showPlanCustomerPicker = false
                planGivenEpochDay = DateHelper.todayEpochDay() + 7L
                editingCustomer = null
                showCustomerSheet = true
            },
            onDismiss = { showPlanCustomerPicker = false }
        )
    }

    if (showCollectPaymentSheet) {
        CollectPaymentSheet(
            customers = uiState.customers,
            allAgendaItems = uiState.allAgendaItems,
            preselectedAccount = preselectedPaymentAccount,
            defaultMethod = PaymentMethod.fromLabel(uiState.agentProfile.defaultPaymentMethod),
            onDismiss = { showCollectPaymentSheet = false },
            onSubmit = { account, amount, dateEpochDay, method, notes ->
                viewModel.recordPayment(
                    account = account,
                    amount = amount,
                    dateEpochDay = dateEpochDay,
                    method = method,
                    notes = notes
                )
                showCollectPaymentSheet = false
            }
        )
    }
}
