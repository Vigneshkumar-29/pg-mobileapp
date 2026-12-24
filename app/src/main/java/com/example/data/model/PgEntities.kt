package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class UserRole {
    NONE,
    OWNER,
    CUSTOMER;

    companion object {
        fun fromName(value: String): UserRole =
            entries.firstOrNull { it.name == value } ?: NONE
    }
}

@Entity(tableName = "user_session")
data class UserSessionEntity(
    @PrimaryKey val id: Int = 1,
    val role: String = UserRole.NONE.name,
    val loggedInTenantId: Long? = null
) {
    val userRole: UserRole get() = UserRole.fromName(role)
}

@Entity(tableName = "pg_profile")
data class PgProfileEntity(
    @PrimaryKey val id: Int = 1,
    val propertyName: String = "My PG Residence",
    val address: String = "",
    val managerName: String = "",
    val managerPhone: String = "",
    val currencySymbol: String = "₹",
    val rentDueDay: Int = 5,
    val ownerPin: String = "",
    val upiId: String = "",
    val lateFeeEnabled: Boolean = false,
    val lateFeeGraceDays: Int = 3,
    val lateFeeType: String = LateFeeType.FLAT.name,
    val lateFeeAmount: Int = 100,
    val themeMode: String = ThemeMode.SYSTEM.name
) {
    val hasOwnerPin: Boolean get() = ownerPin.isNotBlank()
    val lateFeeRuleType: LateFeeType get() = LateFeeType.fromName(lateFeeType)
    val appThemeMode: ThemeMode get() = ThemeMode.fromName(themeMode)
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromName(value: String): ThemeMode =
            entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}

enum class LateFeeType(val label: String) {
    FLAT("Flat Fee"),
    PER_DAY("Per Day");

    companion object {
        fun fromName(value: String): LateFeeType =
            entries.firstOrNull { it.name == value } ?: FLAT
    }
}

@Entity(tableName = "rooms")
data class RoomEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roomNumber: String,
    val floor: Int,
    val totalBeds: Int,
    val rentPerBed: Int,
    val securityDeposit: Int,
    val hasAc: Boolean = false,
    val hasAttachedBath: Boolean = true,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    val sharingLabel: String
        get() = when (totalBeds) {
            1 -> "Single"
            2 -> "2-Sharing"
            3 -> "3-Sharing"
            else -> "$totalBeds-Sharing"
        }
}

@Entity(tableName = "tenants")
data class TenantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roomId: Long,
    val bedLabel: String,
    val fullName: String,
    val phone: String,
    val emergencyContact: String = "",
    val idProofType: String = IdProofType.AADHAAR.label,
    val idProofNumber: String = "",
    val monthlyRent: Int,
    val securityDeposit: Int,
    val checkInDateMillis: Long = System.currentTimeMillis(),
    val checkOutDateMillis: Long? = null,
    val isActive: Boolean = true,
    val notes: String = ""
)

@Entity(tableName = "rent_records")
data class RentRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tenantId: Long,
    val roomId: Long,
    val billingMonth: String, // Format: "YYYY-MM"
    val baseRent: Int = 0,
    val electricityCharge: Int = 0,
    val extraAdjustment: Int = 0, // Positive = extra, negative = deduction/cut
    val lateFeeApplied: Int = 0,
    val lateFeeWaived: Boolean = false,
    val amountDue: Int,
    val amountPaid: Int = 0,
    val status: String = RentStatus.PENDING.name,
    val paymentMode: String = "",
    val paidDateMillis: Long? = null,
    val note: String = "",
    // Customer-submitted payment awaiting Owner verification
    val submittedAmount: Int = 0,
    val submittedMode: String = "",
    val submittedRef: String = "",
    val submittedAtMillis: Long? = null
) {
    val effectiveBaseRent: Int
        get() = if (baseRent > 0) baseRent else (amountDue - electricityCharge - extraAdjustment - lateFeeApplied).coerceAtLeast(0)

    val hasVariableCharges: Boolean
        get() = electricityCharge != 0 || extraAdjustment != 0 || lateFeeApplied != 0
}

@Entity(
    tableName = "payments",
    indices = [
        Index(value = ["rentRecordId"]),
        Index(value = ["tenantId"])
    ]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rentRecordId: Long,
    val tenantId: Long,
    val amount: Int,
    val paymentMode: String,
    val paidAtMillis: Long = System.currentTimeMillis(),
    val referenceNote: String = ""
)

