package com.example.ui.screens

import com.example.ui.components.CustomerIdPill
import com.example.domain.Instalments
import com.example.domain.instalmentLabel
import com.example.domain.paymentFrequency
import com.example.ui.components.safeFileName
import com.example.ui.components.rememberCsvExporter
import com.example.domain.ReportExporter
import com.example.domain.WeekState
import com.example.domain.AccountSchedule
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Share
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEntity
import com.example.data.local.FinanceAccountEntity
import com.example.domain.CollectionDay
import com.example.domain.DateHelper
import com.example.domain.FinanceCalculator
import com.example.domain.PaymentWithContext
import com.example.ui.WeeklyCollectUiState
import com.example.ui.components.CurrencyText
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FintechCard
import com.example.ui.components.MethodBadge
import com.example.ui.components.PaymentReceiptDialog
import com.example.ui.components.ReceiptBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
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
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusOverdueText
import com.example.ui.theme.StatusPartialBg
import com.example.ui.theme.StatusPartialText
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerDetailScreen(
    customerId: Long,
    uiState: WeeklyCollectUiState,
    onBack: () -> Unit,
    onEditCustomer: (CustomerEntity) -> Unit,
    onDeleteCustomer: (CustomerEntity) -> Unit,
    onAddAccount: (CustomerEntity) -> Unit,
    onEditAccount: (FinanceAccountEntity, CustomerEntity) -> Unit,
    onDeleteAccount: (FinanceAccountEntity) -> Unit,
    onChangeAccountDay: (FinanceAccountEntity, CollectionDay) -> Unit,
    onCollectPayment: (FinanceAccountEntity) -> Unit,
    onAutoGenerateWeeklyPayments: (FinanceAccountEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val customerBundle = uiState.customers.firstOrNull { it.customer.id == customerId }
    if (customerBundle == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Customer not found", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onBack,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DualBlue, contentColor = PureWhite),
                modifier = Modifier.height(40.dp)
            ) {
                Text("Back to Customers", maxLines = 1, softWrap = false)
            }
        }
        return
    }

    val context = LocalContext.current
    val customer = customerBundle.customer
    val agendaByAccount = uiState.allAgendaItems.associateBy { it.account.id }
    val customerPayments = uiState.payments.filter { it.payment.customerId == customer.id }

    var showFullAadhaar by remember { mutableStateOf(false) }
    var showDeleteCustomerDialog by remember { mutableStateOf(false) }
    var accountPendingDelete by remember { mutableStateOf<FinanceAccountEntity?>(null) }
    var selectedReceiptItem by remember { mutableStateOf<PaymentWithContext?>(null) }
    var showShareMenu by remember { mutableStateOf(false) }
    val csvExporter = rememberCsvExporter { msg ->
        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
    }
    val sheetFileName = "WeeklyCollect_${safeFileName(customer.fullName)}.csv"

    if (selectedReceiptItem != null) {
        PaymentReceiptDialog(
            item = selectedReceiptItem!!,
            onDismiss = { selectedReceiptItem = null }
        )
    }

    fun copyToClipboard(label: String, value: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    if (showDeleteCustomerDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteCustomerDialog = false },
            containerColor = DarkSurface,
            title = { Text("Delete Customer?", color = TextPrimary) },
            text = {
                Text(
                    text = "Delete ${customer.fullName} along with all ${customerBundle.accounts.size} finance account(s) and ${customerBundle.payments.size} payment record(s)?",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteCustomerDialog = false
                        onDeleteCustomer(customer)
                        onBack()
                    },
                    modifier = Modifier.testTag("detail_confirm_delete_button")
                ) {
                    Text("Delete", color = StatusOverdueText, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteCustomerDialog = false }) {
                    Text("Cancel", color = TextMuted, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    if (accountPendingDelete != null) {
        val acct = accountPendingDelete!!
        AlertDialog(
            onDismissRequest = { accountPendingDelete = null },
            containerColor = DarkSurface,
            title = { Text("Remove Finance Account?", color = TextPrimary) },
            text = {
                Text("Remove ${acct.accountCode} (${acct.label}) and its payments?", color = TextSecondary)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        accountPendingDelete = null
                        onDeleteAccount(acct)
                    }
                ) {
                    Text("Remove", color = StatusOverdueText, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { accountPendingDelete = null }) {
                    Text("Cancel", color = TextMuted, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(color = DarkSurface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("customer_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = customer.fullName,
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            CustomerIdPill(code = customer.customerCode, modifier = Modifier.padding(start = 6.dp))
                        }
                        Text(
                            text = "Customer Profile",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Row {
                    Box {
                        IconButton(
                            onClick = { showShareMenu = true },
                            modifier = Modifier.testTag("detail_share_statement_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share or export customer",
                                tint = DualEmeraldText
                            )
                        }
                        DropdownMenu(
                            expanded = showShareMenu,
                            onDismissRequest = { showShareMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Share statement (WhatsApp text)") },
                                onClick = {
                                    showShareMenu = false
                                    val text = ReportExporter.customerStatementText(
                                        cwa = customerBundle,
                                        agentName = uiState.agentProfile.agentName
                                    )
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(send, "Share statement")) }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Download sheet (Excel CSV)") },
                                onClick = {
                                    showShareMenu = false
                                    csvExporter.download(sheetFileName, ReportExporter.customerSheetCsv(customerBundle))
                                },
                                modifier = Modifier.testTag("detail_download_sheet")
                            )
                            DropdownMenuItem(
                                text = { Text("Share sheet (Excel CSV)") },
                                onClick = {
                                    showShareMenu = false
                                    csvExporter.share(sheetFileName, ReportExporter.customerSheetCsv(customerBundle))
                                }
                            )
                        }
                    }
                    IconButton(
                        onClick = { onEditCustomer(customer) },
                        modifier = Modifier.testTag("detail_edit_customer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit Customer",
                            tint = DualBlueText
                        )
                    }
                    IconButton(
                        onClick = { showDeleteCustomerDialog = true },
                        modifier = Modifier.testTag("detail_delete_customer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete Customer",
                            tint = StatusOverdueText
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = DarkBorder)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("customer_detail_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                FintechCard(contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CustomerAvatar(initials = customer.initials, size = 54.dp, isAccent = true)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = customer.fullName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .testTag("detail_customer_name")
                                )
                                CustomerIdPill(code = customer.customerCode, modifier = Modifier.padding(start = 6.dp))
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = DualEmeraldText,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = customer.placeArea,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "Since ${DateHelper.formatFullDate(DateHelper.millisToEpochDay(customer.createdAtMillis))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = DarkBorder)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("First Name", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                            Text(
                                text = customer.firstName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Last Name", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                            Text(
                                text = customer.lastName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Area", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                            Text(
                                text = customer.placeArea,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Phone,
                                contentDescription = null,
                                tint = DualBlueText,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text("Phone Number", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                                Text(
                                    text = FinanceCalculator.formatPhone(customer.phoneNumber),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        Row {
                            IconButton(
                                onClick = { copyToClipboard("Phone", customer.phoneNumber) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy phone number",
                                    tint = TextMuted,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${customer.phoneNumber}"))
                                    context.startActivity(dialIntent)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("call_customer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = "Call customer",
                                    tint = DualEmeraldText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Badge,
                                contentDescription = null,
                                tint = DualBlueText,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text("Aadhaar Number", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                                Text(
                                    text = if (customer.aadhaarNumber.isBlank()) "Not provided"
                                    else if (showFullAadhaar) FinanceCalculator.formatAadhaar(customer.aadhaarNumber)
                                    else FinanceCalculator.maskAadhaar(customer.aadhaarNumber),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        Row {
                            IconButton(
                                onClick = { copyToClipboard("Aadhaar", FinanceCalculator.formatAadhaar(customer.aadhaarNumber)) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy Aadhaar number",
                                    tint = TextMuted,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            IconButton(
                                onClick = { showFullAadhaar = !showFullAadhaar },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("toggle_aadhaar_visibility_button")
                            ) {
                                Icon(
                                    imageVector = if (showFullAadhaar) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle Aadhaar visibility",
                                    tint = DualBlueText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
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
                                Text("Total Finance", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                                CurrencyText(
                                    text = FinanceCalculator.formatInr(customerBundle.totalPrincipal),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = DualBlueText
                                )
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Weekly Due", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                                CurrencyText(
                                    text = FinanceCalculator.formatInr(customerBundle.totalWeeklyDue),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text("Total Paid", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                                CurrencyText(
                                    text = FinanceCalculator.formatInr(customerBundle.totalCollected),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = DualEmeraldText
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onEditCustomer(customer) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, DualBlueBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = DualBlueSoft,
                                contentColor = DualBlueText
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("profile_edit_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit Profile", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = { showDeleteCustomerDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, StatusOverdueText.copy(alpha = 0.45f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("profile_delete_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(15.dp), tint = StatusOverdueText)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Delete", color = StatusOverdueText, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            item {
                val activeCount = customerBundle.accounts.count { it.isActive }
                val daysSummary = customerBundle.accounts
                    .filter { it.isActive }
                    .map { CollectionDay.fromDayNumber(it.collectionDayNumber).shortLabel }
                    .distinct()
                    .joinToString(", ")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "Finance Accounts (${customerBundle.accounts.size})",
                        subtitle = if (customerBundle.accounts.isEmpty()) {
                            "Multiple accounts supported"
                        } else {
                            "$activeCount active • ${FinanceCalculator.formatInr(customerBundle.totalWeeklyDue)}/wk${if (daysSummary.isNotBlank()) " • $daysSummary" else ""}"
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onAddAccount(customer) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DualBlue,
                            contentColor = PureWhite
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("add_finance_account_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Add Account",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (customerBundle.accounts.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = "No finance accounts yet",
                        message = "Tap 'Add Account' to issue a finance account with automatic ₹600 per ₹10,000 weekly schedule."
                    )
                }
            } else {
                items(customerBundle.accounts, key = { it.id }) { account ->
                    val agenda = agendaByAccount[account.id]
                    val day = CollectionDay.fromDayNumber(account.collectionDayNumber)
                    val totalRepayable = account.weeklyAmount * account.totalWeeks
                    val paidOverall = agenda?.totalPaidOverall ?: 0L
                    val progress = if (totalRepayable > 0L) {
                        (paidOverall.toFloat() / totalRepayable.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    var dayMenuExpanded by remember(account.id) { mutableStateOf(false) }

                    FintechCard(contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                FlowRow(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = DarkSurfaceElevated,
                                        border = BorderStroke(1.dp, DarkBorder)
                                    ) {
                                        Text(
                                            text = account.accountCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DualBlueText,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Box {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = DualEmeraldSoft,
                                            border = BorderStroke(1.dp, DualEmeraldBorder),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { dayMenuExpanded = true }
                                                .testTag("change_day_account_${account.id}")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 3.dp, bottom = 3.dp)
                                            ) {
                                                Text(
                                                    text = "Every ${day.shortLabel}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = DualEmeraldText,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.ArrowDropDown,
                                                    contentDescription = "Change collection day",
                                                    tint = DualEmeraldText,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = dayMenuExpanded,
                                            onDismissRequest = { dayMenuExpanded = false }
                                        ) {
                                            CollectionDay.entries.forEach { optionDay ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = optionDay.fullLabel,
                                                            fontWeight = if (optionDay == day) FontWeight.Bold else FontWeight.Normal,
                                                            color = if (optionDay == day) DualEmeraldText else TextPrimary
                                                        )
                                                    },
                                                    trailingIcon = if (optionDay == day) {
                                                        {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Check,
                                                                contentDescription = null,
                                                                tint = DualEmeraldText,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    } else null,
                                                    onClick = {
                                                        dayMenuExpanded = false
                                                        onChangeAccountDay(account, optionDay)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = account.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            if (!account.isActive) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = DarkSurfaceElevated,
                                    border = BorderStroke(1.dp, DarkBorder)
                                ) {
                                    Text(
                                        text = "Paused",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            } else if (agenda != null) {
                                StatusBadge(status = agenda.status)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Finance Amount", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                                CurrencyText(
                                    text = FinanceCalculator.formatInr(account.principalAmount),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = DualBlueText
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${account.paymentFrequency.label} Payment", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
                                CurrencyText(
                                    text = account.instalmentLabel(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = DualEmeraldText
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = DualEmerald,
                            trackColor = DarkSurfaceElevated,
                            strokeCap = StrokeCap.Round
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val currentWeekNum = agenda?.currentWeekNumber
                            ?: Instalments.instalmentNumber(account)
                        val completedPastWeeks = Instalments.dueCountThrough(account, DateHelper.currentWeekStartEpochDay() - 1L)
                        Text(
                            text = "Given ${DateHelper.formatFullDate(account.startDateEpochDay)} • ${account.paymentFrequency.prefix} $currentWeekNum/${account.totalWeeks}",
                            style = MaterialTheme.typography.labelSmall,
                            color = DualBlueText,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Paid ${FinanceCalculator.formatInr(paidOverall)} / ${FinanceCalculator.formatInr(totalRepayable)} (${agenda?.weeksPaid ?: 0}/${account.totalWeeks} wks)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        customerBundle.schedules[account.id]?.let { schedule ->
                            Spacer(modifier = Modifier.height(6.dp))
                            WeekScheduleSection(schedule = schedule)
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onEditAccount(account, customer) },
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, DarkBorder),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("edit_account_${account.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit account ${account.accountCode}",
                                        tint = DualBlueText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Edit",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = DualBlueText,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                IconButton(
                                    onClick = { accountPendingDelete = account },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("delete_account_${account.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete account ${account.accountCode}",
                                        tint = StatusOverdueText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (completedPastWeeks > (agenda?.weeksPaid ?: 0)) {
                                    TextButton(
                                        onClick = { onAutoGenerateWeeklyPayments(account) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .height(34.dp)
                                            .testTag("auto_fill_weeks_${account.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoMode,
                                            contentDescription = "Auto-create elapsed weekly payments",
                                            tint = DualBlueText,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Auto-Fill",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = DualBlueText,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { onCollectPayment(account) },
                                shape = RoundedCornerShape(9.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = DualEmerald,
                                    contentColor = PureWhite
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("detail_collect_${account.id}")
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
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Payment History (${customerPayments.size})",
                    subtitle = "Installments recorded for ${customer.firstName}"
                )
            }

            if (customerPayments.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = "No payments recorded yet",
                        message = "Tap 'Collect' on any finance account above to log a weekly payment."
                    )
                }
            } else {
                items(customerPayments, key = { it.payment.id }) { pCtx ->
                    val isPartial = pCtx.accountWeeklyAmount > 0L && pCtx.payment.amount < pCtx.accountWeeklyAmount
                    val receiptNo = pCtx.payment.receiptNumber.ifBlank { "RCP-${1000 + pCtx.payment.id}" }

                    FintechCard(
                        onClick = { selectedReceiptItem = pCtx },
                        contentPadding = 14.dp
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
                                    text = "${pCtx.accountCode} • ${pCtx.accountLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = DateHelper.formatFullDate(pCtx.payment.paymentDateEpochDay),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                if (pCtx.clearedWeeksLabel.isNotBlank()) {
                                    Text(
                                        text = "For: ${pCtx.clearedWeeksLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DualBlueText
                                    )
                                }
                                if (pCtx.payment.notes.isNotBlank()) {
                                    Text(
                                        text = pCtx.payment.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                CurrencyText(
                                    text = "+${FinanceCalculator.formatInr(pCtx.payment.amount)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = DualEmeraldText
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                MethodBadge(methodLabel = pCtx.payment.method)
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }
}

/** Week-by-week instalments: which weeks are paid (and when), overdue, and upcoming. */
@Composable
private fun WeekScheduleSection(schedule: AccountSchedule) {
    var expanded by remember(schedule.account.id) { mutableStateOf(false) }
    val overdueCount = schedule.overdueWeeks.size
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp)
                .testTag("week_schedule_toggle_${schedule.account.id}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = buildString {
                    append("Weeks: ${schedule.weeksFullyPaid} paid")
                    if (overdueCount > 0) append(" • $overdueCount overdue")
                    append(" • ${schedule.weeksRemaining} to pay")
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (overdueCount > 0) StatusOverdueText else DualBlueText,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Hide weeks" else "Show weeks",
                tint = TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        if (expanded) {
            schedule.weeks.forEach { week ->
                val color = when (week.state) {
                    WeekState.PAID -> DualEmeraldText
                    WeekState.OVERDUE -> StatusOverdueText
                    WeekState.PARTIAL -> StatusPartialText
                    WeekState.DUE_TODAY -> TextPrimary
                    WeekState.UPCOMING -> TextMuted
                }
                val detail = when {
                    week.paidAmount > 0L -> {
                        val timing = when {
                            week.paidLate -> " (late)"
                            week.paidInAdvance -> " (advance)"
                            else -> ""
                        }
                        val amount = if (week.state == WeekState.PAID) FinanceCalculator.formatInr(week.paidAmount)
                        else "${FinanceCalculator.formatInr(week.paidAmount)}/${FinanceCalculator.formatInr(week.amountDue)}"
                        "$amount paid ${week.lastPaidOn?.let { DateHelper.formatShortDate(it) }}$timing"
                    }
                    else -> "${FinanceCalculator.formatInr(week.amountDue)} ${week.state.label.lowercase()}"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${schedule.account.paymentFrequency.prefix} ${week.weekNumber} • ${DateHelper.formatDayHeaderDate(week.dueEpochDay)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = color
                    )
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = color,
                        fontWeight = if (week.state == WeekState.OVERDUE) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}
