package com.example.data.repository

import com.example.data.local.PgDao
import com.example.data.model.IdProofType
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
import com.example.data.model.RentStatus
import com.example.data.model.RoomEntity
import com.example.data.model.TenantEntity
import com.example.data.model.UserRole
import com.example.data.model.UserSessionEntity
import com.example.data.security.OwnerPinHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class PgRepository(
    private val dao: PgDao,
    val isDemoSandbox: Boolean = false
) {

    val session: Flow<UserSessionEntity> = dao.observeSession().map { it ?: UserSessionEntity() }
    val profile: Flow<PgProfileEntity> = dao.observeProfile().map { it ?: PgProfileEntity() }
    val rooms: Flow<List<RoomEntity>> = dao.observeAllRooms()
    val tenants: Flow<List<TenantEntity>> = dao.observeAllTenants()
    val rentRecords: Flow<List<RentRecordEntity>> = dao.observeAllRentRecords()
    val payments: Flow<List<PaymentEntity>> = dao.observeAllPayments()
    val issues: Flow<List<MaintenanceIssueEntity>> = dao.observeAllIssues()
    val moveOutNotices: Flow<List<MoveOutNoticeEntity>> = dao.observeAllMoveOutNotices()

    // Auth & Session
    suspend fun setupInitialOwnerPin(newPinInput: String): Result<Unit> {
        if (isDemoSandbox) {
            return Result.failure(IllegalStateException("Owner PIN cannot be configured in demo mode."))
        }
        val cleanNew = newPinInput.trim()
        if (!OwnerPinHasher.isValidPinFormat(cleanNew)) {
            return Result.failure(IllegalArgumentException("PIN must be exactly 4 digits."))
        }
        val currentProfile = dao.getProfileOnce() ?: PgProfileEntity()
        if (currentProfile.ownerPin.isNotBlank()) {
            return Result.failure(IllegalStateException("Owner PIN is already configured."))
        }
        val hashed = withContext(Dispatchers.Default) {
            OwnerPinHasher.hashPin(cleanNew)
        }
        dao.upsertProfile(currentProfile.copy(id = 1, ownerPin = hashed))
        dao.upsertSession(UserSessionEntity(id = 1, role = UserRole.OWNER.name, loggedInTenantId = null))
        return Result.success(Unit)
    }

    suspend fun loginOwner(pinInput: String): Boolean {
        if (isDemoSandbox) return false
        val cleanInput = pinInput.trim()
        if (!OwnerPinHasher.isValidPinFormat(cleanInput)) return false
        val currentProfile = dao.getProfileOnce() ?: return false
        val stored = currentProfile.ownerPin.trim()
        if (stored.isBlank()) return false

        val verified = withContext(Dispatchers.Default) {
            when {
                OwnerPinHasher.isHashedPin(stored) -> OwnerPinHasher.verifyPin(cleanInput, stored)
                OwnerPinHasher.isLegacyPlaintextPin(stored) ->
                    OwnerPinHasher.matchesLegacyPlaintextPin(cleanInput, stored)
                else -> false
            }
        }
        if (!verified) return false

        // Transparently upgrade any legacy plaintext PIN to a salted hash on successful login.
        if (OwnerPinHasher.isLegacyPlaintextPin(stored)) {
            val upgradedHash = withContext(Dispatchers.Default) {
                OwnerPinHasher.hashPin(cleanInput)
            }
            dao.upsertProfile(currentProfile.copy(ownerPin = upgradedHash))
        }
        dao.upsertSession(UserSessionEntity(id = 1, role = UserRole.OWNER.name, loggedInTenantId = null))
        return true
    }

    suspend fun loginCustomerByPhone(phoneInput: String): Result<TenantEntity> {
        val normalizedInput = normalizePhoneDigits(phoneInput)
        if (normalizedInput.length < 6) {
            return Result.failure(IllegalArgumentException("Enter a valid registered phone number."))
        }
        val activeTenants = dao.getActiveTenantsOnce()
        val matched = activeTenants.firstOrNull { tenant ->
            val tenantDigits = normalizePhoneDigits(tenant.phone)
            tenantDigits.isNotEmpty() && (
                tenantDigits == normalizedInput ||
                    (tenantDigits.length >= 10 && normalizedInput.length >= 10 &&
                        tenantDigits.takeLast(10) == normalizedInput.takeLast(10))
                )
        }
        return if (matched != null) {
            dao.upsertSession(
                UserSessionEntity(
                    id = 1,
                    role = UserRole.CUSTOMER.name,
                    loggedInTenantId = matched.id
                )
            )
            Result.success(matched)
        } else {
            Result.failure(
                IllegalStateException(
                    "No active resident found with this number. Please ask your PG Owner to check you in first."
                )
            )
        }
    }

    suspend fun loginDemoCustomer(currentBillingMonth: String): TenantEntity {
        check(isDemoSandbox) {
            "Demo customer session can only run inside an isolated in-memory sandbox."
        }
        if (dao.getAllRoomsOnce().isEmpty()) {
            loadSamplePgData(currentBillingMonth)
        }
        val activeTenants = dao.getActiveTenantsOnce()
        val demoTenant = activeTenants.firstOrNull() ?: run {
            val roomId = dao.getAllRoomsOnce().first().id
            val newId = dao.insertTenant(
                TenantEntity(
                    roomId = roomId,
                    bedLabel = "Bed A",
                    fullName = "Arjun Nair",
                    phone = "+91 98801 44512",
                    emergencyContact = "+91 94471 11092",
                    idProofType = IdProofType.AADHAAR.label,
                    idProofNumber = "XXXX-4821",
                    monthlyRent = 11500,
                    securityDeposit = 20000
                )
            )
            dao.getTenantById(newId)!!
        }
        dao.upsertSession(
            UserSessionEntity(
                id = 1,
                role = UserRole.CUSTOMER.name,
                loggedInTenantId = demoTenant.id
            )
        )
        return demoTenant
    }

    suspend fun logout() {
        dao.upsertSession(UserSessionEntity(id = 1, role = UserRole.NONE.name, loggedInTenantId = null))
    }

    private fun normalizePhoneDigits(raw: String): String = raw.filter { it.isDigit() }

    // Profile
    suspend fun saveProfile(profile: PgProfileEntity) {
        val existingPin = dao.getProfileOnce()?.ownerPin.orEmpty()
        dao.upsertProfile(profile.copy(id = 1, currencySymbol = "₹", ownerPin = existingPin))
    }

    suspend fun updateThemeMode(mode: com.example.data.model.ThemeMode) {
        val current = dao.getProfileOnce()
        if (current == null) {
            dao.upsertProfile(PgProfileEntity(themeMode = mode.name))
        } else {
            dao.updateThemeMode(mode.name)
        }
    }

    suspend fun changeOwnerPin(currentPinInput: String, newPinInput: String): Result<Unit> {
        if (isDemoSandbox) {
            return Result.failure(IllegalStateException("Owner PIN cannot be changed in demo mode."))
        }
        val current = dao.getProfileOnce()
            ?: return Result.failure(IllegalStateException("Owner PIN has not been set up yet."))
        val stored = current.ownerPin.trim()
        if (stored.isBlank()) {
            return Result.failure(IllegalStateException("Owner PIN has not been set up yet."))
        }
        val cleanCurrent = currentPinInput.trim()
        val cleanNew = newPinInput.trim()
        if (!OwnerPinHasher.isValidPinFormat(cleanNew)) {
            return Result.failure(IllegalArgumentException("New PIN must be exactly 4 digits."))
        }
        val matchesCurrent = withContext(Dispatchers.Default) {
            when {
                OwnerPinHasher.isHashedPin(stored) -> OwnerPinHasher.verifyPin(cleanCurrent, stored)
                OwnerPinHasher.isLegacyPlaintextPin(stored) ->
                    OwnerPinHasher.matchesLegacyPlaintextPin(cleanCurrent, stored)
                else -> false
            }
        }
        if (!matchesCurrent) {
            return Result.failure(IllegalArgumentException("Current PIN is incorrect."))
        }
        val newHash = withContext(Dispatchers.Default) {
            OwnerPinHasher.hashPin(cleanNew)
        }
        dao.upsertProfile(current.copy(ownerPin = newHash))
        return Result.success(Unit)
    }

    suspend fun updateCustomerPersonalInfo(
        tenantId: Long,
        emergencyContact: String,
        notes: String
    ) {
        dao.updateTenantSafeContact(
            tenantId = tenantId,
            emergencyContact = emergencyContact.trim(),
            notes = notes.trim()
        )
    }

    // Rooms
    suspend fun saveRoom(room: RoomEntity): Long {
        return if (room.id == 0L) {
            dao.insertRoom(room)
        } else {
            dao.updateRoom(room)
            room.id
        }
    }

    suspend fun deleteRoom(room: RoomEntity) {
        dao.deleteRoom(room)
    }

    // Tenants
    private fun createBillForTenant(tenant: TenantEntity, billingMonth: String): RentRecordEntity {
        val prorated = com.example.ui.util.BillingMonthUtil.calculateRentForMonth(
            monthlyRent = tenant.monthlyRent,
            billingMonth = billingMonth,
            checkInDateMillis = tenant.checkInDateMillis
        )
        return RentRecordEntity(
            tenantId = tenant.id,
            roomId = tenant.roomId,
            billingMonth = billingMonth,
            baseRent = prorated.baseRent,
            amountDue = prorated.baseRent,
            amountPaid = 0,
            status = RentStatus.PENDING.name,
            note = prorated.note
        )
    }

    suspend fun saveTenant(
        tenant: TenantEntity,
        autoCreateRentForMonth: String? = null
    ): Long {
        return if (tenant.id == 0L) {
            val newId = dao.insertTenant(tenant)
            if (tenant.isActive) {
                val createdTenant = tenant.copy(id = newId)
                val checkInMonth = com.example.ui.util.BillingMonthUtil.monthKeyFromMillis(tenant.checkInDateMillis)
                // Always bill the tenant's check-in month (pro-rated from the check-in date)
                val monthsToEnsure = buildSet {
                    add(checkInMonth)
                    if (!autoCreateRentForMonth.isNullOrBlank() && autoCreateRentForMonth > checkInMonth) {
                        add(autoCreateRentForMonth)
                    }
                }
                for (month in monthsToEnsure) {
                    val existing = dao.getRentRecordsForMonthOnce(month)
                    if (existing.none { it.tenantId == newId }) {
                        dao.insertRentRecord(createBillForTenant(createdTenant, month))
                    }
                }
            }
            newId
        } else {
            val previous = dao.getTenantById(tenant.id)
            dao.updateTenant(tenant)
            if (previous != null && (previous.roomId != tenant.roomId || previous.bedLabel != tenant.bedLabel)) {
                val roomNumber = dao.getAllRoomsOnce().firstOrNull { it.id == tenant.roomId }?.roomNumber ?: "-"
                dao.updateRoomForUnpaidRentRecords(tenant.id, tenant.roomId)
                dao.updateRoomForActiveMoveOutNotice(
                    tenantId = tenant.id,
                    roomId = tenant.roomId,
                    roomNumberLabel = "Room $roomNumber · ${tenant.bedLabel}"
                )
            }
            tenant.id
        }
    }

    suspend fun vacateTenant(tenant: TenantEntity) {
        val now = System.currentTimeMillis()
        dao.updateTenant(
            tenant.copy(
                isActive = false,
                checkOutDateMillis = now
            )
        )
        // Close any lingering move-out notice so Vacancy Alerts stay accurate
        val activeNotice = dao.getActiveMoveOutNoticeForTenant(tenant.id)
        if (activeNotice != null) {
            dao.updateMoveOutNotice(
                activeNotice.copy(
                    status = MoveOutStatus.CANCELLED.name,
                    deductionNote = activeNotice.deductionNote.ifBlank { "Tenant marked vacated directly by owner" }
                )
            )
        }
    }

    suspend fun reactivateTenant(tenant: TenantEntity, roomId: Long, bedLabel: String) {
        dao.updateTenant(
            tenant.copy(
                roomId = roomId,
                bedLabel = bedLabel,
                isActive = true,
                checkOutDateMillis = null
            )
        )
    }

    suspend fun deleteTenant(tenant: TenantEntity) {
        dao.deleteTenantAndHistory(tenant)
    }

    // Rent Records & Verified Payment Trust Loop
    suspend fun generateMonthlyRentDues(billingMonth: String): Int {
        val activeTenants = dao.getActiveTenantsOnce()
        if (activeTenants.isEmpty()) return 0

        val existingRecords = dao.getRentRecordsForMonthOnce(billingMonth)
        val billedTenantIds = existingRecords.map { it.tenantId }.toSet()

        val newRecords = activeTenants
            .filter { tenant ->
                tenant.id !in billedTenantIds &&
                    com.example.ui.util.BillingMonthUtil.monthKeyFromMillis(tenant.checkInDateMillis) <= billingMonth
            }
            .map { tenant ->
                createBillForTenant(tenant, billingMonth)
            }

        if (newRecords.isNotEmpty()) {
            dao.insertRentRecords(newRecords)
        }
        return newRecords.size
    }

    suspend fun addPayment(
        rentRecordId: Long,
        amount: Int,
        paymentMode: String,
        referenceNote: String,
        paidAtMillis: Long = System.currentTimeMillis()
    ): RentRecordEntity? {
        require(amount > 0) { "Payment amount must be greater than zero." }
        return dao.recordPaymentForRentRecord(
            recordId = rentRecordId,
            amount = amount,
            paymentMode = paymentMode,
            paidAtMillis = paidAtMillis,
            referenceNote = referenceNote
        )
    }

    suspend fun recordRentPayment(
        record: RentRecordEntity,
        amountReceived: Int,
        paymentMode: PaymentMode,
        note: String
    ) {
        require(amountReceived > 0) { "Payment amount must be greater than zero." }
        dao.recordPaymentForRentRecord(
            recordId = record.id,
            amount = amountReceived,
            paymentMode = paymentMode.label,
            paidAtMillis = System.currentTimeMillis(),
            referenceNote = note,
            clearSubmitted = true
        )
    }

    suspend fun reversePayment(
        paymentId: Long,
        reason: String = ""
    ): Result<RentRecordEntity> {
        return runCatching {
            dao.reversePaymentById(
                paymentId = paymentId,
                reason = reason,
                reversedAtMillis = System.currentTimeMillis()
            ) ?: throw IllegalStateException("Rent record not found.")
        }
    }

    suspend fun updateRentBillBreakdown(
        record: RentRecordEntity,
        baseRent: Int,
        electricityCharge: Int,
        extraAdjustment: Int,
        note: String
    ) {
        val safeBase = baseRent.coerceAtLeast(0)
        val safeElec = electricityCharge.coerceAtLeast(0)
        val newTotalDue = (safeBase + safeElec + extraAdjustment + record.lateFeeApplied).coerceAtLeast(0)
        val actualPaid = dao.getTotalPaidForRentRecord(record.id)
        val currentStatus = RentStatus.fromName(record.status)
        val nextStatus = when {
            currentStatus == RentStatus.VERIFYING -> RentStatus.VERIFYING
            actualPaid >= newTotalDue && newTotalDue > 0 -> RentStatus.PAID
            actualPaid > 0 -> RentStatus.PARTIAL
            else -> RentStatus.PENDING
        }
        dao.updateRentRecord(
            record.copy(
                baseRent = safeBase,
                electricityCharge = safeElec,
                extraAdjustment = extraAdjustment,
                amountDue = newTotalDue,
                amountPaid = actualPaid,
                status = nextStatus.name,
                note = note.trim()
            )
        )
    }

    suspend fun applyLateFeesToOverdue(
        billingMonth: String,
        todayMillis: Long = System.currentTimeMillis()
    ): Int {
        val profile = dao.getProfileOnce() ?: PgProfileEntity()
        if (!profile.lateFeeEnabled || profile.lateFeeAmount <= 0) return 0

        val tenantsById = dao.getAllTenantsOnce().associateBy { it.id }
        val records = dao.getRentRecordsForMonthOnce(billingMonth)
        var updatedCount = 0
        for (record in records) {
            if (record.lateFeeWaived) continue
            val status = RentStatus.fromName(record.status)
            if (status == RentStatus.PENDING || status == RentStatus.PARTIAL) {
                val daysOverdue = com.example.ui.util.BillingMonthUtil.daysOverdue(
                    billingMonth = billingMonth,
                    rentDueDay = profile.rentDueDay,
                    checkInDateMillis = tenantsById[record.tenantId]?.checkInDateMillis,
                    todayMillis = todayMillis
                )
                val suggested = com.example.ui.util.BillingMonthUtil.computeSuggestedLateFee(
                    daysOverdue = daysOverdue,
                    enabled = true,
                    graceDays = profile.lateFeeGraceDays,
                    feeType = profile.lateFeeRuleType,
                    feeAmount = profile.lateFeeAmount
                )
                if (suggested > record.lateFeeApplied) {
                    val delta = suggested - record.lateFeeApplied
                    val newDue = record.amountDue + delta
                    dao.updateRentRecord(
                        record.copy(
                            lateFeeApplied = suggested,
                            amountDue = newDue
                        )
                    )
                    updatedCount++
                }
            }
        }
        return updatedCount
    }

    suspend fun waiveLateFee(record: RentRecordEntity) {
        if (record.lateFeeApplied <= 0 && record.lateFeeWaived) return
        val newDue = (record.amountDue - record.lateFeeApplied).coerceAtLeast(0)
        val actualPaid = dao.getTotalPaidForRentRecord(record.id)
        val currentStatus = RentStatus.fromName(record.status)
        val nextStatus = when {
            currentStatus == RentStatus.VERIFYING -> RentStatus.VERIFYING
            actualPaid >= newDue && newDue > 0 -> RentStatus.PAID
            actualPaid > 0 -> RentStatus.PARTIAL
            else -> RentStatus.PENDING
        }
        dao.updateRentRecord(
            record.copy(
                lateFeeApplied = 0,
                lateFeeWaived = true,
                amountDue = newDue,
                amountPaid = actualPaid,
                status = nextStatus.name
            )
        )
    }

    suspend fun exportBackupJson(): String {
        val bundle = com.example.data.backup.PgBackupBundle(
            exportedAtMillis = System.currentTimeMillis(),
            schemaVersion = com.example.data.backup.PgBackupManager.SCHEMA_VERSION,
            profile = dao.getProfileOnce() ?: PgProfileEntity(),
            rooms = dao.getAllRoomsOnce(),
            tenants = dao.getAllTenantsOnce(),
            rentRecords = dao.getAllRentRecordsOnce(),
            moveOutNotices = dao.getAllMoveOutNoticesOnce(),
            issues = dao.getAllIssuesOnce(),
            payments = dao.getAllPaymentsOnce()
        )
        return com.example.data.backup.PgBackupManager.serialize(bundle)
    }

    suspend fun restoreBackup(bundle: com.example.data.backup.PgBackupBundle) {
        if (isDemoSandbox) return
        val existingPin = dao.getProfileOnce()?.ownerPin.orEmpty()
        val safeProfile = if (bundle.profile.ownerPin.isBlank() && existingPin.isNotBlank()) {
            bundle.profile.copy(id = 1, currencySymbol = "₹", ownerPin = existingPin)
        } else {
            bundle.profile.copy(id = 1, currencySymbol = "₹")
        }
        val restoredPayments = if (bundle.payments.isNotEmpty()) {
            bundle.payments
        } else if (bundle.schemaVersion == 1) {
            bundle.rentRecords.filter { it.amountPaid > 0 }.map { rec ->
                PaymentEntity(
                    rentRecordId = rec.id,
                    tenantId = rec.tenantId,
                    amount = rec.amountPaid,
                    paymentMode = rec.paymentMode.ifBlank { "Migrated Payment" },
                    paidAtMillis = rec.paidDateMillis ?: 0L,
                    referenceNote = rec.note.ifBlank { "Migrated from rent record" }
                )
            }
        } else {
            emptyList()
        }
        val paidByRecord = restoredPayments.groupBy { it.rentRecordId }.mapValues { (_, list) -> list.sumOf { it.amount } }
        val syncedRecords = bundle.rentRecords.map { rec ->
            rec.copy(amountPaid = paidByRecord[rec.id] ?: 0)
        }
        dao.replaceAllData(
            profile = safeProfile,
            rooms = bundle.rooms,
            tenants = bundle.tenants,
            rentRecords = syncedRecords,
            moveOutNotices = bundle.moveOutNotices,
            issues = bundle.issues,
            payments = restoredPayments
        )
    }

    suspend fun createOrUpdateRentPaymentForTenant(
        tenant: TenantEntity,
        billingMonth: String,
        amountReceived: Int,
        paymentMode: PaymentMode,
        note: String
    ) {
        val existing = dao.getRentRecordsForMonthOnce(billingMonth)
            .firstOrNull { it.tenantId == tenant.id }
        val baseRecord = existing ?: createBillForTenant(tenant, billingMonth)
        require(amountReceived > 0) { "Payment amount must be greater than zero." }
        dao.addQuickPaymentForTenant(
            baseRecord = baseRecord,
            amount = amountReceived,
            paymentMode = paymentMode.label,
            paidAtMillis = System.currentTimeMillis(),
            referenceNote = note
        )
    }

    /**
     * Customer submits payment proof (UTR/ref + mode) for the exact owner-set rent balance.
     * Moves status to VERIFYING so the PG Owner can confirm receipt with 1 tap before marking PAID.
     */
    suspend fun submitCustomerRentPayment(
        tenant: TenantEntity,
        billingMonth: String,
        paymentMode: PaymentMode,
        referenceNote: String
    ): Result<Unit> {
        val existing = dao.getRentRecordsForMonthOnce(billingMonth)
            .firstOrNull { it.tenantId == tenant.id }
        val baseRecord = existing ?: createBillForTenant(tenant, billingMonth)
        val currentPaid = if (baseRecord.id == 0L) 0 else dao.getTotalPaidForRentRecord(baseRecord.id)
        val balanceToPay = (baseRecord.amountDue - currentPaid).coerceAtLeast(0)
        if (balanceToPay <= 0) {
            return Result.failure(IllegalStateException("This bill is already paid in full."))
        }
        val cleanRef = if (paymentMode == PaymentMode.CASH) {
            referenceNote.trim().ifEmpty { "Cash handed over" }
        } else {
            referenceNote.trim()
        }
        val pendingApproval = baseRecord.copy(
            amountPaid = currentPaid,
            status = RentStatus.VERIFYING.name,
            submittedAmount = balanceToPay,
            submittedMode = paymentMode.label,
            submittedRef = cleanRef,
            submittedAtMillis = System.currentTimeMillis()
        )
        if (baseRecord.id == 0L) {
            dao.insertRentRecord(pendingApproval)
        } else {
            dao.updateRentRecord(pendingApproval)
        }
        return Result.success(Unit)
    }

    /**
     * Owner approves a Customer's submitted payment, recording a payment row and marking Verified Paid.
     * Preserves any prior non-flagged bill note (e.g., meter reading).
     */
    suspend fun approveCustomerRentPayment(record: RentRecordEntity) {
        val currentPaid = dao.getTotalPaidForRentRecord(record.id)
        val addedAmount = if (record.submittedAmount > 0) {
            record.submittedAmount
        } else {
            (record.amountDue - currentPaid).coerceAtLeast(0)
        }
        val refSuffix = record.submittedRef.ifBlank { "Verified" }
        val mergedNote = when {
            record.note.isBlank() || record.note.startsWith("Payment flagged:") -> "Verified · $refSuffix"
            record.note.contains("Verified ·") -> record.note
            else -> "${record.note} | Verified · $refSuffix"
        }
        dao.recordPaymentForRentRecord(
            recordId = record.id,
            amount = addedAmount,
            paymentMode = record.submittedMode.ifBlank { PaymentMode.UPI.label },
            paidAtMillis = System.currentTimeMillis(),
            referenceNote = mergedNote,
            clearSubmitted = true
        )
    }

    /**
     * Owner flags/rejects an unreceived payment claim so the Customer sees why and can re-submit.
     */
    suspend fun rejectCustomerRentPayment(record: RentRecordEntity, reason: String) {
        val actualPaid = dao.getTotalPaidForRentRecord(record.id)
        val revertedStatus = if (actualPaid > 0) RentStatus.PARTIAL else RentStatus.PENDING
        val cleanReason = reason.trim().ifEmpty { "Transfer not received yet — please re-check UTR" }
        dao.updateRentRecord(
            record.copy(
                amountPaid = actualPaid,
                status = revertedStatus.name,
                note = "Payment flagged: $cleanReason",
                submittedAmount = 0,
                submittedMode = "",
                submittedRef = "",
                submittedAtMillis = null
            )
        )
    }

    suspend fun deleteRentRecord(record: RentRecordEntity) {
        dao.deleteRentRecordAndPayments(record)
    }

    // Move-Out Notices & Itemized Security Deposit Settlement
    suspend fun submitMoveOutNotice(
        tenant: TenantEntity,
        roomNumber: String,
        plannedVacateDateMillis: Long,
        reason: String
    ): Result<Long> {
        val existing = dao.getActiveMoveOutNoticeForTenant(tenant.id)
        if (existing != null) {
            return Result.failure(IllegalStateException("You already have an active move-out notice."))
        }
        val rentRecords = dao.getRentRecordsForTenantOnce(tenant.id)
        val pendingRent = rentRecords.sumOf { rec ->
            val paid = dao.getTotalPaidForRentRecord(rec.id)
            (rec.amountDue - paid).coerceAtLeast(0)
        }
        val estimatedRefund = (tenant.securityDeposit - pendingRent).coerceAtLeast(0)

        val id = dao.insertMoveOutNotice(
            MoveOutNoticeEntity(
                tenantId = tenant.id,
                roomId = tenant.roomId,
                tenantName = tenant.fullName,
                roomNumberLabel = "Room $roomNumber · ${tenant.bedLabel}",
                noticeDateMillis = System.currentTimeMillis(),
                plannedVacateDateMillis = plannedVacateDateMillis,
                reason = reason.trim(),
                status = MoveOutStatus.REQUESTED.name,
                depositHeld = tenant.securityDeposit,
                pendingRentDeducted = pendingRent,
                otherDeductions = 0,
                netRefundAmount = estimatedRefund
            )
        )
        return Result.success(id)
    }

    suspend fun cancelMoveOutNotice(notice: MoveOutNoticeEntity) {
        dao.updateMoveOutNotice(notice.copy(status = MoveOutStatus.CANCELLED.name))
    }

    suspend fun approveMoveOutNotice(notice: MoveOutNoticeEntity) {
        dao.updateMoveOutNotice(notice.copy(status = MoveOutStatus.APPROVED.name))
    }

    suspend fun settleMoveOutAndVacate(
        notice: MoveOutNoticeEntity,
        pendingRentDeducted: Int,
        otherDeductions: Int,
        deductionNote: String
    ) {
        dao.settleMoveOutWithDepositPayments(
            notice = notice,
            pendingRentDeducted = pendingRentDeducted,
            otherDeductions = otherDeductions,
            deductionNote = deductionNote,
            settledAtMillis = System.currentTimeMillis()
        )
    }

    // Maintenance Issues
    suspend fun saveIssue(issue: MaintenanceIssueEntity): Long {
        return if (issue.id == 0L) {
            dao.insertIssue(issue)
        } else {
            dao.updateIssue(issue)
            issue.id
        }
    }

    suspend fun updateIssueStatus(issue: MaintenanceIssueEntity, nextStatus: IssueStatus) {
        dao.updateIssue(
            issue.copy(
                status = nextStatus.name,
                resolvedAtMillis = if (nextStatus == IssueStatus.RESOLVED) System.currentTimeMillis() else null
            )
        )
    }

    suspend fun deleteIssue(issue: MaintenanceIssueEntity) {
        dao.deleteIssue(issue)
    }

    /**
     * Sample PG setup triggered explicitly by the Owner from empty state or inside the isolated debug demo sandbox.
     */
    suspend fun resetDemoData(currentBillingMonth: String) {
        val existingProfile = dao.getProfileOnce()
        val preservedPin = existingProfile?.ownerPin.orEmpty()
        val preservedTheme = existingProfile?.themeMode?.ifBlank { com.example.data.model.ThemeMode.SYSTEM.name }
            ?: com.example.data.model.ThemeMode.SYSTEM.name
        dao.replaceAllData(
            profile = PgProfileEntity(ownerPin = preservedPin, themeMode = preservedTheme),
            rooms = emptyList(),
            tenants = emptyList(),
            rentRecords = emptyList(),
            moveOutNotices = emptyList(),
            issues = emptyList()
        )
        loadSamplePgData(currentBillingMonth)
    }

    suspend fun loadSamplePgData(currentBillingMonth: String) {
        if (dao.getAllRoomsOnce().isNotEmpty()) return

        val existingProfile = dao.getProfileOnce()
        val existingPin = existingProfile?.ownerPin.orEmpty()
        val existingTheme = existingProfile?.themeMode?.ifBlank { com.example.data.model.ThemeMode.SYSTEM.name }
            ?: com.example.data.model.ThemeMode.SYSTEM.name

        dao.upsertProfile(
            PgProfileEntity(
                id = 1,
                propertyName = "Veranda Living PG",
                address = "14th Cross, Indiranagar, Bengaluru",
                managerName = "Raghav Menon",
                managerPhone = "+91 98450 22190",
                currencySymbol = "₹",
                rentDueDay = 5,
                ownerPin = existingPin,
                upiId = "verandaliving@okaxis",
                lateFeeEnabled = true,
                lateFeeGraceDays = 3,
                lateFeeType = com.example.data.model.LateFeeType.PER_DAY.name,
                lateFeeAmount = 50,
                themeMode = existingTheme
            )
        )

        val r101 = dao.insertRoom(
            RoomEntity(
                roomNumber = "101",
                floor = 1,
                totalBeds = 2,
                rentPerBed = 11500,
                securityDeposit = 20000,
                hasAc = true,
                hasAttachedBath = true,
                notes = "East-facing balcony room"
            )
        )
        val r102 = dao.insertRoom(
            RoomEntity(
                roomNumber = "102",
                floor = 1,
                totalBeds = 3,
                rentPerBed = 8500,
                securityDeposit = 15000,
                hasAc = false,
                hasAttachedBath = true,
                notes = "Corner room with study desks"
            )
        )
        val r201 = dao.insertRoom(
            RoomEntity(
                roomNumber = "201",
                floor = 2,
                totalBeds = 1,
                rentPerBed = 16500,
                securityDeposit = 30000,
                hasAc = true,
                hasAttachedBath = true,
                notes = "Private studio with wardrobe"
            )
        )
        val r202 = dao.insertRoom(
            RoomEntity(
                roomNumber = "202",
                floor = 2,
                totalBeds = 2,
                rentPerBed = 11000,
                securityDeposit = 20000,
                hasAc = true,
                hasAttachedBath = true,
                notes = "Near terrace lounge"
            )
        )

        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L

        val t1 = dao.insertTenant(
            TenantEntity(
                roomId = r101,
                bedLabel = "Bed A",
                fullName = "Arjun Nair",
                phone = "+91 98801 44512",
                emergencyContact = "+91 94471 11092",
                idProofType = IdProofType.AADHAAR.label,
                idProofNumber = "XXXX-4821",
                monthlyRent = 11500,
                securityDeposit = 20000,
                checkInDateMillis = now - 120 * dayMs,
                notes = "Software engineer, prefers morning tiffin"
            )
        )
        val t2 = dao.insertTenant(
            TenantEntity(
                roomId = r101,
                bedLabel = "Bed B",
                fullName = "Karthik Rao",
                phone = "+91 97402 88319",
                emergencyContact = "+91 98451 66712",
                idProofType = IdProofType.PAN.label,
                idProofNumber = "ABCPR1924K",
                monthlyRent = 11500,
                securityDeposit = 20000,
                checkInDateMillis = now - 85 * dayMs
            )
        )
        val t3 = dao.insertTenant(
            TenantEntity(
                roomId = r102,
                bedLabel = "Bed A",
                fullName = "Meera Deshmukh",
                phone = "+91 96112 73004",
                emergencyContact = "+91 98201 33091",
                idProofType = IdProofType.AADHAAR.label,
                idProofNumber = "XXXX-9104",
                monthlyRent = 8500,
                securityDeposit = 15000,
                checkInDateMillis = now - 60 * dayMs
            )
        )
        val t4 = dao.insertTenant(
            TenantEntity(
                roomId = r102,
                bedLabel = "Bed B",
                fullName = "Sneha Kulkarni",
                phone = "+91 99004 51288",
                emergencyContact = "+91 99004 10021",
                idProofType = IdProofType.STUDENT_ID.label,
                idProofNumber = "BMS-2026-118",
                monthlyRent = 8500,
                securityDeposit = 15000,
                checkInDateMillis = now - 40 * dayMs
            )
        )
        val t5 = dao.insertTenant(
            TenantEntity(
                roomId = r201,
                bedLabel = "Bed A",
                fullName = "Rohan Malhotra",
                phone = "+91 98114 90233",
                emergencyContact = "+91 98114 00192",
                idProofType = IdProofType.PASSPORT.label,
                idProofNumber = "Z4918204",
                monthlyRent = 16500,
                securityDeposit = 30000,
                checkInDateMillis = now - 150 * dayMs
            )
        )
        val t6 = dao.insertTenant(
            TenantEntity(
                roomId = r202,
                bedLabel = "Bed A",
                fullName = "Divya Krishnan",
                phone = "+91 94440 67218",
                emergencyContact = "+91 94440 21800",
                idProofType = IdProofType.AADHAAR.label,
                idProofNumber = "XXXX-3319",
                monthlyRent = 11000,
                securityDeposit = 20000,
                checkInDateMillis = now - 25 * dayMs
            )
        )

        val prevMonth = shiftMonthHelper(currentBillingMonth, -1)

        val r1Id = dao.insertRentRecord(
            RentRecordEntity(
                tenantId = t1,
                roomId = r101,
                billingMonth = prevMonth,
                baseRent = 11500,
                electricityCharge = 650,
                amountDue = 12150,
                amountPaid = 12150,
                status = RentStatus.PAID.name,
                paymentMode = PaymentMode.UPI.label,
                paidDateMillis = now - 34 * dayMs,
                note = "Verified · GPay #381044"
            )
        )
        // Guaranteed overdue bill from previous month so Overdue Alerts & Late Fees are always demo-ready
        dao.insertRentRecord(
            RentRecordEntity(
                tenantId = t4,
                roomId = r102,
                billingMonth = prevMonth,
                baseRent = 8500,
                electricityCharge = 400,
                amountDue = 8900,
                amountPaid = 0,
                status = RentStatus.PENDING.name,
                note = "Previous month AC split pending"
            )
        )
        dao.insertRentRecord(
            RentRecordEntity(
                tenantId = t1,
                roomId = r101,
                billingMonth = currentBillingMonth,
                baseRent = 11500,
                electricityCharge = 720,
                amountDue = 12220,
                amountPaid = 0,
                status = RentStatus.PENDING.name
            )
        )
        dao.insertRentRecord(
            RentRecordEntity(
                tenantId = t2,
                roomId = r101,
                billingMonth = currentBillingMonth,
                baseRent = 11500,
                electricityCharge = 720,
                amountDue = 12220,
                amountPaid = 0,
                status = RentStatus.VERIFYING.name,
                submittedAmount = 12220,
                submittedMode = PaymentMode.UPI.label,
                submittedRef = "UTR4192840192",
                submittedAtMillis = now - 3_600_000L
            )
        )
        val r5Id = dao.insertRentRecord(
            RentRecordEntity(
                tenantId = t3,
                roomId = r102,
                billingMonth = currentBillingMonth,
                baseRent = 8500,
                amountDue = 8500,
                amountPaid = 8500,
                status = RentStatus.PAID.name,
                paymentMode = PaymentMode.BANK_TRANSFER.label,
                paidDateMillis = now - 5 * dayMs,
                note = "Verified · IMPS 92018"
            )
        )
        dao.insertRentRecord(
            RentRecordEntity(
                tenantId = t4,
                roomId = r102,
                billingMonth = currentBillingMonth,
                baseRent = 8500,
                amountDue = 8500,
                amountPaid = 0,
                status = RentStatus.PENDING.name
            )
        )
        val r7Id = dao.insertRentRecord(
            RentRecordEntity(
                tenantId = t5,
                roomId = r201,
                billingMonth = currentBillingMonth,
                baseRent = 16500,
                electricityCharge = 950,
                amountDue = 17450,
                amountPaid = 17450,
                status = RentStatus.PAID.name,
                paymentMode = PaymentMode.UPI.label,
                paidDateMillis = now - 6 * dayMs,
                note = "Verified · PhonePe #7712"
            )
        )
        dao.insertRentRecord(
            RentRecordEntity(
                tenantId = t6,
                roomId = r202,
                billingMonth = currentBillingMonth,
                baseRent = 11000,
                electricityCharge = 500,
                amountDue = 11500,
                amountPaid = 0,
                status = RentStatus.PENDING.name
            )
        )
        dao.insertPayments(
            listOf(
                PaymentEntity(
                    rentRecordId = r1Id,
                    tenantId = t1,
                    amount = 12150,
                    paymentMode = PaymentMode.UPI.label,
                    paidAtMillis = now - 34 * dayMs,
                    referenceNote = "Verified · GPay #381044"
                ),
                PaymentEntity(
                    rentRecordId = r5Id,
                    tenantId = t3,
                    amount = 8500,
                    paymentMode = PaymentMode.BANK_TRANSFER.label,
                    paidAtMillis = now - 5 * dayMs,
                    referenceNote = "Verified · IMPS 92018"
                ),
                PaymentEntity(
                    rentRecordId = r7Id,
                    tenantId = t5,
                    amount = 17450,
                    paymentMode = PaymentMode.UPI.label,
                    paidAtMillis = now - 6 * dayMs,
                    referenceNote = "Verified · PhonePe #7712"
                )
            )
        )

        // Upcoming 30-day move-out notice so Owner can see upcoming vacancies & deposit settlement
        dao.insertMoveOutNotice(
            MoveOutNoticeEntity(
                tenantId = t5,
                roomId = r201,
                tenantName = "Rohan Malhotra",
                roomNumberLabel = "Room 201 · Bed A",
                noticeDateMillis = now - 8 * dayMs,
                plannedVacateDateMillis = now + 22 * dayMs,
                reason = "Relocating to Pune office",
                status = MoveOutStatus.APPROVED.name,
                depositHeld = 30000,
                pendingRentDeducted = 0,
                otherDeductions = 0,
                netRefundAmount = 30000
            )
        )

        dao.insertIssue(
            MaintenanceIssueEntity(
                roomId = r102,
                roomNumberLabel = "Room 102",
                title = "Bathroom geyser not heating",
                category = IssueCategory.APPLIANCE.label,
                priority = IssuePriority.URGENT.name,
                status = IssueStatus.OPEN.name,
                description = "Indicator turns on but water remains cold since morning.",
                raisedByTenantId = t3,
                raisedByName = "Meera Deshmukh",
                createdAtMillis = now - 1 * dayMs
            )
        )
        dao.insertIssue(
            MaintenanceIssueEntity(
                roomId = r101,
                roomNumberLabel = "Room 101",
                title = "AC remote display dim & filter cleaning",
                category = IssueCategory.APPLIANCE.label,
                priority = IssuePriority.MEDIUM.name,
                status = IssueStatus.IN_PROGRESS.name,
                description = "Cooling is slightly slow in the afternoon; requested service.",
                raisedByTenantId = t1,
                raisedByName = "Arjun Nair",
                createdAtMillis = now - 2 * dayMs
            )
        )
        dao.insertIssue(
            MaintenanceIssueEntity(
                roomId = r101,
                roomNumberLabel = "Room 101",
                title = "Balcony door latch oiled & tightened",
                category = IssueCategory.OTHER.label,
                priority = IssuePriority.LOW.name,
                status = IssueStatus.RESOLVED.name,
                description = "Fixed by carpenter.",
                raisedByTenantId = t1,
                raisedByName = "Arjun Nair",
                createdAtMillis = now - 6 * dayMs,
                resolvedAtMillis = now - 5 * dayMs
            )
        )
    }

    private fun shiftMonthHelper(monthKey: String, deltaMonths: Int): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = parts.getOrNull(1)?.toIntOrNull() ?: 12
        val total = year * 12 + (month - 1) + deltaMonths
        val newYear = total / 12
        val newMonth = (total % 12) + 1
        return "%04d-%02d".format(newYear, newMonth)
    }
}
