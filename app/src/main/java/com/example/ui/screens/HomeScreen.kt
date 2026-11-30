package com.example.ui.screens

import com.example.domain.instalmentLabel
import com.example.domain.instalmentTotalsLabel
import com.example.domain.PlannedDisbursement
import com.example.domain.CollectionDay
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FinanceAccountEntity
import com.example.domain.AgendaAccountItem
import com.example.domain.DashboardPeriod
import com.example.domain.DateHelper
import com.example.domain.FinanceCalculator
import com.example.domain.PaymentStatus
import com.example.ui.WeeklyCollectUiState
import com.example.ui.components.CurrencyText
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.components.GroupedCollectionBarChart
import com.example.ui.components.MethodSplitSection
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.TodayCollectionBreakdownCard
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceSubtle
import com.example.ui.theme.DualBlueBorder
import com.example.ui.theme.DualBlueSoft
import com.example.ui.theme.DualBlueText
import com.example.ui.theme.DualEmerald
import com.example.ui.theme.DualEmeraldBorder
import com.example.ui.theme.DualEmeraldSoft
import com.example.ui.theme.DualEmeraldText
import com.example.ui.theme.HeroGradEnd
import com.example.ui.theme.HeroGradStart
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusOverdueBg
import com.example.ui.theme.StatusOverdueBorder
import com.example.ui.theme.StatusOverdueText
import com.example.ui.theme.StatusPartialText
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    uiState: WeeklyCollectUiState,
    onSelectDashboardPeriod: (DashboardPeriod) -> Unit,
    onQuickAddCustomer: () -> Unit,
    onQuickCollectPayment: (FinanceAccountEntity?) -> Unit,
    onNavigateToAgendaToday: () -> Unit,
    onNavigateToCustomers: () -> Unit,
    onOpenCustomerDetail: (Long) -> Unit,
    onOpenMonthlyReport: () -> Unit,
    onPlanFinance: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Finance Given is hidden until the agent taps the eye icon
    var showFinanceGiven by rememberSaveable { mutableStateOf(false) }
    val todayDay = DateHelper.todayCollectionDay()
    val todayEpoch = DateHelper.todayEpochDay()
    val dashboard = uiState.dashboard
    val weeklyDashboard = uiState.weeklyDashboard
    val monthDashboard = uiState.currentMonthDashboard
    val selectedPeriod = uiState.selectedDashboardPeriod

    val activeExpected = when (selectedPeriod) {
        DashboardPeriod.TODAY -> dashboard.todayExpected
        DashboardPeriod.WEEKLY -> weeklyDashboard.totalExpected
        DashboardPeriod.MONTHLY -> monthDashboard.totalExpected
    }
    val activeCollected = when (selectedPeriod) {
        DashboardPeriod.TODAY -> dashboard.todayCollected
        DashboardPeriod.WEEKLY -> weeklyDashboard.totalCollected
        DashboardPeriod.MONTHLY -> monthDashboard.totalCollected
    }
    val activePending = when (selectedPeriod) {
        DashboardPeriod.TODAY -> dashboard.todayPending
        DashboardPeriod.WEEKLY -> weeklyDashboard.totalPending
        DashboardPeriod.MONTHLY -> monthDashboard.totalPending
    }

    val rawProgress = if (activeExpected > 0L) {
        (activeCollected.toFloat() / activeExpected.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 500),
        label = "collection_progress"
    )
    val progressPercent = (rawProgress * 100).toInt()

    val todayAgendaItems = uiState.allAgendaItems
        .filter { it.dueEpochDay == todayEpoch && it.account.isActive }
        .sortedBy {
            when (it.status) {
                PaymentStatus.OVERDUE -> 0
                PaymentStatus.PARTIAL -> 1
                PaymentStatus.PENDING -> 2
                PaymentStatus.UPCOMING -> 3
                PaymentStatus.PAID -> 4
            }
        }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_lazy_column"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "WeeklyCollect",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${uiState.agentProfile.agentName} • ${DateHelper.formatDayHeaderDate(todayEpoch)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = DualEmeraldSoft,
                    border = BorderStroke(1.dp, DualEmeraldBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onNavigateToAgendaToday)
                        .testTag("home_today_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = "Today's Agenda",
                            tint = DualEmeraldText,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${todayDay.shortLabel} Agenda",
                            style = MaterialTheme.typography.labelMedium,
                            color = DualEmeraldText,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Today | Weekly | Monthly Dashboard Switcher
        item {
            DashboardPeriodSwitcher(
                selectedPeriod = selectedPeriod,
                onSelectPeriod = onSelectDashboardPeriod
            )
        }

        // Dynamic Hero Collection Summary Card (Dual Blue + Emerald)
        item {
            val heroTitle = when (selectedPeriod) {
                DashboardPeriod.TODAY -> "TODAY'S COLLECTION"
                DashboardPeriod.WEEKLY -> "WEEKLY • ${weeklyDashboard.weekRangeLabel.uppercase()}"
                DashboardPeriod.MONTHLY -> "MONTHLY • ${monthDashboard.monthLabel.uppercase()}"
            }
            val heroSubtitle = when (selectedPeriod) {
                DashboardPeriod.TODAY -> "Target ${FinanceCalculator.formatInr(activeExpected)} expected today"
                DashboardPeriod.WEEKLY -> "Target ${FinanceCalculator.formatInr(activeExpected)} • ${weeklyDashboard.transactionCount} txn(s)"
                DashboardPeriod.MONTHLY -> "Target ${FinanceCalculator.formatInr(activeExpected)} • ${monthDashboard.transactionCount} txn(s)"
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(HeroGradStart, HeroGradEnd)
                        )
                    )
                    .border(1.dp, DualBlueBorder, RoundedCornerShape(18.dp))
                    .padding(18.dp)
                    .testTag("hero_dashboard_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = heroTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = DualBlueText,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = DualEmeraldSoft,
                            border = BorderStroke(1.dp, DualEmeraldBorder)
                        ) {
                            Text(
                                text = "$progressPercent% Collected",
                                style = MaterialTheme.typography.labelSmall,
                                color = DualEmeraldText,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Column {
                        CurrencyText(
                            text = FinanceCalculator.formatInr(activeCollected),
                            style = MaterialTheme.typography.displaySmall,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = heroSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                        color = DualEmerald,
                        trackColor = DarkSurfaceSubtle,
                        strokeCap = StrokeCap.Round
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(DarkSurfaceSubtle.copy(alpha = 0.72f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        HeroMetricItem(
                            label = "Expected",
                            value = FinanceCalculator.formatInr(activeExpected),
                            valueColor = DualBlueText,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hero_expected_value")
                        )
                        HeroMetricItem(
                            label = "Collected",
                            value = FinanceCalculator.formatInr(activeCollected),
                            valueColor = DualEmeraldText,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hero_collected_value")
                        )
                        HeroMetricItem(
                            label = "Pending",
                            value = FinanceCalculator.formatInr(activePending),
                            valueColor = if (activePending > 0L) StatusPartialText else TextMuted,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hero_pending_value")
                        )
                    }
                }
            }
        }

        // Period Collection Chart & Method Breakdown
        when (selectedPeriod) {
            DashboardPeriod.TODAY -> {
                item {
                    TodayCollectionBreakdownCard(
                        todayExpected = dashboard.todayExpected,
                        todayCollected = dashboard.todayCollected,
                        todayPending = dashboard.todayPending,
                        todayItems = todayAgendaItems,
                        todayMethodBreakdown = dashboard.todayMethodBreakdown
                    )
                }
            }

            DashboardPeriod.WEEKLY -> {
                item {
                    GroupedCollectionBarChart(
                        title = "Weekly Chart",
                        subtitle = "Mon–Sun • ${weeklyDashboard.weekRangeLabel}",
                        points = weeklyDashboard.dailyChartPoints,
                        chartTestTag = "weekly_collection_chart"
                    )
                }
                item {
                    FintechCard(contentPadding = 16.dp) {
                        MethodSplitSection(
                            title = "This Week by Method",
                            breakdown = weeklyDashboard.methodBreakdown
                        )
                        if (weeklyDashboard.overdueAccountsCount > 0) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StatusOverdueBg,
                                border = BorderStroke(1.dp, StatusOverdueBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${weeklyDashboard.overdueAccountsCount} overdue • ${FinanceCalculator.formatInr(weeklyDashboard.overdueAmount)} due",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StatusOverdueText,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            DashboardPeriod.MONTHLY -> {
                item {
                    GroupedCollectionBarChart(
                        title = "Monthly Chart",
                        subtitle = "Weekly breakdown • ${monthDashboard.monthLabel}",
                        points = monthDashboard.weeklyChartPoints,
                        chartTestTag = "monthly_collection_chart"
                    )
                }
                item {
                    FintechCard(contentPadding = 16.dp) {
                        MethodSplitSection(
                            title = "${monthDashboard.monthLabel} by Method",
                            breakdown = monthDashboard.methodBreakdown
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = onOpenMonthlyReport,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .align(Alignment.End)
                                .height(36.dp)
                                .testTag("home_open_monthly_report_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Assessment,
                                contentDescription = null,
                                tint = DualEmeraldText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Full Monthly Report",
                                style = MaterialTheme.typography.labelMedium,
                                color = DualEmeraldText,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Portfolio KPI Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FintechCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_total_customers"),
                    onClick = onNavigateToCustomers,
                    contentPadding = 14.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(DualBlueSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = "Total Customers",
                                tint = DualBlueText,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Text(
                            text = "Customers",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    CurrencyText(
                        text = dashboard.totalCustomers.toString(),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${dashboard.activeAccountsCount} active accounts",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FintechCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_total_finance"),
                    contentPadding = 14.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(DualEmeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = "Total Finance Given",
                                tint = DualEmeraldText,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Text(
                            text = "Finance Given",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showFinanceGiven) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showFinanceGiven) "Hide finance given" else "Show finance given",
                            tint = TextMuted,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { showFinanceGiven = !showFinanceGiven }
                                .padding(5.dp)
                                .testTag("toggle_finance_given_button")
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    CurrencyText(
                        text = if (showFinanceGiven) FinanceCalculator.formatInr(dashboard.totalFinanceGiven) else "₹ ••••••",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (showFinanceGiven) {
                            instalmentTotalsLabel(dashboard.weeklyInstalmentTotal, dashboard.monthlyInstalmentTotal)
                        } else "Tap eye to view",
                        style = MaterialTheme.typography.bodySmall,
                        color = DualEmeraldText,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Quick Actions Row (Sleek & Compact)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onQuickAddCustomer,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("quick_add_customer_button"),
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(1.dp, DualBlueBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = DualBlueSoft,
                        contentColor = DualBlueText
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add Customer",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = { onQuickCollectPayment(null) },
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("quick_collect_payment_button"),
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DualEmerald,
                        contentColor = PureWhite
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddCard,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Collect",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Upcoming Disbursements (finance planned with a future given date)
        item {
            SectionHeader(
                title = "Upcoming Disbursements",
                subtitle = if (dashboard.plannedDisbursements.isEmpty()) {
                    "Plan money to give next week"
                } else {
                    "${dashboard.plannedDisbursements.size} planned • ${FinanceCalculator.formatInr(dashboard.plannedTotal)} cash needed"
                },
                actionLabel = "Plan",
                onActionClick = onPlanFinance
            )
        }
        if (dashboard.plannedDisbursements.isEmpty()) {
            item {
                OutlinedButton(
                    onClick = onPlanFinance,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("plan_finance_button"),
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(1.dp, DualBlueBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = DualBlueSoft,
                        contentColor = DualBlueText
                    )
                ) {
                    Icon(Icons.Rounded.EventAvailable, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Plan Finance for Next Week", style = MaterialTheme.typography.labelMedium)
                }
            }
        } else {
            items(dashboard.plannedDisbursements, key = { "planned_${it.account.id}" }) { planned ->
                PlannedDisbursementRow(
                    planned = planned,
                    todayEpoch = todayEpoch,
                    onClick = { onOpenCustomerDetail(planned.customer.id) }
                )
            }
        }

        // Today's Priority Agenda Preview
        item {
            SectionHeader(
                title = "Today's Agenda",
                subtitle = "${todayDay.fullLabel} • ${todayAgendaItems.size} scheduled",
                actionLabel = "View All",
                onActionClick = onNavigateToAgendaToday
            )
        }

        if (todayAgendaItems.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CalendarToday,
                    title = "No collections scheduled today",
                    message = "Add a customer account for ${todayDay.fullLabel} or check other days in Agenda."
                )
            }
        } else {
            items(todayAgendaItems, key = { it.account.id }) { item ->
                HomeAgendaItemRow(
                    item = item,
                    onCardClick = { onOpenCustomerDetail(item.customer.id) },
                    onCollectClick = { onQuickCollectPayment(item.account) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DashboardPeriodSwitcher(
    selectedPeriod: DashboardPeriod,
    onSelectPeriod: (DashboardPeriod) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = DarkSurface,
        border = BorderStroke(1.dp, DarkBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DashboardPeriod.entries.forEach { period ->
                val isSelected = period == selectedPeriod
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) DualBlueSoft else Color.Transparent,
                    border = if (isSelected) BorderStroke(1.dp, DualBlueBorder) else null,
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onSelectPeriod(period) }
                        .testTag("dashboard_tab_${period.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = period.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) DualBlueText else TextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricItem(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            maxLines = 1,
            softWrap = false
        )
        Spacer(modifier = Modifier.height(2.dp))
        CurrencyText(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = valueColor
        )
    }
}

@Composable
private fun HomeAgendaItemRow(
    item: AgendaAccountItem,
    onCardClick: () -> Unit,
    onCollectClick: () -> Unit
) {
    FintechCard(
        onClick = onCardClick,
        contentPadding = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_agenda_card_${item.account.accountCode}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CustomerAvatar(
                initials = item.customer.initials,
                isAccent = item.status == PaymentStatus.PAID
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.customer.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusBadge(status = item.status)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${item.account.accountCode} • ${item.account.label} • ${item.customer.placeArea}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            item.status == PaymentStatus.PAID -> "Weekly Settled"
                            item.paidThisWeek > 0L -> "Paid ${FinanceCalculator.formatInr(item.paidThisWeek)} • Due ${FinanceCalculator.formatInr(item.remainingThisWeek)}"
                            else -> "Due ${FinanceCalculator.formatInr(item.remainingThisWeek)} / ${FinanceCalculator.formatInr(item.account.weeklyAmount)}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.status == PaymentStatus.PAID) DualEmeraldText else TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    if (item.status != PaymentStatus.PAID) {
                        Button(
                            onClick = onCollectClick,
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DualEmerald,
                                contentColor = PureWhite
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("home_collect_${item.account.id}")
                        ) {
                            Text(
                                text = "Collect",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Paid",
                                tint = DualEmeraldText,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Details",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextMuted,
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlannedDisbursementRow(
    planned: PlannedDisbursement,
    todayEpoch: Long,
    onClick: () -> Unit
) {
    val daysAway = planned.account.startDateEpochDay - todayEpoch
    val whenLabel = when (daysAway) {
        1L -> "Tomorrow"
        else -> "In $daysAway days"
    }
    FintechCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("planned_disbursement_${planned.account.id}"),
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DualBlueSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.EventAvailable,
                    contentDescription = null,
                    tint = DualBlueText,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = planned.customer.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${DateHelper.formatDayHeaderDate(planned.account.startDateEpochDay)} • $whenLabel • " +
                        "collect ${CollectionDay.fromDayNumber(planned.account.collectionDayNumber).shortLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                CurrencyText(
                    text = FinanceCalculator.formatInr(planned.account.principalAmount),
                    style = MaterialTheme.typography.titleSmall,
                    color = DualBlueText
                )
                Text(
                    text = planned.account.instalmentLabel(),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1
                )
            }
        }
    }
}
