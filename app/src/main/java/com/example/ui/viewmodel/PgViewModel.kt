package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.CustomerPortalState
import com.example.data.model.DashboardSummary
import com.example.data.model.IssueCategory
import com.example.data.model.IssuePriority
import com.example.data.model.IssueStatus
import com.example.data.model.MaintenanceIssueEntity
import com.example.data.model.MoveOutNoticeEntity
import com.example.data.model.MoveOutStatus
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMode
import com.example.data.model.PgProfileEntity
import com.example.data.model.RentRecordEntity
import com.example.data.model.RentRecordWithDetails
import com.example.data.model.RentStatus
import com.example.data.model.RoomEntity
import com.example.data.model.RoomWithOccupancy
import com.example.data.model.TenantEntity
import com.example.data.model.TenantWithDetails
import com.example.data.model.UserRole
import com.example.data.model.UserSessionEntity
import com.example.data.repository.PgRepository
import com.example.ui.util.BillingMonthUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Wraps an ephemeral in-memory demo repository and cleanup hook so debug demo sessions
 * never read or mutate the real `nestpg_database.db`.
 */
data class DemoSessionHandle(
    val repository: PgRepository,
    val close: () -> Unit
)

enum class RentFilter(val label: String) {
    ALL("All"),
    UNPAID("Unpaid"),
    OVERDUE("Overdue"),
    VERIFYING("Verifying"),
    PENDING("Pending"),
    PARTIAL("Partial"),
    PAID("Paid")
}

enum class IssueFilter(val label: String) {
    ACTIVE("Active"),
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved"),
    ALL("All")
}

data class PgUiState(
    val session: UserSessionEntity = UserSessionEntity(),
    val authError: String? = null,
    val profile: PgProfileEntity = PgProfileEntity(),
    val selectedBillingMonth: String = BillingMonthUtil.currentMonthKey(),
    val rooms: List<RoomWithOccupancy> = emptyList(),
    val filteredRooms: List<RoomWithOccupancy> = emptyList(),
    val availableFloors: List<Int> = emptyList(),
    val selectedFloor: Int? = null,
    val vacantOnly: Boolean = false,
    val roomSearchQuery: String = "",
    val tenants: List<TenantWithDetails> = emptyList(),
    val filteredTenants: List<TenantWithDetails> = emptyList(),
    val tenantSearchQuery: String = "",
    val showVacatedTenants: Boolean = false,
    val allRentRecords: List<RentRecordEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val monthRentRecords: List<RentRecordWithDetails> = emptyList(),
    val filteredRentRecords: List<RentRecordWithDetails> = emptyList(),
    val overdueRentRecords: List<RentRecordWithDetails> = emptyList(),
    val pendingVerificationRecords: List<RentRecordWithDetails> = emptyList(),
    val rentFilter: RentFilter = RentFilter.ALL,
    val rentSearchQuery: String = "",
    val issues: List<MaintenanceIssueEntity> = emptyList(),
    val filteredIssues: List<MaintenanceIssueEntity> = emptyList(),
    val issueFilter: IssueFilter = IssueFilter.ACTIVE,
    val moveOutNotices: List<MoveOutNoticeEntity> = emptyList(),
    val activeMoveOutNotices: List<MoveOutNoticeEntity> = emptyList(),
    val summary: DashboardSummary = DashboardSummary(),
    val customerPortal: CustomerPortalState = CustomerPortalState(),
    val needsOwnerPinSetup: Boolean = false,
    val isDemoSession: Boolean = false,
    val isDemoCustomerAvailable: Boolean = false,
    val isLoaded: Boolean = false
)

private data class FilterState(
    val billingMonth: String,
    val selectedFloor: Int?,
    val vacantOnly: Boolean,
    val roomSearch: String,
    val tenantSearch: String,
    val showVacatedTenants: Boolean,
    val rentFilter: RentFilter,
    val rentSearch: String,
    val issueFilter: IssueFilter
)

