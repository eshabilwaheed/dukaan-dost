package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BusinessProfile
import com.example.ui.navigation.DukaanDestination
import com.example.ui.theme.BrassGold
import com.example.ui.theme.DukaanTheme
import com.example.util.LocaleHelper

@Composable
fun DukaanSidebar(
    currentDestination: DukaanDestination,
    businessProfile: BusinessProfile,
    lowStockBadgeCount: Int,
    onSelectDestination: (DukaanDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = DukaanTheme.extendedColors
    val scrollState = rememberScrollState()
    val appName = stringResource(R.string.app_name)
    val businessTypeLabel = stringResource(businessProfile.businessType.labelRes)
    val businessMeta = buildString {
        append(businessTypeLabel)
        if (businessProfile.address.isNotBlank()) {
            append("  •  ")
            append(businessProfile.address)
        }
        append("  •  ")
        append(LocaleHelper.ltr(businessProfile.currencyCode))
    }

    Surface(
        modifier = modifier
            .width(276.dp)
            .fillMaxHeight(),
        color = ext.sidebarContainer,
        contentColor = ext.sidebarContent
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 14.dp, vertical = 16.dp)
        ) {
            // Configurable Brand Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Storefront,
                        contentDescription = appName,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = appName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.brand_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.sidebarMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Active business badge (editable via Settings)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectDestination(DukaanDestination.SETTINGS) }
                    .testTag("sidebar_business_badge"),
                shape = RoundedCornerShape(12.dp),
                color = Color.White.copy(alpha = 0.08f)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Text(
                        text = businessProfile.businessName.ifBlank { stringResource(R.string.my_business_fallback) },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = businessMeta,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.sidebarMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Grouped Navigation Items (all 10 core modules)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                DukaanDestination.grouped.forEachIndexed { groupIdx, (group, items) ->
                    if (groupIdx > 0) Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(group.titleRes).uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ext.sidebarMuted.copy(alpha = 0.78f),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                    items.forEach { destination ->
                        val selected = destination == currentDestination
                        SidebarNavItem(
                            destination = destination,
                            selected = selected,
                            badgeCount = if (destination == DukaanDestination.INVENTORY) lowStockBadgeCount else 0,
                            onClick = { onSelectDestination(destination) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            Spacer(modifier = Modifier.height(8.dp))

            // Settings navigation item
            SidebarNavItem(
                destination = DukaanDestination.SETTINGS,
                selected = currentDestination == DukaanDestination.SETTINGS,
                badgeCount = 0,
                onClick = { onSelectDestination(DukaanDestination.SETTINGS) }
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Owner profile footer (clickable to edit in Settings)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectDestination(DukaanDestination.SETTINGS) }
                    .testTag("sidebar_owner_footer")
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(BrassGold.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    val initials = businessProfile.ownerName
                        .trim()
                        .split(" ")
                        .filter { it.isNotBlank() }
                        .take(2)
                        .joinToString("") { it.first().uppercaseChar().toString() }
                    if (initials.isNotEmpty()) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = BrassGold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = stringResource(R.string.owner_role_default),
                            tint = BrassGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = businessProfile.ownerName.ifBlank { stringResource(R.string.owner_role_default) },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (businessProfile.phoneNumber.isNotBlank()) {
                            LocaleHelper.ltr(businessProfile.phoneNumber)
                        } else {
                            stringResource(R.string.owner_role_default)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.sidebarMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SidebarNavItem(
    destination: DukaanDestination,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit
) {
    val ext = DukaanTheme.extendedColors
    val bgColor = if (selected) ext.sidebarActiveItem else Color.Transparent
    val contentColor = if (selected) Color.White else ext.sidebarMuted

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .testTag("nav_item_${destination.route}")
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
            contentDescription = stringResource(destination.labelRes),
            tint = if (selected) BrassGold else contentColor,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = stringResource(destination.labelRes),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(BrassGold)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = LocaleHelper.ltr(badgeCount.toString()),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF2D1E00)
                )
            }
        } else if (!destination.isFoundationReady) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f))
            )
        }
    }
}
