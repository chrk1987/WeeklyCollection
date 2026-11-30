package com.example.ui.screens

import com.example.domain.paymentFrequency
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FinanceAccountEntity
import com.example.domain.AgendaAccountItem
import com.example.domain.CollectionDay
import com.example.domain.DateHelper
import com.example.domain.FinanceCalculator
import com.example.domain.PaymentStatus
import com.example.ui.WeeklyCollectUiState
import com.example.ui.components.CurrencyText
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.DualBlue
import com.example.ui.theme.DualBlueSoft
import com.example.ui.theme.DualBlueText
import com.example.ui.theme.DualEmerald
import com.example.ui.theme.DualEmeraldBorder
import com.example.ui.theme.DualEmeraldSoft
import com.example.ui.theme.DualEmeraldText
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusOverdueText
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AgendaScreen(
    uiState: WeeklyCollectUiState,
    onSelectDay: (CollectionDay) -> Unit,
    onSelectStatusFilter: (PaymentStatus?) -> Unit,
    onCollectPayment: (FinanceAccountEntity?) -> Unit,
    onOpenCustomerDetail: (Long) -> Unit,
    onShiftWeek: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val selectedDay = uiState.selectedAgendaDay
    val todayDay = DateHelper.todayCollectionDay()
    val weekOffset = uiState.agendaWeekOffset
    val isThisWeek = weekOffset == 0
    val weekStart = uiState.agendaWeekStart
    val dayEpoch = weekStart + (selectedDay.dayNumber - 1)

    val dayItemsAll = uiState.agendaWeekItems
        .filter { it.account.isActive && it.dueEpochDay == dayEpoch }
        .sortedBy {
            when (it.status) {
                PaymentStatus.OVERDUE -> 0
                PaymentStatus.PARTIAL -> 1
                PaymentStatus.PENDING -> 2
                PaymentStatus.UPCOMING -> 3
                PaymentStatus.PAID -> 4
            }
        }

    val filteredItems = if (uiState.agendaStatusFilter == null) {
        dayItemsAll
    } else {
        dayItemsAll.filter { it.status == uiState.agendaStatusFilter }
    }

    val dayExpected = dayItemsAll.sumOf { it.account.weeklyAmount }
    val dayCollected = dayItemsAll.sumOf { it.paidThisWeek }
    val dayRemaining = dayItemsAll.sumOf { it.remainingThisWeek }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(color = DarkSurface, shadowElevation = 0.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Weekly Agenda",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${selectedDay.fullLabel} • ${DateHelper.formatFullDate(dayEpoch)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    if (selectedDay != todayDay || !isThisWeek) {
                        OutlinedButton(
                            onClick = {
                                onShiftWeek(0)
                                onSelectDay(todayDay)
                            },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, DarkBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("agenda_jump_today_button")
                        ) {
                            Text(
                                text = "Jump to Today",
                                style = MaterialTheme.typography.labelMedium,
                                color = DualBlueText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = DualEmeraldSoft,
                            border = BorderStroke(1.dp, DualEmeraldBorder)
                        ) {
                            Text(
                                text = "Today",
                                style = MaterialTheme.typography.labelMedium,
                                color = DualEmeraldText,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                WeekSwitcher(
                    weekOffset = weekOffset,
                    weekStart = weekStart,
                    onShiftWeek = onShiftWeek
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CollectionDay.entries.forEach { day ->
                        val isSelected = day == selectedDay
                        val isToday = isThisWeek && day == todayDay
                        val count = uiState.agendaWeekDayCounts[day] ?: 0
                        DayTabPill(
                            day = day,
                            dateLabel = DateHelper.formatShortDate(weekStart + (day.dayNumber - 1)),
                            count = count,
                            isSelected = isSelected,
                            isToday = isToday,
                            onClick = { onSelectDay(day) }
                        )
                    }
                }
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
                    containerColor = DarkSurface,
                    contentPadding = 16.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedDay.fullLabel} Target",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextMuted,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            CurrencyText(
                                text = FinanceCalculator.formatInr(dayExpected),
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Collected",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                CurrencyText(
                                    text = FinanceCalculator.formatInr(dayCollected),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = DualEmeraldText
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Pending",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                CurrencyText(
                                    text = FinanceCalculator.formatInr(dayRemaining),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (dayRemaining > 0L) StatusOverdueText else DualEmeraldText
                                )
                            }
                        }
                    }

                    val dayProgress = if (dayExpected > 0L) {
                        (dayCollected.toFloat() / dayExpected.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { dayProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = DualEmerald,
                        trackColor = DarkSurfaceElevated,
                        strokeCap = StrokeCap.Round
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = uiState.agendaStatusFilter == null,
                            onClick = { onSelectStatusFilter(null) },
                            label = {
                                Text(
                                    text = "All (${dayItemsAll.size})",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = DarkSurfaceElevated,
                                labelColor = TextSecondary,
                                selectedContainerColor = DualBlueSoft,
                                selectedLabelColor = DualBlueText
                            ),
                            modifier = Modifier.testTag("agenda_filter_all")
                        )
                        PaymentStatus.entries.forEach { status ->
                            val cnt = dayItemsAll.count { it.status == status }
                            FilterChip(
                                selected = uiState.agendaStatusFilter == status,
                                onClick = { onSelectStatusFilter(status) },
                                label = {
                                    Text(
                                        text = "${status.label} ($cnt)",
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = DarkSurfaceElevated,
                                    labelColor = TextSecondary,
                                    selectedContainerColor = DualBlueSoft,
                                    selectedLabelColor = DualBlueText
                                ),
                                modifier = Modifier.testTag("agenda_filter_${status.label.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (filteredItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "No accounts for ${selectedDay.fullLabel}",
                        message = if (uiState.agendaStatusFilter != null) {
                            "No ${uiState.agendaStatusFilter.label.lowercase()} collections on ${selectedDay.fullLabel}. Tap 'All' to view every account."
                        } else {
                            "Assign a finance account to ${selectedDay.fullLabel} from Customers to schedule weekly visits."
                        }
                    )
                }
            } else {
                items(filteredItems, key = { it.account.id }) { item ->
                    AgendaAccountCard(
                        item = item,
                        onOpenCustomerDetail = { onOpenCustomerDetail(item.customer.id) },
                        onCollectPayment = { onCollectPayment(item.account) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun DayTabPill(
    day: CollectionDay,
    dateLabel: String,
    count: Int,
    isSelected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit
) {
    val bgColor = when {
        isSelected -> DualBlue
        isToday -> DualEmeraldSoft
        else -> DarkSurfaceElevated
    }
    val textColor = when {
        isSelected -> PureWhite
        isToday -> DualEmeraldText
        else -> TextPrimary
    }
    val border = when {
        isSelected -> BorderStroke(1.dp, DualBlue)
        isToday -> BorderStroke(1.dp, DualEmeraldBorder)
        else -> BorderStroke(1.dp, DarkBorder)
    }

    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("agenda_day_tab_${day.shortLabel.lowercase()}"),
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = border
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = day.shortLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = textColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                if (isToday) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) PureWhite else DualEmeraldText)
                    )
                }
            }
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = "$count due",
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) PureWhite.copy(alpha = 0.85f) else TextMuted,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun AgendaAccountCard(
    item: AgendaAccountItem,
    onOpenCustomerDetail: () -> Unit,
    onCollectPayment: () -> Unit
) {
    FintechCard(
        onClick = onOpenCustomerDetail,
        contentPadding = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("agenda_card_${item.account.accountCode}")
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
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusBadge(status = item.status)
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = DualEmeraldText,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = item.customer.placeArea,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Phone,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = item.customer.phoneNumber,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = DarkSurfaceElevated,
            border = BorderStroke(1.dp, DarkBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${item.account.accountCode} • ${item.account.label}",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${FinanceCalculator.formatInr(item.account.principalAmount)} • ${item.account.paymentFrequency.prefix} ${item.currentWeekNumber}/${item.account.totalWeeks} (${item.weeksPaid} paid)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = item.account.paymentFrequency.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                    CurrencyText(
                        text = FinanceCalculator.formatInr(item.account.weeklyAmount),
                        style = MaterialTheme.typography.titleMedium,
                        color = DualBlueText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Paid: ${FinanceCalculator.formatInr(item.paidThisWeek)}" +
                        (item.lastPaidOnEpochDay?.let { " on ${DateHelper.formatShortDate(it)}" + if (item.paidLate) " (late)" else "" } ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = DualEmeraldText,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.remainingThisWeek > 0L) {
                    Text(
                        text = "Balance: ${FinanceCalculator.formatInr(item.remainingThisWeek)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusOverdueText,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = "Week settled",
                        style = MaterialTheme.typography.bodySmall,
                        color = DualEmeraldText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (item.status != PaymentStatus.PAID) {
                Button(
                    onClick = onCollectPayment,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DualEmerald,
                        contentColor = PureWhite
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("collect_payment_agenda_${item.account.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddCard,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Collect",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onCollectPayment,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DualEmeraldBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = DualEmeraldSoft,
                        contentColor = DualEmeraldText
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("collect_payment_agenda_${item.account.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Add Extra",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/** ‹ This Week › switcher for browsing past (and a few upcoming) agenda weeks. */
@Composable
private fun WeekSwitcher(
    weekOffset: Int,
    weekStart: Long,
    onShiftWeek: (Int) -> Unit
) {
    val label = when {
        weekOffset == 0 -> "This Week"
        weekOffset == -1 -> "Last Week"
        weekOffset == 1 -> "Next Week"
        weekOffset < 0 -> "${-weekOffset} Weeks Ago"
        else -> "In $weekOffset Weeks"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = { onShiftWeek(-1) },
            enabled = weekOffset > -52,
            modifier = Modifier.testTag("agenda_prev_week")
        ) {
            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous week", tint = DualBlueText)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = if (weekOffset == 0) DualEmeraldText else TextPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("agenda_week_label")
            )
            Text(
                text = "${DateHelper.formatShortDate(weekStart)} – ${DateHelper.formatShortDate(weekStart + 6L)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
        IconButton(
            onClick = { onShiftWeek(1) },
            enabled = weekOffset < 4,
            modifier = Modifier.testTag("agenda_next_week")
        ) {
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = "Next week",
                tint = if (weekOffset < 4) DualBlueText else TextMuted
            )
        }
    }
}
