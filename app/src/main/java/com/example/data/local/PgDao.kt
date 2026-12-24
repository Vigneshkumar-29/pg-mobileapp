package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.MaintenanceIssueEntity
import com.example.data.model.MoveOutNoticeEntity
import com.example.data.model.PAYMENT_MODE_DEPOSIT_DEDUCTION
import com.example.data.model.PAYMENT_MODE_REVERSAL
import com.example.data.model.PaymentEntity
import com.example.data.model.PgProfileEntity
import com.example.data.model.RentRecordEntity
import com.example.data.model.RentStatus
import com.example.data.model.RoomEntity
import com.example.data.model.TenantEntity
import com.example.data.model.UserSessionEntity
import com.example.data.model.parseReversedPaymentId
import com.example.data.model.reversalReferencePrefix
import com.example.data.model.stripFlaggedNote
import kotlinx.coroutines.flow.Flow

@Dao
interface PgDao {

    // User Session
    @Query("SELECT * FROM user_session WHERE id = 1")
    fun observeSession(): Flow<UserSessionEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: UserSessionEntity)

    // PG Profile
    @Query("SELECT * FROM pg_profile WHERE id = 1")
    fun observeProfile(): Flow<PgProfileEntity?>

    @Query("SELECT * FROM pg_profile WHERE id = 1")
    suspend fun getProfileOnce(): PgProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PgProfileEntity)

    // Rooms
    @Query("SELECT * FROM rooms ORDER BY floor ASC, roomNumber ASC")
    fun observeAllRooms(): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms")
    suspend fun getAllRoomsOnce(): List<RoomEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoom(room: RoomEntity): Long

    @Update
    suspend fun updateRoom(room: RoomEntity)

    @Delete
    suspend fun deleteRoom(room: RoomEntity)

    // Tenants
    @Query("SELECT * FROM tenants ORDER BY isActive DESC, fullName ASC")
    fun observeAllTenants(): Flow<List<TenantEntity>>

    @Query("SELECT * FROM tenants WHERE isActive = 1")
    suspend fun getActiveTenantsOnce(): List<TenantEntity>

    @Query("SELECT * FROM tenants WHERE id = :tenantId LIMIT 1")
    suspend fun getTenantById(tenantId: Long): TenantEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTenant(tenant: TenantEntity): Long

    @Update
    suspend fun updateTenant(tenant: TenantEntity)

    @Query("UPDATE tenants SET emergencyContact = :emergencyContact, notes = :notes WHERE id = :tenantId")
    suspend fun updateTenantSafeContact(tenantId: Long, emergencyContact: String, notes: String)

    @Query("UPDATE pg_profile SET themeMode = :themeMode WHERE id = 1")
    suspend fun updateThemeMode(themeMode: String)

    @Delete
    suspend fun deleteTenant(tenant: TenantEntity)

    // Rent Records
    @Query("SELECT * FROM rent_records ORDER BY billingMonth DESC, id DESC")
    fun observeAllRentRecords(): Flow<List<RentRecordEntity>>

    @Query("SELECT * FROM rent_records WHERE billingMonth = :billingMonth")
    suspend fun getRentRecordsForMonthOnce(billingMonth: String): List<RentRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRentRecord(record: RentRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRentRecords(records: List<RentRecordEntity>)

    @Update
    suspend fun updateRentRecord(record: RentRecordEntity)

    @Delete
    suspend fun deleteRentRecord(record: RentRecordEntity)

    @Query("DELETE FROM rent_records WHERE tenantId = :tenantId")
    suspend fun deleteRentRecordsForTenant(tenantId: Long)

    @Query("SELECT * FROM rent_records WHERE id = :rentRecordId LIMIT 1")
    suspend fun getRentRecordById(rentRecordId: Long): RentRecordEntity?

    @Query("UPDATE rent_records SET roomId = :roomId WHERE tenantId = :tenantId AND status != 'PAID'")
    suspend fun updateRoomForUnpaidRentRecords(tenantId: Long, roomId: Long)

    // Payments (single source of truth for RentRecordEntity.amountPaid)
    @Query("SELECT * FROM payments ORDER BY paidAtMillis DESC, id DESC")
    fun observeAllPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments ORDER BY paidAtMillis ASC, id ASC")
    suspend fun getAllPaymentsOnce(): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE rentRecordId = :rentRecordId ORDER BY paidAtMillis ASC, id ASC")
    suspend fun getPaymentsForRentRecordOnce(rentRecordId: Long): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE id = :paymentId LIMIT 1")
    suspend fun getPaymentById(paymentId: Long): PaymentEntity?

    @Query("SELECT COALESCE(SUM(amount), 0) FROM payments WHERE rentRecordId = :rentRecordId")
    suspend fun getTotalPaidForRentRecord(rentRecordId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: PaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(payments: List<PaymentEntity>)

    @Query("DELETE FROM payments WHERE rentRecordId = :rentRecordId")
    suspend fun deletePaymentsForRentRecord(rentRecordId: Long)

    @Query("DELETE FROM payments WHERE tenantId = :tenantId")
    suspend fun deletePaymentsForTenant(tenantId: Long)

    @Query("DELETE FROM payments")
    suspend fun clearPayments()

    @Transaction
    suspend fun deleteRentRecordAndPayments(record: RentRecordEntity) {
        deletePaymentsForRentRecord(record.id)
        deleteRentRecord(record)
    }

    @Transaction
    suspend fun deleteTenantAndHistory(tenant: TenantEntity) {
        deletePaymentsForTenant(tenant.id)
        deleteRentRecordsForTenant(tenant.id)
        deleteMoveOutNoticesForTenant(tenant.id)
        unlinkIssuesForTenant(tenant.id)
        deleteTenant(tenant)
    }

    @Transaction
    suspend fun recordPaymentForRentRecord(
        recordId: Long,
        amount: Int,
        paymentMode: String,
        paidAtMillis: Long,
        referenceNote: String,
        clearSubmitted: Boolean = false
    ): RentRecordEntity? {
        val current = getRentRecordById(recordId) ?: return null
        if (amount > 0) {
            val currentPaid = getTotalPaidForRentRecord(current.id)
            val balanceDue = (current.amountDue - currentPaid).coerceAtLeast(0)
            if (amount > balanceDue) {
                throw IllegalArgumentException(
                    "Payment amount cannot exceed the balance due ($balanceDue)."
                )
            }
            insertPayment(
                PaymentEntity(
                    rentRecordId = current.id,
                    tenantId = current.tenantId,
                    amount = amount,
                    paymentMode = paymentMode,
                    paidAtMillis = paidAtMillis,
                    referenceNote = referenceNote.trim()
                )
            )
        }
        val totalPaid = getTotalPaidForRentRecord(current.id)
        val newStatus = when {
            totalPaid >= current.amountDue -> RentStatus.PAID
            totalPaid > 0 -> RentStatus.PARTIAL
            else -> RentStatus.PENDING
        }
        val updated = current.copy(
            amountPaid = totalPaid,
            status = newStatus.name,
            paymentMode = if (totalPaid > 0) paymentMode else "",
            paidDateMillis = if (totalPaid > 0) paidAtMillis else null,
            note = stripFlaggedNote(current.note),
            submittedAmount = if (clearSubmitted) 0 else current.submittedAmount,
            submittedMode = if (clearSubmitted) "" else current.submittedMode,
            submittedRef = if (clearSubmitted) "" else current.submittedRef,
            submittedAtMillis = if (clearSubmitted) null else current.submittedAtMillis
        )
        updateRentRecord(updated)
        return updated
    }

    @Transaction
    suspend fun addQuickPaymentForTenant(
        baseRecord: RentRecordEntity,
        amount: Int,
        paymentMode: String,
        paidAtMillis: Long,
        referenceNote: String
    ): RentRecordEntity? {
        val recordId = if (baseRecord.id == 0L) {
            insertRentRecord(baseRecord.copy(amountPaid = 0))
        } else {
            baseRecord.id
        }
        return recordPaymentForRentRecord(
            recordId = recordId,
            amount = amount,
            paymentMode = paymentMode,
            paidAtMillis = paidAtMillis,
            referenceNote = referenceNote,
            clearSubmitted = true
        )
    }

    @Transaction
    suspend fun reversePaymentById(
        paymentId: Long,
        reason: String,
        reversedAtMillis: Long
    ): RentRecordEntity? {
        val original = getPaymentById(paymentId)
            ?: throw IllegalArgumentException("Payment record not found.")
        if (original.paymentMode == PAYMENT_MODE_REVERSAL || original.amount <= 0) {
            throw IllegalStateException("Reversal entries cannot be reversed.")
        }
        if (original.paymentMode == PAYMENT_MODE_DEPOSIT_DEDUCTION) {
            throw IllegalStateException("Deposit deduction payments cannot be reversed.")
        }
        val existingForBill = getPaymentsForRentRecordOnce(original.rentRecordId)
        val alreadyReversed = existingForBill.any { parseReversedPaymentId(it) == original.id }
        if (alreadyReversed) {
            throw IllegalStateException("This payment has already been reversed.")
        }

        val prefix = reversalReferencePrefix(original.id)
        val cleanReason = reason.trim()
        val note = if (cleanReason.isNotBlank()) {
            "$prefix · $cleanReason"
        } else {
            "$prefix · ${original.paymentMode}"
        }
        insertPayment(
            PaymentEntity(
                rentRecordId = original.rentRecordId,
                tenantId = original.tenantId,
                amount = -original.amount,
                paymentMode = PAYMENT_MODE_REVERSAL,
                paidAtMillis = reversedAtMillis,
                referenceNote = note
            )
        )

        val current = getRentRecordById(original.rentRecordId) ?: return null
        val updatedRows = getPaymentsForRentRecordOnce(original.rentRecordId)
        val reversedIds = updatedRows.mapNotNull(::parseReversedPaymentId).toSet()
        val lastActivePayment = updatedRows.lastOrNull {
            it.amount > 0 && it.paymentMode != PAYMENT_MODE_REVERSAL && it.id !in reversedIds
        }
        val totalPaid = getTotalPaidForRentRecord(original.rentRecordId).coerceAtLeast(0)
        val newStatus = when {
            totalPaid >= current.amountDue -> RentStatus.PAID
            totalPaid > 0 -> RentStatus.PARTIAL
            else -> RentStatus.PENDING
        }
        val updated = current.copy(
            amountPaid = totalPaid,
            status = newStatus.name,
            paymentMode = lastActivePayment?.paymentMode.orEmpty(),
            paidDateMillis = lastActivePayment?.paidAtMillis,
            submittedAmount = 0,
            submittedMode = "",
            submittedRef = "",
            submittedAtMillis = null
        )
        updateRentRecord(updated)
        return updated
    }

    @Transaction
    suspend fun settleMoveOutWithDepositPayments(
        notice: MoveOutNoticeEntity,
        pendingRentDeducted: Int,
        otherDeductions: Int,
        deductionNote: String,
        settledAtMillis: Long
    ) {
        val deposit = notice.depositHeld.coerceAtLeast(0)
        val safeOther = otherDeductions.coerceIn(0, deposit)
        val maxRentDeduction = (deposit - safeOther).coerceAtLeast(0)
        val safePending = pendingRentDeducted.coerceIn(0, maxRentDeduction)
        val netRefund = (deposit - safePending - safeOther).coerceAtLeast(0)
        val cleanNote = deductionNote.trim()
        val paymentRef = cleanNote.ifBlank { "Security deposit deduction on move-out" }

        var remaining = safePending
        if (remaining > 0) {
            val tenantRecords = getRentRecordsForTenantOnce(notice.tenantId)
                .sortedWith(compareBy({ it.billingMonth }, { it.id }))
            for (rec in tenantRecords) {
                if (remaining <= 0) break
                val alreadyPaid = getTotalPaidForRentRecord(rec.id)
                val balance = (rec.amountDue - alreadyPaid).coerceAtLeast(0)
                if (balance <= 0) continue

                val applied = minOf(remaining, balance)
                insertPayment(
                    PaymentEntity(
                        rentRecordId = rec.id,
                        tenantId = notice.tenantId,
                        amount = applied,
                        paymentMode = PAYMENT_MODE_DEPOSIT_DEDUCTION,
                        paidAtMillis = settledAtMillis,
                        referenceNote = paymentRef
                    )
                )
                val newPaid = getTotalPaidForRentRecord(rec.id)
                val newStatus = if (newPaid >= rec.amountDue) RentStatus.PAID else RentStatus.PARTIAL
                val updatedNote = when {
                    rec.note.isBlank() -> "Deposit Deduction · $paymentRef"
                    rec.note.contains("Deposit Deduction") -> rec.note
                    else -> "${rec.note} | Deposit Deduction · $paymentRef"
                }
                updateRentRecord(
                    rec.copy(
                        amountPaid = newPaid,
                        status = newStatus.name,
                        paymentMode = PAYMENT_MODE_DEPOSIT_DEDUCTION,
                        paidDateMillis = settledAtMillis,
                        note = updatedNote,
                        submittedAmount = 0,
                        submittedMode = "",
                        submittedRef = "",
                        submittedAtMillis = null
                    )
                )
                remaining -= applied
            }
        }

        updateMoveOutNotice(
            notice.copy(
                status = "SETTLED",
                pendingRentDeducted = safePending,
                otherDeductions = safeOther,
                deductionNote = cleanNote,
                netRefundAmount = netRefund,
                settledAtMillis = settledAtMillis
            )
        )

        val tenant = getTenantById(notice.tenantId)
        if (tenant != null && tenant.isActive) {
            updateTenant(
                tenant.copy(
                    isActive = false,
                    checkOutDateMillis = settledAtMillis
                )
            )
        }
    }

    // Maintenance Issues
    @Query("SELECT * FROM maintenance_issues ORDER BY CASE status WHEN 'OPEN' THEN 0 WHEN 'IN_PROGRESS' THEN 1 ELSE 2 END, CASE priority WHEN 'URGENT' THEN 0 WHEN 'MEDIUM' THEN 1 ELSE 2 END, createdAtMillis DESC")
    fun observeAllIssues(): Flow<List<MaintenanceIssueEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIssue(issue: MaintenanceIssueEntity): Long

    @Update
    suspend fun updateIssue(issue: MaintenanceIssueEntity)

    @Delete
    suspend fun deleteIssue(issue: MaintenanceIssueEntity)

    // Move-Out Notices & Deposit Settlement
    @Query("SELECT * FROM move_out_notices ORDER BY CASE status WHEN 'REQUESTED' THEN 0 WHEN 'APPROVED' THEN 1 WHEN 'SETTLED' THEN 2 ELSE 3 END, plannedVacateDateMillis ASC")
    fun observeAllMoveOutNotices(): Flow<List<MoveOutNoticeEntity>>

    @Query("SELECT * FROM move_out_notices WHERE tenantId = :tenantId AND status IN ('REQUESTED', 'APPROVED') LIMIT 1")
    suspend fun getActiveMoveOutNoticeForTenant(tenantId: Long): MoveOutNoticeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoveOutNotice(notice: MoveOutNoticeEntity): Long

    @Update
    suspend fun updateMoveOutNotice(notice: MoveOutNoticeEntity)

    @Query("DELETE FROM move_out_notices WHERE tenantId = :tenantId")
    suspend fun deleteMoveOutNoticesForTenant(tenantId: Long)

    @Query("UPDATE move_out_notices SET roomId = :roomId, roomNumberLabel = :roomNumberLabel WHERE tenantId = :tenantId AND status IN ('REQUESTED', 'APPROVED')")
    suspend fun updateRoomForActiveMoveOutNotice(tenantId: Long, roomId: Long, roomNumberLabel: String)

    @Query("UPDATE maintenance_issues SET raisedByTenantId = NULL WHERE raisedByTenantId = :tenantId")
    suspend fun unlinkIssuesForTenant(tenantId: Long)

    @Query("SELECT * FROM rent_records WHERE tenantId = :tenantId")
    suspend fun getRentRecordsForTenantOnce(tenantId: Long): List<RentRecordEntity>

    // Backup / Restore helpers
    @Query("SELECT * FROM tenants")
    suspend fun getAllTenantsOnce(): List<TenantEntity>

    @Query("SELECT * FROM rent_records")
    suspend fun getAllRentRecordsOnce(): List<RentRecordEntity>

    @Query("SELECT * FROM move_out_notices")
    suspend fun getAllMoveOutNoticesOnce(): List<MoveOutNoticeEntity>

    @Query("SELECT * FROM maintenance_issues")
    suspend fun getAllIssuesOnce(): List<MaintenanceIssueEntity>

    @Query("DELETE FROM maintenance_issues")
    suspend fun clearIssues()

    @Query("DELETE FROM move_out_notices")
    suspend fun clearMoveOutNotices()

    @Query("DELETE FROM rent_records")
    suspend fun clearRentRecords()

    @Query("DELETE FROM tenants")
    suspend fun clearTenants()

    @Query("DELETE FROM rooms")
    suspend fun clearRooms()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRooms(rooms: List<RoomEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTenants(tenants: List<TenantEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoveOutNotices(notices: List<MoveOutNoticeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIssues(issues: List<MaintenanceIssueEntity>)

    @Transaction
    suspend fun replaceAllData(
        profile: PgProfileEntity,
        rooms: List<RoomEntity>,
        tenants: List<TenantEntity>,
        rentRecords: List<RentRecordEntity>,
        moveOutNotices: List<MoveOutNoticeEntity>,
        issues: List<MaintenanceIssueEntity>,
        payments: List<PaymentEntity> = emptyList()
    ) {
        clearIssues()
        clearMoveOutNotices()
        clearPayments()
        clearRentRecords()
        clearTenants()
        clearRooms()
        upsertProfile(profile)
        if (rooms.isNotEmpty()) insertRooms(rooms)
        if (tenants.isNotEmpty()) insertTenants(tenants)
        if (rentRecords.isNotEmpty()) insertRentRecords(rentRecords)
        if (payments.isNotEmpty()) insertPayments(payments)
        if (moveOutNotices.isNotEmpty()) insertMoveOutNotices(moveOutNotices)
        if (issues.isNotEmpty()) insertIssues(issues)
    }
}
