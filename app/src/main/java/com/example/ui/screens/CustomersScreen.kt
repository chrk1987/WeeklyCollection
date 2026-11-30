package com.example.ui.screens

import com.example.ui.components.CustomerIdPill
import com.example.ui.theme.DualBlueBorder
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEntity
import com.example.domain.CollectionDay
import com.example.domain.CustomerSearch
import com.example.domain.CustomerSearchMode
import com.example.domain.CustomerWithAccounts
import com.example.domain.FinanceCalculator
import com.example.ui.WeeklyCollectUiState
import com.example.ui.components.CurrencyText
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.DualBlue
import com.example.ui.theme.DualBlueSoft
import com.example.ui.theme.DualBlueText
import com.example.ui.theme.DualEmeraldSoft
import com.example.ui.theme.DualEmeraldText
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusOverdueText
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CustomersScreen(
    uiState: WeeklyCollectUiState,
    onSearchQueryChange: (String) -> Unit,
    onAddCustomer: () -> Unit,
    onEditCustomer: (CustomerEntity) -> Unit,
    onDeleteCustomer: (CustomerEntity) -> Unit,
    onOpenCustomerDetail: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDeleteBundle by remember { mutableStateOf<CustomerWithAccounts?>(null) }
    var selectedAreaFilter by remember { mutableStateOf<String?>(null) }

    val availableAreas = remember(uiState.customers) {
        uiState.customers.map { it.customer.placeArea.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    var searchMode by rememberSaveable { mutableStateOf(CustomerSearchMode.ALL) }
    val query = uiState.customerSearchQuery.trim()
    val filteredCustomers = remember(uiState.customers, query, searchMode, selectedAreaFilter) {
        CustomerSearch.filter(uiState.customers, query, searchMode, selectedAreaFilter)
    }

    if (pendingDeleteBundle != null) {
        val targetBundle = pendingDeleteBundle!!
        val target = targetBundle.customer
        AlertDialog(
            onDismissRequest = { pendingDeleteBundle = null },
            containerColor = DarkSurface,
            title = { Text("Delete Customer?", color = TextPrimary) },
            text = {
                Text(
                    text = "Remove ${target.fullName} (${target.placeArea}) along with ${targetBundle.accounts.size} finance account(s) and ${targetBundle.payments.size} payment record(s)?",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCustomer(target)
                        pendingDeleteBundle = null
                    },
                    modifier = Modifier.testTag("confirm_delete_customer_button")
                ) {
                    Text("Delete", color = StatusOverdueText, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBundle = null }) {
                    Text("Cancel", color = TextMuted, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(color = DarkSurface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            text = "Customers",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${uiState.customers.size} customers • ${uiState.dashboard.activeAccountsCount} accounts",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = onAddCustomer,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DualBlue,
                            contentColor = PureWhite
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("add_customer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                OutlinedTextField(
                    value = uiState.customerSearchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = if (searchMode == CustomerSearchMode.ID) {
                                "Type Customer ID, e.g. 201"
                            } else {
                                "Search ID, name, phone, Aadhaar, area..."
                            },
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = "Search customers", tint = TextMuted)
                    },
                    trailingIcon = {
                        if (uiState.customerSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = TextMuted)
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = if (searchMode == CustomerSearchMode.ID) {
                        KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Search
                        )
                    } else {
                        KeyboardOptions(imeAction = ImeAction.Search)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = DarkSurfaceElevated,
                        unfocusedContainerColor = DarkSurfaceElevated,
                        focusedBorderColor = DualBlue,
                        unfocusedBorderColor = DarkBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("customer_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Search by",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                    CustomerSearchMode.entries.forEach { mode ->
                        FilterChip(
                            selected = searchMode == mode,
                            onClick = { searchMode = mode },
                            label = { Text(mode.label, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = DarkSurfaceElevated,
                                labelColor = TextSecondary,
                                selectedContainerColor = DualBlueSoft,
                                selectedLabelColor = DualBlueText
                            ),
                            modifier = Modifier.testTag("customer_search_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                if (availableAreas.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedAreaFilter == null,
                            onClick = { selectedAreaFilter = null },
                            label = {
                                Text(
                                    text = "All Areas (${uiState.customers.size})",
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
                            modifier = Modifier.testTag("area_filter_all")
                        )
                        availableAreas.forEach { area ->
                            val cnt = uiState.customers.count {
                                it.customer.placeArea.equals(area, ignoreCase = true)
                            }
                            FilterChip(
                                selected = selectedAreaFilter.equals(area, ignoreCase = true),
                                onClick = {
                                    selectedAreaFilter = if (selectedAreaFilter.equals(area, ignoreCase = true)) null else area
                                },
                                label = {
                                    Text(
                                        text = "$area ($cnt)",
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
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
        }
        HorizontalDivider(color = DarkBorder)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (query.isNotBlank() || selectedAreaFilter != null) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Showing ${filteredCustomers.size} of ${uiState.customers.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                        TextButton(
                            onClick = {
                                onSearchQueryChange("")
                                selectedAreaFilter = null
                            }
                        ) {
                            Text("Clear Filters", color = DualEmeraldText, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            if (filteredCustomers.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Groups,
                        title = "No matching customers",
                        message = if (query.isNotBlank() || selectedAreaFilter != null) {
                            "Try clearing the search query or area filter, or tap Add to register a new customer."
                        } else {
                            "Tap 'Add' to register your first customer and open a finance account."
                        }
                    )
                }
            } else {
                items(filteredCustomers, key = { it.customer.id }) { item ->
                    CustomerListCard(
                        item = item,
                        maskAadhaar = uiState.agentProfile.maskAadhaarInLists,
                        onOpenDetail = { onOpenCustomerDetail(item.customer.id) },
                        onEdit = { onEditCustomer(item.customer) },
                        onDelete = { pendingDeleteBundle = item }
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomerListCard(
    item: CustomerWithAccounts,
    maskAadhaar: Boolean,
    onOpenDetail: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val customer = item.customer
    FintechCard(
        onClick = onOpenDetail,
        contentPadding = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_card_${customer.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CustomerAvatar(initials = customer.initials, size = 44.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = customer.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    CustomerIdPill(code = customer.customerCode, modifier = Modifier.padding(start = 6.dp))
                    Spacer(modifier = Modifier.weight(1f))
                    Row {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("edit_customer_${customer.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit ${customer.fullName}",
                                tint = DualBlueText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("delete_customer_${customer.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete ${customer.fullName}",
                                tint = StatusOverdueText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = DualEmeraldText,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = customer.placeArea,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Phone,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = customer.phoneNumber,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Badge,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Aadhaar: ${
                            if (customer.aadhaarNumber.isBlank()) "Not provided"
                            else if (maskAadhaar) FinanceCalculator.maskAadhaar(customer.aadhaarNumber)
                            else FinanceCalculator.formatAadhaar(customer.aadhaarNumber)
                        }",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = DualBlueText,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (item.accounts.size == 1) "1 Account" else "${item.accounts.size} Accounts",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CurrencyText(
                            text = FinanceCalculator.formatInr(item.totalPrincipal),
                            style = MaterialTheme.typography.labelLarge,
                            color = DualBlueText
                        )
                        Text(
                            text = "• ${item.instalmentSummary}",
                            style = MaterialTheme.typography.labelMedium,
                            color = DualEmeraldText,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (item.accounts.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item.accounts.forEach { acct ->
                            val day = CollectionDay.fromDayNumber(acct.collectionDayNumber)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = DarkSurface,
                                border = BorderStroke(1.dp, DarkBorder)
                            ) {
                                val completed = item.schedules[acct.id]?.isCompleted == true
                                Text(
                                    text = when {
                                        completed -> "${acct.accountCode} • ${FinanceCalculator.formatInr(acct.principalAmount)} • Completed ✓"
                                        acct.isActive -> "${acct.accountCode} • ${FinanceCalculator.formatInr(acct.principalAmount)} • ${day.shortLabel}"
                                        else -> "${acct.accountCode} • Paused"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        completed -> DualEmeraldText
                                        acct.isActive -> TextSecondary
                                        else -> TextMuted
                                    },
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
