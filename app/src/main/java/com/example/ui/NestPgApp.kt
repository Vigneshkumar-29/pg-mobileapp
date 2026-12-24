package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.backup.PgBackupBundle
import com.example.data.backup.PgBackupManager
import com.example.data.model.MaintenanceIssueEntity
import com.example.data.model.MoveOutNoticeEntity
import com.example.data.model.RentRecordWithDetails
import com.example.data.model.RoomEntity
import com.example.data.model.RoomWithOccupancy
import com.example.data.model.TenantEntity
import com.example.data.model.TenantWithDetails
import com.example.data.model.UserRole
import com.example.ui.components.BrandedLoadingScreen
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EditRentBillDialog
import com.example.ui.components.FloatingInkPillNavBar
import com.example.ui.components.FloatingPillNavItem
import com.example.ui.components.IssueFormDialog
import com.example.ui.components.RecordPaymentDialog
import com.example.ui.components.RejectPaymentDialog
import com.example.ui.components.RestoreBackupConfirmDialog
import com.example.ui.components.RoomDetailSheet
import com.example.ui.components.RoomFormDialog
import com.example.ui.components.SettleMoveOutDialog
import com.example.ui.components.TenantDetailSheet
import com.example.ui.components.TenantFormScreen
import com.example.ui.screens.IssuesScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.OwnerPinSetupScreen
import com.example.ui.screens.OwnerProfileSettingsScreen
import com.example.ui.screens.RentScreen
import com.example.ui.screens.RoomsScreen
import com.example.ui.screens.TenantsScreen
import com.example.ui.theme.EditorialHoney
import com.example.ui.theme.EditorialInk
import com.example.ui.util.BillingMonthUtil
import com.example.ui.viewmodel.PgUiState
import com.example.ui.viewmodel.PgViewModel
import com.example.ui.viewmodel.RentFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class NestPgDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    OVERVIEW(R.string.nav_overview, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_overview"),
    ROOMS(R.string.nav_rooms, Icons.Filled.MeetingRoom, Icons.Outlined.MeetingRoom, "nav_rooms"),
    TENANTS(R.string.nav_tenants, Icons.Filled.Group, Icons.Outlined.Group, "nav_tenants"),
    RENT(R.string.nav_rent, Icons.Filled.Payments, Icons.Outlined.Payments, "nav_rent"),
    ISSUES(R.string.nav_issues, Icons.Filled.Build, Icons.Outlined.Build, "nav_issues")
}

@Composable
fun NestPgApp(viewModel: PgViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (!uiState.isLoaded) {
        BrandedLoadingScreen()
        return
    }

    when {
        uiState.isDemoSession -> {
            CustomerPortalShell(
                uiState = uiState,
                viewModel = viewModel,
                snackbarHostState = snackbarHostState
            )
        }

        uiState.needsOwnerPinSetup -> {
            OwnerPinSetupScreen(
                propertyName = uiState.profile.propertyName,
                authError = uiState.authError,
                showDemoCustomer = uiState.isDemoCustomerAvailable,
                onClearError = { viewModel.clearAuthError() },
                onSetupPin = { viewModel.setupInitialOwnerPin(it) },
                onLoginDemoCustomer = { viewModel.loginDemoCustomer() }
            )
        }

        uiState.session.userRole == UserRole.NONE -> {
            LoginScreen(
                propertyName = uiState.profile.propertyName,
                activeTenantCount = uiState.summary.activeTenants,
                authError = uiState.authError,
                showDemoCustomer = uiState.isDemoCustomerAvailable,
                onClearError = { viewModel.clearAuthError() },
                onLoginOwner = { viewModel.loginOwner(it) },
                onLoginCustomer = { viewModel.loginCustomer(it) },
                onLoginDemoCustomer = { viewModel.loginDemoCustomer() }
            )
        }

        uiState.session.userRole == UserRole.OWNER -> {
            OwnerPortalShell(
                uiState = uiState,
                viewModel = viewModel,
                snackbarHostState = snackbarHostState
            )
        }

        else -> {
            CustomerPortalShell(
                uiState = uiState,
                viewModel = viewModel,
                snackbarHostState = snackbarHostState
            )
        }
    }
}

