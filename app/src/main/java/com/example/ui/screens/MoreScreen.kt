package com.example.ui.screens

import com.example.ui.components.rememberCsvExporter
import com.example.domain.ReportExporter
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Download
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AgentProfileEntity
import com.example.data.repository.BackupPreview
import com.example.domain.DateHelper
import com.example.domain.FinanceCalculator
import com.example.domain.PaymentMethod
import com.example.ui.WeeklyCollectUiState
import com.example.ui.components.CurrencyText
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.DriveBackupActions
import com.example.ui.components.DriveBackupCard
import com.example.ui.components.AgentMoneySummary
import com.example.domain.MoneyInMarket
import com.example.ui.components.GoogleAccountCard
import com.example.ui.components.FintechCard
import com.example.ui.components.GroupedCollectionBarChart
import com.example.ui.components.MethodSplitSection
import com.example.ui.components.SectionHeader
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.DualBlue
import com.example.ui.theme.DualBlueBorder
import com.example.ui.theme.DualBlueSoft
import com.example.ui.theme.DualBlueText
import com.example.ui.theme.DualEmerald
import com.example.ui.theme.DualEmeraldBorder
import com.example.ui.theme.DualEmeraldSoft
import com.example.ui.theme.DualEmeraldText
import com.example.ui.theme.HeroGradStart
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusOverdueBg
import com.example.ui.theme.StatusOverdueBorder
import com.example.ui.theme.StatusOverdueText
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

enum class MoreSection {
    HUB,
    MONTHLY_REPORT,
    SETTINGS,
    BACKUP,
    PROFILE
}

@Composable
fun MoreScreen(
    uiState: WeeklyCollectUiState,
    onShiftReportMonth: (Int) -> Unit,
    onUpdateProfileAndSettings: (AgentProfileEntity) -> Unit,
    onGenerateBackupJson: suspend () -> String,
    onInspectBackupJson: (String) -> BackupPreview?,
    onRestoreBackupJson: (String) -> Unit,
    onSaveLocalSnapshot: () -> Unit,
    onRestoreLocalSnapshot: () -> Unit,
    onResetSampleData: () -> Unit,
    onNotify: (String) -> Unit,
    driveBackupActions: DriveBackupActions,
    requestedSection: MoreSection? = null,
    onConsumeRequestedSection: () -> Unit = {},
    hubResetTrigger: Int = 0,
    modifier: Modifier = Modifier
) {
    var activeSection by rememberSaveable { mutableStateOf(MoreSection.HUB) }

    LaunchedEffect(requestedSection) {
        if (requestedSection != null) {
            activeSection = requestedSection
            onConsumeRequestedSection()
        }
    }

    LaunchedEffect(hubResetTrigger) {
        if (hubResetTrigger > 0) {
            activeSection = MoreSection.HUB
        }
    }

    if (activeSection != MoreSection.HUB) {
        BackHandler { activeSection = MoreSection.HUB }
    }

    when (activeSection) {
        MoreSection.HUB -> MoreHubView(
            uiState = uiState,
            onSelectSection = { activeSection = it },
            driveBackupActions = driveBackupActions,
            onNotify = onNotify,
            modifier = modifier
        )
        MoreSection.MONTHLY_REPORT -> MonthlyReportSubView(
            uiState = uiState,
            onShiftMonth = onShiftReportMonth,
            onNotify = onNotify,
            onBack = { activeSection = MoreSection.HUB },
            modifier = modifier
        )
        MoreSection.SETTINGS -> SettingsSubView(
            profile = uiState.agentProfile,
            onSave = onUpdateProfileAndSettings,
            onBack = { activeSection = MoreSection.HUB },
            modifier = modifier
        )
        MoreSection.BACKUP -> BackupSubView(
            uiState = uiState,
            onGenerateBackupJson = onGenerateBackupJson,
            onInspectBackupJson = onInspectBackupJson,
            onRestoreBackupJson = onRestoreBackupJson,
            onSaveLocalSnapshot = onSaveLocalSnapshot,
            onRestoreLocalSnapshot = onRestoreLocalSnapshot,
            onResetSampleData = onResetSampleData,
            onNotify = onNotify,
            driveBackupActions = driveBackupActions,
            onBack = { activeSection = MoreSection.HUB },
            modifier = modifier
        )
        MoreSection.PROFILE -> ProfileSubView(
            uiState = uiState,
            onSave = onUpdateProfileAndSettings,
            onBack = { activeSection = MoreSection.HUB },
            modifier = modifier
        )
    }
}

