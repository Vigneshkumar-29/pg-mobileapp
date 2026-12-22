package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.MaintenanceIssueEntity
import com.example.data.model.MoveOutNoticeEntity
import com.example.data.model.PgProfileEntity
import com.example.data.model.RentRecordEntity
import com.example.data.model.RoomEntity
import com.example.data.model.TenantEntity
import com.example.data.model.UserSessionEntity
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

    @Query("UPDATE rent_records SET roomId = :roomId WHERE tenantId = :tenantId AND status != 'PAID'")
    suspend fun updateRoomForUnpaidRentRecords(tenantId: Long, roomId: Long)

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

    @androidx.room.Transaction
    suspend fun replaceAllData(
        profile: PgProfileEntity,
        rooms: List<RoomEntity>,
        tenants: List<TenantEntity>,
        rentRecords: List<RentRecordEntity>,
        moveOutNotices: List<MoveOutNoticeEntity>,
        issues: List<MaintenanceIssueEntity>
    ) {
        clearIssues()
        clearMoveOutNotices()
        clearRentRecords()
        clearTenants()
        clearRooms()
        upsertProfile(profile)
        if (rooms.isNotEmpty()) insertRooms(rooms)
        if (tenants.isNotEmpty()) insertTenants(tenants)
        if (rentRecords.isNotEmpty()) insertRentRecords(rentRecords)
        if (moveOutNotices.isNotEmpty()) insertMoveOutNotices(moveOutNotices)
        if (issues.isNotEmpty()) insertIssues(issues)
    }
}
