package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEntity
import com.example.data.local.FinanceAccountEntity
import com.example.domain.AgendaAccountItem
import com.example.domain.CollectionDay
import com.example.domain.CustomerWithAccounts
import com.example.domain.DateHelper
import com.example.domain.FinanceCalculator
import com.example.domain.PaymentMethod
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
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
private fun darkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = DarkSurface,
    unfocusedContainerColor = DarkSurface,
    focusedBorderColor = DualBlue,
    unfocusedBorderColor = DarkBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = DualBlueText,
    unfocusedLabelColor = TextMuted
)

@Composable
private fun blueFilterChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = DarkSurfaceElevated,
    labelColor = TextSecondary,
    selectedContainerColor = DualBlueSoft,
    selectedLabelColor = DualBlueText
)

@Composable
private fun emeraldFilterChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = DarkSurfaceElevated,
    labelColor = TextSecondary,
    selectedContainerColor = DualEmeraldSoft,
    selectedLabelColor = DualEmeraldText
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomerFormSheet(
    existingCustomer: CustomerEntity?,
    defaultWeeks: Int,
    defaultMethod: PaymentMethod,
    onDismiss: () -> Unit,
    onSave: (
        firstName: String,
        lastName: String,
        phone: String,
        aadhaar: String,
        placeArea: String,
        initialPrincipal: Long?,
        initialLabel: String,
        initialDay: CollectionDay,
        initialWeeks: Int,
        initialActiveDateEpochDay: Long,
        autoCreateWeeklyPayments: Boolean,
        includeCurrentWeekPayment: Boolean,
        autoPaymentMethod: PaymentMethod
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var firstName by remember(existingCustomer) { mutableStateOf(existingCustomer?.firstName ?: "") }
    var lastName by remember(existingCustomer) { mutableStateOf(existingCustomer?.lastName ?: "") }
    var phone by remember(existingCustomer) { mutableStateOf(existingCustomer?.phoneNumber ?: "") }
    var aadhaar by remember(existingCustomer) { mutableStateOf(existingCustomer?.aadhaarNumber ?: "") }
    var placeArea by remember(existingCustomer) { mutableStateOf(existingCustomer?.placeArea ?: "") }

    var createInitialAccount by remember(existingCustomer) { mutableStateOf(existingCustomer == null) }
    var principalText by remember { mutableStateOf("10000") }
    var accountLabel by remember { mutableStateOf("Business Finance") }
    var activeDateEpochDay by remember { mutableLongStateOf(DateHelper.todayEpochDay()) }
    var selectedDay by remember { mutableStateOf(DateHelper.todayCollectionDay()) }
    var autoCreatePayments by remember { mutableStateOf(false) }
    var includeCurrentWeek by remember { mutableStateOf(false) }
    var autoPaymentMethod by remember { mutableStateOf(defaultMethod) }
    var showActiveDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    if (showActiveDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateHelper.epochDayToMillis(activeDateEpochDay)
        )
        DatePickerDialog(
            onDismissRequest = { showActiveDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = DateHelper.millisToEpochDay(millis)
                            activeDateEpochDay = picked
                            selectedDay = DateHelper.collectionDayForEpochDay(picked)
                        }
                        showActiveDatePicker = false
                    }
                ) { Text("Select", maxLines = 1, softWrap = false) }
            },
            dismissButton = {
                TextButton(onClick = { showActiveDatePicker = false }) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DarkSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (existingCustomer == null) "Add Customer" else "Edit Customer",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "KYC and collection area details",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextMuted)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = firstName,
                    onValueChange = { firstName = it; errorMessage = null },
                    label = { Text("First Name *", maxLines = 1, softWrap = false) },
                    singleLine = true,
                    colors = darkFieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("first_name_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = lastName,
                    onValueChange = { lastName = it; errorMessage = null },
                    label = { Text("Last Name *", maxLines = 1, softWrap = false) },
                    singleLine = true,
                    colors = darkFieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("last_name_input"),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            OutlinedTextField(
                value = phone,
                onValueChange = { input ->
                    val digits = input.filter { it.isDigit() }
                    phone = if (digits.length > 10 && digits.startsWith("91")) {
                        digits.drop(2).take(10)
                    } else {
                        digits.take(10)
                    }
                    errorMessage = null
                },
                label = { Text("Phone Number (10 digits) *", maxLines = 1, softWrap = false) },
                supportingText = {
                    Text(
                        text = "${phone.length}/10 digits${if (phone.length == 10) " • ${FinanceCalculator.formatPhone(phone)}" else ""}",
                        maxLines = 1,
                        softWrap = false
                    )
                },
                isError = errorMessage != null && phone.length < 10,
                singleLine = true,
                colors = darkFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("phone_input"),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = aadhaar,
                onValueChange = { input ->
                    aadhaar = input.filter { it.isDigit() }.take(12)
                    errorMessage = null
                },
                label = { Text("Aadhaar Number (12 digits) *", maxLines = 1, softWrap = false) },
                supportingText = {
                    val formatted = if (aadhaar.isNotEmpty()) " • ${FinanceCalculator.formatAadhaar(aadhaar)}" else ""
                    Text("${aadhaar.length}/12 digits$formatted", maxLines = 1, softWrap = false)
                },
                isError = errorMessage != null && aadhaar.length < 12,
                singleLine = true,
                colors = darkFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("aadhaar_input"),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = placeArea,
                onValueChange = { placeArea = it; errorMessage = null },
                label = { Text("Place / Area *", maxLines = 1, softWrap = false) },
                isError = errorMessage != null && placeArea.isBlank(),
                singleLine = true,
                colors = darkFieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("place_input"),
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Gandhi Nagar", "MG Road Market", "Station Bazaar", "Anna Colony", "Nehru Chowk", "Lakshmi Puram").forEach { areaSuggestion ->
                    FilterChip(
                        selected = placeArea.equals(areaSuggestion, ignoreCase = true),
                        onClick = { placeArea = areaSuggestion; errorMessage = null },
                        label = { Text(areaSuggestion, maxLines = 1, softWrap = false) },
                        colors = blueFilterChipColors()
                    )
                }
            }

            if (existingCustomer == null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DarkSurfaceElevated,
                    border = BorderStroke(1.dp, DarkBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Open Initial Finance Account",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "₹600 weekly per ₹10,000 finance",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = createInitialAccount,
                                onCheckedChange = { createInitialAccount = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = PureWhite,
                                    checkedTrackColor = DualEmerald
                                ),
                                modifier = Modifier.testTag("customer_initial_account_switch")
                            )
                        }

                        if (createInitialAccount) {
                            val principal = principalText.toLongOrNull() ?: 0L
                            val weekly = FinanceCalculator.calculateWeeklyPayment(principal)

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(10_000L, 20_000L, 30_000L, 50_000L).forEach { preset ->
                                    FilterChip(
                                        selected = principal == preset,
                                        onClick = { principalText = preset.toString() },
                                        label = {
                                            Text(
                                                text = FinanceCalculator.formatInr(preset),
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        colors = blueFilterChipColors()
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = principalText,
                                onValueChange = { input ->
                                    principalText = input.filter { it.isDigit() }.take(7)
                                },
                                label = { Text("Finance Amount (₹)", maxLines = 1, softWrap = false) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = darkFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("customer_initial_principal_input"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            OutlinedTextField(
                                value = accountLabel,
                                onValueChange = { accountLabel = it },
                                label = { Text("Account Purpose", maxLines = 1, softWrap = false) },
                                singleLine = true,
                                colors = darkFieldColors(),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )

                            val todayEpoch = DateHelper.todayEpochDay()
                            val calculatedWeek = DateHelper.currentWeekNumberFromActiveDate(
                                activeEpochDay = activeDateEpochDay,
                                referenceEpochDay = todayEpoch,
                                totalWeeks = defaultWeeks
                            )
                            val pastCompletedWeeks = DateHelper.completedWeeksBeforeCurrentWeek(activeDateEpochDay)

                            Text(
                                text = "Active Date",
                                style = MaterialTheme.typography.labelMedium,
                                color = DualBlueText,
                                maxLines = 1,
                                softWrap = false
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(
                                    "Today" to todayEpoch,
                                    "1 Wk Ago" to (todayEpoch - 7L),
                                    "2 Wks Ago" to (todayEpoch - 14L),
                                    "4 Wks Ago" to (todayEpoch - 28L)
                                ).forEach { (chipLabel, epoch) ->
                                    FilterChip(
                                        selected = activeDateEpochDay == epoch,
                                        onClick = {
                                            activeDateEpochDay = epoch
                                            selectedDay = DateHelper.collectionDayForEpochDay(epoch)
                                        },
                                        label = { Text(chipLabel, maxLines = 1, softWrap = false) },
                                        colors = blueFilterChipColors()
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showActiveDatePicker = true },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, DarkBorder),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = "Pick Active Date",
                                        tint = DualBlueText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = DateHelper.formatShortDate(activeDateEpochDay),
                                        color = DualBlueText,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = DarkSurface,
                                border = BorderStroke(1.dp, DarkBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Active ${DateHelper.formatFullDate(activeDateEpochDay)} • Week $calculatedWeek/$defaultWeeks (${selectedDay.shortLabel})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }

                            Text(
                                text = "Collection Day",
                                style = MaterialTheme.typography.labelMedium,
                                color = DualBlueText,
                                maxLines = 1,
                                softWrap = false
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CollectionDay.entries.forEach { day ->
                                    FilterChip(
                                        selected = selectedDay == day,
                                        onClick = { selectedDay = day },
                                        label = { Text(day.shortLabel, maxLines = 1, softWrap = false) },
                                        colors = blueFilterChipColors(),
                                        modifier = Modifier.testTag("customer_day_chip_${day.shortLabel.lowercase()}")
                                    )
                                }
                            }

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
                                                text = "Auto-create Weekly Payments",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (pastCompletedWeeks > 0) {
                                                    "$pastCompletedWeeks elapsed week(s) from active date"
                                                } else {
                                                    "Generate Week 1 payment on save"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextMuted,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Switch(
                                            checked = autoCreatePayments,
                                            onCheckedChange = { autoCreatePayments = it },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = PureWhite,
                                                checkedTrackColor = DualEmerald
                                            ),
                                            modifier = Modifier.testTag("customer_auto_create_switch")
                                        )
                                    }

                                    if (autoCreatePayments) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Include current week payment",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Switch(
                                                checked = includeCurrentWeek,
                                                onCheckedChange = { includeCurrentWeek = it },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = PureWhite,
                                                    checkedTrackColor = DualEmerald
                                                )
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            PaymentMethod.entries.forEach { method ->
                                                FilterChip(
                                                    selected = autoPaymentMethod == method,
                                                    onClick = { autoPaymentMethod = method },
                                                    label = {
                                                        Text(
                                                            text = method.shortLabel,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    colors = emeraldFilterChipColors(),
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                        val autoWeeksCount = (pastCompletedWeeks + if (includeCurrentWeek) 1 else 0).coerceIn(0, defaultWeeks)
                                        Text(
                                            text = "Auto-creates $autoWeeksCount payment(s) = ${FinanceCalculator.formatInr(autoWeeksCount * weekly)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = DualEmeraldText,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DualEmeraldSoft,
                                border = BorderStroke(1.dp, DualEmeraldBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Weekly Collection",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = DualEmeraldText,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        CurrencyText(
                                            text = "${FinanceCalculator.formatInr(weekly)} / wk",
                                            color = DualEmeraldText
                                        )
                                    }
                                    Text(
                                        text = "${FinanceCalculator.formatInr(principal)} × ₹600 ÷ ₹10,000 = ${FinanceCalculator.formatInr(weekly)} / wk",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusOverdueText
                )
            }

            Button(
                onClick = {
                    when {
                        firstName.isBlank() || lastName.isBlank() ->
                            errorMessage = "Please enter first and last name."
                        phone.length < 10 ->
                            errorMessage = "Please enter a valid 10-digit phone number."
                        aadhaar.length < 12 ->
                            errorMessage = "Please enter a valid 12-digit Aadhaar number."
                        placeArea.isBlank() ->
                            errorMessage = "Please enter the customer's place or area."
                        createInitialAccount && (principalText.toLongOrNull() ?: 0L) < 1000L ->
                            errorMessage = "Please enter a finance amount of at least ₹1,000."
                        else -> {
                            onSave(
                                firstName,
                                lastName,
                                phone,
                                aadhaar,
                                placeArea,
                                if (existingCustomer == null && createInitialAccount) principalText.toLongOrNull() else null,
                                accountLabel,
                                selectedDay,
                                defaultWeeks,
                                activeDateEpochDay,
                                autoCreatePayments,
                                includeCurrentWeek,
                                autoPaymentMethod
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .testTag("save_customer_button"),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DualBlue,
                    contentColor = PureWhite
                )
            ) {
                Text(
                    text = if (existingCustomer == null) "Save Customer" else "Update Customer",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FinanceAccountFormSheet(
    customerName: String,
    existingAccount: FinanceAccountEntity?,
    defaultWeeks: Int,
    defaultMethod: PaymentMethod,
    onDismiss: () -> Unit,
    onSave: (
        label: String,
        principal: Long,
        day: CollectionDay,
        totalWeeks: Int,
        activeDateEpochDay: Long,
        isActive: Boolean,
        autoCreateWeeklyPayments: Boolean,
        includeCurrentWeekPayment: Boolean,
        autoPaymentMethod: PaymentMethod
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var label by remember(existingAccount) {
        mutableStateOf(existingAccount?.label ?: "Business Finance")
    }
    var principalText by remember(existingAccount) {
        mutableStateOf((existingAccount?.principalAmount ?: 10_000L).toString())
    }
    var activeDateEpochDay by remember(existingAccount) {
        mutableLongStateOf(existingAccount?.startDateEpochDay ?: DateHelper.todayEpochDay())
    }
    var selectedDay by remember(existingAccount) {
        mutableStateOf(
            existingAccount?.let { CollectionDay.fromDayNumber(it.collectionDayNumber) }
                ?: DateHelper.todayCollectionDay()
        )
    }
    var totalWeeks by remember(existingAccount) {
        mutableIntStateOf(existingAccount?.totalWeeks ?: defaultWeeks)
    }
    var isActive by remember(existingAccount) {
        mutableStateOf(existingAccount?.isActive ?: true)
    }
    var autoCreateWeeklyPayments by remember(existingAccount) {
        mutableStateOf(false)
    }
    var includeCurrentWeek by remember { mutableStateOf(false) }
    var autoPaymentMethod by remember { mutableStateOf(defaultMethod) }
    var showActiveDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val principal = principalText.toLongOrNull() ?: 0L
    val calculatedWeekly = FinanceCalculator.calculateWeeklyPayment(principal)
    val todayEpoch = DateHelper.todayEpochDay()
    val calculatedWeek = DateHelper.currentWeekNumberFromActiveDate(
        activeEpochDay = activeDateEpochDay,
        referenceEpochDay = todayEpoch,
        totalWeeks = totalWeeks
    )
    val pastCompletedWeeks = DateHelper.completedWeeksBeforeCurrentWeek(activeDateEpochDay)

    if (showActiveDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateHelper.epochDayToMillis(activeDateEpochDay)
        )
        DatePickerDialog(
            onDismissRequest = { showActiveDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = DateHelper.millisToEpochDay(millis)
                            activeDateEpochDay = picked
                            selectedDay = DateHelper.collectionDayForEpochDay(picked)
                        }
                        showActiveDatePicker = false
                    }
                ) { Text("Select", maxLines = 1, softWrap = false) }
            },
            dismissButton = {
                TextButton(onClick = { showActiveDatePicker = false }) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DarkSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (existingAccount == null) "Add Finance Account" else "Edit Finance Account",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Customer: $customerName",
                        style = MaterialTheme.typography.bodySmall,
                        color = DualEmeraldText,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextMuted)
                }
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it; errorMessage = null },
                label = { Text("Account Label / Purpose *", maxLines = 1, softWrap = false) },
                singleLine = true,
                colors = darkFieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_label_input"),
                shape = RoundedCornerShape(12.dp)
            )

            Text(
                text = "Quick Principal Presets",
                style = MaterialTheme.typography.labelMedium,
                color = DualBlueText,
                maxLines = 1,
                softWrap = false
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(10_000L, 20_000L, 30_000L, 40_000L, 50_000L).forEach { preset ->
                    FilterChip(
                        selected = principal == preset,
                        onClick = { principalText = preset.toString(); errorMessage = null },
                        label = {
                            Text(
                                text = FinanceCalculator.formatInr(preset),
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = blueFilterChipColors(),
                        modifier = Modifier.testTag("account_principal_preset_$preset")
                    )
                }
            }

            OutlinedTextField(
                value = principalText,
                onValueChange = { input ->
                    principalText = input.filter { it.isDigit() }.take(7)
                    errorMessage = null
                },
                label = { Text("Finance Principal Amount (₹) *", maxLines = 1, softWrap = false) },
                singleLine = true,
                colors = darkFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("principal_amount_input"),
                shape = RoundedCornerShape(12.dp)
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = DualEmeraldSoft,
                border = BorderStroke(1.dp, DualEmeraldBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Auto Weekly Payment",
                            style = MaterialTheme.typography.labelLarge,
                            color = DualEmeraldText,
                            maxLines = 1,
                            softWrap = false
                        )
                        CurrencyText(
                            text = "${FinanceCalculator.formatInr(calculatedWeekly)} / week",
                            style = MaterialTheme.typography.titleLarge,
                            color = DualEmeraldText
                        )
                    }
                    Text(
                        text = "${FinanceCalculator.formatInr(principal)} × ₹600 ÷ ₹10,000 • Total ${FinanceCalculator.formatInr(calculatedWeekly * totalWeeks)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = "Active Date",
                style = MaterialTheme.typography.labelMedium,
                color = DualBlueText,
                maxLines = 1,
                softWrap = false
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    "Today" to todayEpoch,
                    "1 Wk Ago" to (todayEpoch - 7L),
                    "2 Wks Ago" to (todayEpoch - 14L),
                    "4 Wks Ago" to (todayEpoch - 28L)
                ).forEach { (chipLabel, epoch) ->
                    FilterChip(
                        selected = activeDateEpochDay == epoch,
                        onClick = {
                            activeDateEpochDay = epoch
                            selectedDay = DateHelper.collectionDayForEpochDay(epoch)
                        },
                        label = { Text(chipLabel, maxLines = 1, softWrap = false) },
                        colors = blueFilterChipColors()
                    )
                }
                OutlinedButton(
                    onClick = { showActiveDatePicker = true },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DarkBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("account_active_date_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = "Pick Active Date",
                        tint = DualBlueText,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = DateHelper.formatShortDate(activeDateEpochDay),
                        color = DualBlueText,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Active: ${DateHelper.formatFullDate(activeDateEpochDay)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Day: ${selectedDay.fullLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = DualBlueSoft,
                        border = BorderStroke(1.dp, DualBlueBorder)
                    ) {
                        Text(
                            text = "Week $calculatedWeek/$totalWeeks",
                            style = MaterialTheme.typography.labelSmall,
                            color = DualBlueText,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = "Collection Day (Weekly Agenda)",
                style = MaterialTheme.typography.labelMedium,
                color = DualBlueText,
                maxLines = 1,
                softWrap = false
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CollectionDay.entries.forEach { day ->
                    FilterChip(
                        selected = selectedDay == day,
                        onClick = { selectedDay = day },
                        label = { Text(day.shortLabel, maxLines = 1, softWrap = false) },
                        colors = blueFilterChipColors(),
                        modifier = Modifier.testTag("account_day_chip_${day.shortLabel.lowercase()}")
                    )
                }
            }

            Text(
                text = "Duration (Weeks)",
                style = MaterialTheme.typography.labelMedium,
                color = DualBlueText,
                maxLines = 1,
                softWrap = false
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(16, 20, 24, 30).forEach { wks ->
                    FilterChip(
                        selected = totalWeeks == wks,
                        onClick = { totalWeeks = wks },
                        label = { Text("$wks wks", maxLines = 1, softWrap = false) },
                        colors = blueFilterChipColors()
                    )
                }
            }

            if (existingAccount != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DarkSurfaceElevated,
                    border = BorderStroke(1.dp, DarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Account Active",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = if (isActive) "Included in Weekly Agenda" else "Paused from Weekly Agenda",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = isActive,
                            onCheckedChange = { isActive = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = DualEmerald
                            ),
                            modifier = Modifier.testTag("account_active_switch")
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = DarkSurfaceElevated,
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
                                text = "Auto-create Weekly Payments",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (pastCompletedWeeks > 0) {
                                    "Fill $pastCompletedWeeks elapsed week(s)"
                                } else {
                                    "Log initial weekly payment"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = autoCreateWeeklyPayments,
                            onCheckedChange = { autoCreateWeeklyPayments = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = DualEmerald
                            ),
                            modifier = Modifier.testTag("auto_create_weekly_payments_switch")
                        )
                    }

                    if (autoCreateWeeklyPayments) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Include current week payment",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = includeCurrentWeek,
                                onCheckedChange = { includeCurrentWeek = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = PureWhite,
                                    checkedTrackColor = DualEmerald
                                )
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PaymentMethod.entries.forEach { method ->
                                FilterChip(
                                    selected = autoPaymentMethod == method,
                                    onClick = { autoPaymentMethod = method },
                                    label = {
                                        Text(
                                            text = method.shortLabel,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = emeraldFilterChipColors(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        val targetCount = (pastCompletedWeeks + if (includeCurrentWeek) 1 else 0).coerceIn(0, totalWeeks)
                        Text(
                            text = "Up to $targetCount payment(s) × ${FinanceCalculator.formatInr(calculatedWeekly)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = DualEmeraldText,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusOverdueText
                )
            }

            Button(
                onClick = {
                    if (principal < 1000L) {
                        errorMessage = "Enter a valid finance amount (at least ₹1,000)."
                    } else {
                        onSave(
                            label,
                            principal,
                            selectedDay,
                            totalWeeks,
                            activeDateEpochDay,
                            isActive,
                            autoCreateWeeklyPayments,
                            includeCurrentWeek,
                            autoPaymentMethod
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .testTag("save_account_button"),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DualBlue,
                    contentColor = PureWhite
                )
            ) {
                Text(
                    text = if (existingAccount == null) "Create Finance Account" else "Save Account Changes",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectPaymentSheet(
    customers: List<CustomerWithAccounts>,
    allAgendaItems: List<AgendaAccountItem>,
    preselectedAccount: FinanceAccountEntity?,
    defaultMethod: PaymentMethod,
    onDismiss: () -> Unit,
    onSubmit: (account: FinanceAccountEntity, amount: Long, dateEpochDay: Long, method: PaymentMethod, notes: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val customersWithAccounts = remember(customers) {
        customers.filter { it.accounts.isNotEmpty() }
    }

    val initialAccount = remember(preselectedAccount, allAgendaItems, customersWithAccounts) {
        preselectedAccount
            ?: allAgendaItems.firstOrNull {
                it.dueEpochDay == DateHelper.todayEpochDay() && it.remainingThisWeek > 0L
            }?.account
            ?: allAgendaItems.firstOrNull { it.remainingThisWeek > 0L }?.account
            ?: customersWithAccounts.firstOrNull()?.accounts?.firstOrNull()
    }

    var selectedCustomerId by remember(initialAccount) {
        mutableLongStateOf(initialAccount?.customerId ?: customersWithAccounts.firstOrNull()?.customer?.id ?: 0L)
    }
    var selectedAccountId by remember(initialAccount) {
        mutableLongStateOf(initialAccount?.id ?: 0L)
    }

    val selectedCustomer = customersWithAccounts.firstOrNull { it.customer.id == selectedCustomerId }
    val customerAccounts = selectedCustomer?.accounts.orEmpty()
    val selectedAccount = customerAccounts.firstOrNull { it.id == selectedAccountId }
        ?: customerAccounts.firstOrNull()

    val agendaItemForSelected = allAgendaItems.firstOrNull { it.account.id == selectedAccount?.id }
    val suggestedAmount = remember(selectedAccount?.id) {
        val rem = agendaItemForSelected?.remainingThisWeek ?: 0L
        if (rem > 0L) rem else selectedAccount?.weeklyAmount ?: 0L
    }

    var amountText by remember(selectedAccount?.id) {
        mutableStateOf(if (suggestedAmount > 0L) suggestedAmount.toString() else "")
    }
    var selectedDateEpoch by remember { mutableLongStateOf(DateHelper.todayEpochDay()) }
    var selectedMethod by remember { mutableStateOf(defaultMethod) }
    var notes by remember { mutableStateOf("") }
    var customerDropdownExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DarkSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Collect Payment",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Record weekly installment into ledger",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextMuted)
                }
            }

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
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = preselectedAccount == null) {
                                customerDropdownExpanded = true
                            }
                            .testTag("payment_customer_selector"),
                        shape = RoundedCornerShape(12.dp),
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
                                    text = selectedCustomer?.customer?.fullName ?: "Select customer",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (selectedCustomer != null) {
                                    Text(
                                        text = "${selectedCustomer.customer.placeArea} • ${selectedCustomer.accounts.size} account(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (preselectedAccount == null) {
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = "Choose customer",
                                    tint = DualBlueText
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = customerDropdownExpanded,
                        onDismissRequest = { customerDropdownExpanded = false }
                    ) {
                        customersWithAccounts.forEach { item ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = item.customer.fullName,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.customer.placeArea} • ${FinanceCalculator.formatInr(item.totalWeeklyDue)}/wk",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                },
                                onClick = {
                                    selectedCustomerId = item.customer.id
                                    val firstAcct = item.accounts.firstOrNull()
                                    if (firstAcct != null) {
                                        selectedAccountId = firstAcct.id
                                        val rem = allAgendaItems.firstOrNull { it.account.id == firstAcct.id }?.remainingThisWeek
                                        amountText = (if (rem != null && rem > 0L) rem else firstAcct.weeklyAmount).toString()
                                    }
                                    customerDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                if (customerAccounts.isNotEmpty()) {
                    Text(
                        text = "Finance Account",
                        style = MaterialTheme.typography.labelMedium,
                        color = DualBlueText,
                        maxLines = 1,
                        softWrap = false
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        customerAccounts.forEach { acct ->
                            val isSelected = selectedAccount?.id == acct.id
                            val dayLabel = CollectionDay.fromDayNumber(acct.collectionDayNumber).shortLabel
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedAccountId = acct.id
                                    val rem = allAgendaItems.firstOrNull { it.account.id == acct.id }?.remainingThisWeek
                                    amountText = (if (rem != null && rem > 0L) rem else acct.weeklyAmount).toString()
                                },
                                label = {
                                    Text(
                                        text = "${acct.accountCode} • ${acct.label} ($dayLabel)",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = blueFilterChipColors()
                            )
                        }
                    }
                }

                if (selectedAccount != null && agendaItemForSelected != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DualEmeraldSoft,
                        border = BorderStroke(1.dp, DualEmeraldBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Weekly Due: ${FinanceCalculator.formatInr(selectedAccount.weeklyAmount)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = "Paid this week: ${FinanceCalculator.formatInr(agendaItemForSelected.paidThisWeek)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusBadge(status = agendaItemForSelected.status)
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        amountText = input.filter { it.isDigit() }.take(7)
                        errorMessage = null
                    },
                    label = { Text("Payment Amount (₹) *", maxLines = 1, softWrap = false) },
                    singleLine = true,
                    colors = darkFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_amount_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                if (selectedAccount != null) {
                    val weekly = selectedAccount.weeklyAmount
                    val alreadyPaid = agendaItemForSelected?.paidThisWeek ?: 0L
                    val rem = agendaItemForSelected?.remainingThisWeek ?: weekly
                    val typedAmt = amountText.toLongOrNull() ?: 0L
                    if (typedAmt > 0L) {
                        val remainingAfter = (weekly - (alreadyPaid + typedAmt)).coerceAtLeast(0L)
                        val impactText = when {
                            remainingAfter > 0L ->
                                "Partial • ${FinanceCalculator.formatInr(remainingAfter)} remains unpaid"
                            alreadyPaid + typedAmt > weekly ->
                                "Full + ${FinanceCalculator.formatInr((alreadyPaid + typedAmt) - weekly)} extra"
                            else ->
                                "Full weekly settlement • ₹0 balance"
                        }
                        Text(
                            text = impactText,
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
                                onClick = { amountText = rem.toString() },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, DarkBorder),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("payment_quick_due")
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
                            onClick = { amountText = weekly.toString() },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, DarkBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("payment_quick_full")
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
                            onClick = { amountText = (weekly / 2L).toString() },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, DarkBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("payment_quick_half")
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

                Text(
                    text = "Payment Date",
                    style = MaterialTheme.typography.labelMedium,
                    color = DualBlueText,
                    maxLines = 1,
                    softWrap = false
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val today = DateHelper.todayEpochDay()
                    FilterChip(
                        selected = selectedDateEpoch == today,
                        onClick = { selectedDateEpoch = today },
                        label = { Text("Today", maxLines = 1, softWrap = false) },
                        colors = blueFilterChipColors()
                    )
                    FilterChip(
                        selected = selectedDateEpoch == today - 1L,
                        onClick = { selectedDateEpoch = today - 1L },
                        label = { Text("Yesterday", maxLines = 1, softWrap = false) },
                        colors = blueFilterChipColors()
                    )
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DarkBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Pick Date",
                            tint = DualBlueText,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = DateHelper.formatShortDate(selectedDateEpoch),
                            color = DualBlueText,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = "Payment Method",
                    style = MaterialTheme.typography.labelMedium,
                    color = DualBlueText,
                    maxLines = 1,
                    softWrap = false
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentMethod.entries.forEach { method ->
                        val methodTag = "payment_method_chip_${method.label.lowercase().replace(" ", "_")}"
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
                            colors = emeraldFilterChipColors()
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)", maxLines = 1, softWrap = false) },
                    singleLine = true,
                    colors = darkFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusOverdueText
                    )
                }

                Button(
                    onClick = {
                        val amt = amountText.toLongOrNull() ?: 0L
                        val acct = selectedAccount
                        when {
                            acct == null -> errorMessage = "Please select a finance account."
                            amt <= 0L -> errorMessage = "Enter a valid payment amount."
                            else -> onSubmit(acct, amt, selectedDateEpoch, selectedMethod, notes)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("record_payment_submit_button"),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DualEmerald,
                        contentColor = PureWhite
                    )
                ) {
                    Text(
                        text = "Record Payment",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
