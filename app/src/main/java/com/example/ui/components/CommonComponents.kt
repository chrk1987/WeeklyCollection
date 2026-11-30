package com.example.ui.components

import androidx.compose.material.icons.rounded.Event
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timelapse
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.DateHelper
import com.example.domain.FinanceCalculator
import com.example.domain.PaymentMethod
import com.example.domain.PaymentStatus
import com.example.domain.PaymentWithContext
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.DualBlueBorder
import com.example.ui.theme.DualBlueSoft
import com.example.ui.theme.DualBlueText
import com.example.ui.theme.DualEmeraldBorder
import com.example.ui.theme.DualEmeraldSoft
import com.example.ui.theme.DualEmeraldText
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusOverdueBg
import com.example.ui.theme.StatusOverdueBorder
import com.example.ui.theme.StatusOverdueText
import com.example.ui.theme.StatusPaidBg
import com.example.ui.theme.StatusPaidBorder
import com.example.ui.theme.StatusPaidText
import com.example.ui.theme.StatusPartialBg
import com.example.ui.theme.StatusPartialBorder
import com.example.ui.theme.StatusPartialText
import com.example.ui.theme.StatusPendingBg
import com.example.ui.theme.StatusPendingBorder
import com.example.ui.theme.StatusPendingText
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

