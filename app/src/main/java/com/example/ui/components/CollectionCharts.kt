package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AgendaAccountItem
import com.example.domain.CollectionChartPoint
import com.example.domain.FinanceCalculator
import com.example.domain.MethodBreakdown
import com.example.domain.PaymentMethod
import com.example.domain.PaymentStatus
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.DualBlue
import com.example.ui.theme.DualBlueBorder
import com.example.ui.theme.DualBlueSoft
import com.example.ui.theme.DualBlueText
import com.example.ui.theme.DualEmerald
import com.example.ui.theme.DualEmeraldText
import com.example.ui.theme.StatusOverdueBg
import com.example.ui.theme.StatusOverdueText
import com.example.ui.theme.StatusPaidBg
import com.example.ui.theme.StatusPaidText
import com.example.ui.theme.StatusPartialBg
import com.example.ui.theme.StatusPartialText
import com.example.ui.theme.StatusPendingBg
import com.example.ui.theme.StatusPendingText
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun GroupedCollectionBarChart(
    title: String,
    subtitle: String,
    points: List<CollectionChartPoint>,
    modifier: Modifier = Modifier,
    chartTestTag: String = "collection_bar_chart"
) {
    val defaultIndex = remember(points) {
        points.indexOfFirst { it.isCurrent }.takeIf { it >= 0 } ?: 0
    }
    var selectedIndex by remember(points) { mutableIntStateOf(defaultIndex) }
    LaunchedEffect(defaultIndex) {
        if (selectedIndex !in points.indices) {
            selectedIndex = defaultIndex
        }
    }

    val maxValue = remember(points) {
        points.maxOfOrNull { maxOf(it.expected, it.collected) }?.coerceAtLeast(1L) ?: 1L
    }
    val hasAnyData = remember(points) {
        points.any { it.expected > 0L || it.collected > 0L }
    }

    FintechCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag(chartTestTag),
        contentPadding = 16.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendDot(color = DualBlue.copy(alpha = 0.65f), label = "Expected")
                ChartLegendDot(color = DualEmerald, label = "Collected")
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (points.isEmpty() || !hasAnyData) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DarkSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No scheduled collections or payments yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            val animProgress by animateFloatAsState(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 450),
                label = "chart_bars_anim"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Peak ${FinanceCalculator.formatInr(maxValue)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "Tap bar for details",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val width = size.width
                val height = size.height
                val topPad = 8.dp.toPx()
                val bottomPad = 4.dp.toPx()
                val chartHeight = (height - topPad - bottomPad).coerceAtLeast(1f)
                val count = points.size.coerceAtLeast(1)
                val slotWidth = width / count.toFloat()

                val gridStroke = 1.dp.toPx()
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                listOf(0f, 0.5f, 1f).forEach { level ->
                    val y = topPad + chartHeight * (1f - level)
                    drawLine(
                        color = DarkBorder,
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = gridStroke,
                        pathEffect = if (level > 0f) dashEffect else null
                    )
                }

                val barPairWidth = (slotWidth * 0.62f).coerceAtMost(38.dp.toPx())
                val singleBarWidth = ((barPairWidth - 4.dp.toPx()) / 2f).coerceAtLeast(6.dp.toPx())
                val gap = 4.dp.toPx()
                val corner = CornerRadius(5.dp.toPx(), 5.dp.toPx())

                points.forEachIndexed { index, point ->
                    val slotLeft = index * slotWidth
                    if (index == selectedIndex) {
                        drawRoundRect(
                            color = DarkSurfaceElevated,
                            topLeft = Offset(slotLeft + 3.dp.toPx(), 0f),
                            size = Size(
                                width = (slotWidth - 6.dp.toPx()).coerceAtLeast(1f),
                                height = height
                            ),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                        )
                    }

                    val expectedRatio = (point.expected.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
                    val collectedRatio = (point.collected.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)

                    val expectedH = (chartHeight * expectedRatio * animProgress)
                        .let { if (point.expected > 0L) maxOf(it, 4.dp.toPx()) else 0f }
                    val collectedH = (chartHeight * collectedRatio * animProgress)
                        .let { if (point.collected > 0L) maxOf(it, 4.dp.toPx()) else 0f }

                    val groupLeft = slotLeft + (slotWidth - (singleBarWidth * 2f + gap)) / 2f
                    val baseY = topPad + chartHeight

                    if (expectedH > 0f) {
                        drawRoundRect(
                            color = if (index == selectedIndex) {
                                DualBlue.copy(alpha = 0.72f)
                            } else {
                                DualBlue.copy(alpha = 0.42f)
                            },
                            topLeft = Offset(groupLeft, baseY - expectedH),
                            size = Size(singleBarWidth, expectedH),
                            cornerRadius = corner
                        )
                    }

                    if (collectedH > 0f) {
                        drawRoundRect(
                            color = if (index == selectedIndex) DualEmeraldText else DualEmerald,
                            topLeft = Offset(groupLeft + singleBarWidth + gap, baseY - collectedH),
                            size = Size(singleBarWidth, collectedH),
                            cornerRadius = corner
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                points.forEachIndexed { index, point ->
                    val isSelected = index == selectedIndex
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) DualBlueSoft else Color.Transparent)
                            .clickable { selectedIndex = index }
                            .padding(vertical = 6.dp, horizontal = 2.dp)
                            .testTag("${chartTestTag}_bar_$index"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = point.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected || point.isCurrent) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isSelected -> DualBlueText
                                point.isCurrent -> DualEmeraldText
                                else -> TextMuted
                            },
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                        if (point.isCurrent) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(DualEmeraldText)
                            )
                        }
                    }
                }
            }

            val selectedPoint = points.getOrNull(selectedIndex)
            if (selectedPoint != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DarkSurfaceElevated,
                    border = BorderStroke(1.dp, DualBlueBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedPoint.fullLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            val pct = if (selectedPoint.expected > 0L) {
                                ((selectedPoint.collected * 100L) / selectedPoint.expected).toInt().coerceIn(0, 100)
                            } else if (selectedPoint.collected > 0L) 100 else 0
                            Text(
                                text = "$pct% collected",
                                style = MaterialTheme.typography.labelSmall,
                                color = DualEmeraldText,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            ChartMetricColumn(
                                label = "Expected",
                                amount = selectedPoint.expected,
                                valueColor = DualBlueText,
                                modifier = Modifier.weight(1f)
                            )
                            ChartMetricColumn(
                                label = "Collected",
                                amount = selectedPoint.collected,
                                valueColor = DualEmeraldText,
                                modifier = Modifier.weight(1f)
                            )
                            ChartMetricColumn(
                                label = "Pending",
                                amount = selectedPoint.pending,
                                valueColor = if (selectedPoint.pending > 0L) StatusPartialText else TextMuted,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TodayCollectionBreakdownCard(
    todayExpected: Long,
    todayCollected: Long,
    todayPending: Long,
    todayItems: List<AgendaAccountItem>,
    todayMethodBreakdown: List<MethodBreakdown>,
    modifier: Modifier = Modifier
) {
    val paidCount = todayItems.count { it.status == PaymentStatus.PAID }
    val partialCount = todayItems.count { it.status == PaymentStatus.PARTIAL }
    val pendingCount = todayItems.count { it.status == PaymentStatus.PENDING }
    val overdueCount = todayItems.count { it.status == PaymentStatus.OVERDUE }
    val totalVolume = (todayCollected + todayPending).coerceAtLeast(todayExpected).coerceAtLeast(1L)

    val collectedWeight = (todayCollected.toFloat() / totalVolume.toFloat()).coerceIn(0f, 1f)
    val pendingWeight = (todayPending.toFloat() / totalVolume.toFloat()).coerceIn(0f, (1f - collectedWeight).coerceAtLeast(0f))

    FintechCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("today_collection_chart_card"),
        contentPadding = 16.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Today's Breakdown",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChartLegendDot(color = DualEmerald, label = "Collected")
                ChartLegendDot(color = DualBlue, label = "Pending")
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "${todayItems.size} scheduled account(s) today",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(12.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(50))
        ) {
            drawRect(color = DarkSurfaceElevated, size = size)
            val collectedW = size.width * collectedWeight
            val pendingW = size.width * pendingWeight
            if (collectedW > 0f) {
                drawRect(
                    color = DualEmerald,
                    topLeft = Offset.Zero,
                    size = Size(collectedW, size.height)
                )
            }
            if (pendingW > 0f) {
                drawRect(
                    color = DualBlue.copy(alpha = 0.65f),
                    topLeft = Offset(collectedW, 0f),
                    size = Size(pendingW, size.height)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusCountPill(
                label = "Paid",
                count = paidCount,
                bg = StatusPaidBg,
                fg = StatusPaidText,
                modifier = Modifier.weight(1f)
            )
            StatusCountPill(
                label = "Partial",
                count = partialCount,
                bg = StatusPartialBg,
                fg = StatusPartialText,
                modifier = Modifier.weight(1f)
            )
            StatusCountPill(
                label = "Pending",
                count = pendingCount,
                bg = StatusPendingBg,
                fg = StatusPendingText,
                modifier = Modifier.weight(1f)
            )
            StatusCountPill(
                label = "Overdue",
                count = overdueCount,
                bg = StatusOverdueBg,
                fg = StatusOverdueText,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = DarkBorder)
        Spacer(modifier = Modifier.height(12.dp))

        MethodSplitSection(
            title = "Today by Payment Method",
            breakdown = todayMethodBreakdown
        )
    }
}

@Composable
fun MethodSplitSection(
    title: String,
    breakdown: List<MethodBreakdown>,
    modifier: Modifier = Modifier
) {
    val totalCollected = breakdown.sumOf { it.amount }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            CurrencyText(
                text = FinanceCalculator.formatInr(totalCollected),
                style = MaterialTheme.typography.labelLarge,
                color = DualEmeraldText
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
        ) {
            drawRect(color = DarkSurfaceElevated, size = size)
            if (totalCollected > 0L) {
                var startX = 0f
                breakdown.forEach { item ->
                    if (item.amount > 0L) {
                        val segW = size.width * (item.amount.toFloat() / totalCollected.toFloat())
                        drawRect(
                            color = methodColor(item.method),
                            topLeft = Offset(startX, 0f),
                            size = Size(segW, size.height)
                        )
                        startX += segW
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            breakdown.forEach { item ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = DarkSurfaceElevated,
                    border = BorderStroke(1.dp, DarkBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(methodColor(item.method))
                            )
                            Text(
                                text = item.method.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        CurrencyText(
                            text = FinanceCalculator.formatInr(item.amount),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${item.count} txn${if (item.count == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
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

private fun methodColor(method: PaymentMethod): Color = when (method) {
    PaymentMethod.CASH -> DualEmerald
    PaymentMethod.UPI -> DualBlue
    PaymentMethod.BANK_TRANSFER -> DualBlueText
}

@Composable
private fun ChartLegendDot(
    color: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ChartMetricColumn(
    label: String,
    amount: Long,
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
            text = FinanceCalculator.formatInr(amount),
            style = MaterialTheme.typography.titleSmall,
            color = valueColor
        )
    }
}

@Composable
private fun StatusCountPill(
    label: String,
    count: Int,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CurrencyText(
                text = count.toString(),
                style = MaterialTheme.typography.titleSmall,
                color = fg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }
    }
}