@Composable
private fun MoreHubView(
    uiState: WeeklyCollectUiState,
    onSelectSection: (MoreSection) -> Unit,
    driveBackupActions: DriveBackupActions,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = uiState.agentProfile
    val initials = profile.agentName
        .split(" ")
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .take(2)
        .joinToString("")

    Column(modifier = modifier.fillMaxSize()) {
        Surface(color = DarkSurface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = "More",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "Reports, settings, backup & profile",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        HorizontalDivider(color = DarkBorder)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FintechCard(
                    onClick = { onSelectSection(MoreSection.PROFILE) },
                    containerColor = HeroGradStart,
                    borderColor = DualBlueBorder,
                    contentPadding = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("more_profile_banner")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CustomerAvatar(
                            initials = initials,
                            size = 50.dp,
                            isAccent = true
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.agentName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOf(profile.agentCode, profile.branchArea).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = DualBlueText,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open Profile",
                            tint = DualBlueText
                        )
                    }
                }
            }

            // Who is signed in, and Sign out (to stop using this phone or switch Google account)
            item {
                GoogleAccountCard(
                    state = uiState.cloudBackup,
                    actions = driveBackupActions,
                    onNotify = onNotify
                )
            }

            item {
                MoreMenuCard(
                    icon = Icons.Rounded.Assessment,
                    iconBg = DualEmeraldSoft,
                    iconTint = DualEmeraldText,
                    title = "Monthly Report",
                    subtitle = "${uiState.monthlyReport.monthLabel} • ${uiState.monthlyReport.collectionRatePercent}% rate",
                    testTag = "more_monthly_report",
                    onClick = { onSelectSection(MoreSection.MONTHLY_REPORT) }
                )
            }

            item {
                MoreMenuCard(
                    icon = Icons.Rounded.Settings,
                    iconBg = DualBlueSoft,
                    iconTint = DualBlueText,
                    title = "Settings",
                    subtitle = "₹600 per ₹10,000 rule & defaults",
                    testTag = "more_settings",
                    onClick = { onSelectSection(MoreSection.SETTINGS) }
                )
            }

            item {
                MoreMenuCard(
                    icon = Icons.Rounded.Backup,
                    iconBg = DualEmeraldSoft,
                    iconTint = DualEmeraldText,
                    title = "Backup & Restore",
                    subtitle = "Google Drive, JSON & snapshots",
                    testTag = "more_backup",
                    onClick = { onSelectSection(MoreSection.BACKUP) }
                )
            }

            item {
                MoreMenuCard(
                    icon = Icons.Rounded.Person,
                    iconBg = DualBlueSoft,
                    iconTint = DualBlueText,
                    title = "Profile",
                    subtitle = "Agent identity & portfolio stats",
                    testTag = "more_profile",
                    onClick = { onSelectSection(MoreSection.PROFILE) }
                )
            }
        }
    }
}

@Composable
private fun MoreMenuCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    FintechCard(
        onClick = onClick,
        contentPadding = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = TextMuted
            )
        }
    }
}

