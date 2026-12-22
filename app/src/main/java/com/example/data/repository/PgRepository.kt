package com.example.data.repository

import com.example.data.local.PgDao
import com.example.data.model.IdProofType
import com.example.data.model.IssueCategory
import com.example.data.model.IssuePriority
import com.example.data.model.IssueStatus
import com.example.data.model.MaintenanceIssueEntity
import com.example.data.model.MoveOutNoticeEntity
import com.example.data.model.MoveOutStatus
import com.example.data.model.PaymentMode
import com.example.data.model.PgProfileEntity
import com.example.data.model.RentRecordEntity
import com.example.data.model.RentStatus
import com.example.data.model.RoomEntity
import com.example.data.model.TenantEntity
import com.example.data.model.UserRole
import com.example.data.model.UserSessionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PgRepository(private val dao: PgDao) {

    val session: Flow<UserSessionEntity> = dao.observeSession().map { it ?: UserSessionEntity() }
    val profile: Flow<PgProfileEntity> = dao.observeProfile().map { it ?: PgProfileEntity() }
    val rooms: Flow<List<RoomEntity>> = dao.observeAllRooms()
    val tenants: Flow<List<TenantEntity>> = dao.observeAllTenants()
    val rentRecords: Flow<List<RentRecordEntity>> = dao.observeAllRentRecords()
    val issues: Flow<List<MaintenanceIssueEntity>> = dao.observeAllIssues()
    val moveOutNotices: Flow<List<MoveOutNoticeEntity>> = dao.observeAllMoveOutNotices()

    // Auth & Session
    suspend fun loginOwner(pinInput: String): Boolean {
        val currentProfile = dao.getProfileOnce() ?: PgProfileEntity().also { dao.upsertProfile(it) }
        val expectedPin = currentProfile.ownerPin.ifBlank { "1234" }
        if (pinInput.trim() != expectedPin) return false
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
                    "No active resident found with this number. Please ask your PG Owner to check you in first, or tap Try Demo Customer."
                )
            )
        }
    }

    suspend fun loginDemoCustomer(currentBillingMonth: String): TenantEntity {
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
        dao.upsertProfile(profile.copy(id = 1, currencySymbol = "₹"))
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
        val current = dao.getProfileOnce() ?: PgProfileEntity().also { dao.upsertProfile(it) }
        val expected = current.ownerPin.ifBlank { "1234" }
        val cleanNew = newPinInput.trim()
        return when {
            currentPinInput.trim() != expected ->
                Result.failure(IllegalArgumentException("Current PIN is incorrect."))
            cleanNew.length != 4 || !cleanNew.all { it.isDigit() } ->
                Result.failure(IllegalArgumentException("New PIN must be exactly 4 digits."))
            else -> {
                dao.upsertProfile(current.copy(ownerPin = cleanNew))
                Result.success(Unit)
            }
        }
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
    suspend fun saveTenant(
        tenant: TenantEntity,
        autoCreateRentForMonth: String? = null
    ): Long {
        return if (tenant.id == 0L) {
            val newId = dao.insertTenant(tenant)
            if (tenant.isActive && !autoCreateRentForMonth.isNullOrBlank()) {
                val existing = dao.getRentRecordsForMonthOnce(autoCreateRentForMonth)
                if (existing.none { it.tenantId == newId }) {
                    dao.insertRentRecord(
                        RentRecordEntity(
                            tenantId = newId,
                            roomId = tenant.roomId,
                            billingMonth = autoCreateRentForMonth,
                            baseRent = tenant.monthlyRent,
                            amountDue = tenant.monthlyRent,
                            amountPaid = 0,
                            status = RentStatus.PENDING.name
                        )
                    )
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
        dao.deleteRentRecordsForTenant(tenant.id)
        dao.deleteMoveOutNoticesForTenant(tenant.id)
        dao.unlinkIssuesForTenant(tenant.id)
        dao.deleteTenant(tenant)
    }

    // Rent Records & Verified Payment Trust Loop
    suspend fun generateMonthlyRentDues(billingMonth: String): Int {
        val activeTenants = dao.getActiveTenantsOnce()
        if (activeTenants.isEmpty()) return 0

        val existingRecords = dao.getRentRecordsForMonthOnce(billingMonth)
        val billedTenantIds = existingRecords.map { it.tenantId }.toSet()

        val newRecords = activeTenants
            .filter { it.id !in billedTenantIds }
            .map { tenant ->
                RentRecordEntity(
                    tenantId = tenant.id,
                    roomId = tenant.roomId,
                    billingMonth = billingMonth,
                    baseRent = tenant.monthlyRent,
                    amountDue = tenant.monthlyRent,
                    amountPaid = 0,
                    status = RentStatus.PENDING.name
                )
            }

        if (newRecords.isNotEmpty()) {
            dao.insertRentRecords(newRecords)
        }
        return newRecords.size
    }

    suspend fun recordRentPayment(
        record: RentRecordEntity,
        amountReceived: Int,
        paymentMode: PaymentMode,
        note: String
    ) {
        val clampedPaid = amountReceived.coerceAtLeast(0)
        val newStatus = when {
            clampedPaid >= record.amountDue -> RentStatus.PAID
            clampedPaid > 0 -> RentStatus.PARTIAL
            else -> RentStatus.PENDING
        }
        dao.updateRentRecord(
            record.copy(
                amountPaid = clampedPaid,
                status = newStatus.name,
                paymentMode = if (clampedPaid > 0) paymentMode.label else "",
                paidDateMillis = if (clampedPaid > 0) System.currentTimeMillis() else null,
                note = note.trim(),
                submittedAmount = 0,
                submittedMode = "",
                submittedRef = "",
                submittedAtMillis = null
            )
        )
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
        val currentStatus = RentStatus.fromName(record.status)
        val nextStatus = when {
            currentStatus == RentStatus.VERIFYING -> RentStatus.VERIFYING
            record.amountPaid >= newTotalDue && newTotalDue > 0 -> RentStatus.PAID
            record.amountPaid > 0 -> RentStatus.PARTIAL
            else -> RentStatus.PENDING
        }
        dao.updateRentRecord(
            record.copy(
                baseRent = safeBase,
                electricityCharge = safeElec,
                extraAdjustment = extraAdjustment,
                amountDue = newTotalDue,
                status = nextStatus.name,
                note = note.trim()
            )
        )
    }

    suspend fun applyLateFeesToOverdue(billingMonth: String): Int {
        val profile = dao.getProfileOnce() ?: PgProfileEntity()
        if (!profile.lateFeeEnabled || profile.lateFeeAmount <= 0) return 0
        val daysOverdue = com.example.ui.util.BillingMonthUtil.daysOverdue(billingMonth, profile.rentDueDay)
        val suggested = com.example.ui.util.BillingMonthUtil.computeSuggestedLateFee(
            daysOverdue = daysOverdue,
            enabled = true,
            graceDays = profile.lateFeeGraceDays,
            feeType = profile.lateFeeRuleType,
            feeAmount = profile.lateFeeAmount
        )
        if (suggested <= 0) return 0

        val records = dao.getRentRecordsForMonthOnce(billingMonth)
        var updatedCount = 0
        for (record in records) {
            val status = RentStatus.fromName(record.status)
            if (status == RentStatus.PENDING || status == RentStatus.PARTIAL) {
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
        if (record.lateFeeApplied <= 0) return
        val newDue = (record.amountDue - record.lateFeeApplied).coerceAtLeast(0)
        val currentStatus = RentStatus.fromName(record.status)
        val nextStatus = when {
            currentStatus == RentStatus.VERIFYING -> RentStatus.VERIFYING
            record.amountPaid >= newDue && newDue > 0 -> RentStatus.PAID
            record.amountPaid > 0 -> RentStatus.PARTIAL
            else -> RentStatus.PENDING
        }
        dao.updateRentRecord(
            record.copy(
                lateFeeApplied = 0,
                amountDue = newDue,
                status = nextStatus.name
            )
        )
    }

    suspend fun exportBackupJson(): String {
        val bundle = com.example.data.backup.PgBackupBundle(
            exportedAtMillis = System.currentTimeMillis(),
            schemaVersion = 1,
            profile = dao.getProfileOnce() ?: PgProfileEntity(),
            rooms = dao.getAllRoomsOnce(),
            tenants = dao.getAllTenantsOnce(),
            rentRecords = dao.getAllRentRecordsOnce(),
            moveOutNotices = dao.getAllMoveOutNoticesOnce(),
            issues = dao.getAllIssuesOnce()
        )
        return com.example.data.backup.PgBackupManager.serialize(bundle)
    }

    suspend fun restoreBackup(bundle: com.example.data.backup.PgBackupBundle) {
        dao.replaceAllData(
            profile = bundle.profile,
            rooms = bundle.rooms,
            tenants = bundle.tenants,
            rentRecords = bundle.rentRecords,
            moveOutNotices = bundle.moveOutNotices,
            issues = bundle.issues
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
        val baseRecord = existing ?: RentRecordEntity(
            tenantId = tenant.id,
            roomId = tenant.roomId,
            billingMonth = billingMonth,
            baseRent = tenant.monthlyRent,
            amountDue = tenant.monthlyRent
        )
        val clampedPaid = amountReceived.coerceAtLeast(0)
        val newStatus = when {
            clampedPaid >= baseRecord.amountDue -> RentStatus.PAID
            clampedPaid > 0 -> RentStatus.PARTIAL
            else -> RentStatus.PENDING
        }
        val updated = baseRecord.copy(
            amountPaid = clampedPaid,
            status = newStatus.name,
            paymentMode = if (clampedPaid > 0) paymentMode.label else "",
            paidDateMillis = if (clampedPaid > 0) System.currentTimeMillis() else null,
            note = note.trim(),
            submittedAmount = 0,
            submittedMode = "",
            submittedRef = "",
            submittedAtMillis = null
        )
        if (baseRecord.id == 0L) {
            dao.insertRentRecord(updated)
        } else {
            dao.updateRentRecord(updated)
        }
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
        val baseRecord = existing ?: RentRecordEntity(
            tenantId = tenant.id,
            roomId = tenant.roomId,
            billingMonth = billingMonth,
            baseRent = tenant.monthlyRent,
            amountDue = tenant.monthlyRent
        )
        val balanceToPay = (baseRecord.amountDue - baseRecord.amountPaid).coerceAtLeast(0)
        if (balanceToPay <= 0) {
            return Result.failure(IllegalStateException("This bill is already paid in full."))
        }
        val cleanRef = if (paymentMode == PaymentMode.CASH) {
            referenceNote.trim().ifEmpty { "Cash handed over" }
        } else {
            referenceNote.trim()
        }
        val pendingApproval = baseRecord.copy(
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
     * Owner approves a Customer's submitted payment, marking the invoice Verified Paid.
     * Preserves any prior non-flagged bill note (e.g., meter reading).
     */
    suspend fun approveCustomerRentPayment(record: RentRecordEntity) {
        val addedAmount = if (record.submittedAmount > 0) record.submittedAmount else (record.amountDue - record.amountPaid).coerceAtLeast(0)
        val totalPaid = (record.amountPaid + addedAmount).coerceAtMost(record.amountDue.coerceAtLeast(record.amountPaid + addedAmount))
        val finalStatus = if (totalPaid >= record.amountDue) RentStatus.PAID else RentStatus.PARTIAL
        val refSuffix = record.submittedRef.ifBlank { "Verified" }
        val mergedNote = when {
            record.note.isBlank() || record.note.startsWith("Payment flagged:") -> "Verified · $refSuffix"
            record.note.contains("Verified ·") -> record.note
            else -> "${record.note} | Verified · $refSuffix"
        }
        dao.updateRentRecord(
            record.copy(
                amountPaid = totalPaid,
                status = finalStatus.name,
                paymentMode = record.submittedMode.ifBlank { PaymentMode.UPI.label },
                paidDateMillis = System.currentTimeMillis(),
                note = mergedNote,
                submittedAmount = 0,
                submittedMode = "",
                submittedRef = "",
                submittedAtMillis = null
            )
        )
    }

    /**
     * Owner flags/rejects an unreceived payment claim so the Customer sees why and can re-submit.
     */
    suspend fun rejectCustomerRentPayment(record: RentRecordEntity, reason: String) {
        val revertedStatus = if (record.amountPaid > 0) RentStatus.PARTIAL else RentStatus.PENDING
        val cleanReason = reason.trim().ifEmpty { "Transfer not received yet — please re-check UTR" }
        dao.updateRentRecord(
            record.copy(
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
        dao.deleteRentRecord(record)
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
        val pendingRent = rentRecords.sumOf { (it.amountDue - it.amountPaid).coerceAtLeast(0) }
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
        val safePending = pendingRentDeducted.coerceAtLeast(0)
        val safeOther = otherDeductions.coerceAtLeast(0)
        val netRefund = (notice.depositHeld - safePending - safeOther).coerceAtLeast(0)

        dao.updateMoveOutNotice(
            notice.copy(
                status = MoveOutStatus.SETTLED.name,
                pendingRentDeducted = safePending,
                otherDeductions = safeOther,
                deductionNote = deductionNote.trim(),
                netRefundAmount = netRefund,
                settledAtMillis = System.currentTimeMillis()
            )
        )

        val tenant = dao.getTenantById(notice.tenantId)
        if (tenant != null && tenant.isActive) {
            dao.updateTenant(
                tenant.copy(
                    isActive = false,
                    checkOutDateMillis = System.currentTimeMillis()
                )
            )
        }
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
     * Sample PG setup triggered explicitly by the user from empty state or "Try Demo Customer".
     */
    suspend fun resetDemoData(currentBillingMonth: String) {
        val existingProfile = dao.getProfileOnce()
        val preservedPin = existingProfile?.ownerPin?.ifBlank { "1234" } ?: "1234"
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
        val existingPin = existingProfile?.ownerPin?.ifBlank { "1234" } ?: "1234"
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

        dao.insertRentRecords(
            listOf(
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
                ),
                // Guaranteed overdue bill from previous month so Overdue Alerts & Late Fees are always demo-ready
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
                ),
                RentRecordEntity(
                    tenantId = t1,
                    roomId = r101,
                    billingMonth = currentBillingMonth,
                    baseRent = 11500,
                    electricityCharge = 720,
                    amountDue = 12220,
                    amountPaid = 0,
                    status = RentStatus.PENDING.name
                ),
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
                ),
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
                ),
                RentRecordEntity(
                    tenantId = t4,
                    roomId = r102,
                    billingMonth = currentBillingMonth,
                    baseRent = 8500,
                    amountDue = 8500,
                    amountPaid = 0,
                    status = RentStatus.PENDING.name
                ),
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
                ),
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
