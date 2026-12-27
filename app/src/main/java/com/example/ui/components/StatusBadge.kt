package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PaymentStatus
import com.example.ui.theme.DukaanTheme

@Composable
fun StatusBadge(
    status: PaymentStatus,
    modifier: Modifier = Modifier
) {
    val ext = DukaanTheme.extendedColors
    val (bg, fg) = when (status) {
        PaymentStatus.PAID,
        PaymentStatus.RECEIVED,
        PaymentStatus.IN_STOCK -> ext.positiveContainer to ext.positive

        PaymentStatus.PARTIAL,
        PaymentStatus.PENDING,
        PaymentStatus.LOW_STOCK -> ext.warningContainer to ext.warning

        PaymentStatus.CREDIT -> ext.infoContainer to ext.info

        PaymentStatus.OUT_OF_STOCK -> ext.negativeContainer to ext.negative
    }
    TonePill(
        text = stringResource(status.labelRes),
        background = bg,
        contentColor = fg,
        showDot = true,
        modifier = modifier
    )
}

@Composable
fun TonePill(
    text: String,
    background: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = false
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(contentColor)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1
        )
    }
}