@Composable
private fun OwnerPortalShell(
    uiState: PgUiState,
    viewModel: PgViewModel,
    snackbarHostState: SnackbarHostState
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentDestination by rememberSaveable { mutableStateOf(NestPgDestination.OVERVIEW) }

    // Dialog & Sheet states (saveable primitives/IDs survive rotation)
    var showPropertySettings by rememberSaveable { mutableStateOf(false) }
    var pendingRestoreBundle by remember { mutableStateOf<PgBackupBundle?>(null) }
    var showRoomDialog by rememberSaveable { mutableStateOf(false) }
    var editingRoomId by rememberSaveable { mutableLongStateOf(-1L) }

    var showTenantDialog by rememberSaveable { mutableStateOf(false) }
    var preselectedRoomIdForTenant by rememberSaveable { mutableLongStateOf(-1L) }
    var editingTenantId by rememberSaveable { mutableLongStateOf(-1L) }

    var showIssueDialog by rememberSaveable { mutableStateOf(false) }

    var selectedRoomIdForSheet by rememberSaveable { mutableLongStateOf(-1L) }
    var selectedTenantIdForSheet by rememberSaveable { mutableLongStateOf(-1L) }
    var paymentDialogRecordId by rememberSaveable { mutableLongStateOf(-1L) }
    var editingBillRecordId by rememberSaveable { mutableLongStateOf(-1L) }
    var rejectingPaymentRecordId by rememberSaveable { mutableLongStateOf(-1L) }
    var settlingMoveOutNoticeId by rememberSaveable { mutableLongStateOf(-1L) }
    var quickPaymentTenantId by rememberSaveable { mutableLongStateOf(-1L) }

    // Destructive-action confirmations
    var confirmDeleteRoomId by rememberSaveable { mutableLongStateOf(-1L) }
    var confirmDeleteTenantId by rememberSaveable { mutableLongStateOf(-1L) }
    var confirmVacateTenantId by rememberSaveable { mutableLongStateOf(-1L) }
    var confirmDeleteIssueId by rememberSaveable { mutableLongStateOf(-1L) }
    var confirmReversePaymentId by rememberSaveable { mutableLongStateOf(-1L) }

    // Resolve live entities from uiState
    val detailRentRecords = uiState.monthRentRecords + uiState.overdueRentRecords + uiState.pendingVerificationRecords
    val editingRoom = uiState.rooms.firstOrNull { it.room.id == editingRoomId }?.room
    val editingTenant = uiState.tenants.firstOrNull { it.tenant.id == editingTenantId }?.tenant
    val paymentDialogRecord = detailRentRecords.firstOrNull { it.record.id == paymentDialogRecordId }
    val editingBillRecord = detailRentRecords.firstOrNull { it.record.id == editingBillRecordId }
    val rejectingPaymentRecord = detailRentRecords.firstOrNull { it.record.id == rejectingPaymentRecordId }
    val settlingMoveOutNotice = uiState.moveOutNotices.firstOrNull { it.id == settlingMoveOutNoticeId }
    val quickPaymentTenant = uiState.tenants.firstOrNull { it.tenant.id == quickPaymentTenantId }?.tenant
    val confirmDeleteRoom = uiState.rooms.firstOrNull { it.room.id == confirmDeleteRoomId }
    val confirmDeleteTenant = uiState.tenants.firstOrNull { it.tenant.id == confirmDeleteTenantId }
    val confirmVacateTenant = uiState.tenants.firstOrNull { it.tenant.id == confirmVacateTenantId }
    val confirmDeleteIssue = uiState.issues.firstOrNull { it.id == confirmDeleteIssueId }
    val confirmReversePayment = uiState.payments.firstOrNull { it.id == confirmReversePaymentId }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    val json = viewModel.exportBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        } ?: throw IllegalStateException("Unable to open backup file for writing")
                    }
                }
                result.onSuccess {
                    viewModel.notifyMessage("Backup saved successfully")
                }.onFailure { err ->
                    viewModel.notifyMessage("Backup failed: ${err.message ?: "unknown error"}")
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val rawResult = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            stream.bufferedReader(Charsets.UTF_8).readText()
                        } ?: throw IllegalStateException("Unable to read selected file")
                    }
                }
                rawResult.onSuccess { rawJson ->
                    val parsed = withContext(Dispatchers.Default) {
                        PgBackupManager.parse(rawJson)
                    }
                    parsed
                        .onSuccess { bundle ->
                            showPropertySettings = false
                            pendingRestoreBundle = bundle
                        }
                        .onFailure { err ->
                            viewModel.notifyMessage(err.message ?: "Invalid backup file")
                        }
                }.onFailure { err ->
                    viewModel.notifyMessage("Restore failed: ${err.message ?: "unable to read file"}")
                }
            }
        }
    }

    // Return to Overview when pressing Back on any secondary tab
    BackHandler(enabled = !showPropertySettings && !showTenantDialog && currentDestination != NestPgDestination.OVERVIEW) {
        currentDestination = NestPgDestination.OVERVIEW
    }

    Box(modifier = Modifier.fillMaxSize()) {
    if (showPropertySettings) {
        OwnerProfileSettingsScreen(
            profile = uiState.profile,
            summary = uiState.summary,
            snackbarHostState = snackbarHostState,
            onBack = { showPropertySettings = false },
            onSaveProfile = { viewModel.saveProfile(it) },
            onSelectThemeMode = { viewModel.updateThemeMode(it) },
            onChangePin = { currentPin, newPin, onResult ->
                viewModel.changeOwnerPin(currentPin, newPin, onResult)
            },
            onExportBackup = {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                exportBackupLauncher.launch("nestpg_backup_$stamp.json")
            },
            onRestoreBackup = {
                importBackupLauncher.launch(arrayOf("application/json", "*/*"))
            },
            onResetDemoData = {
                viewModel.resetDemoData()
                showPropertySettings = false
                currentDestination = NestPgDestination.OVERVIEW
            },
            onSignOut = {
                showPropertySettings = false
                viewModel.logout()
            },
            onNotify = { viewModel.notifyMessage(it) }
        )
    } else {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp
        val fabBottomOffset = if (!useNavRail) 80.dp else 0.dp
        val snackbarBottomOffset = if (!useNavRail) 84.dp else 0.dp

        Scaffold(
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = snackbarBottomOffset)
                )
            },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {},
            floatingActionButton = {
                when (currentDestination) {
                    NestPgDestination.ROOMS -> {
                        ExtendedFloatingActionButton(
                            onClick = {
                                editingRoomId = -1L
                                showRoomDialog = true
                            },
                            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                            text = { Text(stringResource(R.string.action_add_room)) },
                            containerColor = EditorialInk,
                            contentColor = EditorialHoney,
                            modifier = Modifier
                                .padding(bottom = fabBottomOffset)
                                .testTag("fab_add_room")
                        )
                    }
                    NestPgDestination.TENANTS -> {
                        ExtendedFloatingActionButton(
                            onClick = {
                                editingTenantId = -1L
                                preselectedRoomIdForTenant = -1L
                                showTenantDialog = true
                            },
                            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                            text = { Text(stringResource(R.string.action_checkin_tenant)) },
                            containerColor = EditorialInk,
                            contentColor = EditorialHoney,
                            modifier = Modifier
                                .padding(bottom = fabBottomOffset)
                                .testTag("fab_checkin_tenant")
                        )
                    }
                    NestPgDestination.ISSUES -> {
                        ExtendedFloatingActionButton(
                            onClick = { showIssueDialog = true },
                            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                            text = { Text(stringResource(R.string.action_log_issue)) },
                            containerColor = EditorialHoney,
                            contentColor = EditorialInk,
                            modifier = Modifier
                                .padding(bottom = fabBottomOffset)
                                .testTag("fab_log_issue")
                        )
                    }
                    else -> Unit
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        NestPgDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            val badgeCount = when (dest) {
                                NestPgDestination.RENT -> uiState.summary.pendingRentCount
                                NestPgDestination.ISSUES -> uiState.summary.openIssuesCount
                                else -> 0
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EditorialInk,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = EditorialHoney,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge(
                                                    containerColor = EditorialHoney,
                                                    contentColor = EditorialInk
                                                ) { Text(badgeCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = 840.dp)

                    Crossfade(
                        targetState = currentDestination,
                        animationSpec = tween(durationMillis = 210),
                        label = "owner_tab_transition"
                    ) { dest ->
                        when (dest) {
                            NestPgDestination.OVERVIEW -> {
                            OverviewScreen(
                                uiState = uiState,
                                onOpenSettings = { showPropertySettings = true },
                                onSignOut = { viewModel.logout() },
                                onAddRoom = {
                                    editingRoomId = -1L
                                    showRoomDialog = true
                                },
                                onCheckInTenant = {
                                    editingTenantId = -1L
                                    preselectedRoomIdForTenant = -1L
                                    showTenantDialog = true
                                },
                                onGenerateRent = { viewModel.generateMonthlyRentDues() },
                                onLogIssue = { showIssueDialog = true },
                                onLoadSampleData = { viewModel.loadSamplePgData() },
                                onOpenRoomsTab = { currentDestination = NestPgDestination.ROOMS },
                                onOpenRentTab = { currentDestination = NestPgDestination.RENT },
                                onOpenOverdueBill = { item ->
                                    viewModel.openRentMonthWithFilter(item.record.billingMonth, RentFilter.OVERDUE)
                                    currentDestination = NestPgDestination.RENT
                                },
                                onOpenIssuesTab = { currentDestination = NestPgDestination.ISSUES },
                                onCollectRent = { paymentDialogRecordId = it.record.id },
                                onApprovePayment = { viewModel.approveCustomerRentPayment(it.record) },
                                onRejectPayment = { rejectingPaymentRecordId = it.record.id },
                                onReviewMoveOutNotice = { settlingMoveOutNoticeId = it.id },
                                onAdvanceIssue = { issue, next -> viewModel.updateIssueStatus(issue, next) },
                                modifier = contentModifier
                            )
                        }

                        NestPgDestination.ROOMS -> {
                            RoomsScreen(
                                uiState = uiState,
                                onSearchChange = { viewModel.setRoomSearch(it) },
                                onSelectFloor = { viewModel.setFloorFilter(it) },
                                onToggleVacantOnly = { viewModel.toggleVacantOnly() },
                                onAddRoom = {
                                    editingRoomId = -1L
                                    showRoomDialog = true
                                },
                                onSelectRoom = { selectedRoomIdForSheet = it.room.id },
                                onQuickCheckIn = { roomId ->
                                    editingTenantId = -1L
                                    preselectedRoomIdForTenant = roomId
                                    showTenantDialog = true
                                },
                                modifier = contentModifier
                            )
                        }

                        NestPgDestination.TENANTS -> {
                            TenantsScreen(
                                uiState = uiState,
                                onSearchChange = { viewModel.setTenantSearch(it) },
                                onToggleVacated = { viewModel.setShowVacatedTenants(it) },
                                onCheckInTenant = {
                                    editingTenantId = -1L
                                    preselectedRoomIdForTenant = -1L
                                    showTenantDialog = true
                                },
                                onSelectTenant = { selectedTenantIdForSheet = it.tenant.id },
                                modifier = contentModifier
                            )
                        }

                        NestPgDestination.RENT -> {
                            RentScreen(
                                uiState = uiState,
                                onSearchChange = { viewModel.setRentSearch(it) },
                                onPreviousMonth = { viewModel.shiftBillingMonth(-1) },
                                onNextMonth = { viewModel.shiftBillingMonth(1) },
                                onGenerateDues = { viewModel.generateMonthlyRentDues() },
                                onSelectFilter = { viewModel.setRentFilter(it) },
                                onRecordPayment = { paymentDialogRecordId = it.record.id },
                                onQuickMarkPaid = { viewModel.markRentPaidInFull(it.record) },
                                onApprovePayment = { viewModel.approveCustomerRentPayment(it.record) },
                                onRejectPayment = { rejectingPaymentRecordId = it.record.id },
                                onEditBillCharges = { editingBillRecordId = it.record.id },
                                onApplyLateFees = { viewModel.applyLateFeesForSelectedMonth() },
                                onWaiveLateFee = { viewModel.waiveLateFee(it.record) },
                                modifier = contentModifier
                            )
                        }

                        NestPgDestination.ISSUES -> {
                            IssuesScreen(
                                uiState = uiState,
                                onSelectFilter = { viewModel.setIssueFilter(it) },
                                onAddIssue = { showIssueDialog = true },
                                onUpdateStatus = { issue, next -> viewModel.updateIssueStatus(issue, next) },
                                onDeleteIssue = { confirmDeleteIssueId = it.id },
                                modifier = contentModifier
                            )
                        }
                        }
                    }
                }
            }
        }

        if (!useNavRail) {
            val pillItems = NestPgDestination.entries.map { dest ->
                val badgeCount = when (dest) {
                    NestPgDestination.RENT -> uiState.summary.pendingRentCount
                    NestPgDestination.ISSUES -> uiState.summary.openIssuesCount
                    else -> 0
                }
                FloatingPillNavItem(
                    id = dest.name,
                    label = stringResource(dest.labelRes),
                    selectedIcon = dest.selectedIcon,
                    unselectedIcon = dest.unselectedIcon,
                    badgeCount = badgeCount,
                    testTag = dest.tag
                )
            }
            FloatingInkPillNavBar(
                items = pillItems,
                selectedId = currentDestination.name,
                onSelect = { id ->
                    NestPgDestination.entries.firstOrNull { it.name == id }?.let {
                        currentDestination = it
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
    }

    // Full-screen Add/Edit Tenant Form overlay (covers floating nav bar)
    if (showTenantDialog) {
        TenantFormScreen(
            rooms = uiState.rooms,
            preselectedRoomId = preselectedRoomIdForTenant.takeIf { it > 0L },
            initialTenant = editingTenant,
            currencySymbol = uiState.profile.currencySymbol,
            onDismiss = {
                showTenantDialog = false
                editingTenantId = -1L
                preselectedRoomIdForTenant = -1L
            },
            onSave = {
                showTenantDialog = false
                editingTenantId = -1L
                preselectedRoomIdForTenant = -1L
                viewModel.saveTenant(it)
            }
        )
    }
    }

    // Room Detail Sheet
    val activeRoomForSheet = uiState.rooms.firstOrNull { it.room.id == selectedRoomIdForSheet }
    if (activeRoomForSheet != null) {
        RoomDetailSheet(
            roomWithOccupancy = activeRoomForSheet,
            currencySymbol = uiState.profile.currencySymbol,
            onDismiss = { selectedRoomIdForSheet = -1L },
            onEditRoom = {
                selectedRoomIdForSheet = -1L
                editingRoomId = activeRoomForSheet.room.id
                showRoomDialog = true
            },
            onDeleteRoom = {
                selectedRoomIdForSheet = -1L
                confirmDeleteRoomId = activeRoomForSheet.room.id
            },
            onCheckInToRoom = {
                selectedRoomIdForSheet = -1L
                editingTenantId = -1L
                preselectedRoomIdForTenant = activeRoomForSheet.room.id
                showTenantDialog = true
            },
            onSelectTenant = { tenant ->
                selectedRoomIdForSheet = -1L
                selectedTenantIdForSheet = tenant.id
            }
        )
    }

    // Tenant Detail Sheet
    val activeTenantForSheet = uiState.tenants.firstOrNull { it.tenant.id == selectedTenantIdForSheet }
    if (activeTenantForSheet != null) {
        val tenantRentHistory = uiState.allRentRecords
            .filter { it.tenantId == activeTenantForSheet.tenant.id }
            .sortedByDescending { it.billingMonth }

        TenantDetailSheet(
            tenantDetails = activeTenantForSheet,
            rentHistory = tenantRentHistory,
            currencySymbol = uiState.profile.currencySymbol,
            onDismiss = { selectedTenantIdForSheet = -1L },
            onRecordRent = {
                selectedTenantIdForSheet = -1L
                val monthRecord = uiState.monthRentRecords.firstOrNull { it.record.tenantId == activeTenantForSheet.tenant.id }
                if (monthRecord != null) {
                    paymentDialogRecordId = monthRecord.record.id
                } else {
                    quickPaymentTenantId = activeTenantForSheet.tenant.id
                }
            },
            onEditTenant = {
                selectedTenantIdForSheet = -1L
                editingTenantId = activeTenantForSheet.tenant.id
                preselectedRoomIdForTenant = activeTenantForSheet.tenant.roomId
                showTenantDialog = true
            },
            onVacateTenant = {
                selectedTenantIdForSheet = -1L
                confirmVacateTenantId = activeTenantForSheet.tenant.id
            },
            onDeleteTenant = {
                selectedTenantIdForSheet = -1L
                confirmDeleteTenantId = activeTenantForSheet.tenant.id
            }
        )
    }

    // Dialogs
    pendingRestoreBundle?.let { bundle ->
        RestoreBackupConfirmDialog(
            bundle = bundle,
            onDismiss = { pendingRestoreBundle = null },
            onConfirmRestore = {
                viewModel.restoreBackup(bundle)
                pendingRestoreBundle = null
            }
        )
    }

    if (showRoomDialog) {
        RoomFormDialog(
            initialRoom = editingRoom,
            existingRooms = uiState.rooms,
            currencySymbol = uiState.profile.currencySymbol,
            onDismiss = {
                showRoomDialog = false
                editingRoomId = -1L
            },
            onSave = {
                showRoomDialog = false
                editingRoomId = -1L
                viewModel.saveRoom(it)
            }
        )
    }

    if (showIssueDialog) {
        IssueFormDialog(
            rooms = uiState.rooms,
            onDismiss = { showIssueDialog = false },
            onSave = {
                showIssueDialog = false
                viewModel.saveIssue(it)
            }
        )
    }

    paymentDialogRecord?.let { selectedDetails ->
        val liveRecord = uiState.allRentRecords.firstOrNull { it.id == selectedDetails.record.id } ?: selectedDetails.record
        val billPayments = uiState.payments
            .filter { it.rentRecordId == liveRecord.id }
            .sortedWith(compareByDescending<com.example.data.model.PaymentEntity> { it.paidAtMillis }.thenByDescending { it.id })
        RecordPaymentDialog(
            tenantName = selectedDetails.tenantName,
            roomNumber = selectedDetails.roomNumber,
            amountDue = liveRecord.amountDue,
            currentAmountPaid = liveRecord.amountPaid,
            initialModeLabel = liveRecord.paymentMode,
            initialNote = liveRecord.note,
            currencySymbol = uiState.profile.currencySymbol,
            existingPayments = billPayments,
            onReversePayment = { payment -> confirmReversePaymentId = payment.id },
            onDismiss = { paymentDialogRecordId = -1L },
            onConfirm = { amount, mode, note ->
                viewModel.recordRentPayment(liveRecord, amount, mode, note)
                paymentDialogRecordId = -1L
            }
        )
    }

    quickPaymentTenant?.let { tenant ->
        val roomNum = uiState.rooms.firstOrNull { it.room.id == tenant.roomId }?.room?.roomNumber ?: "-"
        val existingBill = uiState.allRentRecords.firstOrNull {
            it.tenantId == tenant.id && it.billingMonth == uiState.selectedBillingMonth
        }
        val effectiveDue = existingBill?.amountDue ?: BillingMonthUtil.calculateRentForMonth(
            monthlyRent = tenant.monthlyRent,
            billingMonth = uiState.selectedBillingMonth,
            checkInDateMillis = tenant.checkInDateMillis
        ).baseRent
        val effectivePaid = existingBill?.amountPaid ?: 0
        val billPayments = existingBill?.let { bill ->
            uiState.payments
                .filter { it.rentRecordId == bill.id }
                .sortedWith(compareByDescending<com.example.data.model.PaymentEntity> { it.paidAtMillis }.thenByDescending { it.id })
        }.orEmpty()
        RecordPaymentDialog(
            tenantName = tenant.fullName,
            roomNumber = roomNum,
            amountDue = effectiveDue,
            currentAmountPaid = effectivePaid,
            initialModeLabel = existingBill?.paymentMode.orEmpty(),
            initialNote = existingBill?.note.orEmpty(),
            currencySymbol = uiState.profile.currencySymbol,
            existingPayments = billPayments,
            onReversePayment = if (existingBill != null) ({ payment -> confirmReversePaymentId = payment.id }) else null,
            onDismiss = { quickPaymentTenantId = -1L },
            onConfirm = { amount, mode, note ->
                viewModel.recordQuickTenantRent(tenant, amount, mode, note)
                quickPaymentTenantId = -1L
            }
        )
    }

    confirmReversePayment?.let { payment ->
        ConfirmActionDialog(
            title = "Reverse Payment?",
            message = "This keeps the original ${BillingMonthUtil.formatCurrency(payment.amount, uiState.profile.currencySymbol)} (${payment.paymentMode}) payment in history and adds an offsetting reversal entry. The bill balance will update automatically.",
            confirmLabel = "Reverse Payment",
            isDestructive = true,
            confirmTestTag = "confirm_reverse_payment_button",
            onDismiss = { confirmReversePaymentId = -1L },
            onConfirm = {
                viewModel.reversePayment(payment.id)
                confirmReversePaymentId = -1L
            }
        )
    }

    editingBillRecord?.let { recordDetails ->
        EditRentBillDialog(
            recordDetails = recordDetails,
            currencySymbol = uiState.profile.currencySymbol,
            onDismiss = { editingBillRecordId = -1L },
            onSave = { baseRent, elec, adj, note ->
                viewModel.updateRentBillBreakdown(recordDetails.record, baseRent, elec, adj, note)
                editingBillRecordId = -1L
            }
        )
    }

    rejectingPaymentRecord?.let { recordDetails ->
        RejectPaymentDialog(
            recordDetails = recordDetails,
            onDismiss = { rejectingPaymentRecordId = -1L },
            onConfirmReject = { reason ->
                viewModel.rejectCustomerRentPayment(recordDetails.record, reason)
                rejectingPaymentRecordId = -1L
            }
        )
    }

    settlingMoveOutNotice?.let { notice ->
        val currentPending = uiState.allRentRecords
            .filter { it.tenantId == notice.tenantId }
            .sumOf { (it.amountDue - it.amountPaid).coerceAtLeast(0) }
        SettleMoveOutDialog(
            notice = notice,
            currentPendingRent = currentPending,
            currencySymbol = uiState.profile.currencySymbol,
            onDismiss = { settlingMoveOutNoticeId = -1L },
            onApproveOnly = {
                viewModel.approveMoveOutNotice(notice)
                settlingMoveOutNoticeId = -1L
            },
            onSettleAndVacate = { pendingDeducted, otherDeducted, note ->
                viewModel.settleMoveOutAndVacate(notice, pendingDeducted, otherDeducted, note)
                settlingMoveOutNoticeId = -1L
            }
        )
    }

    confirmDeleteRoom?.let { roomWithOcc ->
        ConfirmActionDialog(
            title = "Delete Room ${roomWithOcc.room.roomNumber}?",
            message = "This permanently removes Room ${roomWithOcc.room.roomNumber} from your property list. Rooms with active residents cannot be deleted.",
            confirmLabel = "Delete Room",
            isDestructive = true,
            confirmTestTag = "confirm_delete_room_button",
            onDismiss = { confirmDeleteRoomId = -1L },
            onConfirm = {
                viewModel.deleteRoom(roomWithOcc)
                confirmDeleteRoomId = -1L
            }
        )
    }

    confirmVacateTenant?.let { details ->
        ConfirmActionDialog(
            title = "Mark ${details.tenant.fullName} Vacated?",
            message = "This marks the resident as vacated, frees ${details.tenant.bedLabel} in Room ${details.roomNumber}, and closes any active move-out notice.",
            confirmLabel = "Mark Vacated",
            isDestructive = true,
            confirmTestTag = "confirm_vacate_tenant_button",
            onDismiss = { confirmVacateTenantId = -1L },
            onConfirm = {
                viewModel.vacateTenant(details.tenant)
                confirmVacateTenantId = -1L
            }
        )
    }

    confirmDeleteTenant?.let { details ->
        ConfirmActionDialog(
            title = "Delete ${details.tenant.fullName}?",
            message = "This permanently deletes the resident record along with their rent history and move-out notices. This action cannot be undone.",
            confirmLabel = "Delete Resident",
            isDestructive = true,
            confirmTestTag = "confirm_delete_tenant_button",
            onDismiss = { confirmDeleteTenantId = -1L },
            onConfirm = {
                viewModel.deleteTenant(details.tenant)
                confirmDeleteTenantId = -1L
            }
        )
    }

    confirmDeleteIssue?.let { issue ->
        ConfirmActionDialog(
            title = "Delete Issue?",
            message = "Permanently remove \"${issue.title}\" (${issue.roomNumberLabel}) from maintenance logs?",
            confirmLabel = "Delete Issue",
            isDestructive = true,
            confirmTestTag = "confirm_delete_issue_button",
            onDismiss = { confirmDeleteIssueId = -1L },
            onConfirm = {
                viewModel.deleteIssue(issue)
                confirmDeleteIssueId = -1L
            }
        )
    }
}
