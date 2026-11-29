package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEntity
import com.example.domain.CollectionDay
import com.example.domain.DateHelper
import com.example.domain.FinanceCalculator
import com.example.domain.PaymentMethod
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DualBlueBorder
import com.example.ui.theme.DualBlueSoft
import com.example.ui.theme.DualBlueText
import com.example.ui.theme.DualEmerald
import com.example.ui.theme.DualEmeraldText
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusOverdueText
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * "Given Date" picker row shared by the customer and account forms. Past dates onboard an
 * existing loan; future dates plan a disbursement (shown on Home, not yet in Agenda).
 */
@Composable
internal fun GivenDateChips(
    selectedEpochDay: Long,
    onSelect: (Long) -> Unit,
    onOpenCalendar: () -> Unit,
    calendarTestTag: String
) {
    val todayEpoch = DateHelper.todayEpochDay()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(
            "Today" to todayEpoch,
            "Next Week" to (todayEpoch + 7L),
            "1 Wk Ago" to (todayEpoch - 7L),
            "4 Wks Ago" to (todayEpoch - 28L),
            "8 Wks Ago" to (todayEpoch - 56L)
        ).forEach { (chipLabel, epoch) ->
            FilterChip(
                selected = selectedEpochDay == epoch,
                onClick = { onSelect(epoch) },
                label = { Text(chipLabel, maxLines = 1, softWrap = false) },
                colors = blueFilterChipColors()
            )
        }
        OutlinedButton(
            onClick = onOpenCalendar,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, DarkBorder),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            modifier = Modifier
                .height(34.dp)
                .testTag(calendarTestTag)
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = "Pick given date",
                tint = DualBlueText,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = DateHelper.formatShortDate(selectedEpochDay),
                color = DualBlueText,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * For a customer who already paid some weeks before being added to the app: records one payment
 * per paid week on its collection date. When the given date is in the future, shows the
 * planned-disbursement note instead.
 */
@Composable
internal fun WeeksAlreadyPaidSection(
    givenEpochDay: Long,
    collectionDay: CollectionDay,
    totalWeeks: Int,
    weeklyAmount: Long,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    weeksPaid: Int,
    onWeeksPaidChange: (Int) -> Unit,
    method: PaymentMethod,
    onMethodChange: (PaymentMethod) -> Unit,
    switchTestTag: String
) {
    val todayEpoch = DateHelper.todayEpochDay()
    val firstDue = DateHelper.firstDueEpochDay(givenEpochDay, collectionDay.dayNumber)

    if (givenEpochDay > todayEpoch) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = DualBlueSoft,
            border = BorderStroke(1.dp, DualBlueBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.EventAvailable,
                    contentDescription = null,
                    tint = DualBlueText,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Planned disbursement",
                        style = MaterialTheme.typography.labelLarge,
                        color = DualBlueText,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Give on ${DateHelper.formatFullDate(givenEpochDay)}. Shown under Upcoming " +
                            "Disbursements on Home; first collection ${DateHelper.formatDayHeaderDate(firstDue)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
        return
    }

    val dueSoFar = DateHelper.dueWeeksThrough(givenEpochDay, collectionDay.dayNumber, totalWeeks, todayEpoch)
    val effectiveWeeks = weeksPaid.coerceIn(0, dueSoFar)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = DarkSurface,
        border = BorderStroke(1.dp, DarkBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Already paid some weeks?",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (dueSoFar > 0) {
                            "$dueSoFar week(s) due so far • 1st on ${DateHelper.formatShortDate(firstDue)}"
                        } else {
                            "First collection ${DateHelper.formatDayHeaderDate(firstDue)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { on ->
                        onEnabledChange(on)
                        if (on && weeksPaid == 0) onWeeksPaidChange(dueSoFar)
                    },
                    enabled = dueSoFar > 0,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = PureWhite,
                        checkedTrackColor = DualEmerald
                    ),
                    modifier = Modifier.testTag(switchTestTag)
                )
            }

            if (enabled && dueSoFar > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Weeks paid",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onWeeksPaidChange((effectiveWeeks - 1).coerceAtLeast(0)) },
                        enabled = effectiveWeeks > 0,
                        modifier = Modifier.testTag("weeks_paid_minus")
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Fewer weeks", tint = DualBlueText)
                    }
                    Text(
                        text = "$effectiveWeeks / $dueSoFar",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("weeks_paid_value")
                    )
                    IconButton(
                        onClick = { onWeeksPaidChange((effectiveWeeks + 1).coerceAtMost(dueSoFar)) },
                        enabled = effectiveWeeks < dueSoFar,
                        modifier = Modifier.testTag("weeks_paid_plus")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "More weeks", tint = DualBlueText)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { onMethodChange(m) },
                            label = {
                                Text(m.shortLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            },
                            colors = emeraldFilterChipColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val unpaid = dueSoFar - effectiveWeeks
                Text(
                    text = "Records $effectiveWeeks payment(s) = ${FinanceCalculator.formatInr(effectiveWeeks * weeklyAmount)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = DualEmeraldText,
                    fontWeight = FontWeight.SemiBold
                )
                if (unpaid > 0) {
                    Text(
                        text = "$unpaid due week(s) stay unpaid and show as overdue",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusOverdueText
                    )
                }
            }
        }
    }
}

/** Customer chooser for "Plan Finance" on Home; offers adding a new customer too. */
@Composable
fun PlanFinanceCustomerPicker(
    customers: List<CustomerEntity>,
    onPick: (CustomerEntity) -> Unit,
    onNewCustomer: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(customers, query) {
        val q = query.trim()
        if (q.isEmpty()) customers
        else customers.filter {
            it.fullName.contains(q, ignoreCase = true) ||
                it.phoneNumber.contains(q) ||
                it.placeArea.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = { Text("Plan Finance For", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onNewCustomer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DualBlueBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plan_new_customer_button")
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = DualBlueText, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Customer", color = DualBlueText)
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search existing customer") },
                    singleLine = true,
                    colors = darkFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plan_customer_search")
                )
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(filtered, key = { it.id }) { customer ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(customer) }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(customer.fullName, color = TextPrimary, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "${customer.placeArea} • ${FinanceCalculator.formatPhone(customer.phoneNumber)}",
                                color = TextMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        HorizontalDivider(color = DarkBorder)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
