package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.RentStatus
import com.example.data.model.TenantWithDetails
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoveOutStatusBadge
import com.example.ui.components.NestPgCard
import com.example.ui.components.RentStatusBadge
import com.example.ui.components.moveOutAccentColor
import com.example.ui.components.rentStatusAccentColor
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.EditorialHoney
import com.example.ui.theme.EditorialInk
import com.example.ui.theme.LocalNestPgDarkTheme
import com.example.ui.util.BillingMonthUtil
import com.example.ui.util.ShareReceiptUtil
import com.example.ui.viewmodel.PgUiState

@Composable
fun TenantsScreen(
    uiState: PgUiState,
    onSearchChange: (String) -> Unit,
    onToggleVacated: (Boolean) -> Unit,
    onCheckInTenant: () -> Unit,
    onSelectTenant: (TenantWithDetails) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = uiState.profile.currencySymbol
    val activeCount = uiState.tenants.count { it.tenant.isActive }
    val vacatedCount = uiState.tenants.count { !it.tenant.isActive }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.tenants_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "$activeCount Active · $vacatedCount Vacated",
                    fontFamily = DmMonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            OutlinedTextField(
                value = uiState.tenantSearchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.search_tenants_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.tenantSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tenant_search_input")
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !uiState.showVacatedTenants,
                    onClick = { onToggleVacated(false) },
                    label = { Text("${stringResource(R.string.filter_active)} ($activeCount)") },
                    modifier = Modifier.testTag("filter_active_tenants")
                )
                FilterChip(
                    selected = uiState.showVacatedTenants,
                    onClick = { onToggleVacated(true) },
                    label = { Text("${stringResource(R.string.filter_vacated)} ($vacatedCount)") },
                    modifier = Modifier.testTag("filter_vacated_tenants")
                )
            }
        }

        if (uiState.filteredTenants.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Group,
                    title = stringResource(R.string.empty_tenants_title),
                    subtitle = if (uiState.rooms.isEmpty()) {
                        "Add at least one room first, then check in tenants to track beds and monthly rent."
                    } else {
                        stringResource(R.string.empty_tenants_subtitle)
                    },
                    primaryActionLabel = if (!uiState.showVacatedTenants && uiState.rooms.any { it.vacantBeds > 0 }) {
                        stringResource(R.string.dialog_checkin_tenant)
                    } else null,
                    onPrimaryAction = if (!uiState.showVacatedTenants && uiState.rooms.any { it.vacantBeds > 0 }) {
                        onCheckInTenant
                    } else null
                )
            }
        } else {
            items(uiState.filteredTenants, key = { it.tenant.id }) { item ->
                TenantCard(
                    item = item,
                    currencySymbol = currency,
                    onClick = { onSelectTenant(item) }
                )
            }
        }

        item { Spacer(Modifier.height(148.dp)) }
    }
}

@Composable
private fun TenantCard(
    item: TenantWithDetails,
    currencySymbol: String,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val tenant = item.tenant
    val accentColor = when {
        item.activeMoveOutNotice != null -> moveOutAccentColor(item.activeMoveOutNotice.moveOutStatus)
        tenant.isActive && item.currentMonthRent != null -> rentStatusAccentColor(RentStatus.fromName(item.currentMonthRent.status))
        else -> null
    }

    val isDark = LocalNestPgDarkTheme.current
    NestPgCard(
        accentColor = accentColor,
        cornerRadius = 18.dp,
        onClick = onClick,
        modifier = Modifier.testTag("tenant_card_${tenant.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            tenant.isActive && isDark -> EditorialHoney
                            tenant.isActive -> EditorialInk
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = BillingMonthUtil.initialsFor(tenant.fullName),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = when {
                        tenant.isActive && isDark -> EditorialInk
                        tenant.isActive -> EditorialHoney
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = tenant.fullName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (tenant.isActive && item.currentMonthRent != null) {
                        RentStatusBadge(RentStatus.fromName(item.currentMonthRent.status))
                    }
                    item.activeMoveOutNotice?.let { notice ->
                        MoveOutStatusBadge(notice.moveOutStatus)
                    }
                }
                Text(
                    text = "Room ${item.roomNumber} · ${tenant.bedLabel} · ${BillingMonthUtil.formatCurrency(tenant.monthlyRent, currencySymbol)}/mo",
                    fontFamily = DmMonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tenant.phone,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.width(8.dp))

            FilledTonalIconButton(
                onClick = { ShareReceiptUtil.dialPhoneSafely(context, tenant.phone) }
            ) {
                Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = stringResource(R.string.action_call_tenant)
                )
            }
        }
    }
}
