package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.CustomerComplaintDialog
import com.example.ui.components.CustomerPayRentDialog
import com.example.ui.components.FloatingInkPillNavBar
import com.example.ui.components.FloatingPillNavItem
import com.example.ui.components.SubmitMoveOutDialog
import com.example.ui.screens.CustomerComplaintsScreen
import com.example.ui.screens.CustomerProfileScreen
import com.example.ui.screens.CustomerRentScreen
import com.example.ui.screens.CustomerStayScreen
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.EditorialHoney
import com.example.ui.theme.EditorialInk
import com.example.ui.util.BillingMonthUtil
import com.example.ui.viewmodel.PgUiState
import com.example.ui.viewmodel.PgViewModel

private data class PayRentTarget(
    val billingMonth: String,
    val ownerSetMonthlyRent: Int,
    val amountPayableNow: Int,
    val baseRent: Int,
    val electricityCharge: Int,
    val extraAdjustment: Int,
    val lateFeeApplied: Int
)

enum class CustomerDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    STAY(R.string.cnav_stay, Icons.Filled.Bed, Icons.Outlined.Bed, "cnav_stay"),
    RENT(R.string.cnav_rent, Icons.Filled.Payments, Icons.Outlined.Payments, "cnav_rent"),
    COMPLAINTS(R.string.cnav_complaints, Icons.Filled.Build, Icons.Outlined.Build, "cnav_complaints"),
    PROFILE(R.string.cnav_profile, Icons.Filled.Person, Icons.Outlined.Person, "cnav_profile")
}