@Composable
fun FintechCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = DarkSurface,
    borderColor: Color = DarkBorder,
    contentPadding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = if (onClick != null) {
        modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    } else {
        modifier
    }
    Surface(
        modifier = cardModifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun CurrencyText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = TextPrimary,
    fontWeight: FontWeight = FontWeight.Bold
) {
    Text(
        text = text,
        modifier = modifier,
        style = style.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = fontWeight,
            fontFeatureSettings = "tnum"
        ),
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun StatusBadge(
    status: PaymentStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg, border, icon) = when (status) {
        PaymentStatus.PAID -> QuadStyle(
            StatusPaidBg, StatusPaidText, StatusPaidBorder, Icons.Rounded.CheckCircle
        )
        PaymentStatus.PARTIAL -> QuadStyle(
            StatusPartialBg, StatusPartialText, StatusPartialBorder, Icons.Rounded.Timelapse
        )
        PaymentStatus.PENDING -> QuadStyle(
            StatusPendingBg, StatusPendingText, StatusPendingBorder, Icons.Rounded.Schedule
        )
        PaymentStatus.OVERDUE -> QuadStyle(
            StatusOverdueBg, StatusOverdueText, StatusOverdueBorder, Icons.Rounded.WarningAmber
        )
        PaymentStatus.UPCOMING -> QuadStyle(
            DualBlueSoft, DualBlueText, DualBlueBorder, Icons.Rounded.Event
        )
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = status.label,
            tint = fg,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MethodBadge(
    methodLabel: String,
    modifier: Modifier = Modifier
) {
    val method = PaymentMethod.fromLabel(methodLabel)
    val (bg, fg, icon) = when (method) {
        PaymentMethod.CASH -> Triple(DualEmeraldSoft, DualEmeraldText, Icons.Rounded.Payments)
        PaymentMethod.UPI -> Triple(DualBlueSoft, DualBlueText, Icons.Rounded.QrCode2)
        PaymentMethod.BANK_TRANSFER -> Triple(DualBlueSoft, DualBlueText, Icons.Rounded.AccountBalance)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = method.label,
            tint = fg,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = method.shortLabel,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CustomerAvatar(
    initials: String,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    isAccent: Boolean = false
) {
    val bg = if (isAccent) DualEmeraldSoft else DualBlueSoft
    val fg = if (isAccent) DualEmeraldText else DualBlueText
    val border = if (isAccent) DualEmeraldBorder else DualBlueBorder
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials.ifBlank { "WC" },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = DualEmeraldText,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier
) {
    FintechCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = 22.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(DualBlueSoft)
                    .border(1.dp, DualBlueBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = DualBlueText,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun ReceiptBadge(
    receiptNumber: String,
    modifier: Modifier = Modifier
) {
    val label = receiptNumber.ifBlank { "RCP-0000" }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(DarkSurfaceElevated)
            .border(1.dp, DarkBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Receipt,
            contentDescription = "Receipt $label",
            tint = DualBlueText,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = DualBlueText,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PaymentReceiptDialog(
    item: PaymentWithContext,
    onDismiss: () -> Unit,
    onOpenCustomer: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val receiptNo = item.payment.receiptNumber.ifBlank { "RCP-${1000 + item.payment.id}" }
    val isPartial = item.accountWeeklyAmount > 0L && item.payment.amount < item.accountWeeklyAmount
    val dateLabel = DateHelper.formatFullDate(item.payment.paymentDateEpochDay)
    val timeLabel = DateHelper.formatTime(item.payment.paymentTimeMillis)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Payment Receipt",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    ReceiptBadge(receiptNumber = receiptNo)
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadge(status = if (isPartial) PaymentStatus.PARTIAL else PaymentStatus.PAID)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DualEmeraldSoft,
                    border = BorderStroke(1.dp, DualEmeraldBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isPartial) "Partial Amount Paid" else "Amount Paid",
                            style = MaterialTheme.typography.labelMedium,
                            color = DualEmeraldText,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        CurrencyText(
                            text = FinanceCalculator.formatInr(item.payment.amount),
                            style = MaterialTheme.typography.headlineMedium,
                            color = DualEmeraldText
                        )
                        if (isPartial) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Weekly Installment: ${FinanceCalculator.formatInr(item.accountWeeklyAmount)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                ReceiptDetailRow("Customer", item.customerName)
                if (item.customerPlace.isNotBlank()) {
                    ReceiptDetailRow("Area", item.customerPlace)
                }
                ReceiptDetailRow("Account", "${item.accountCode} • ${item.accountLabel}")
                ReceiptDetailRow("Method", item.payment.method)
                ReceiptDetailRow("Date & Time", "$dateLabel • $timeLabel")
                if (item.clearedWeeksLabel.isNotBlank()) {
                    ReceiptDetailRow("For Week", item.clearedWeeksLabel)
                }
                if (item.payment.notes.isNotBlank()) {
                    ReceiptDetailRow("Note", item.payment.notes)
                }

                HorizontalDivider(color = DarkBorder)

                OutlinedButton(
                    onClick = {
                        val summary = buildString {
                            appendLine("WeeklyCollect Receipt: $receiptNo")
                            appendLine("Customer: ${item.customerName}")
                            appendLine("Account: ${item.accountCode} (${item.accountLabel})")
                            appendLine("Paid: ${FinanceCalculator.formatInr(item.payment.amount)} via ${item.payment.method}")
                            if (item.clearedWeeksLabel.isNotBlank()) appendLine("For: ${item.clearedWeeksLabel}")
                            append("Date: $dateLabel $timeLabel")
                        }
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Payment Receipt", summary))
                        Toast.makeText(context, "Receipt $receiptNo copied", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DualBlueBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .testTag("copy_receipt_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = DualBlueText
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Copy Receipt Details",
                        color = DualBlueText,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        confirmButton = {
            if (onOpenCustomer != null) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenCustomer()
                    }
                ) {
                    Text(
                        text = "View Customer",
                        color = DualEmeraldText,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Done",
                        color = DualBlueText,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        },
        dismissButton = {
            if (onOpenCustomer != null) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Close",
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    )
}

@Composable
private fun ReceiptDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            maxLines = 1,
            softWrap = false
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class QuadStyle(
    val bg: Color,
    val fg: Color,
    val border: Color,
    val icon: ImageVector
)

/** "ID 201" pill shown after a customer's name. Renders nothing when the ID is blank. */
@Composable
fun CustomerIdPill(code: String, modifier: Modifier = Modifier) {
    if (code.isBlank()) return
    Surface(
        shape = RoundedCornerShape(50),
        color = DualBlueSoft,
        border = BorderStroke(1.dp, DualBlueBorder),
        modifier = modifier.testTag("customer_code_badge")
    ) {
        Text(
            text = "ID $code",
            style = MaterialTheme.typography.labelSmall,
            color = DualBlueText,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}
