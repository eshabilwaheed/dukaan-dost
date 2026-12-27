package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DukaanTheme

enum class MetricTone {
    EMERALD, TEAL, GOLD, CRIMSON, INFO, HERO_DARK
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    badgePositive: Boolean = true,
    tone: MetricTone = MetricTone.EMERALD,
    testTag: String? = null,
    onClick: (() -> Unit)? = null
) {
    val ext = DukaanTheme.extendedColors
    val isHero = tone == MetricTone.HERO_DARK

    val (iconBg, iconTint) = when (tone) {
        MetricTone.EMERALD -> ext.positiveContainer to ext.positive
        MetricTone.TEAL -> ext.tealContainer to ext.tealSeries
        MetricTone.GOLD -> ext.warningContainer to ext.warning
        MetricTone.CRIMSON -> ext.negativeContainer to ext.negative
        MetricTone.INFO -> ext.infoContainer to ext.info
        MetricTone.HERO_DARK -> Color.White.copy(alpha = 0.16f) to Color.White
    }

    val containerModifier = modifier
        .fillMaxWidth()
        .let { if (testTag != null) it.testTag(testTag) else it }
        .clip(MaterialTheme.shapes.large)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Surface(
        modifier = containerModifier,
        shape = MaterialTheme.shapes.large,
        color = if (isHero) Color.Transparent else MaterialTheme.colorScheme.surface,
        border = if (isHero) null else BorderStroke(1.dp, ext.subtleBorder),
        tonalElevation = 0.dp
    ) {
        val innerModifier = if (isHero) {
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF064E3B), Color(0xFF0B6E52))
                    )
                )
                .padding(16.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .padding(16.dp)
        }

        Column(modifier = innerModifier) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (badgeText != null) {
                    TonePill(
                        text = badgeText,
                        background = if (isHero) {
                            Color.White.copy(alpha = 0.18f)
                        } else if (badgePositive) {
                            ext.positiveContainer
                        } else {
                            ext.negativeContainer
                        },
                        contentColor = if (isHero) {
                            Color(0xFFD1FAE5)
                        } else if (badgePositive) {
                            ext.positive
                        } else {
                            ext.negative
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = if (isHero) Color(0xFFD1FAE5) else ext.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = if (isHero) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (isHero) Color.White.copy(alpha = 0.78f) else ext.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