@Composable
fun CustomerPortalShell(
    uiState: PgUiState,
    viewModel: PgViewModel,
    snackbarHostState: SnackbarHostState
) {
    var currentDestination by rememberSaveable { mutableStateOf(CustomerDestination.STAY) }
    var showComplaintDialog by rememberSaveable { mutableStateOf(false) }
    var showMoveOutDialog by rememberSaveable { mutableStateOf(false) }
    var payRentMonthKey by rememberSaveable { mutableStateOf<String?>(null) }

    val payRentTarget: PayRentTarget? = payRentMonthKey?.let { month ->
        val portal = uiState.customerPortal
        val matched = portal.rentHistory.firstOrNull { it.billingMonth == month }
            ?: portal.currentMonthRent?.takeIf { it.billingMonth == month }
        if (matched != null) {
            PayRentTarget(
                billingMonth = matched.billingMonth,
                ownerSetMonthlyRent = matched.amountDue,
                amountPayableNow = (matched.amountDue - matched.amountPaid).coerceAtLeast(0),
                baseRent = matched.effectiveBaseRent,
                electricityCharge = matched.electricityCharge,
                extraAdjustment = matched.extraAdjustment,
                lateFeeApplied = matched.lateFeeApplied
            )
        } else {
            val fallbackDue = portal.currentMonthAmountDue
            PayRentTarget(
                billingMonth = month,
                ownerSetMonthlyRent = fallbackDue,
                amountPayableNow = portal.currentMonthBalance,
                baseRent = fallbackDue,
                electricityCharge = 0,
                extraAdjustment = 0,
                lateFeeApplied = 0
            )
        }
    }

    BackHandler(enabled = currentDestination != CustomerDestination.STAY) {
        currentDestination = CustomerDestination.STAY
    }

    val openComplaints = uiState.customerPortal.openComplaintsCount
    val hasPendingRent = uiState.customerPortal.currentPendingBalance > 0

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
                if (currentDestination == CustomerDestination.COMPLAINTS && uiState.customerPortal.tenant != null) {
                    ExtendedFloatingActionButton(
                        onClick = { showComplaintDialog = true },
                        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.customer_raise_complaint)) },
                        containerColor = EditorialHoney,
                        contentColor = EditorialInk,
                        modifier = Modifier
                            .padding(bottom = fabBottomOffset)
                            .testTag("fab_customer_complaint")
                    )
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
                        CustomerDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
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
                                            when {
                                                dest == CustomerDestination.COMPLAINTS && openComplaints > 0 ->
                                                    Badge(
                                                        containerColor = EditorialHoney,
                                                        contentColor = EditorialInk
                                                    ) { Text(openComplaints.toString()) }
                                                dest == CustomerDestination.RENT && hasPendingRent ->
                                                    Badge(containerColor = EditorialHoney)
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

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (uiState.isDemoSession) {
                        Surface(
                            color = EditorialHoney,
                            contentColor = EditorialInk,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .padding(top = 8.dp, bottom = 2.dp, start = 16.dp, end = 16.dp)
                                .testTag("demo_sandbox_banner")
                        ) {
                            Text(
                                text = stringResource(R.string.demo_sandbox_banner),
                                fontFamily = DmMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    val contentModifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .widthIn(max = 840.dp)

                    Crossfade(
                        targetState = currentDestination,
                        animationSpec = tween(durationMillis = 210),
                        label = "customer_tab_transition",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) { dest ->
                        when (dest) {
                            CustomerDestination.STAY -> {
                            CustomerStayScreen(
                                uiState = uiState,
                                onSignOut = { viewModel.logout() },
                                onRaiseComplaint = { showComplaintDialog = true },
                                onPayCurrentMonthRent = {
                                    val portal = uiState.customerPortal
                                    val curRent = portal.currentMonthRent
                                    payRentMonthKey = curRent?.billingMonth
                                        ?: portal.currentBillingMonth.ifBlank { BillingMonthUtil.currentMonthKey() }
                                },
                                onSubmitMoveOut = { showMoveOutDialog = true },
                                onCancelMoveOut = { viewModel.cancelMoveOutNotice(it) },
                                onOpenRentTab = { currentDestination = CustomerDestination.RENT },
                                modifier = contentModifier
                            )
                        }

                        CustomerDestination.RENT -> {
                            CustomerRentScreen(
                                uiState = uiState,
                                onPayForMonth = { month, _, _, _, _, _, _ ->
                                    payRentMonthKey = month
                                },
                                modifier = contentModifier
                            )
                        }

                        CustomerDestination.COMPLAINTS -> {
                            CustomerComplaintsScreen(
                                uiState = uiState,
                                onRaiseComplaint = { showComplaintDialog = true },
                                modifier = contentModifier
                            )
                        }

                        CustomerDestination.PROFILE -> {
                            CustomerProfileScreen(
                                uiState = uiState,
                                onSavePersonalInfo = { emergency, notes ->
                                    viewModel.updateCustomerPersonalInfo(emergency, notes)
                                },
                                onSelectThemeMode = { viewModel.updateThemeMode(it) },
                                onSignOut = { viewModel.logout() },
                                modifier = contentModifier
                            )
                        }
                        }
                    }
                }
            }
        }

        if (!useNavRail) {
            val pillItems = CustomerDestination.entries.map { dest ->
                FloatingPillNavItem(
                    id = dest.name,
                    label = stringResource(dest.labelRes),
                    selectedIcon = dest.selectedIcon,
                    unselectedIcon = dest.unselectedIcon,
                    badgeCount = if (dest == CustomerDestination.COMPLAINTS) openComplaints else 0,
                    showDot = dest == CustomerDestination.RENT && hasPendingRent,
                    testTag = dest.tag
                )
            }
            FloatingInkPillNavBar(
                items = pillItems,
                selectedId = currentDestination.name,
                onSelect = { id ->
                    CustomerDestination.entries.firstOrNull { it.name == id }?.let {
                        currentDestination = it
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    if (showComplaintDialog) {
        val roomLabel = uiState.customerPortal.room?.let { "Room ${it.roomNumber}" } ?: "Your Room"
        CustomerComplaintDialog(
            roomLabel = roomLabel,
            onDismiss = { showComplaintDialog = false },
            onSubmit = { title, category, priority, description ->
                showComplaintDialog = false
                viewModel.submitCustomerComplaint(title, category, priority, description)
            }
        )
    }

    payRentTarget?.let { target ->
        val tenant = uiState.customerPortal.tenant
        val room = uiState.customerPortal.room
        val roomLabel = buildString {
            append(room?.let { "Room ${it.roomNumber}" } ?: "Assigned Room")
            if (!tenant?.bedLabel.isNullOrBlank()) append(" · ${tenant!!.bedLabel}")
        }
        CustomerPayRentDialog(
            propertyName = uiState.profile.propertyName,
            upiId = uiState.profile.upiId,
            roomLabel = roomLabel,
            billingMonth = target.billingMonth,
            ownerSetMonthlyRent = target.ownerSetMonthlyRent,
            amountPayableNow = target.amountPayableNow,
            currencySymbol = uiState.profile.currencySymbol,
            baseRent = target.baseRent,
            electricityCharge = target.electricityCharge,
            extraAdjustment = target.extraAdjustment,
            lateFeeApplied = target.lateFeeApplied,
            onDismiss = { payRentMonthKey = null },
            onConfirmPayment = { mode, refNote ->
                viewModel.submitCustomerRentPayment(target.billingMonth, mode, refNote)
                payRentMonthKey = null
            }
        )
    }

    if (showMoveOutDialog) {
        val portal = uiState.customerPortal
        val tenant = portal.tenant
        if (tenant != null) {
            SubmitMoveOutDialog(
                depositHeld = tenant.securityDeposit,
                pendingRent = portal.currentPendingBalance,
                currencySymbol = uiState.profile.currencySymbol,
                onDismiss = { showMoveOutDialog = false },
                onSubmit = { plannedMillis, reason ->
                    showMoveOutDialog = false
                    viewModel.submitCustomerMoveOutNotice(plannedMillis, reason)
                }
            )
        } else {
            showMoveOutDialog = false
        }
    }
}
