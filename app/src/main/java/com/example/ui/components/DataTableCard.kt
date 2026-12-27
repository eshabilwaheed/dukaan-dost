package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.DukaanTheme

@Immutable
data class TableColumn<T>(
    val header: String,
    val width: Dp,
    val alignEnd: Boolean = false,
    val cell: @Composable (T) -> Unit
)

@Composable
fun <T> DataTableCard(
    title: String,
    subtitle: String? = null,
    rows: List<T>,
    columns: List<TableColumn<T>>,
    emptyMessage: String? = null,
    modifier: Modifier = Modifier,
    headerAction: (@Composable () -> Unit)? = null
) {
    val ext = DukaanTheme.extendedColors
    val scrollState = rememberScrollState()
    val resolvedEmptyMessage = emptyMessage ?: stringResource(R.string.empty_records)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                if (headerAction != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    headerAction()
                }
            }

            if (rows.isEmpty()) {
                HorizontalDivider(color = ext.subtleBorder)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Inbox,
                        contentDescription = null,
                        tint = ext.mutedText,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = resolvedEmptyMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.mutedText,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(scrollState)
                ) {
                    // Header row
                    Row(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                            .padding(horizontal = 18.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        columns.forEach { col ->
                            Box(
                                modifier = Modifier.width(col.width),
                                contentAlignment = if (col.alignEnd) Alignment.CenterEnd else Alignment.CenterStart
                            ) {
                                Text(
                                    text = col.header.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = ext.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    rows.forEachIndexed { index, item ->
                        HorizontalDivider(color = ext.subtleBorder)
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            columns.forEach { col ->
                                Box(
                                    modifier = Modifier
                                        .width(col.width)
                                        .padding(end = if (col.alignEnd) 0.dp else 8.dp),
                                    contentAlignment = if (col.alignEnd) Alignment.CenterEnd else Alignment.CenterStart
                                ) {
                                    col.cell(item)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}