const val PAYMENT_MODE_DEPOSIT_DEDUCTION = "Deposit Deduction"
const val PAYMENT_MODE_REVERSAL = "Reversal"

fun reversalReferencePrefix(originalPaymentId: Long): String = "Reversal of #$originalPaymentId"

fun parseReversedPaymentId(payment: PaymentEntity): Long? {
    if (payment.paymentMode != PAYMENT_MODE_REVERSAL) return null
    val match = Regex("^Reversal of #(\\d+)").find(payment.referenceNote.trim()) ?: return null
    return match.groupValues.getOrNull(1)?.toLongOrNull()
}

const val PAYMENT_FLAGGED_PREFIX = "Payment flagged:"

fun stripFlaggedNote(note: String): String {
    if (note.isBlank()) return ""
    return note.split("|")
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith(PAYMENT_FLAGGED_PREFIX, ignoreCase = true) }
        .joinToString(" | ")
}

fun withFlaggedNote(existingNote: String, reason: String): String {
    val cleanBase = stripFlaggedNote(existingNote)
    val flagged = "$PAYMENT_FLAGGED_PREFIX ${reason.trim()}"
    return if (cleanBase.isEmpty()) flagged else "$cleanBase | $flagged"
}

@Entity(tableName = "move_out_notices")
data class MoveOutNoticeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tenantId: Long,
    val roomId: Long,
    val tenantName: String,
    val roomNumberLabel: String,
    val noticeDateMillis: Long = System.currentTimeMillis(),
    val plannedVacateDateMillis: Long,
    val reason: String = "",
    val status: String = MoveOutStatus.REQUESTED.name,
    val depositHeld: Int,
    val pendingRentDeducted: Int = 0,
    val otherDeductions: Int = 0,
    val deductionNote: String = "",
    val netRefundAmount: Int = 0,
    val settledAtMillis: Long? = null
) {
    val moveOutStatus: MoveOutStatus get() = MoveOutStatus.fromName(status)
}

@Entity(tableName = "maintenance_issues")
data class MaintenanceIssueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roomId: Long? = null,
    val roomNumberLabel: String = "Common Area",
    val title: String,
    val category: String = IssueCategory.PLUMBING.label,
    val priority: String = IssuePriority.MEDIUM.name,
    val status: String = IssueStatus.OPEN.name,
    val description: String = "",
    val raisedByTenantId: Long? = null,
    val raisedByName: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val resolvedAtMillis: Long? = null
)

enum class RentStatus(val label: String) {
    PENDING("Due"),
    PARTIAL("Partial"),
    VERIFYING("Verifying"),
    PAID("Paid");

    companion object {
        fun fromName(value: String): RentStatus =
            entries.firstOrNull { it.name == value } ?: PENDING
    }
}

enum class MoveOutStatus(val label: String) {
    REQUESTED("Notice Sent"),
    APPROVED("Approved"),
    SETTLED("Settled"),
    CANCELLED("Cancelled");

    companion object {
        fun fromName(value: String): MoveOutStatus =
            entries.firstOrNull { it.name == value } ?: REQUESTED
    }
}

enum class PaymentMode(val label: String) {
    UPI("UPI"),
    CASH("Cash"),
    BANK_TRANSFER("Bank Transfer"),
    CARD("Card")
}

enum class IssuePriority(val label: String) {
    URGENT("Urgent"),
    MEDIUM("Medium"),
    LOW("Low");

    companion object {
        fun fromName(value: String): IssuePriority =
            entries.firstOrNull { it.name == value } ?: MEDIUM
    }
}

enum class IssueStatus(val label: String) {
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved");

    companion object {
        fun fromName(value: String): IssueStatus =
            entries.firstOrNull { it.name == value } ?: OPEN
    }
}

enum class IssueCategory(val label: String) {
    PLUMBING("Plumbing"),
    ELECTRICAL("Electrical"),
    WIFI("Wi-Fi"),
    APPLIANCE("AC / Appliance"),
    HOUSEKEEPING("Housekeeping"),
    FOOD("Food / Mess"),
    OTHER("Other")
}

enum class IdProofType(val label: String) {
    AADHAAR("Aadhaar"),
    PAN("PAN"),
    PASSPORT("Passport"),
    DRIVING_LICENSE("Driving License"),
    STUDENT_ID("College / Work ID")
}

