package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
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
import com.example.ui.components.AmberCapPillButton
import com.example.ui.components.BentoMiniMetricTile
import com.example.ui.components.CollectionTrendPoint
import com.example.ui.components.CollectionTrendSparklineCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FolderTabOption
import com.example.ui.components.FolderTabbedTray
import com.example.ui.components.GreetingHeaderRow
import com.example.ui.components.HeaderCircleIconButton
import com.example.ui.components.MoveOutStatusBadge
import com.example.ui.components.NestPgCard
import com.example.ui.components.OverdueBadge
import com.example.ui.components.PriorityBadge
import com.example.ui.components.RentStatusBadge
import com.example.ui.components.issueStatusAccentColor
import com.example.ui.components.moveOutAccentColor
import com.example.ui.components.rentStatusAccentColor
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.EditorialHoney
import com.example.ui.theme.EditorialHoneyDeep
import com.example.ui.theme.EditorialHoneyTrayBorderDark
import com.example.ui.theme.EditorialInk
import com.example.ui.theme.LocalNestPgDarkTheme
import com.example.ui.util.BillingMonthUtil
import com.example.ui.util.ShareReceiptUtil
import com.example.ui.viewmodel.PgUiState

private enum class DeskTab(val label: String) {
    ALL("All"),
    OVERDUE("Overdue"),
    APPROVALS("Approvals"),
    MOVE_OUTS("Move-Outs"),
    ISSUES("Issues")
}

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
    onOpenOverdueBill: (RentRecordWithDetails) -> Unit = {},
    onOpenIssuesTab: () -> Unit,
    onCollectRent: (RentRecordWithDetails) -> Unit,
    onApprovePayment: (RentRecordWithDetails) -> Unit,
    onRejectPayment: (RentRecordWithDetails) -> Unit,
    onReviewMoveOutNotice: (MoveOutNoticeEntity) -> Unit,
    onAdvanceIssue: (MaintenanceIssueEntity, IssueStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = LocalNestPgDarkTheme.current
    val currency = uiState.profile.currencySymbol
    val summary = uiState.summary
    val overdueRents = uiState.overdueRentRecords
    val verifyingRents = uiState.pendingVerificationRecords
    val activeMoveOuts = uiState.activeMoveOutNotices
    val pendingRents = uiState.monthRentRecords.filter {
        !it.isOverdue && (it.rentStatus == RentStatus.PENDING || it.rentStatus == RentStatus.PARTIAL)
    }
    val activeIssues = uiState.issues.filter { IssueStatus.fromName(it.status) != IssueStatus.RESOLVED }

    var selectedDeskTab by rememberSaveable { mutableStateOf(DeskTab.ALL) }

    val trendPoints = remember(uiState.allRentRecords, uiState.selectedBillingMonth) {
        val selectedKey = uiState.selectedBillingMonth
        (-5..0).map { offset ->
            val key = BillingMonthUtil.shiftMonth(selectedKey, offset)
            val monthRecords = uiState.allRentRecords.filter { it.billingMonth == key }
            CollectionTrendPoint(
                monthKey = key,
                shortLabel = BillingMonthUtil.formatMonthLabel(key).substringBefore(" "),
                collected = monthRecords.sumOf { it.amountPaid },
                expected = monthRecords.sumOf { it.amountDue },
                isSelected = offset == 0
            )
        }
    }

    val ownerDisplayName = uiState.profile.managerName.ifBlank { uiState.profile.propertyName }
    val allDeskCount = overdueRents.size + verifyingRents.size + activeMoveOuts.size + pendingRents.size + activeIssues.size
    val deskTabs = remember(overdueRents.size, verifyingRents.size, activeMoveOuts.size, activeIssues.size, allDeskCount) {
        listOf(
            FolderTabOption(DeskTab.ALL.name, DeskTab.ALL.label, count = allDeskCount, testTag = "desk_tab_all"),
            FolderTabOption(DeskTab.OVERDUE.name, DeskTab.OVERDUE.label, count = overdueRents.size, testTag = "desk_tab_overdue"),
            FolderTabOption(DeskTab.APPROVALS.name, DeskTab.APPROVALS.label, count = verifyingRents.size, testTag = "desk_tab_approvals"),
            FolderTabOption(DeskTab.MOVE_OUTS.name, DeskTab.MOVE_OUTS.label, count = activeMoveOuts.size, testTag = "desk_tab_moveouts"),
            FolderTabOption(DeskTab.ISSUES.name, DeskTab.ISSUES.label, count = activeIssues.size, testTag = "desk_tab_issues")
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Editorial Avatar Greeting Header
        item {
            GreetingHeaderRow(
                initials = BillingMonthUtil.initialsFor(ownerDisplayName),
                greeting = "Hey,",
                displayName = ownerDisplayName,
                subtitleBadge = BillingMonthUtil.formatMonthLabel(uiState.selectedBillingMonth).uppercase(),
                trailingActions = {
                    HeaderCircleIconButton(
                        icon = Icons.Filled.ManageAccounts,
                        contentDescription = stringResource(R.string.owner_settings_title),
                        onClick = onOpenSettings,
                        testTag = "property_settings_button"
                    )
                    HeaderCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = stringResource(R.string.action_sign_out),
                        onClick = onSignOut,
                        testTag = "owner_sign_out_button"
                    )
                }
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

        // 2. Split Dual-Metric Summary Card (Collected | Pending)
        item {
            SplitMetricCardWrapper(
                collectedText = BillingMonthUtil.formatCurrency(summary.collectedRent, currency),
                collectedCaption = "${summary.collectionPercent}% of ${BillingMonthUtil.formatCurrency(summary.expectedRent, currency)}",
                pendingText = BillingMonthUtil.formatCurrency(summary.pendingRent, currency),
                pendingCaption = if (overdueRents.isNotEmpty()) {
                    "${overdueRents.size} overdue · ${summary.pendingRentCount} due"
                } else {
                    "${summary.pendingRentCount} pending bill${if (summary.pendingRentCount == 1) "" else "s"}"
                },
                hasOverdue = overdueRents.isNotEmpty(),
                onOpenRentTab = onOpenRentTab
            )
        }

        // 3. Bento 2-Column KPI Summary Row (Occupancy | Action Queue)
        item {
            val occupiedPct = summary.occupancyPercent.coerceIn(0, 100)
            val actionQueueCount = overdueRents.size + verifyingRents.size + activeIssues.size
            val queueBreakdown = buildList {
                if (overdueRents.isNotEmpty()) add("${overdueRents.size} overdue")
                if (verifyingRents.isNotEmpty()) add("${verifyingRents.size} UTR")
                if (activeIssues.isNotEmpty()) add("${activeIssues.size} open")
            }.joinToString(" · ").ifEmpty { "All queues clear" }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BentoMiniMetricTile(
                    eyebrow = "Occupancy",
                    value = "$occupiedPct%",
                    caption = "${summary.occupiedBeds}/${summary.totalBeds} beds filled",
                    darkStyle = true,
                    progressFraction = occupiedPct / 100f,
                    accentColor = EditorialHoney,
                    icon = Icons.Filled.HomeWork,
                    onClick = onOpenRoomsTab,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 112.dp)
                        .testTag("overview_occupancy_card")
                )
                BentoMiniMetricTile(
                    eyebrow = "Action Queue",
                    value = "$actionQueueCount",
                    caption = queueBreakdown,
                    darkStyle = false,
                    accentColor = if (overdueRents.isNotEmpty()) MaterialTheme.colorScheme.error else EditorialHoneyDeep,
                    icon = if (overdueRents.isNotEmpty()) Icons.Filled.WarningAmber else Icons.Filled.CheckCircle,
                    onClick = {
                        when {
                            overdueRents.isNotEmpty() -> selectedDeskTab = DeskTab.OVERDUE
                            verifyingRents.isNotEmpty() -> selectedDeskTab = DeskTab.APPROVALS
                            activeMoveOuts.isNotEmpty() -> selectedDeskTab = DeskTab.MOVE_OUTS
                            activeIssues.isNotEmpty() -> selectedDeskTab = DeskTab.ISSUES
                            else -> onOpenIssuesTab()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 112.dp)
                        .testTag("overview_action_queue_card")
                )
            }
        }

        // 4. Signature Dual Ink-Black + Amber-Cap Pill CTAs (Hick's Law: 2 decisive actions)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AmberCapPillButton(
                    label = if (summary.unbilledActiveTenantsCount > 0) "Bill Dues" else "Collect Rent",
                    icon = if (summary.unbilledActiveTenantsCount > 0) Icons.Filled.ReceiptLong else Icons.Filled.Payments,
                    onClick = {
                        if (summary.unbilledActiveTenantsCount > 0) onGenerateRent() else onOpenRentTab()
                    },
                    testTag = "quick_generate_rent",
                    modifier = Modifier.weight(1f)
                )
                AmberCapPillButton(
                    label = "Check In",
                    icon = Icons.Filled.PersonAdd,
                    onClick = onCheckInTenant,
                    useLightCap = true,
                    testTag = "quick_checkin_tenant",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 5. Dual-Series 6-Month Collection Trend Chart (Collected vs Expected)
        item {
            CollectionTrendSparklineCard(
                points = trendPoints,
                currencySymbol = currency,
                title = "Collection Trend",
                subtitle = "${uiState.profile.propertyName} · Last 6 months",
                onClick = onOpenRentTab
            )
        }

        // 6. Signature Folder-Tabbed Honey-Gold Priority Desk Tray
        item {
            FolderTabbedTray(
                tabs = deskTabs,
                selectedTabId = selectedDeskTab.name,
                onSelectTab = { id ->
                    DeskTab.entries.firstOrNull { it.name == id }?.let { selectedDeskTab = it }
                },
                title = "Priority Desk",
                trailingHeader = {
                    if (overdueRents.isNotEmpty()) {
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
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = if (isDark) EditorialHoney else EditorialInk,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Remind All",
                                color = if (isDark) EditorialHoney else EditorialInk,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    } else {
                        TextButton(onClick = onOpenRentTab) {
                            Text(
                                text = "See All",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            ) {
                val showOverdue = selectedDeskTab == DeskTab.ALL || selectedDeskTab == DeskTab.OVERDUE
                val showApprovals = selectedDeskTab == DeskTab.ALL || selectedDeskTab == DeskTab.APPROVALS
                val showMoveOuts = selectedDeskTab == DeskTab.ALL || selectedDeskTab == DeskTab.MOVE_OUTS
                val showPending = selectedDeskTab == DeskTab.ALL
                val showIssues = selectedDeskTab == DeskTab.ALL || selectedDeskTab == DeskTab.ISSUES

                var renderedCount = 0

                if (showOverdue) {
                    overdueRents.take(if (selectedDeskTab == DeskTab.ALL) 3 else 10).forEach { item ->
                        renderedCount++
                        OverviewOverdueCard(
                            item = item,
                            currency = currency,
                            onClick = { onOpenOverdueBill(item) },
                            onCollect = { onCollectRent(item) },
                            onRemind = {
                                ShareReceiptUtil.shareRentReminder(
                                    context = context,
                                    profile = uiState.profile,
                                    details = item
                                )
                            }
                        )
                    }
                }

                if (showApprovals) {
                    verifyingRents.take(if (selectedDeskTab == DeskTab.ALL) 3 else 10).forEach { item ->
                        renderedCount++
                        OverviewApprovalCard(
                            item = item,
                            currency = currency,
                            onApprove = { onApprovePayment(item) },
                            onFlag = { onRejectPayment(item) }
                        )
                    }
                }

                if (showMoveOuts) {
                    activeMoveOuts.take(if (selectedDeskTab == DeskTab.ALL) 2 else 10).forEach { notice ->
                        renderedCount++
                        OverviewMoveOutCard(
                            notice = notice,
                            currency = currency,
                            onSettle = { onReviewMoveOutNotice(notice) }
                        )
                    }
                }

                if (showPending) {
                    pendingRents.take(2).forEach { item ->
                        renderedCount++
                        OverviewPendingRentCard(
                            item = item,
                            currency = currency,
                            onCollect = { onCollectRent(item) }
                        )
                    }
                }

                if (showIssues) {
                    activeIssues.take(if (selectedDeskTab == DeskTab.ALL) 2 else 10).forEach { issue ->
                        renderedCount++
                        OverviewIssueCard(
                            issue = issue,
                            onOpenIssues = onOpenIssuesTab,
                            onAdvance = { next -> onAdvanceIssue(issue, next) }
                        )
                    }
                }

                if (renderedCount == 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                tint = if (isDark) EditorialHoney else EditorialHoneyDeep,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = when (selectedDeskTab) {
                                    DeskTab.ALL -> stringResource(R.string.all_caught_up)
                                    DeskTab.OVERDUE -> "Zero overdue rent bills right now."
                                    DeskTab.APPROVALS -> "No payment UTRs waiting for verification."
                                    DeskTab.MOVE_OUTS -> "No active 30-day move-out notices."
                                    DeskTab.ISSUES -> "All maintenance issues are resolved."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 7. Secondary Shortcut Strip (quick access without cluttering the hero)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecondaryShortcutChip(
                    icon = Icons.Filled.AddHome,
                    label = "Add Room",
                    onClick = onAddRoom,
                    testTag = "quick_add_room",
                    modifier = Modifier.weight(1f)
                )
                SecondaryShortcutChip(
                    icon = Icons.Filled.ReceiptLong,
                    label = "Generate Bills",
                    onClick = onGenerateRent,
                    testTag = "quick_generate_bills",
                    modifier = Modifier.weight(1f)
                )
                SecondaryShortcutChip(
                    icon = Icons.Filled.Build,
                    label = "Log Issue",
                    onClick = onLogIssue,
                    testTag = "quick_log_issue",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Bottom clearance above floating dark ink pill navigation bar
        item { Spacer(Modifier.height(104.dp)) }
    }
}

@Composable
private fun SplitMetricCardWrapper(
    collectedText: String,
    collectedCaption: String,
    pendingText: String,
    pendingCaption: String,
    hasOverdue: Boolean,
    onOpenRentTab: () -> Unit
) {
    com.example.ui.components.SplitMetricCard(
        emblemIcon = Icons.Filled.AccountBalanceWallet,
        leftLabel = "Collected",
        leftValue = collectedText,
        leftCaption = collectedCaption,
        onLeftClick = onOpenRentTab,
        rightLabel = "Pending",
        rightValue = pendingText,
        rightCaption = pendingCaption,
        rightValueColor = if (hasOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        onRightClick = onOpenRentTab,
        modifier = Modifier.testTag("overview_rent_card")
    )
}

@Composable
private fun OverviewOverdueCard(
    item: RentRecordWithDetails,
    currency: String,
    onClick: () -> Unit,
    onCollect: () -> Unit,
    onRemind: () -> Unit
) {
    NestPgCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
        accentColor = MaterialTheme.colorScheme.error,
        cornerRadius = 18.dp,
        onClick = onClick,
        modifier = Modifier.testTag("overview_overdue_card_${item.record.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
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
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${BillingMonthUtil.formatCurrency(item.balanceDue, currency)} · ${BillingMonthUtil.formatMonthLabel(item.record.billingMonth)}",
                        fontFamily = DmMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.width(8.dp))
                OverdueBadge(item.overdueDays)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onCollect,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EditorialInk,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overview_collect_overdue_${item.record.id}")
                ) {
                    Text("Collect", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onRemind,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("overview_remind_overdue_${item.record.id}")
                ) {
                    Text("Remind", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun OverviewApprovalCard(
    item: RentRecordWithDetails,
    currency: String,
    onApprove: () -> Unit,
    onFlag: () -> Unit
) {
    val rec = item.record
    NestPgCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        accentColor = EditorialHoneyDeep,
        cornerRadius = 18.dp,
        modifier = Modifier.testTag("overview_verify_card_${rec.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(EditorialInk),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = EditorialHoney,
                            modifier = Modifier.size(18.dp)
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
                            text = "UTR: ${rec.submittedRef.ifBlank { "—" }} · ${BillingMonthUtil.formatCurrency(rec.submittedAmount.takeIf { it > 0 } ?: item.balanceDue, currency)}",
                            fontFamily = DmMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                RentStatusBadge(item.rentStatus)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onApprove,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EditorialInk,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overview_approve_payment_${rec.id}")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Verify", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onFlag,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("overview_flag_payment_${rec.id}")
                ) {
                    Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Flag", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun OverviewMoveOutCard(
    notice: MoveOutNoticeEntity,
    currency: String,
    onSettle: () -> Unit
) {
    NestPgCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        accentColor = moveOutAccentColor(notice.moveOutStatus),
        cornerRadius = 18.dp,
        modifier = Modifier.testTag("overview_moveout_card_${notice.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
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
                Text(
                    text = "Room ${notice.roomNumberLabel} · ${BillingMonthUtil.formatDate(notice.plannedVacateDateMillis)} · ${BillingMonthUtil.formatCurrency(notice.depositHeld, currency)}",
                    fontFamily = DmMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onSettle,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("overview_settle_moveout_${notice.id}")
            ) {
                Text("Settle", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun OverviewPendingRentCard(
    item: RentRecordWithDetails,
    currency: String,
    onCollect: () -> Unit
) {
    NestPgCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        accentColor = rentStatusAccentColor(item.rentStatus, item.isOverdue),
        cornerRadius = 18.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.tenantName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    RentStatusBadge(item.rentStatus)
                }
                Text(
                    text = "Room ${item.roomNumber} · Due ${BillingMonthUtil.formatCurrency(item.balanceDue, currency)}",
                    fontFamily = DmMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onCollect,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("Collect", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun OverviewIssueCard(
    issue: MaintenanceIssueEntity,
    onOpenIssues: () -> Unit,
    onAdvance: (IssueStatus) -> Unit
) {
    val currentStatus = IssueStatus.fromName(issue.status)
    val nextStatus = if (currentStatus == IssueStatus.OPEN) IssueStatus.IN_PROGRESS else IssueStatus.RESOLVED
    NestPgCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        accentColor = issueStatusAccentColor(currentStatus),
        cornerRadius = 18.dp,
        onClick = onOpenIssues
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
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
                Text(
                    text = "${issue.roomNumberLabel} · ${issue.category}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(
                onClick = { onAdvance(nextStatus) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (nextStatus == IssueStatus.IN_PROGRESS) "Start" else "Resolve",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun SecondaryShortcutChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val isDark = LocalNestPgDarkTheme.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (isDark) EditorialHoneyTrayBorderDark else MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .height(62.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isDark) EditorialHoney else EditorialInk,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
