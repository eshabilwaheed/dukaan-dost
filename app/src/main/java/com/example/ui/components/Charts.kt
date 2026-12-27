package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChartPoint
import com.example.data.model.TimeRange
import com.example.ui.theme.DukaanTheme
import com.example.util.LocaleHelper
import com.example.util.PkrFormatter
import kotlin.math.max

@Composable
private fun localizedChartLabel(raw: String): String = when (raw) {
    "Mon" -> stringResource(R.string.chart_day_mon)
    "Tue" -> stringResource(R.string.chart_day_tue)
    "Wed" -> stringResource(R.string.chart_day_wed)
    "Thu" -> stringResource(R.string.chart_day_thu)
    "Fri" -> stringResource(R.string.chart_day_fri)
    "Sat" -> stringResource(R.string.chart_day_sat)
    "Sun" -> stringResource(R.string.chart_day_sun)
    else -> if (raw.length == 2 && raw.startsWith("W") && raw[1].isDigit()) {
        stringResource(R.string.chart_week_label, LocaleHelper.ltr(raw[1].toString()))
    } else {
        LocaleHelper.ltr(raw)
    }
}

@Composable
fun CashflowBarChartCard(
    title: String,
    subtitle: String,
    points: List<ChartPoint>,
    selectedRange: TimeRange,
    onRangeSelected: (TimeRange) -> Unit,
    modifier: Modifier = Modifier,
    currencyCode: String = "PKR"
) {
    val ext = DukaanTheme.extendedColors
    val revenueColor = MaterialTheme.colorScheme.primary
    val expenseColor = ext.warning
    val gridColor = ext.subtleBorder
    val maxVal = max(points.maxOfOrNull { max(it.revenuePkr, it.expensePkr) } ?: 1.0, 1.0)
    val ltrCurrency = LocaleHelper.ltr(currencyCode)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TimeRange.entries.forEach { range ->
                        val selected = range == selectedRange
                        FilterChip(
                            selected = selected,
                            onClick = { onRangeSelected(range) },
                            label = {
                                Text(
                                    text = stringResource(range.labelRes),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = ext.subtleBorder,
                                selectedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("range_chip_${range.name.lowercase()}")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendItem(
                    color = revenueColor,
                    label = stringResource(R.string.dashboard_chart_sales, ltrCurrency)
                )
                LegendItem(
                    color = expenseColor,
                    label = stringResource(R.string.dashboard_chart_expenses, ltrCurrency)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Keep time-series plot and axes left-to-right so numeric trends remain easy to scan in RTL mode
            val hasData = points.any { it.revenuePkr > 0.0 || it.expensePkr > 0.0 }
            if (!hasData) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BarChart,
                            contentDescription = null,
                            tint = ext.mutedText,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = stringResource(R.string.empty_chart),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.mutedText,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.chart_empty_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(
                            modifier = Modifier
                                .width(56.dp)
                                .height(168.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = PkrFormatter.formatCompact(maxVal, showPrefix = false),
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText
                            )
                            Text(
                                text = PkrFormatter.formatCompact(maxVal * 0.5, showPrefix = false),
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText
                            )
                            Text(
                                text = LocaleHelper.ltr(stringResource(R.string.chart_axis_zero)),
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(168.dp)
                            ) {
                                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                                listOf(0f, 0.5f, 1f).forEach { ratio ->
                                    val y = size.height * ratio
                                    drawLine(
                                        color = gridColor,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = 1.dp.toPx(),
                                        pathEffect = if (ratio < 1f) dash else null
                                    )
                                }

                                val slotWidth = size.width / points.size
                                val barWidth = (slotWidth * 0.28f).coerceIn(8.dp.toPx(), 20.dp.toPx())
                                val gap = 4.dp.toPx()
                                val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                                points.forEachIndexed { idx, point ->
                                    val centerX = slotWidth * idx + slotWidth / 2f
                                    if (point.revenuePkr > 0.0) {
                                        val revHeight = ((point.revenuePkr / maxVal).toFloat() * (size.height - 6.dp.toPx()))
                                            .coerceAtLeast(4.dp.toPx())
                                        drawRoundRect(
                                            color = revenueColor,
                                            topLeft = Offset(centerX - barWidth - gap / 2f, size.height - revHeight),
                                            size = Size(barWidth, revHeight),
                                            cornerRadius = radius
                                        )
                                    }
                                    if (point.expensePkr > 0.0) {
                                        val expHeight = ((point.expensePkr / maxVal).toFloat() * (size.height - 6.dp.toPx()))
                                            .coerceAtLeast(4.dp.toPx())
                                        drawRoundRect(
                                            color = expenseColor,
                                            topLeft = Offset(centerX + gap / 2f, size.height - expHeight),
                                            size = Size(barWidth, expHeight),
                                            cornerRadius = radius
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(modifier = Modifier.fillMaxWidth()) {
                                points.forEach { point ->
                                    Text(
                                        text = localizedChartLabel(point.label),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = ext.mutedText,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
private fun LegendItem(color: Color, label: String) {
    val ext = DukaanTheme.extendedColors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = ext.mutedText
        )
    }
}

@Composable
fun AllocationProgressBar(
    label: String,
    valueText: String,
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val ext = DukaanTheme.extendedColors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
        val clampedProgress = if (progress <= 0f) 0f else progress.coerceIn(0.03f, 1f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(100.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (clampedProgress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clampedProgress)
                        .height(8.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .background(color)
                )
            }
        }
    }
}
