package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddHome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.IssuePriority
import com.example.data.model.IssueStatus
import com.example.data.model.MaintenanceIssueEntity
import com.example.data.model.MoveOutNoticeEntity
import com.example.data.model.RentRecordWithDetails
import com.example.data.model.RentStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoveOutStatusBadge
import com.example.ui.components.OccupancyDonutRing
import com.example.ui.components.OverdueBadge
import com.example.ui.components.PriorityBadge
import com.example.ui.components.RentStatusBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.util.BillingMonthUtil
import com.example.ui.util.ShareReceiptUtil
import com.example.ui.viewmodel.PgUiState

@Composable
fun OverviewScreen(
    uiState: PgUiState,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit,
    onAddRoom: () -> Unit,
    onCheckInTenant: () -> Unit,
    onGenerateRent: () -> Unit,
    onLogIssue: () -> Unit,
    onLoadSampleData: () -> Unit,
    onOpenRoomsTab: () -> Unit,
    onOpenRentTab: () -> Unit,
    onOpenIssuesTab: () -> Unit,
    onCollectRent: (RentRecordWithDetails) -> Unit,
    onApprovePayment: (RentRecordWithDetails) -> Unit,
    onRejectPayment: (RentRecordWithDetails) -> Unit,
    onReviewMoveOutNotice: (MoveOutNoticeEntity) -> Unit,
    onAdvanceIssue: (MaintenanceIssueEntity, IssueStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val currency = uiState.profile.currencySymbol
    val summary = uiState.summary
    val overdueRents = uiState.overdueRentRecords
    val verifyingRents = uiState.pendingVerificationRecords
    val activeMoveOuts = uiState.activeMoveOutNotices
    val pendingRents = uiState.monthRentRecords.filter {
        !it.isOverdue && (it.rentStatus == RentStatus.PENDING || it.rentStatus == RentStatus.PARTIAL)
    }
    val activeIssues = uiState.issues.filter { IssueStatus.fromName(it.status) != IssueStatus.RESOLVED }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Property Banner
        item {
            PropertyHeroBanner(
                propertyName = uiState.profile.propertyName,
                address = uiState.profile.address.ifBlank { stringResource(R.string.default_pg_address) },
                billingMonthLabel = BillingMonthUtil.formatMonthLabel(uiState.selectedBillingMonth),
                vacantBeds = summary.vacantBeds,
                totalBeds = summary.totalBeds,
                onOpenSettings = onOpenSettings,
                onSignOut = onSignOut
            )
        }

        // First-launch onboarding state if no rooms exist
        if (uiState.isLoaded && uiState.rooms.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.HomeWork,
                    title = stringResource(R.string.welcome_empty_title),
                    subtitle = stringResource(R.string.welcome_empty_subtitle),
                    primaryActionLabel = stringResource(R.string.btn_add_first_room),
                    onPrimaryAction = onAddRoom,
                    secondaryActionLabel = stringResource(R.string.btn_load_sample_data),
                    onSecondaryAction = onLoadSampleData
                )
            }
        }

        // PRIORITY 1: Overdue Rent Alerts (top of dashboard)
        if (overdueRents.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Overdue Rent Alerts",
                    subtitle = "${overdueRents.size} overdue · ${BillingMonthUtil.formatCurrency(summary.overdueRentAmount, currency)} pending",
                    trailing = {
                        TextButton(
                            onClick = {
                                ShareReceiptUtil.shareBulkOverdueReminders(
                                    context = context,
                                    profile = uiState.profile,
                                    overdueRecords = overdueRents
                                )
                            },
                            modifier = Modifier.testTag("overview_remind_all_overdue")
                        ) {
                            Text("Remind All")
                        }
                    }
                )
            }
            items(overdueRents.take(4).size) { idx ->
                val item = overdueRents[idx]
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overview_overdue_card_${item.record.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.tenantName} · Room ${item.roomNumber}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Balance ${BillingMonthUtil.formatCurrency(item.balanceDue, currency)} · ${BillingMonthUtil.formatMonthLabel(item.record.billingMonth)}",
                                    fontFamily = DmMonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                )
                            }
                            OverdueBadge(item.overdueDays)
                        }
                        if (item.record.lateFeeApplied > 0) {
                            Text(
                                text = "Includes ${BillingMonthUtil.formatCurrency(item.record.lateFeeApplied, currency)} late fee",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        } else if (uiState.profile.lateFeeEnabled && item.pendingLateFeeDelta > 0) {
                            Text(
                                text = "Late fee due: ${BillingMonthUtil.formatCurrency(item.pendingLateFeeDelta, currency)} (apply in Rent tab)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onCollectRent(item) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("overview_collect_overdue_${item.record.id}")
                            ) {
                                Text("Collect", style = MaterialTheme.typography.labelMedium)
                            }
                            FilledTonalButton(
                                onClick = {
                                    ShareReceiptUtil.shareRentReminder(
                                        context = context,
                                        profile = uiState.profile,
                                        details = item
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("overview_remind_overdue_${item.record.id}")
                            ) {
                                Text("Remind", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // PRIORITY 2: Upcoming Vacancies (30-Day Move-Out Notices) & Vacant Beds alert
        if (activeMoveOuts.isNotEmpty() || summary.vacantBeds > 0) {
            item {
                SectionHeader(
                    title = "Vacancy Alerts",
                    subtitle = buildString {
                        append("${summary.vacantBeds} bed${if (summary.vacantBeds == 1) "" else "s"} vacant now")
                        if (activeMoveOuts.isNotEmpty()) {
                            append(" · ${activeMoveOuts.size} move-out notice${if (activeMoveOuts.size == 1) "" else "s"}")
                        }
                    },
                    trailing = {
                        TextButton(onClick = onOpenRoomsTab) {
                            Text("Rooms")
                        }
                    }
                )
            }
            if (activeMoveOuts.isNotEmpty()) {
                items(activeMoveOuts.size) { idx ->
                    val notice = activeMoveOuts[idx]
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(18.dp),
                        tonalElevation = 1.dp,
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("overview_moveout_card_${notice.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = notice.tenantName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    MoveOutStatusBadge(notice.moveOutStatus)
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Room ${notice.roomNumberLabel} · Vacates ${BillingMonthUtil.formatDate(notice.plannedVacateDateMillis)}",
                                    fontFamily = DmMonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Deposit held: ${BillingMonthUtil.formatCurrency(notice.depositHeld, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = { onReviewMoveOutNotice(notice) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("overview_settle_moveout_${notice.id}")
                            ) {
                                Text("Settle", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // PRIORITY 3: Pending Payment Approvals (Customer-submitted UTRs awaiting Owner verification)
        if (verifyingRents.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Payment Approvals",
                    subtitle = "${verifyingRents.size} resident payment${if (verifyingRents.size == 1) "" else "s"} awaiting UTR check",
                    trailing = {
                        TextButton(onClick = onOpenRentTab) {
                            Text("Rent Tab")
                        }
                    }
                )
            }
            items(verifyingRents.size) { idx ->
                val item = verifyingRents[idx]
                val rec = item.record
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overview_verify_card_${rec.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = item.tenantName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Room ${item.roomNumber} · ${BillingMonthUtil.formatMonthLabel(rec.billingMonth)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            RentStatusBadge(item.rentStatus)
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(12.dp),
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
                                        text = "${rec.submittedMode.ifBlank { "UPI" }} · UTR: ${rec.submittedRef.ifBlank { "—" }}",
                                        fontFamily = DmMonoFontFamily,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Submitted ${BillingMonthUtil.formatDate(rec.submittedAtMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = BillingMonthUtil.formatCurrency(
                                        rec.submittedAmount.takeIf { it > 0 } ?: item.balanceDue,
                                        currency
                                    ),
                                    fontFamily = DmMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onApprovePayment(item) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("overview_approve_payment_${rec.id}")
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Verify & Approve")
                            }
                            OutlinedButton(
                                onClick = { onRejectPayment(item) },
                                modifier = Modifier.testTag("overview_flag_payment_${rec.id}")
                            ) {
                                Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Flag")
                            }
                        }
                    }
                }
            }
        }

        // Bento KPI Row: Occupancy Ring + Monthly Rent Collection
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Occupancy Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(22.dp),
                    tonalElevation = 1.dp,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { onOpenRoomsTab() }
                        .testTag("overview_occupancy_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.occupancy_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            OccupancyDonutRing(percent = summary.occupancyPercent, size = 86.dp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "${summary.occupiedBeds}/${summary.totalBeds}",
                                    fontFamily = DmMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Beds filled",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${summary.vacantBeds}",
                                    fontFamily = DmMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "Vacant",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Rent Collection Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(22.dp),
                    tonalElevation = 1.dp,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { onOpenRentTab() }
                        .testTag("overview_rent_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.rent_collection_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = BillingMonthUtil.formatCurrency(summary.collectedRent, currency),
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "of ${BillingMonthUtil.formatCurrency(summary.expectedRent, currency)}",
                                fontFamily = DmMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        LinearProgressIndicator(
                            progress = { (summary.collectionPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            strokeCap = StrokeCap.Round
                        )

                        Spacer(Modifier.height(2.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = BillingMonthUtil.formatCurrency(summary.pendingRent, currency),
                                    fontFamily = DmMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (summary.pendingRent > 0) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Text(
                                    text = "${summary.pendingRentCount} due",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${summary.collectionPercent}%",
                                fontFamily = DmMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = stringResource(R.string.quick_actions_title))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Filled.AddHome,
                        label = stringResource(R.string.action_add_room),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = onAddRoom,
                        testTag = "quick_add_room",
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = Icons.Filled.PersonAdd,
                        label = stringResource(R.string.action_checkin_tenant),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = onCheckInTenant,
                        testTag = "quick_checkin_tenant",
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = Icons.Filled.ReceiptLong,
                        label = stringResource(R.string.action_generate_rent),
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = onGenerateRent,
                        testTag = "quick_generate_rent",
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = Icons.Filled.Build,
                        label = stringResource(R.string.action_log_issue),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = onLogIssue,
                        testTag = "quick_log_issue",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Upcoming Dues & Open Issues Section
        item {
            SectionHeader(
                title = stringResource(R.string.attention_needed_title),
                subtitle = "${pendingRents.size} upcoming due · ${activeIssues.size} open issues",
                trailing = if (pendingRents.isNotEmpty()) {
                    {
                        TextButton(onClick = onOpenRentTab) {
                            Text("View Rent")
                        }
                    }
                } else null
            )
        }

        if (pendingRents.isEmpty() && activeIssues.isEmpty() && overdueRents.isEmpty() && verifyingRents.isEmpty() && activeMoveOuts.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = stringResource(R.string.all_caught_up),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            // Top pending non-overdue rent dues
            items(pendingRents.take(3).size) { idx ->
                val item = pendingRents[idx]
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(18.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = item.tenantName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                RentStatusBadge(item.rentStatus)
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Room ${item.roomNumber} · Balance ${BillingMonthUtil.formatCurrency(item.balanceDue, currency)}",
                                fontFamily = DmMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = { onCollectRent(item) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Collect", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Top open maintenance issues
            items(activeIssues.take(2).size) { idx ->
                val issue = activeIssues[idx]
                val currentStatus = IssueStatus.fromName(issue.status)
                val nextStatus = if (currentStatus == IssueStatus.OPEN) IssueStatus.IN_PROGRESS else IssueStatus.RESOLVED
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(18.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onOpenIssuesTab() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = issue.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                PriorityBadge(IssuePriority.fromName(issue.priority))
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${issue.roomNumberLabel} · ${issue.category}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { onAdvanceIssue(issue, nextStatus) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (currentStatus == IssueStatus.OPEN) "Start" else "Resolve",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun PropertyHeroBanner(
    propertyName: String,
    address: String,
    billingMonthLabel: String,
    vacantBeds: Int,
    totalBeds: Int,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(RoundedCornerShape(24.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_pg_hero_1797341423109),
            contentDescription = stringResource(R.string.cd_hero_banner),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x660B2E2C),
                            Color(0xCC092624)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color(0xCC0F5C58),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "OWNER · ${billingMonthLabel.uppercase()}",
                        fontFamily = DmMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalIconButton(
                        onClick = onOpenSettings,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color(0xAA102C2A),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("property_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ManageAccounts,
                            contentDescription = stringResource(R.string.cd_settings)
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onSignOut,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color(0xAA102C2A),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("owner_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = stringResource(R.string.cd_sign_out)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = propertyName,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = Color(0xFFFFD5C2),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = address,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE9F3F1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (totalBeds > 0) {
                        Surface(
                            color = Color(0xFFE07A52),
                            contentColor = Color.White,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "$vacantBeds free",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(contentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    modifier = Modifier.size(19.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