// Rich UI read models
data class RoomWithOccupancy(
    val room: RoomEntity,
    val activeTenants: List<TenantEntity>
) {
    val occupiedBeds: Int get() = activeTenants.size
    val vacantBeds: Int get() = (room.totalBeds - activeTenants.size).coerceAtLeast(0)
    val isFull: Boolean get() = vacantBeds == 0
    val occupancyFraction: Float
        get() = if (room.totalBeds > 0) (occupiedBeds.toFloat() / room.totalBeds).coerceIn(0f, 1f) else 0f
}

data class TenantWithDetails(
    val tenant: TenantEntity,
    val roomNumber: String,
    val floor: Int,
    val currentMonthRent: RentRecordEntity?,
    val activeMoveOutNotice: MoveOutNoticeEntity? = null
)

data class RentRecordWithDetails(
    val record: RentRecordEntity,
    val tenantName: String,
    val tenantPhone: String,
    val roomNumber: String,
    val bedLabel: String,
    val isTenantActive: Boolean,
    val overdueDays: Int = 0,
    val suggestedLateFee: Int = 0
) {
    val balanceDue: Int get() = (record.amountDue - record.amountPaid).coerceAtLeast(0)
    val rentStatus: RentStatus get() = RentStatus.fromName(record.status)
    val isOverdue: Boolean get() = overdueDays > 0 && rentStatus != RentStatus.PAID && rentStatus != RentStatus.VERIFYING
    val pendingLateFeeDelta: Int
        get() = if (record.lateFeeWaived) 0 else (suggestedLateFee - record.lateFeeApplied).coerceAtLeast(0)
}

data class DashboardSummary(
    val totalRooms: Int = 0,
    val totalBeds: Int = 0,
    val occupiedBeds: Int = 0,
    val vacantBeds: Int = 0,
    val activeTenants: Int = 0,
    val expectedRent: Int = 0,
    val collectedRent: Int = 0,
    val pendingRent: Int = 0,
    val pendingRentCount: Int = 0,
    val overdueRentCount: Int = 0,
    val overdueRentAmount: Int = 0,
    val unappliedLateFeeCount: Int = 0,
    val pendingVerificationCount: Int = 0,
    val upcomingVacanciesCount: Int = 0,
    val unbilledActiveTenantsCount: Int = 0,
    val openIssuesCount: Int = 0,
    val urgentIssuesCount: Int = 0
) {
    val occupancyPercent: Int
        get() = if (totalBeds > 0) ((occupiedBeds * 100f) / totalBeds).toInt().coerceIn(0, 100) else 0

    val collectionPercent: Int
        get() = if (expectedRent > 0) ((collectedRent * 100f) / expectedRent).toInt().coerceIn(0, 100) else 0
}

/**
 * Strictly scoped read model for the logged-in Customer (Tenant).
 */
data class CustomerPortalState(
    val tenant: TenantEntity? = null,
    val room: RoomEntity? = null,
    val currentBillingMonth: String = "",
    val currentMonthRent: RentRecordEntity? = null,
    val rentHistory: List<RentRecordEntity> = emptyList(),
    val myIssues: List<MaintenanceIssueEntity> = emptyList(),
    val moveOutNotice: MoveOutNoticeEntity? = null,
    val totalPaidAllTime: Int = 0,
    val currentPendingBalance: Int = 0
) {
    val openComplaintsCount: Int
        get() = myIssues.count { IssueStatus.fromName(it.status) != IssueStatus.RESOLVED }

    val currentMonthAmountDue: Int
        get() = currentMonthRent?.amountDue ?: (tenant?.monthlyRent ?: 0)

    val currentMonthAmountPaid: Int
        get() = currentMonthRent?.amountPaid ?: 0

    val currentMonthBalance: Int
        get() = (currentMonthAmountDue - currentMonthAmountPaid).coerceAtLeast(0)

    val currentMonthStatus: RentStatus
        get() = currentMonthRent?.let { RentStatus.fromName(it.status) } ?: RentStatus.PENDING

    val isCurrentMonthPaid: Boolean
        get() = currentMonthStatus == RentStatus.PAID

    val isCurrentMonthVerifying: Boolean
        get() = currentMonthStatus == RentStatus.VERIFYING
}