private data class SessionAndMoveOutData(
    val session: UserSessionEntity,
    val moveOutNotices: List<MoveOutNoticeEntity>,
    val authError: String?,
    val isDemoSession: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class PgViewModel(
    private val realRepository: PgRepository,
    private val demoSessionFactory: (() -> DemoSessionHandle)? = null
) : ViewModel() {

    private val _activeRepository = MutableStateFlow(realRepository)
    private val _isDemoSession = MutableStateFlow(false)
    private var activeDemoHandle: DemoSessionHandle? = null

    private val repository: PgRepository
        get() = _activeRepository.value

    private val _selectedBillingMonth = MutableStateFlow(BillingMonthUtil.currentMonthKey())
    private val _selectedFloor = MutableStateFlow<Int?>(null)
    private val _vacantOnly = MutableStateFlow(false)
    private val _roomSearch = MutableStateFlow("")
    private val _tenantSearch = MutableStateFlow("")
    private val _showVacatedTenants = MutableStateFlow(false)
    private val _rentFilter = MutableStateFlow(RentFilter.ALL)
    private val _rentSearch = MutableStateFlow("")
    private val _issueFilter = MutableStateFlow(IssueFilter.ACTIVE)
    private val _authError = MutableStateFlow<String?>(null)

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val filterFlow = combine(
        _selectedBillingMonth,
        _selectedFloor,
        _vacantOnly,
        _tenantSearch,
        _showVacatedTenants
    ) { month, floor, vacantOnly, search, showVacated ->
        FilterState(
            billingMonth = month,
            selectedFloor = floor,
            vacantOnly = vacantOnly,
            roomSearch = "",
            tenantSearch = search,
            showVacatedTenants = showVacated,
            rentFilter = RentFilter.ALL,
            rentSearch = "",
            issueFilter = IssueFilter.ACTIVE
        )
    }.combine(_rentFilter) { base, rentFilter ->
        base.copy(rentFilter = rentFilter)
    }.combine(_issueFilter) { base, issueFilter ->
        base.copy(issueFilter = issueFilter)
    }.combine(_roomSearch) { base, roomSearch ->
        base.copy(roomSearch = roomSearch)
    }.combine(_rentSearch) { base, rentSearch ->
        base.copy(rentSearch = rentSearch)
    }

    private val dataFlow = _activeRepository.flatMapLatest { repo ->
        combine(
            repo.profile,
            repo.rooms,
            repo.tenants,
            repo.rentRecords,
            repo.issues
        ) { profile, rooms, tenants, rentRecords, issues ->
            RawPgData(profile, rooms, tenants, rentRecords, issues, emptyList())
        }.combine(repo.payments) { base, payments ->
            base.copy(payments = payments)
        }
    }

    private val sessionAndMoveOutFlow = _activeRepository.flatMapLatest { repo ->
        combine(
            repo.session,
            repo.moveOutNotices,
            _authError,
            _isDemoSession
        ) { session, moveOutNotices, authError, isDemo ->
            SessionAndMoveOutData(session, moveOutNotices, authError, isDemo)
        }
    }

    val uiState: StateFlow<PgUiState> = combine(
        dataFlow,
        filterFlow,
        sessionAndMoveOutFlow
    ) { raw, filters, community ->
        val roomById = raw.rooms.associateBy { it.id }
        val activeTenantsByRoom = raw.tenants.filter { it.isActive }.groupBy { it.roomId }

        val roomsWithOccupancy = raw.rooms.map { room ->
            RoomWithOccupancy(
                room = room,
                activeTenants = activeTenantsByRoom[room.id].orEmpty()
            )
        }

        val availableFloors = raw.rooms.map { it.floor }.distinct().sorted()
        val effectiveFloor = filters.selectedFloor?.takeIf { it in availableFloors }

        val roomSearchTerm = filters.roomSearch.trim().lowercase()
        val filteredRooms = roomsWithOccupancy.filter { item ->
            val floorMatch = effectiveFloor == null || item.room.floor == effectiveFloor
            val vacantMatch = !filters.vacantOnly || item.vacantBeds > 0
            val queryMatch = roomSearchTerm.isEmpty() ||
                item.room.roomNumber.lowercase().contains(roomSearchTerm) ||
                item.room.floor.toString().contains(roomSearchTerm) ||
                "floor ${item.room.floor}".contains(roomSearchTerm) ||
                item.activeTenants.any { it.fullName.lowercase().contains(roomSearchTerm) }
            floorMatch && vacantMatch && queryMatch
        }

        val activeMoveOuts = community.moveOutNotices.filter {
            it.moveOutStatus == MoveOutStatus.REQUESTED || it.moveOutStatus == MoveOutStatus.APPROVED
        }
        val activeMoveOutByTenant = activeMoveOuts.associateBy { it.tenantId }

        val paidByRecordId = raw.payments
            .groupBy { it.rentRecordId }
            .mapValues { (_, rows) -> rows.sumOf { it.amount } }
        val derivedRentRecords = raw.rentRecords.map { rec ->
            rec.copy(amountPaid = paidByRecordId[rec.id] ?: 0)
        }

        val monthRecordsRaw = derivedRentRecords.filter { it.billingMonth == filters.billingMonth }
        val monthRecordByTenant = monthRecordsRaw.associateBy { it.tenantId }

        val tenantsWithDetails = raw.tenants.map { tenant ->
            val room = roomById[tenant.roomId]
            TenantWithDetails(
                tenant = tenant,
                roomNumber = room?.roomNumber ?: "Unassigned",
                floor = room?.floor ?: 0,
                currentMonthRent = monthRecordByTenant[tenant.id],
                activeMoveOutNotice = activeMoveOutByTenant[tenant.id]
            )
        }

        val searchTerm = filters.tenantSearch.trim().lowercase()
        val filteredTenants = tenantsWithDetails.filter { item ->
            val statusMatch = if (filters.showVacatedTenants) !item.tenant.isActive else item.tenant.isActive
            val queryMatch = searchTerm.isEmpty() ||
                item.tenant.fullName.lowercase().contains(searchTerm) ||
                item.tenant.phone.lowercase().contains(searchTerm) ||
                item.roomNumber.lowercase().contains(searchTerm)
            statusMatch && queryMatch
        }

        val tenantById = raw.tenants.associateBy { it.id }
        fun toRentDetails(record: RentRecordEntity): RentRecordWithDetails {
            val tenant = tenantById[record.tenantId]
            val room = roomById[record.roomId] ?: tenant?.let { roomById[it.roomId] }
            val overdueDays = BillingMonthUtil.daysOverdue(
                billingMonth = record.billingMonth,
                rentDueDay = raw.profile.rentDueDay,
                checkInDateMillis = tenant?.checkInDateMillis
            )
            val suggestedLateFee = if (record.lateFeeWaived) {
                0
            } else {
                BillingMonthUtil.computeSuggestedLateFee(
                    daysOverdue = overdueDays,
                    enabled = raw.profile.lateFeeEnabled,
                    graceDays = raw.profile.lateFeeGraceDays,
                    feeType = raw.profile.lateFeeRuleType,
                    feeAmount = raw.profile.lateFeeAmount
                )
            }
            return RentRecordWithDetails(
                record = record,
                tenantName = tenant?.fullName ?: "Former Tenant",
                tenantPhone = tenant?.phone ?: "",
                roomNumber = room?.roomNumber ?: "-",
                bedLabel = tenant?.bedLabel ?: "",
                isTenantActive = tenant?.isActive ?: false,
                overdueDays = overdueDays,
                suggestedLateFee = suggestedLateFee
            )
        }

        val monthRentDetails = monthRecordsRaw.map(::toRentDetails).sortedWith(
            compareBy<RentRecordWithDetails> {
                when {
                    it.isOverdue -> 0
                    it.rentStatus == RentStatus.VERIFYING -> 1
                    it.rentStatus == RentStatus.PENDING -> 2
                    it.rentStatus == RentStatus.PARTIAL -> 3
                    else -> 4
                }
            }.thenByDescending { it.overdueDays }.thenBy { it.roomNumber }.thenBy { it.tenantName }
        )

        val overdueAll = derivedRentRecords
            .map(::toRentDetails)
            .filter { it.isOverdue }
            .sortedWith(compareByDescending<RentRecordWithDetails> { it.overdueDays }.thenBy { it.roomNumber })

        val pendingVerificationAll = derivedRentRecords
            .filter { RentStatus.fromName(it.status) == RentStatus.VERIFYING }
            .map(::toRentDetails)
            .sortedByDescending { it.record.submittedAtMillis ?: 0L }

        val rentSearchTerm = filters.rentSearch.trim().lowercase()
        val filteredRentRecords = monthRentDetails.filter { item ->
            val filterMatch = when (filters.rentFilter) {
                RentFilter.ALL -> true
                RentFilter.UNPAID -> item.rentStatus != RentStatus.PAID
                RentFilter.OVERDUE -> item.isOverdue
                RentFilter.VERIFYING -> item.rentStatus == RentStatus.VERIFYING
                RentFilter.PENDING -> item.rentStatus == RentStatus.PENDING
                RentFilter.PARTIAL -> item.rentStatus == RentStatus.PARTIAL
                RentFilter.PAID -> item.rentStatus == RentStatus.PAID
            }
            val queryMatch = rentSearchTerm.isEmpty() ||
                item.tenantName.lowercase().contains(rentSearchTerm) ||
                item.roomNumber.lowercase().contains(rentSearchTerm) ||
                item.tenantPhone.lowercase().contains(rentSearchTerm) ||
                item.record.note.lowercase().contains(rentSearchTerm)
            filterMatch && queryMatch
        }

        val filteredIssues = raw.issues.filter { issue ->
            val st = IssueStatus.fromName(issue.status)
            when (filters.issueFilter) {
                IssueFilter.ACTIVE -> st != IssueStatus.RESOLVED
                IssueFilter.OPEN -> st == IssueStatus.OPEN
                IssueFilter.IN_PROGRESS -> st == IssueStatus.IN_PROGRESS
                IssueFilter.RESOLVED -> st == IssueStatus.RESOLVED
                IssueFilter.ALL -> true
            }
        }

        val totalBeds = raw.rooms.sumOf { it.totalBeds }
        val activeTenantsList = raw.tenants.filter { it.isActive }
        val occupiedBeds = activeTenantsList.size.coerceAtMost(totalBeds)
        val vacantBeds = (totalBeds - occupiedBeds).coerceAtLeast(0)

        val billedIds = monthRecordsRaw.map { it.tenantId }.toSet()
        val unbilledActiveCount = activeTenantsList.count { it.id !in billedIds }

        val expectedRent = if (monthRecordsRaw.isNotEmpty()) {
            monthRecordsRaw.sumOf { it.amountDue }
        } else {
            activeTenantsList.sumOf { it.monthlyRent }
        }
        val collectedRent = monthRecordsRaw.sumOf { it.amountPaid }
        val pendingRent = (expectedRent - collectedRent).coerceAtLeast(0)
        val pendingRentCount = monthRecordsRaw.count {
            RentStatus.fromName(it.status) != RentStatus.PAID
        }
        val overdueRentAmount = overdueAll.sumOf { it.balanceDue }
        val unappliedLateFeeCount = monthRentDetails.count { it.isOverdue && it.pendingLateFeeDelta > 0 }

        val openIssuesCount = raw.issues.count { IssueStatus.fromName(it.status) != IssueStatus.RESOLVED }
        val urgentIssuesCount = raw.issues.count {
            IssueStatus.fromName(it.status) != IssueStatus.RESOLVED && it.priority == "URGENT"
        }

        val customerPortal = buildCustomerPortalState(
            session = community.session,
            tenants = raw.tenants,
            roomById = roomById,
            rentRecords = derivedRentRecords,
            issues = raw.issues,
            moveOutNotices = community.moveOutNotices,
            currentBillingMonth = BillingMonthUtil.currentMonthKey()
        )

        PgUiState(
            session = community.session,
            authError = community.authError,
            profile = raw.profile,
            selectedBillingMonth = filters.billingMonth,
            rooms = roomsWithOccupancy,
            filteredRooms = filteredRooms,
            availableFloors = availableFloors,
            selectedFloor = effectiveFloor,
            vacantOnly = filters.vacantOnly,
            roomSearchQuery = filters.roomSearch,
            tenants = tenantsWithDetails,
            filteredTenants = filteredTenants,
            tenantSearchQuery = filters.tenantSearch,
            showVacatedTenants = filters.showVacatedTenants,
            allRentRecords = derivedRentRecords,
            payments = raw.payments,
            monthRentRecords = monthRentDetails,
            filteredRentRecords = filteredRentRecords,
            overdueRentRecords = overdueAll,
            pendingVerificationRecords = pendingVerificationAll,
            rentFilter = filters.rentFilter,
            rentSearchQuery = filters.rentSearch,
            issues = raw.issues,
            filteredIssues = filteredIssues,
            issueFilter = filters.issueFilter,
            moveOutNotices = community.moveOutNotices,
            activeMoveOutNotices = activeMoveOuts,
            summary = DashboardSummary(
                totalRooms = raw.rooms.size,
                totalBeds = totalBeds,
                occupiedBeds = occupiedBeds,
                vacantBeds = vacantBeds,
                activeTenants = activeTenantsList.size,
                expectedRent = expectedRent,
                collectedRent = collectedRent,
                pendingRent = pendingRent,
                pendingRentCount = pendingRentCount,
                overdueRentCount = overdueAll.size,
                overdueRentAmount = overdueRentAmount,
                unappliedLateFeeCount = unappliedLateFeeCount,
                pendingVerificationCount = pendingVerificationAll.size,
                upcomingVacanciesCount = activeMoveOuts.size,
                unbilledActiveTenantsCount = unbilledActiveCount,
                openIssuesCount = openIssuesCount,
                urgentIssuesCount = urgentIssuesCount
            ),
            customerPortal = customerPortal,
            needsOwnerPinSetup = !community.isDemoSession && !raw.profile.hasOwnerPin,
            isDemoSession = community.isDemoSession,
            isDemoCustomerAvailable = demoSessionFactory != null,
            isLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PgUiState()
    )

    private fun buildCustomerPortalState(
        session: UserSessionEntity,
        tenants: List<TenantEntity>,
        roomById: Map<Long, RoomEntity>,
        rentRecords: List<RentRecordEntity>,
        issues: List<MaintenanceIssueEntity>,
        moveOutNotices: List<MoveOutNoticeEntity>,
        currentBillingMonth: String
    ): CustomerPortalState {
        if (session.userRole != UserRole.CUSTOMER || session.loggedInTenantId == null) {
            return CustomerPortalState()
        }
        val tenant = tenants.firstOrNull { it.id == session.loggedInTenantId } ?: return CustomerPortalState()
        val room = roomById[tenant.roomId]
        val myRents = rentRecords
            .filter { it.tenantId == tenant.id }
            .sortedByDescending { it.billingMonth }
        val currentMonthRent = myRents.firstOrNull { it.billingMonth == currentBillingMonth }
        val myIssues = issues.filter { issue ->
            issue.raisedByTenantId == tenant.id ||
                (issue.raisedByTenantId == null && issue.roomId != null && issue.roomId == tenant.roomId)
        }
        val latestMoveOut = moveOutNotices
            .filter { it.tenantId == tenant.id && it.moveOutStatus != MoveOutStatus.CANCELLED }
            .maxByOrNull { it.noticeDateMillis }

        val totalPaid = myRents.sumOf { it.amountPaid }
        val billedPending = myRents.sumOf { (it.amountDue - it.amountPaid).coerceAtLeast(0) }
        val pendingBalance = if (currentMonthRent == null && tenant.isActive) {
            billedPending + tenant.monthlyRent
        } else {
            billedPending
        }

        return CustomerPortalState(
            tenant = tenant,
            room = room,
            currentBillingMonth = currentBillingMonth,
            currentMonthRent = currentMonthRent,
            rentHistory = myRents,
            myIssues = myIssues,
            moveOutNotice = latestMoveOut,
            totalPaidAllTime = totalPaid,
            currentPendingBalance = pendingBalance
        )
    }

    // Auth actions
    fun clearAuthError() {
        _authError.value = null
    }

    fun setupInitialOwnerPin(pin: String, onResult: (Result<Unit>) -> Unit = {}) {
        if (_isDemoSession.value) return
        viewModelScope.launch {
            _authError.value = null
            val result = realRepository.setupInitialOwnerPin(pin)
            result.onSuccess {
                _snackbarMessages.tryEmit("Owner PIN set securely")
            }.onFailure { err ->
                _authError.value = err.message ?: "Unable to set Owner PIN."
            }
            onResult(result)
        }
    }

    fun loginOwner(pin: String) {
        if (_isDemoSession.value) return
        viewModelScope.launch {
            _authError.value = null
            if (!uiState.value.profile.hasOwnerPin) {
                _authError.value = "Please set up your Owner PIN first."
                return@launch
            }
            val ok = realRepository.loginOwner(pin)
            if (!ok) {
                _authError.value = "Incorrect Owner PIN. Please try again."
            } else {
                _snackbarMessages.tryEmit("Signed in as PG Owner")
            }
        }
    }

    fun loginCustomer(phone: String) {
        if (_isDemoSession.value) return
        viewModelScope.launch {
            _authError.value = null
            val result = realRepository.loginCustomerByPhone(phone)
            result.onSuccess { tenant ->
                _snackbarMessages.tryEmit("Welcome back, ${tenant.fullName.substringBefore(" ")}!")
            }.onFailure { err ->
                _authError.value = err.message ?: "Unable to find your resident profile."
            }
        }
    }

    fun loginDemoCustomer() {
        val factory = demoSessionFactory ?: return
        if (_isDemoSession.value) return
        viewModelScope.launch {
            _authError.value = null
            val handle = factory()
            val result = runCatching {
                handle.repository.loginDemoCustomer(BillingMonthUtil.currentMonthKey())
            }
            result.onSuccess { demoTenant ->
                activeDemoHandle = handle
                resetFilters()
                _activeRepository.value = handle.repository
                _isDemoSession.value = true
                _snackbarMessages.tryEmit("Demo sandbox: ${demoTenant.fullName} (real data untouched)")
            }.onFailure { err ->
                withContext(Dispatchers.IO) { runCatching { handle.close() } }
                _authError.value = err.message ?: "Unable to start demo sandbox."
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            _authError.value = null
            if (_isDemoSession.value) {
                val handleToClose = activeDemoHandle
                activeDemoHandle = null
                _isDemoSession.value = false
                resetFilters()
                _activeRepository.value = realRepository
                withContext(Dispatchers.IO) {
                    runCatching { handleToClose?.close() }
                }
                _snackbarMessages.tryEmit("Exited demo sandbox")
            } else {
                realRepository.logout()
                _snackbarMessages.tryEmit("Signed out")
            }
        }
    }

    private fun resetFilters() {
        _selectedBillingMonth.value = BillingMonthUtil.currentMonthKey()
        _rentFilter.value = RentFilter.ALL
        _rentSearch.value = ""
        _issueFilter.value = IssueFilter.ACTIVE
        _selectedFloor.value = null
        _vacantOnly.value = false
        _roomSearch.value = ""
        _tenantSearch.value = ""
        _showVacatedTenants.value = false
    }

    override fun onCleared() {
        val handleToClose = activeDemoHandle
        activeDemoHandle = null
        runCatching { handleToClose?.close() }
        super.onCleared()
    }

    // Customer actions
    fun submitCustomerComplaint(
        title: String,
        category: IssueCategory,
        priority: IssuePriority,
        description: String
    ) {
        val currentTenant = uiState.value.customerPortal.tenant ?: return
        val currentRoom = uiState.value.customerPortal.room
        viewModelScope.launch {
            repository.saveIssue(
                MaintenanceIssueEntity(
                    roomId = currentRoom?.id ?: currentTenant.roomId,
                    roomNumberLabel = currentRoom?.let { "Room ${it.roomNumber}" } ?: "Resident Room",
                    title = title.trim(),
                    category = category.label,
                    priority = priority.name,
                    status = IssueStatus.OPEN.name,
                    description = description.trim(),
                    raisedByTenantId = currentTenant.id,
                    raisedByName = currentTenant.fullName
                )
            )
            _snackbarMessages.tryEmit("Complaint submitted to PG Owner")
        }
    }

    fun submitCustomerRentPayment(
        billingMonth: String,
        paymentMode: PaymentMode,
        referenceNote: String
    ) {
        val currentTenant = uiState.value.customerPortal.tenant ?: return
        viewModelScope.launch {
            val result = repository.submitCustomerRentPayment(
                tenant = currentTenant,
                billingMonth = billingMonth,
                paymentMode = paymentMode,
                referenceNote = referenceNote
            )
            result.onSuccess {
                val label = BillingMonthUtil.formatMonthLabel(billingMonth)
                _snackbarMessages.tryEmit("Payment submitted for $label — awaiting Owner verification")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Payment already settled")
            }
        }
    }

    fun submitCustomerMoveOutNotice(plannedVacateDateMillis: Long, reason: String) {
        val portal = uiState.value.customerPortal
        val tenant = portal.tenant ?: return
        val roomNumber = portal.room?.roomNumber ?: "-"
        viewModelScope.launch {
            val result = repository.submitMoveOutNotice(
                tenant = tenant,
                roomNumber = roomNumber,
                plannedVacateDateMillis = plannedVacateDateMillis,
                reason = reason
            )
            result.onSuccess {
                _snackbarMessages.tryEmit("Move-out notice submitted & timestamped")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Unable to submit notice")
            }
        }
    }

    fun cancelMoveOutNotice(notice: MoveOutNoticeEntity) {
        viewModelScope.launch {
            repository.cancelMoveOutNotice(notice)
            _snackbarMessages.tryEmit("Move-out notice cancelled")
        }
    }

    // Owner verification & settlement actions
    fun approveCustomerRentPayment(record: RentRecordEntity) {
        viewModelScope.launch {
            repository.approveCustomerRentPayment(record)
            _snackbarMessages.tryEmit("Payment verified & receipt issued!")
        }
    }

    fun rejectCustomerRentPayment(record: RentRecordEntity, reason: String) {
        viewModelScope.launch {
            repository.rejectCustomerRentPayment(record, reason)
            _snackbarMessages.tryEmit("Payment flagged for resident to re-check")
        }
    }

    fun updateRentBillBreakdown(
        record: RentRecordEntity,
        baseRent: Int,
        electricityCharge: Int,
        extraAdjustment: Int,
        note: String
    ) {
        viewModelScope.launch {
            repository.updateRentBillBreakdown(record, baseRent, electricityCharge, extraAdjustment, note)
            _snackbarMessages.tryEmit("Bill updated with itemized charges")
        }
    }

    fun approveMoveOutNotice(notice: MoveOutNoticeEntity) {
        viewModelScope.launch {
            repository.approveMoveOutNotice(notice)
            _snackbarMessages.tryEmit("Move-out notice acknowledged")
        }
    }

    fun settleMoveOutAndVacate(
        notice: MoveOutNoticeEntity,
        pendingRentDeducted: Int,
        otherDeductions: Int,
        deductionNote: String
    ) {
        viewModelScope.launch {
            repository.settleMoveOutAndVacate(notice, pendingRentDeducted, otherDeductions, deductionNote)
            _snackbarMessages.tryEmit("Deposit settled & ${notice.tenantName} checked out")
        }
    }

    // Filter mutators
    fun shiftBillingMonth(deltaMonths: Int) {
        _selectedBillingMonth.value = BillingMonthUtil.shiftMonth(_selectedBillingMonth.value, deltaMonths)
    }

    fun setFloorFilter(floor: Int?) {
        _selectedFloor.value = floor
    }

    fun toggleVacantOnly() {
        _vacantOnly.value = !_vacantOnly.value
    }

    fun setRoomSearch(query: String) {
        _roomSearch.value = query
    }

    fun setTenantSearch(query: String) {
        _tenantSearch.value = query
    }

    fun setShowVacatedTenants(showVacated: Boolean) {
        _showVacatedTenants.value = showVacated
    }

    fun setRentFilter(filter: RentFilter) {
        _rentFilter.value = filter
    }

    fun setRentSearch(query: String) {
        _rentSearch.value = query
    }

    fun openRentMonthWithFilter(billingMonth: String, filter: RentFilter) {
        _selectedBillingMonth.value = billingMonth
        _rentFilter.value = filter
    }

    fun setIssueFilter(filter: IssueFilter) {
        _issueFilter.value = filter
    }

    // Owner Mutations
    fun saveProfile(profile: PgProfileEntity) {
        if (_isDemoSession.value) return
        viewModelScope.launch {
            realRepository.saveProfile(profile)
            _snackbarMessages.tryEmit("Property details saved")
        }
    }

    fun updateThemeMode(mode: com.example.data.model.ThemeMode) {
        viewModelScope.launch {
            repository.updateThemeMode(mode)
        }
    }

    fun changeOwnerPin(
        currentPin: String,
        newPin: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (_isDemoSession.value) {
            onResult(Result.failure(IllegalStateException("Owner PIN cannot be changed in demo mode.")))
            return
        }
        viewModelScope.launch {
            val result = realRepository.changeOwnerPin(currentPin, newPin)
            if (result.isSuccess) {
                _snackbarMessages.tryEmit("Owner PIN updated")
            }
            onResult(result)
        }
    }

    fun updateCustomerPersonalInfo(emergencyContact: String, notes: String) {
        val currentTenant = uiState.value.customerPortal.tenant ?: return
        viewModelScope.launch {
            repository.updateCustomerPersonalInfo(currentTenant.id, emergencyContact, notes)
            _snackbarMessages.tryEmit("Profile contact details updated")
        }
    }

    fun saveRoom(room: RoomEntity) {
        viewModelScope.launch {
            val isNew = room.id == 0L
            repository.saveRoom(room)
            _snackbarMessages.tryEmit(if (isNew) "Room ${room.roomNumber} added" else "Room ${room.roomNumber} updated")
        }
    }

    fun deleteRoom(roomWithOccupancy: RoomWithOccupancy) {
        if (roomWithOccupancy.occupiedBeds > 0) {
            _snackbarMessages.tryEmit("Vacate all tenants in Room ${roomWithOccupancy.room.roomNumber} before deleting")
            return
        }
        viewModelScope.launch {
            repository.deleteRoom(roomWithOccupancy.room)
            _snackbarMessages.tryEmit("Room ${roomWithOccupancy.room.roomNumber} deleted")
        }
    }

    fun saveTenant(tenant: TenantEntity, createRentForSelectedMonth: Boolean = true) {
        viewModelScope.launch {
            val isNew = tenant.id == 0L
            val currentMonth = BillingMonthUtil.currentMonthKey()
            repository.saveTenant(
                tenant,
                autoCreateRentForMonth = if (createRentForSelectedMonth) currentMonth else null,
                currentMonthKey = currentMonth
            )
            _snackbarMessages.tryEmit(if (isNew) "${tenant.fullName} checked in" else "${tenant.fullName} updated")
        }
    }

    fun vacateTenant(tenant: TenantEntity) {
        viewModelScope.launch {
            repository.vacateTenant(tenant)
            _snackbarMessages.tryEmit("${tenant.fullName} marked as vacated")
        }
    }

    fun reactivateTenant(tenant: TenantEntity, roomId: Long, bedLabel: String) {
        viewModelScope.launch {
            repository.reactivateTenant(tenant, roomId, bedLabel)
            _snackbarMessages.tryEmit("${tenant.fullName} re-activated")
        }
    }

    fun deleteTenant(tenant: TenantEntity) {
        viewModelScope.launch {
            repository.deleteTenant(tenant)
            _snackbarMessages.tryEmit("${tenant.fullName} removed")
        }
    }

    fun generateMonthlyRentDues() {
        viewModelScope.launch {
            val month = _selectedBillingMonth.value
            val createdCount = repository.generateMonthlyRentDues(month)
            val label = BillingMonthUtil.formatMonthLabel(month)
            if (createdCount > 0) {
                _snackbarMessages.tryEmit("Generated $createdCount rent bill${if (createdCount == 1) "" else "s"} for $label")
            } else {
                _snackbarMessages.tryEmit("All active tenants are already billed for $label")
            }
        }
    }

    fun recordRentPayment(
        record: RentRecordEntity,
        amountReceived: Int,
        paymentMode: PaymentMode,
        note: String
    ) {
        if (amountReceived <= 0) {
            _snackbarMessages.tryEmit("Enter a payment amount greater than zero")
            return
        }
        val balanceDue = (record.amountDue - record.amountPaid).coerceAtLeast(0)
        if (amountReceived > balanceDue) {
            _snackbarMessages.tryEmit("Payment cannot exceed the balance due (${BillingMonthUtil.formatCurrency(balanceDue)})")
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.recordRentPayment(record, amountReceived, paymentMode, note)
            }.onSuccess {
                _snackbarMessages.tryEmit("Payment added")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Unable to add payment")
            }
        }
    }

    fun reversePayment(paymentId: Long, reason: String = "") {
        viewModelScope.launch {
            val result = repository.reversePayment(paymentId, reason)
            result.onSuccess {
                _snackbarMessages.tryEmit("Payment reversed")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Unable to reverse payment")
            }
        }
    }

    fun markRentPaidInFull(record: RentRecordEntity, paymentMode: PaymentMode = PaymentMode.UPI) {
        val remainingBalance = (record.amountDue - record.amountPaid).coerceAtLeast(0)
        if (remainingBalance <= 0) {
            _snackbarMessages.tryEmit("This bill is already paid in full")
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.recordRentPayment(record, remainingBalance, paymentMode, "Marked paid in full")
            }.onSuccess {
                _snackbarMessages.tryEmit("Marked as paid in full")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Unable to mark paid in full")
            }
        }
    }

    fun recordQuickTenantRent(
        tenant: TenantEntity,
        amountReceived: Int,
        paymentMode: PaymentMode,
        note: String
    ) {
        if (amountReceived <= 0) {
            _snackbarMessages.tryEmit("Enter a payment amount greater than zero")
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.createOrUpdateRentPaymentForTenant(
                    tenant = tenant,
                    billingMonth = _selectedBillingMonth.value,
                    amountReceived = amountReceived,
                    paymentMode = paymentMode,
                    note = note
                )
            }.onSuccess {
                _snackbarMessages.tryEmit("Payment recorded for ${tenant.fullName}")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Unable to record payment")
            }
        }
    }

    fun deleteRentRecord(record: RentRecordEntity) {
        viewModelScope.launch {
            repository.deleteRentRecord(record)
            _snackbarMessages.tryEmit("Rent record removed")
        }
    }

    fun saveIssue(issue: MaintenanceIssueEntity) {
        viewModelScope.launch {
            val isNew = issue.id == 0L
            repository.saveIssue(issue)
            _snackbarMessages.tryEmit(if (isNew) "Issue logged" else "Issue updated")
        }
    }

    fun updateIssueStatus(issue: MaintenanceIssueEntity, status: IssueStatus) {
        viewModelScope.launch {
            repository.updateIssueStatus(issue, status)
            _snackbarMessages.tryEmit("Issue marked as ${status.label}")
        }
    }

    fun deleteIssue(issue: MaintenanceIssueEntity) {
        viewModelScope.launch {
            repository.deleteIssue(issue)
            _snackbarMessages.tryEmit("Issue deleted")
        }
    }

    fun loadSamplePgData() {
        if (_isDemoSession.value) return
        viewModelScope.launch {
            realRepository.loadSamplePgData(_selectedBillingMonth.value)
            _snackbarMessages.tryEmit("Sample PG loaded — customize anytime")
        }
    }

    fun resetDemoData() {
        if (_isDemoSession.value) return
        viewModelScope.launch {
            val currentMonth = BillingMonthUtil.currentMonthKey()
            resetFilters()
            realRepository.resetDemoData(currentMonth)
            _snackbarMessages.tryEmit("Demo PG data reset to fresh sample")
        }
    }

    fun applyLateFeesForSelectedMonth() {
        if (_isDemoSession.value) return
        viewModelScope.launch {
            val month = _selectedBillingMonth.value
            val count = realRepository.applyLateFeesToOverdue(month)
            if (count > 0) {
                _snackbarMessages.tryEmit("Applied late fees to $count overdue bill${if (count == 1) "" else "s"}")
            } else {
                _snackbarMessages.tryEmit("No new late fees due under your current grace rule")
            }
        }
    }

    fun waiveLateFee(record: RentRecordEntity) {
        if (_isDemoSession.value) return
        viewModelScope.launch {
            realRepository.waiveLateFee(record)
            _snackbarMessages.tryEmit("Late fee waived")
        }
    }

    suspend fun exportBackupJson(): String {
        check(!_isDemoSession.value) { "Backups cannot be exported from demo mode." }
        return realRepository.exportBackupJson()
    }

    fun restoreBackup(bundle: com.example.data.backup.PgBackupBundle) {
        if (_isDemoSession.value) return
        viewModelScope.launch {
            realRepository.restoreBackup(bundle)
            _snackbarMessages.tryEmit("Restored backup: ${bundle.summaryLabel}")
        }
    }

    fun notifyMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    private data class RawPgData(
        val profile: PgProfileEntity,
        val rooms: List<RoomEntity>,
        val tenants: List<TenantEntity>,
        val rentRecords: List<RentRecordEntity>,
        val issues: List<MaintenanceIssueEntity>,
        val payments: List<PaymentEntity>
    )
}

class PgViewModelFactory(
    private val repository: PgRepository,
    private val demoSessionFactory: (() -> DemoSessionHandle)? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PgViewModel::class.java)) {
            return PgViewModel(repository, demoSessionFactory) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
