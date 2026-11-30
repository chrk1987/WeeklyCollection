package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.FinanceCalculator
import com.example.domain.MoneyInMarket
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DualBlueText
import com.example.ui.theme.DualEmeraldText
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Agent Profile → "My Business": how much was given to customers, how much they still have to
 * return, and the profit, for running loans, completed loans, all time and per area. Amounts stay
 * hidden until the eye is tapped (the phone is often shown to customers).
 */
@Composable
fun AgentMoneySummary(
    money: MoneyInMarket,
    byArea: List<Pair<String, MoneyInMarket>>,
    modifier: Modifier = Modifier
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    fun inr(amount: Long) = if (visible) FinanceCalculator.formatInr(amount) else "₹ ••••"

    FintechCard(contentPadding = 16.dp, modifier = modifier.fillMaxWidth().testTag("agent_money_summary")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("My Business", style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                Text(
                    "Money given, to be returned and profit",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
            Icon(
                imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = if (visible) "Hide amounts" else "Show amounts",
                tint = TextMuted,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable { visible = !visible }
                    .padding(7.dp)
                    .testTag("agent_money_toggle")
            )
        }

        // Headline: total profit so far
        Spacer(modifier = Modifier.height(12.dp))
        Text("Profit earned so far", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Text(
            inr(money.totalProfitEarned),
            style = MaterialTheme.typography.headlineSmall,
            color = DualEmeraldText,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag("agent_profit_earned")
        )
        Text(
            if (visible) "Expected when all running loans finish: ${FinanceCalculator.formatInr(money.totalProfitEarned + money.expectedProfit - money.earnedProfit)}"
            else "Tap the eye to see amounts",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )

        SummarySection("Running loans (${money.runningLoans})") {
            AmountRow("Given to customers", inr(money.invested))
            AmountRow("To be returned in total", inr(money.collected + money.toCollect))
            AmountRow("Returned so far", inr(money.collected), DualEmeraldText)
            AmountRow("Still to collect", inr(money.toCollect), DualBlueText, bold = true)
            AmountRow("Profit expected", inr(money.expectedProfit))
            AmountRow("Profit earned so far", inr(money.earnedProfit), DualEmeraldText)
            if (visible && money.runningLoans > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { money.collectedPercent / 100f },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = DualEmeraldText,
                    trackColor = DarkBorder
                )
                Text("${money.collectedPercent}% returned", style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
        }

        SummarySection("Completed loans (${money.completedLoans})") {
            AmountRow("Given", inr(money.completedInvested))
            AmountRow("Returned", inr(money.completedReturned), DualEmeraldText)
            AmountRow("Profit", inr(money.completedProfit), DualEmeraldText, bold = true)
        }

        SummarySection("All time") {
            AmountRow("Total given", inr(money.totalGiven))
            AmountRow("Total returned", inr(money.totalCollected), DualEmeraldText)
            AmountRow("Total profit earned", inr(money.totalProfitEarned), DualEmeraldText, bold = true)
        }

        if (byArea.isNotEmpty()) {
            SummarySection("By area") {
                byArea.forEach { (area, m) ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(area, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${m.runningLoans} running • ${m.completedLoans} completed • given ${inr(m.invested)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(inr(m.toCollect), style = MaterialTheme.typography.bodyMedium, color = DualBlueText, fontWeight = FontWeight.Bold)
                            Text("to collect", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            "Profit = what customers repay minus what was given. A loan moves to Completed when every instalment is paid. " +
                "Loans with a future given date are not counted until they start.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )
    }
}

@Composable
private fun SummarySection(title: String, content: @Composable () -> Unit) {
    Spacer(modifier = Modifier.height(12.dp))
    HorizontalDivider(color = DarkBorder)
    Spacer(modifier = Modifier.height(10.dp))
    Text(title, style = MaterialTheme.typography.labelLarge, color = TextSecondary, fontWeight = FontWeight.SemiBold)
    Spacer(modifier = Modifier.height(4.dp))
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { content() }
}

@Composable
private fun AmountRow(label: String, value: String, color: Color = TextPrimary, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}
