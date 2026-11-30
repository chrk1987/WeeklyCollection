package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FinanceAccountEntity
import com.example.data.local.PaymentEntity
import com.example.domain.CollectionDay
import com.example.domain.DateHelper
import com.example.domain.FinanceCalculator
import com.example.domain.PaymentMethod
import com.example.domain.PaymentWithContext
import com.example.ui.WeeklyCollectUiState
import com.example.ui.components.CurrencyText
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.components.MethodBadge
import com.example.ui.components.PaymentReceiptDialog
import com.example.ui.components.ReceiptBadge
import com.example.ui.components.SectionHeader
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
import com.example.ui.theme.StatusPartialBg
import com.example.ui.theme.StatusPartialText
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionsScreen(
    uiState: WeeklyCollectUiState,
    onMethodFilterChange: (PaymentMethod?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRecordPayment: (account: FinanceAccountEntity, amount: Long, dateEpochDay: Long, method: PaymentMethod, notes: String) -> Unit,
    onDeletePayment: (PaymentEntity) -> Unit,
    onOpenCustomerDetail: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val customersWithAccounts = remember(uiState.customers) {
        uiState.customers.filter { it.accounts.isNotEmpty() }
    }

    var isFormExpanded by rememberSaveable { mutableStateOf(true) }
    var selectedCustomerId by rememberSaveable {
        mutableLongStateOf(customersWithAccounts.firstOrNull()?.customer?.id ?: 0L)
    }
    LaunchedEffect(customersWithAccounts) {
        if (customersWithAccounts.isNotEmpty() && customersWithAccounts.none { it.customer.id == selectedCustomerId }) {
            selectedCustomerId = customersWithAccounts.first().customer.id
        }
    }
    val selectedCustomer = customersWithAccounts.firstOrNull { it.customer.id == selectedCustomerId }
        ?: customersWithAccounts.firstOrNull()
    val customerAccounts = selectedCustomer?.accounts.orEmpty()

    var selectedAccountId by rememberSaveable(selectedCustomer?.customer?.id) {
        mutableLongStateOf(customerAccounts.firstOrNull()?.id ?: 0L)
    }
    LaunchedEffect(customerAccounts) {
        if (customerAccounts.isNotEmpty() && customerAccounts.none { it.id == selectedAccountId }) {
            selectedAccountId = customerAccounts.first().id
        }
    }
    val selectedAccount = customerAccounts.firstOrNull { it.id == selectedAccountId }
        ?: customerAccounts.firstOrNull()
    val agendaItemForSelected = uiState.allAgendaItems.firstOrNull { it.account.id == selectedAccount?.id }
    val suggestedAmount = remember(selectedAccount?.id, agendaItemForSelected?.remainingThisWeek) {
        val rem = agendaItemForSelected?.remainingThisWeek ?: 0L
        if (rem > 0L) rem else selectedAccount?.weeklyAmount ?: 0L
    }

    var amountText by remember(selectedAccount?.id) {
        mutableStateOf(if (suggestedAmount > 0L) suggestedAmount.toString() else "")
    }
    var selectedDateEpoch by remember { mutableLongStateOf(DateHelper.todayEpochDay()) }
    var selectedMethod by remember(uiState.agentProfile.defaultPaymentMethod) {
        mutableStateOf(PaymentMethod.fromLabel(uiState.agentProfile.defaultPaymentMethod))
    }
    var notes by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    var customerDropdownExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var paymentPendingDelete by remember { mutableStateOf<PaymentEntity?>(null) }
    var selectedReceiptItem by remember { mutableStateOf<PaymentWithContext?>(null) }

    if (selectedReceiptItem != null) {
        val receiptItem = selectedReceiptItem!!
        PaymentReceiptDialog(
            item = receiptItem,
            onDismiss = { selectedReceiptItem = null },
            onOpenCustomer = { onOpenCustomerDetail(receiptItem.payment.customerId) }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateHelper.epochDayToMillis(selectedDateEpoch)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            selectedDateEpoch = DateHelper.millisToEpochDay(millis)
                        }
                        showDatePicker = false
                    }
                ) { Text("Select", maxLines = 1, softWrap = false) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (paymentPendingDelete != null) {
        val target = paymentPendingDelete!!
        AlertDialog(
            onDismissRequest = { paymentPendingDelete = null },
            containerColor = DarkSurface,
            title = { Text("Remove Payment Entry?", color = TextPrimary) },
            text = {
                Text(
                    text = "Delete this ${FinanceCalculator.formatInr(target.amount)} (${target.method}) payment record?",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePayment(target)
                        paymentPendingDelete = null
                    }
                ) {
                    Text("Delete", color = StatusOverdueText, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { paymentPendingDelete = null }) {
                    Text("Cancel", color = TextMuted, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    val query = uiState.collectionSearchQuery.trim().lowercase()
    val filteredPayments = remember(uiState.payments, uiState.collectionMethodFilter, query) {
        uiState.payments.filter { item ->
            val methodMatches = uiState.collectionMethodFilter == null ||
                item.payment.method.equals(uiState.collectionMethodFilter.label, ignoreCase = true)
            val queryMatches = query.isBlank() ||
                item.customerName.lowercase().contains(query) ||
                item.accountCode.lowercase().contains(query) ||
                item.accountLabel.lowercase().contains(query) ||
                item.customerPlace.lowercase().contains(query) ||
                item.payment.receiptNumber.lowercase().contains(query)
            methodMatches && queryMatches
        }
    }

    val totalRecordedAmount = remember(uiState.payments) {
        uiState.payments.sumOf { it.payment.amount }
    }

    val darkFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = DarkSurfaceElevated,
        unfocusedContainerColor = DarkSurfaceElevated,
        focusedBorderColor = DualBlue,
        unfocusedBorderColor = DarkBorder,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
    )

    Column(modifier = modifier.fillMaxSize()) {
        Surface(color = DarkSurface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Collections",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Record installments & payment ledger",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = DualEmeraldSoft,
                        border = BorderStroke(1.dp, DualEmeraldBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "Total Recorded",
                                style = MaterialTheme.typography.labelSmall,
                                color = DualEmeraldText,
                                maxLines = 1,
                                softWrap = false
                            )
                            CurrencyText(
                                text = FinanceCalculator.formatInr(totalRecordedAmount),
                                style = MaterialTheme.typography.titleSmall,
                                color = DualEmeraldText
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = DarkBorder)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("collections_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                FintechCard(contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { isFormExpanded = !isFormExpanded }
                            .testTag("toggle_record_payment_form"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddCard,
                                contentDescription = null,
                                tint = DualEmeraldText,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Record Payment",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Amount, date, and method",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = if (isFormExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isFormExpanded) "Collapse form" else "Expand form",
                            tint = DualBlueText
                        )
                    }

                    AnimatedVisibility(visible = isFormExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (customersWithAccounts.isEmpty()) {
                                Text(
                                    text = "Add a customer with a finance account first to record payments.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { customerDropdownExpanded = true }
                                            .testTag("collections_customer_dropdown"),
                                        shape = RoundedCornerShape(10.dp),
                                        color = DarkSurfaceElevated,
                                        border = BorderStroke(1.dp, DarkBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Customer",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextMuted,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                Text(
                                                    text = selectedCustomer?.customer?.fullName ?: "Select Customer",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = TextPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Rounded.ExpandMore,
                                                contentDescription = "Choose customer",
                                                tint = DualBlueText
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = customerDropdownExpanded,
                                        onDismissRequest = { customerDropdownExpanded = false }
                                    ) {
                                        customersWithAccounts.forEach { item ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "${item.customer.displayName} (${item.customer.placeArea})",
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                onClick = {
                                                    selectedCustomerId = item.customer.id
                                                    val firstAcct = item.accounts.firstOrNull()
                                                    if (firstAcct != null) {
                                                        selectedAccountId = firstAcct.id
                                                        val rem = uiState.allAgendaItems.firstOrNull { it.account.id == firstAcct.id }?.remainingThisWeek
                                                        amountText = (if (rem != null && rem > 0L) rem else firstAcct.weeklyAmount).toString()
                                                    }
                                                    customerDropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                if (customerAccounts.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        customerAccounts.forEach { acct ->
                                            val day = CollectionDay.fromDayNumber(acct.collectionDayNumber).shortLabel
                                            FilterChip(
                                                selected = selectedAccount?.id == acct.id,
                                                onClick = {
                                                    selectedAccountId = acct.id
                                                    val rem = uiState.allAgendaItems.firstOrNull { it.account.id == acct.id }?.remainingThisWeek
                                                    amountText = (if (rem != null && rem > 0L) rem else acct.weeklyAmount).toString()
                                                },
                                                label = {
                                                    Text(
                                                        text = "${acct.accountCode} • ${FinanceCalculator.formatInr(acct.weeklyAmount)} ($day)",
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    containerColor = DarkSurfaceElevated,
                                                    labelColor = TextSecondary,
                                                    selectedContainerColor = DualBlueSoft,
                                                    selectedLabelColor = DualBlueText
                                                )
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = amountText,
                                        onValueChange = { input ->
                                            amountText = input.filter { it.isDigit() }.take(7)
                                            formError = null
                                        },
                                        label = { Text("Amount (₹)", maxLines = 1, softWrap = false) },
                                        singleLine = true,
                                        colors = darkFieldColors,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("collections_amount_input"),
                                        shape = RoundedCornerShape(10.dp)
                                    )

                                    OutlinedButton(
                                        onClick = { showDatePicker = true },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, DarkBorder),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .height(42.dp)
                                            .testTag("collections_date_picker_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CalendarMonth,
                                            contentDescription = "Select Payment Date",
                                            modifier = Modifier.size(16.dp),
                                            tint = DualBlueText
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (selectedDateEpoch == DateHelper.todayEpochDay()) "Today"
                                            else DateHelper.formatShortDate(selectedDateEpoch),
                                            color = DualBlueText,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                if (selectedAccount != null) {
                                    val weekly = selectedAccount.weeklyAmount
                                    val alreadyPaid = agendaItemForSelected?.paidThisWeek ?: 0L
                                    val rem = agendaItemForSelected?.remainingThisWeek ?: weekly
                                    val typedAmt = amountText.toLongOrNull() ?: 0L
                                    if (typedAmt > 0L) {
                                        val remainingAfter = (weekly - (alreadyPaid + typedAmt)).coerceAtLeast(0L)
                                        Text(
                                            text = when {
                                                remainingAfter > 0L ->
                                                    "Partial • ${FinanceCalculator.formatInr(remainingAfter)} remains unpaid"
                                                alreadyPaid + typedAmt > weekly ->
                                                    "Full + ${FinanceCalculator.formatInr((alreadyPaid + typedAmt) - weekly)} extra"
                                                else ->
                                                    "Full weekly settlement • ₹0 balance"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (remainingAfter > 0L) TextSecondary else DualEmeraldText,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (rem > 0L && rem != weekly) {
                                            OutlinedButton(
                                                onClick = { amountText = rem.toString(); formError = null },
                                                shape = RoundedCornerShape(9.dp),
                                                border = BorderStroke(1.dp, DarkBorder),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .height(36.dp)
                                                    .testTag("collections_quick_due")
                                            ) {
                                                Text(
                                                    text = "Due ${FinanceCalculator.formatInr(rem)}",
                                                    color = DualBlueText,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { amountText = weekly.toString(); formError = null },
                                            shape = RoundedCornerShape(9.dp),
                                            border = BorderStroke(1.dp, DarkBorder),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .height(36.dp)
                                                .testTag("collections_quick_full")
                                        ) {
                                            Text(
                                                text = "Full ${FinanceCalculator.formatInr(weekly)}",
                                                color = DualBlueText,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { amountText = (weekly / 2L).toString(); formError = null },
                                            shape = RoundedCornerShape(9.dp),
                                            border = BorderStroke(1.dp, DarkBorder),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .height(36.dp)
                                                .testTag("collections_quick_half")
                                        ) {
                                            Text(
                                                text = "Half ${FinanceCalculator.formatInr(weekly / 2L)}",
                                                color = DualBlueText,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PaymentMethod.entries.forEach { method ->
                                        val methodTag = "collections_method_${method.label.lowercase().replace(" ", "_")}"
                                        FilterChip(
                                            selected = selectedMethod == method,
                                            onClick = { selectedMethod = method },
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

                                OutlinedTextField(
                                    value = notes,
                                    onValueChange = { notes = it },
                                    label = { Text("Reference / Note (optional)", maxLines = 1, softWrap = false) },
                                    singleLine = true,
                                    colors = darkFieldColors,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                )

                                if (formError != null) {
                                    Text(
                                        text = formError!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusOverdueText
                                    )
                                }

                                Button(
                                    onClick = {
                                        val amt = amountText.toLongOrNull() ?: 0L
                                        val acct = selectedAccount
                                        when {
                                            acct == null -> formError = "Select a finance account."
                                            amt <= 0L -> formError = "Enter a valid payment amount."
                                            else -> {
                                                onRecordPayment(acct, amt, selectedDateEpoch, selectedMethod, notes)
                                                notes = ""
                                                formError = null
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(42.dp)
                                        .testTag("collections_save_payment_button"),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = DualEmerald,
                                        contentColor = PureWhite
                                    )
                                ) {
                                    Text(
                                        text = "Save Payment",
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

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Payment History (${filteredPayments.size})",
                        subtitle = "Chronological collection ledger"
                    )

                    OutlinedTextField(
                        value = uiState.collectionSearchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = "Search receipt #, customer, or area...",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = "Search payments", tint = TextMuted)
                        },
                        trailingIcon = {
                            if (uiState.collectionSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = TextMuted)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = DarkSurface,
                            unfocusedContainerColor = DarkSurface,
                            focusedBorderColor = DualBlue,
                            unfocusedBorderColor = DarkBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("collections_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = uiState.collectionMethodFilter == null,
                            onClick = { onMethodFilterChange(null) },
                            label = {
                                Text(
                                    text = "All (${uiState.payments.size})",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = DarkSurfaceElevated,
                                labelColor = TextSecondary,
                                selectedContainerColor = DualBlueSoft,
                                selectedLabelColor = DualBlueText
                            )
                        )
                        PaymentMethod.entries.forEach { method ->
                            val count = uiState.payments.count {
                                it.payment.method.equals(method.label, ignoreCase = true)
                            }
                            FilterChip(
                                selected = uiState.collectionMethodFilter == method,
                                onClick = { onMethodFilterChange(method) },
                                label = {
                                    Text(
                                        text = "${method.shortLabel} ($count)",
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = DarkSurfaceElevated,
                                    labelColor = TextSecondary,
                                    selectedContainerColor = DualBlueSoft,
                                    selectedLabelColor = DualBlueText
                                )
                            )
                        }
                    }
                }
            }

            if (filteredPayments.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = "No payment transactions",
                        message = "Record a customer payment above to see it appear in your collection history."
                    )
                }
            } else {
                items(filteredPayments, key = { it.payment.id }) { item ->
                    PaymentHistoryCard(
                        item = item,
                        onOpenReceipt = { selectedReceiptItem = item },
                        onDelete = { paymentPendingDelete = item.payment }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }
}

@Composable
private fun PaymentHistoryCard(
    item: PaymentWithContext,
    onOpenReceipt: () -> Unit,
    onDelete: () -> Unit
) {
    val isPartial = item.accountWeeklyAmount > 0L && item.payment.amount < item.accountWeeklyAmount
    val receiptNo = item.payment.receiptNumber.ifBlank { "RCP-${1000 + item.payment.id}" }

    FintechCard(
        onClick = onOpenReceipt,
        contentPadding = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_history_card_${item.payment.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReceiptBadge(receiptNumber = receiptNo)
                    if (isPartial) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = StatusPartialBg
                        ) {
                            Text(
                                text = "Partial",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusPartialText,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.customerName,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.accountCode} • ${item.accountLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = DateHelper.formatFullDate(item.payment.paymentDateEpochDay),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                    MethodBadge(methodLabel = item.payment.method)
                }
                if (item.clearedWeeksLabel.isNotBlank()) {
                    Text(
                        text = "For: ${item.clearedWeeksLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = DualBlueText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.payment.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.payment.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CurrencyText(
                    text = "+${FinanceCalculator.formatInr(item.payment.amount)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = DualEmeraldText
                )
                if (isPartial) {
                    Text(
                        text = "of ${FinanceCalculator.formatInr(item.accountWeeklyAmount)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_payment_${item.payment.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete payment",
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