@Composable
private fun SubViewTopBar(
    title: String,
    onBack: () -> Unit
) {
    Surface(color = DarkSurface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("more_subview_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    HorizontalDivider(color = DarkBorder)
}

@Composable
private fun MonthlyReportSubView(
    uiState: WeeklyCollectUiState,
    onShiftMonth: (Int) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val report = uiState.monthlyReport
    Column(modifier = modifier.fillMaxSize()) {
        SubViewTopBar(title = "Monthly Report", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                FintechCard(contentPadding = 10.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onShiftMonth(-1) }) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month", tint = DualBlueText)
                        }
                        Text(
                            text = report.monthLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                        IconButton(
                            onClick = { onShiftMonth(1) },
                            enabled = uiState.reportMonthOffset < 0
                        ) {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = "Next month",
                                tint = if (uiState.reportMonthOffset < 0) DualBlueText else TextMuted.copy(alpha = 0.35f)
                            )
                        }
                    }
                }
            }

            item {
                ReportExportCard(uiState = uiState, monthLabel = report.monthLabel, onNotify = onNotify)
            }

            item {
                FintechCard(contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Collected in ${report.monthLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextMuted,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            CurrencyText(
                                text = FinanceCalculator.formatInr(report.totalCollected),
                                style = MaterialTheme.typography.headlineMedium,
                                color = DualEmeraldText
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = DualEmeraldSoft,
                            border = BorderStroke(1.dp, DualEmeraldBorder)
                        ) {
                            Text(
                                text = "${report.collectionRatePercent}% Rate",
                                style = MaterialTheme.typography.labelMedium,
                                color = DualEmeraldText,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (report.collectionRatePercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                        color = DualEmerald,
                        trackColor = DarkSurfaceElevated,
                        strokeCap = StrokeCap.Round
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(DarkSurfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Expected", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                            CurrencyText(
                                text = FinanceCalculator.formatInr(report.totalExpected),
                                style = MaterialTheme.typography.titleSmall,
                                color = DualBlueText
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Collected", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                            CurrencyText(
                                text = FinanceCalculator.formatInr(report.totalCollected),
                                style = MaterialTheme.typography.titleSmall,
                                color = DualEmeraldText
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pending", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                            CurrencyText(
                                text = FinanceCalculator.formatInr(report.totalPending),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (report.totalPending > 0L) StatusOverdueText else TextMuted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${report.transactionCount} transaction(s) recorded",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            item {
                GroupedCollectionBarChart(
                    title = "Weekly Breakdown",
                    subtitle = "${report.monthLabel} expected vs collected",
                    points = report.weeklyChartPoints,
                    chartTestTag = "monthly_report_chart"
                )
            }

            if (report.overdueAccountsCount > 0) {
                item {
                    FintechCard(
                        containerColor = StatusOverdueBg,
                        borderColor = StatusOverdueBorder,
                        contentPadding = 14.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Overdue",
                                tint = StatusOverdueText
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${report.overdueAccountsCount} Overdue Account(s)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StatusOverdueText,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = "Overdue balance: ${FinanceCalculator.formatInr(report.overdueAmount)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusOverdueText,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item {
                FintechCard(contentPadding = 16.dp) {
                    MethodSplitSection(
                        title = "By Payment Method",
                        breakdown = report.methodBreakdown
                    )
                }
            }

            item {
                FintechCard(contentPadding = 16.dp) {
                    SectionHeader(
                        title = "Collection by Area",
                        subtitle = "Geographic split for ${report.monthLabel}"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (report.areaBreakdown.isEmpty()) {
                        Text(
                            text = "No payments recorded in ${report.monthLabel}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            report.areaBreakdown.forEach { area ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = area.area,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${area.customerCount} customer(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    CurrencyText(
                                        text = FinanceCalculator.formatInr(area.amount),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = DualEmeraldText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSubView(
    profile: AgentProfileEntity,
    onSave: (AgentProfileEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var defaultWeeks by remember(profile) { mutableIntStateOf(profile.defaultWeeks) }
    var defaultMethod by remember(profile) {
        mutableStateOf(PaymentMethod.fromLabel(profile.defaultPaymentMethod))
    }
    var maskAadhaar by remember(profile) { mutableStateOf(profile.maskAadhaarInLists) }
    var remindersEnabled by remember(profile) { mutableStateOf(profile.weeklyRemindersEnabled) }

    Column(modifier = modifier.fillMaxSize()) {
        SubViewTopBar(title = "Settings", onBack = onBack)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("more_settings_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                FintechCard(
                    containerColor = DualEmeraldSoft,
                    borderColor = DualEmeraldBorder,
                    contentPadding = 16.dp
                ) {
                    Text(
                        text = "Weekly Finance Calculation Standard",
                        style = MaterialTheme.typography.titleSmall,
                        color = DualEmeraldText,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "• ₹10,000 finance  →  ₹600 weekly\n• ₹20,000 finance  →  ₹1,200 weekly\n• ₹30,000 finance  →  ₹1,800 weekly",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }

            item {
                FintechCard(contentPadding = 16.dp) {
                    Text(
                        text = "Default Finance Duration",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(16, 20, 24, 30).forEach { wks ->
                            FilterChip(
                                selected = defaultWeeks == wks,
                                onClick = { defaultWeeks = wks },
                                label = { Text("$wks wks", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("settings_weeks_$wks"),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = DarkSurfaceElevated,
                                    labelColor = TextSecondary,
                                    selectedContainerColor = DualBlueSoft,
                                    selectedLabelColor = DualBlueText
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Default Payment Method",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaymentMethod.entries.forEach { method ->
                            val methodTag = "settings_method_${method.label.lowercase().replace(" ", "_")}"
                            FilterChip(
                                selected = defaultMethod == method,
                                onClick = { defaultMethod = method },
                                label = {
                                    Text(
                                        text = method.shortLabel,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(methodTag),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = DarkSurfaceElevated,
                                    labelColor = TextSecondary,
                                    selectedContainerColor = DualEmeraldSoft,
                                    selectedLabelColor = DualEmeraldText
                                )
                            )
                        }
                    }
                }
            }

            item {
                FintechCard(contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Mask Aadhaar in Customer List",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Show XXXX XXXX 1234 in directory",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = maskAadhaar,
                            onCheckedChange = { maskAadhaar = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = DualEmerald
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = DarkBorder)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Agenda Highlights",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Prioritize due & overdue on Home",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = remindersEnabled,
                            onCheckedChange = { remindersEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = DualEmerald
                            )
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        onSave(
                            profile.copy(
                                defaultWeeks = defaultWeeks,
                                defaultPaymentMethod = defaultMethod.label,
                                maskAadhaarInLists = maskAadhaar,
                                weeklyRemindersEnabled = remindersEnabled
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("save_settings_button"),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DualBlue,
                        contentColor = PureWhite
                    )
                ) {
                    Text(
                        text = "Save Settings",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackupSubView(
    uiState: WeeklyCollectUiState,
    onGenerateBackupJson: suspend () -> String,
    onInspectBackupJson: (String) -> BackupPreview?,
    onRestoreBackupJson: (String) -> Unit,
    onSaveLocalSnapshot: () -> Unit,
    onRestoreLocalSnapshot: () -> Unit,
    onResetSampleData: () -> Unit,
    onNotify: (String) -> Unit,
    driveBackupActions: DriveBackupActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showResetDialog by remember { mutableStateOf(false) }
    var showSnapshotRestoreDialog by remember { mutableStateOf(false) }
    var previewJsonText by remember { mutableStateOf<String?>(null) }
    var showPasteRestoreDialog by remember { mutableStateOf(false) }
    var pastedJsonInput by remember { mutableStateOf("") }
    var pendingFileRestoreJson by remember { mutableStateOf<String?>(null) }
    var pendingFilePreview by remember { mutableStateOf<BackupPreview?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = onGenerateBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray())
                    }
                }.onSuccess {
                    onNotify("Backup JSON exported")
                }.onFailure {
                    onNotify("Could not export backup")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) {
                    val preview = onInspectBackupJson(text)
                    if (preview != null) {
                        pendingFilePreview = preview
                        pendingFileRestoreJson = text
                    } else {
                        onNotify("Invalid WeeklyCollect JSON backup file")
                    }
                }
            }.onFailure {
                onNotify("Could not read backup file")
            }
        }
    }

    if (showSnapshotRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showSnapshotRestoreDialog = false },
            containerColor = DarkSurface,
            title = { Text("Restore Local Snapshot?", color = TextPrimary) },
            text = {
                Text(
                    text = "This will replace current customers, finance accounts, and payments with your saved local snapshot.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSnapshotRestoreDialog = false
                        onRestoreLocalSnapshot()
                    },
                    modifier = Modifier.testTag("confirm_restore_snapshot_button")
                ) {
                    Text("Restore", color = DualEmeraldText, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSnapshotRestoreDialog = false }) {
                    Text("Cancel", color = TextMuted, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    if (pendingFileRestoreJson != null && pendingFilePreview != null) {
        val preview = pendingFilePreview!!
        AlertDialog(
            onDismissRequest = {
                pendingFileRestoreJson = null
                pendingFilePreview = null
            },
            containerColor = DarkSurface,
            title = { Text("Restore Imported JSON?", color = TextPrimary) },
            text = {
                Text(
                    text = "Found ${preview.customerCount} customer(s), ${preview.accountCount} account(s), and ${preview.paymentCount} payment(s). Replace current local data?",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val json = pendingFileRestoreJson!!
                        pendingFileRestoreJson = null
                        pendingFilePreview = null
                        onRestoreBackupJson(json)
                    }
                ) {
                    Text("Restore Backup", color = DualEmeraldText, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingFileRestoreJson = null
                        pendingFilePreview = null
                    }
                ) { Text("Cancel", color = TextMuted, maxLines = 1, softWrap = false) }
            }
        )
    }

    if (previewJsonText != null) {
        val jsonContent = previewJsonText!!
        AlertDialog(
            onDismissRequest = { previewJsonText = null },
            containerColor = DarkSurface,
            title = {
                Text(
                    text = "JSON Backup Preview",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${uiState.customers.size} customers • ${uiState.dashboard.activeAccountsCount} active • ${uiState.payments.size} payments",
                        style = MaterialTheme.typography.labelMedium,
                        color = DualEmeraldText,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = DarkSurfaceElevated,
                        border = BorderStroke(1.dp, DarkBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                    ) {
                        Text(
                            text = jsonContent,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = TextSecondary,
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("WeeklyCollect Backup JSON", jsonContent))
                        onNotify("Backup JSON copied to clipboard")
                        previewJsonText = null
                    },
                    modifier = Modifier.testTag("copy_json_backup_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = DualEmeraldText)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy JSON", color = DualEmeraldText, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { previewJsonText = null }) {
                    Text("Close", color = TextMuted, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    if (showPasteRestoreDialog) {
        val parsedPreview = remember(pastedJsonInput) {
            if (pastedJsonInput.isBlank()) null else onInspectBackupJson(pastedJsonInput)
        }
        val pasteSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPasteRestoreDialog = false },
            sheetState = pasteSheetState,
            containerColor = DarkSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Restore from JSON",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "Paste a WeeklyCollect backup JSON payload below to restore all records.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = pastedJsonInput,
                    onValueChange = { pastedJsonInput = it },
                    placeholder = { Text("{\"app\": \"WeeklyCollect\", ...}") },
                    singleLine = false,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = DarkSurfaceElevated,
                        unfocusedContainerColor = DarkSurfaceElevated,
                        focusedBorderColor = DualBlue,
                        unfocusedBorderColor = DarkBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(136.dp)
                        .testTag("paste_json_input"),
                    shape = RoundedCornerShape(10.dp)
                )
                if (pastedJsonInput.isNotBlank()) {
                    Text(
                        text = if (parsedPreview != null) {
                            "Valid: ${parsedPreview.customerCount} customers • ${parsedPreview.accountCount} accounts • ${parsedPreview.paymentCount} payments"
                        } else {
                            "Invalid WeeklyCollect JSON format"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (parsedPreview != null) DualEmeraldText else StatusOverdueText,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showPasteRestoreDialog = false },
                        border = BorderStroke(1.dp, DarkBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Cancel", color = TextMuted, maxLines = 1, softWrap = false)
                    }
                    Button(
                        enabled = parsedPreview != null,
                        onClick = {
                            onRestoreBackupJson(pastedJsonInput)
                            pastedJsonInput = ""
                            showPasteRestoreDialog = false
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("confirm_paste_restore_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DualEmerald,
                            contentColor = PureWhite
                        )
                    ) {
                        Text("Restore", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = DarkSurface,
            title = { Text("Reset to Sample Data?", color = TextPrimary) },
            text = {
                Text(
                    text = "This will replace current local records with the 10 sample customers, 14 finance accounts, and sample payments.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetSampleData()
                    },
                    modifier = Modifier.testTag("confirm_reset_sample_data_button")
                ) {
                    Text("Reset Data", color = StatusOverdueText, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = TextMuted, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    val lastBackupText = if (uiState.agentProfile.lastBackupMillis > 0L) {
        val epochDay = DateHelper.millisToEpochDay(uiState.agentProfile.lastBackupMillis)
        "${DateHelper.formatFullDate(epochDay)} • ${DateHelper.formatTime(uiState.agentProfile.lastBackupMillis)}"
    } else {
        "Not backed up yet"
    }

    Column(modifier = modifier.fillMaxSize()) {
        SubViewTopBar(title = "Backup & Restore", onBack = onBack)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("more_backup_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                FintechCard(contentPadding = 16.dp) {
                    Text(
                        text = "Local Storage Summary",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${uiState.customers.size} Customers • ${uiState.dashboard.activeAccountsCount} Accounts • ${uiState.payments.size} Payments",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Auto-saved in local SQLite database.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Last backup: $lastBackupText",
                        style = MaterialTheme.typography.bodySmall,
                        color = DualEmeraldText,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            item {
                DriveBackupCard(
                    state = uiState.cloudBackup,
                    actions = driveBackupActions,
                    onNotify = onNotify
                )
            }

            item {
                FintechCard(contentPadding = 16.dp) {
                    SectionHeader(
                        title = "Quick Local Snapshot",
                        subtitle = "Save inside app private storage"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onSaveLocalSnapshot,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("save_snapshot_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DualBlue,
                                contentColor = PureWhite
                            )
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Save Snapshot",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { showSnapshotRestoreDialog = true },
                            enabled = uiState.hasLocalSnapshot,
                            border = BorderStroke(1.dp, DarkBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("restore_snapshot_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp), tint = DualBlueText)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Restore",
                                style = MaterialTheme.typography.labelMedium,
                                color = DualBlueText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            item {
                FintechCard(contentPadding = 16.dp) {
                    SectionHeader(
                        title = "JSON Backup & Restore",
                        subtitle = "Export, import or copy/paste JSON"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                exportLauncher.launch("weeklycollect_backup.json")
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("export_json_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DualEmerald,
                                contentColor = PureWhite
                            )
                        ) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Export JSON",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                importLauncher.launch(arrayOf("application/json", "*/*"))
                            },
                            border = BorderStroke(1.dp, DarkBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("import_json_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp), tint = DualBlueText)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Import JSON",
                                style = MaterialTheme.typography.labelMedium,
                                color = DualBlueText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    previewJsonText = onGenerateBackupJson()
                                }
                            },
                            border = BorderStroke(1.dp, DarkBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("preview_json_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp), tint = DualBlueText)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "View / Copy",
                                style = MaterialTheme.typography.labelMedium,
                                color = DualBlueText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                pastedJsonInput = ""
                                showPasteRestoreDialog = true
                            },
                            border = BorderStroke(1.dp, DarkBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("paste_json_restore_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp), tint = DualBlueText)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Paste JSON",
                                style = MaterialTheme.typography.labelMedium,
                                color = DualBlueText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Demo data is never mixed with a Google account: only offered when signed out
            if (!uiState.cloudBackup.settings.isSignedIn) item {
                OutlinedButton(
                    onClick = { showResetDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .testTag("reset_sample_data_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StatusOverdueBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = StatusOverdueBg,
                        contentColor = StatusOverdueText
                    )
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Reset to Sample Data",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileSubView(
    uiState: WeeklyCollectUiState,
    onSave: (AgentProfileEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = uiState.agentProfile
    var agentName by remember(profile) { mutableStateOf(profile.agentName) }
    var agentCode by remember(profile) { mutableStateOf(profile.agentCode) }
    var phone by remember(profile) { mutableStateOf(profile.phoneNumber) }
    var branchArea by remember(profile) { mutableStateOf(profile.branchArea) }

    val darkFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = DarkSurfaceElevated,
        unfocusedContainerColor = DarkSurfaceElevated,
        focusedBorderColor = DualBlue,
        unfocusedBorderColor = DarkBorder,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
    )

    Column(modifier = modifier.fillMaxSize()) {
        SubViewTopBar(title = "Agent Profile", onBack = onBack)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("more_profile_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                FintechCard(contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val initials = agentName.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("")
                        CustomerAvatar(initials = initials, size = 54.dp, isAccent = true)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = agentName.ifBlank { "Agent" },
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOf(agentCode, branchArea).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = DualEmeraldText,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = DarkSurfaceElevated,
                        border = BorderStroke(1.dp, DarkBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Customers", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                                CurrencyText(
                                    text = uiState.dashboard.totalCustomers.toString(),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Running loans", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                                CurrencyText(
                                    text = uiState.dashboard.moneyInMarket.runningLoans.toString(),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = DualBlueText
                                )
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text("Completed", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                                CurrencyText(
                                    text = uiState.dashboard.moneyInMarket.completedLoans.toString(),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = DualEmeraldText
                                )
                            }
                        }
                    }
                }
            }

            // Money given, to be returned and profit (detailed; amounts hidden until the eye is tapped)
            item {
                val today = DateHelper.todayEpochDay()
                val byArea = remember(uiState.customers) { MoneyInMarket.byArea(uiState.customers, today) }
                AgentMoneySummary(money = uiState.dashboard.moneyInMarket, byArea = byArea)
            }

            item {
                FintechCard(contentPadding = 16.dp) {
                    SectionHeader(title = "Edit Profile Details")
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = agentName,
                            onValueChange = { agentName = it },
                            label = { Text("Agent Name", maxLines = 1, softWrap = false) },
                            singleLine = true,
                            colors = darkFieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_name_input"),
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = agentCode,
                            onValueChange = { agentCode = it },
                            label = { Text("Agent ID", maxLines = 1, softWrap = false) },
                            singleLine = true,
                            colors = darkFieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_code_input"),
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { input -> phone = input.filter { it.isDigit() }.take(10) },
                            label = { Text("Phone Number", maxLines = 1, softWrap = false) },
                            singleLine = true,
                            colors = darkFieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_phone_input"),
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = branchArea,
                            onValueChange = { branchArea = it },
                            label = { Text("Assigned Area / Branch", maxLines = 1, softWrap = false) },
                            singleLine = true,
                            colors = darkFieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_branch_input"),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Button(
                            onClick = {
                                onSave(
                                    profile.copy(
                                        agentName = agentName.trim().ifBlank { AgentProfileEntity.DEFAULT_AGENT_NAME },
                                        agentCode = agentCode.trim().ifBlank { "WC-AGT-042" },
                                        phoneNumber = phone,
                                        branchArea = branchArea.trim()
                                    )
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .testTag("save_profile_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DualBlue,
                                contentColor = PureWhite
                            )
                        ) {
                            Text(
                                text = "Save Profile",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Download customer-wise weekly / monthly reports as CSV (opens in Excel / Google Sheets). */
@Composable
private fun ReportExportCard(
    uiState: WeeklyCollectUiState,
    monthLabel: String,
    onNotify: (String) -> Unit
) {
    val exporter = rememberCsvExporter(onNotify)

    val today = DateHelper.todayEpochDay()
    val weekStart = DateHelper.currentWeekStartEpochDay()
    val weekEnd = weekStart + 6L
    val (monthStart, monthEnd) = DateHelper.monthEpochBounds(uiState.reportMonthOffset)

    fun weeklyCsv() = ReportExporter.periodReportCsv(
        uiState.customers, "Weekly Report", weekStart, weekEnd, today
    )
    fun monthlyCsv() = ReportExporter.periodReportCsv(
        uiState.customers, "Monthly Report $monthLabel", monthStart, monthEnd, today
    )
    val weeklyName = "WeeklyCollect_Week_${DateHelper.formatShortDate(weekStart).replace(' ', '-')}.csv"
    val monthlyName = "WeeklyCollect_${monthLabel.replace(' ', '_')}.csv"
    fun ledgerCsv() = ReportExporter.customerLedgerCsv(uiState.customers, today)
    val ledgerName = "WeeklyCollect_Customer_Ledger_${DateHelper.formatShortDate(today).replace(' ', '-')}.csv"

    FintechCard(contentPadding = 14.dp) {
        Text(
            text = "Download Customer Reports",
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Village-wise paid, pending & remaining, plus a week-by-week customer ledger (CSV for Excel)",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )
        Spacer(modifier = Modifier.height(10.dp))
        listOf(
            Triple("This Week (${DateHelper.formatShortDate(weekStart)} – ${DateHelper.formatShortDate(weekEnd)})", weeklyName, ::weeklyCsv),
            Triple(monthLabel, monthlyName, ::monthlyCsv),
            Triple("All Customers – Week-wise Ledger", ledgerName, ::ledgerCsv)
        ).forEachIndexed { index, (label, fileName, build) ->
            if (index > 0) Spacer(modifier = Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = DualBlueText)
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { exporter.download(fileName, build()) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DualBlueBorder),
                    modifier = Modifier
                        .weight(1f)
                        .testTag(listOf("download_weekly_report", "download_monthly_report", "download_customer_ledger")[index])
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = DualBlueText, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download", color = DualBlueText, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { exporter.share(fileName, build()) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DualEmeraldBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = DualEmeraldText, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share", color = DualEmeraldText, maxLines = 1)
                }
            }
        }
    }
}
