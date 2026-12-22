package com.example.data.backup

import com.example.data.model.LateFeeType
import com.example.data.model.MaintenanceIssueEntity
import com.example.data.model.MoveOutNoticeEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.PgProfileEntity
import com.example.data.model.RentRecordEntity
import com.example.data.model.RoomEntity
import com.example.data.model.TenantEntity
import com.example.data.model.ThemeMode
import com.example.data.security.OwnerPinHasher
import org.json.JSONArray
import org.json.JSONObject

data class PgBackupBundle(
    val exportedAtMillis: Long,
    val schemaVersion: Int,
    val profile: PgProfileEntity,
    val rooms: List<RoomEntity>,
    val tenants: List<TenantEntity>,
    val rentRecords: List<RentRecordEntity>,
    val moveOutNotices: List<MoveOutNoticeEntity>,
    val issues: List<MaintenanceIssueEntity>,
    val payments: List<PaymentEntity> = emptyList()
) {
    val summaryLabel: String
        get() = "${rooms.size} rooms, ${tenants.size} tenants, ${rentRecords.size} bills, ${payments.size} payments, ${moveOutNotices.size} notices, ${issues.size} issues"
}

object PgBackupManager {

    private const val APP_TAG = "NestPG"
    const val SCHEMA_VERSION = 2

    fun serialize(bundle: PgBackupBundle): String {
        val root = JSONObject().apply {
            put("app", APP_TAG)
            put("schemaVersion", SCHEMA_VERSION)
            put("exportedAtMillis", bundle.exportedAtMillis)
            put("profile", profileToJson(bundle.profile))
            put("rooms", JSONArray().apply { bundle.rooms.forEach { put(roomToJson(it)) } })
            put("tenants", JSONArray().apply { bundle.tenants.forEach { put(tenantToJson(it)) } })
            put("rentRecords", JSONArray().apply { bundle.rentRecords.forEach { put(rentToJson(it)) } })
            put("payments", JSONArray().apply { bundle.payments.forEach { put(paymentToJson(it)) } })
            put("moveOutNotices", JSONArray().apply { bundle.moveOutNotices.forEach { put(moveOutToJson(it)) } })
            put("issues", JSONArray().apply { bundle.issues.forEach { put(issueToJson(it)) } })
        }
        return root.toString(2)
    }

    fun parse(rawJson: String): Result<PgBackupBundle> {
        return runCatching {
            val root = JSONObject(rawJson)
            val app = root.optString("app")
            if (app != APP_TAG) {
                throw IllegalArgumentException("This file is not a valid NestPG backup.")
            }
            val schemaVersion = root.optInt("schemaVersion", 0)
            if (schemaVersion <= 0 || schemaVersion > SCHEMA_VERSION) {
                throw IllegalArgumentException("Unsupported backup version ($schemaVersion).")
            }

            val profileObj = root.optJSONObject("profile") ?: JSONObject()
            val profile = jsonToProfile(profileObj)

            val rooms = parseArray(root.optJSONArray("rooms"), ::jsonToRoom)
            val tenants = parseArray(root.optJSONArray("tenants"), ::jsonToTenant)
            val rentRecords = parseArray(root.optJSONArray("rentRecords"), ::jsonToRent)
            val paymentsArray = root.optJSONArray("payments")
            val payments = if (paymentsArray != null) {
                parseArray(paymentsArray, ::jsonToPayment)
            } else {
                // Legacy v1 backup without a payments array: synthesize one row per paid/partial bill
                rentRecords.filter { it.amountPaid > 0 }.map { rec ->
                    PaymentEntity(
                        rentRecordId = rec.id,
                        tenantId = rec.tenantId,
                        amount = rec.amountPaid,
                        paymentMode = rec.paymentMode.ifBlank { "Migrated Payment" },
                        paidAtMillis = rec.paidDateMillis ?: 0L,
                        referenceNote = rec.note.ifBlank { "Migrated from rent record" }
                    )
                }
            }
            val moveOutNotices = parseArray(root.optJSONArray("moveOutNotices"), ::jsonToMoveOut)
            val issues = parseArray(root.optJSONArray("issues"), ::jsonToIssue)

            PgBackupBundle(
                exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis()),
                schemaVersion = schemaVersion,
                profile = profile,
                rooms = rooms,
                tenants = tenants,
                rentRecords = rentRecords,
                moveOutNotices = moveOutNotices,
                issues = issues,
                payments = payments
            )
        }
    }

    private fun <T> parseArray(array: JSONArray?, mapper: (JSONObject) -> T): List<T> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                add(mapper(obj))
            }
        }
    }

    private fun profileToJson(p: PgProfileEntity) = JSONObject().apply {
        put("propertyName", p.propertyName)
        put("address", p.address)
        put("managerName", p.managerName)
        put("managerPhone", p.managerPhone)
        put("currencySymbol", "₹")
        put("rentDueDay", p.rentDueDay)
        val safePin = when {
            OwnerPinHasher.isHashedPin(p.ownerPin) -> p.ownerPin
            OwnerPinHasher.isLegacyPlaintextPin(p.ownerPin) -> OwnerPinHasher.hashPin(p.ownerPin)
            else -> ""
        }
        put("ownerPin", safePin)
        put("upiId", p.upiId)
        put("lateFeeEnabled", p.lateFeeEnabled)
        put("lateFeeGraceDays", p.lateFeeGraceDays)
        put("lateFeeType", p.lateFeeType)
        put("lateFeeAmount", p.lateFeeAmount)
        put("themeMode", p.themeMode)
    }

    private fun jsonToProfile(o: JSONObject): PgProfileEntity {
        val rawPin = o.optString("ownerPin", "").trim()
        val safePin = when {
            OwnerPinHasher.isHashedPin(rawPin) -> rawPin
            OwnerPinHasher.isLegacyPlaintextPin(rawPin) -> OwnerPinHasher.hashPin(rawPin)
            else -> ""
        }
        return PgProfileEntity(
            id = 1,
            propertyName = o.optString("propertyName", "My PG Residence"),
            address = o.optString("address", ""),
            managerName = o.optString("managerName", ""),
            managerPhone = o.optString("managerPhone", ""),
            currencySymbol = "₹",
            rentDueDay = o.optInt("rentDueDay", 5).coerceIn(1, 28),
            ownerPin = safePin,
            upiId = o.optString("upiId", ""),
            lateFeeEnabled = o.optBoolean("lateFeeEnabled", false),
            lateFeeGraceDays = o.optInt("lateFeeGraceDays", 3).coerceIn(0, 30),
            lateFeeType = LateFeeType.fromName(o.optString("lateFeeType", LateFeeType.FLAT.name)).name,
            lateFeeAmount = o.optInt("lateFeeAmount", 100).coerceAtLeast(0),
            themeMode = ThemeMode.fromName(o.optString("themeMode", ThemeMode.SYSTEM.name)).name
        )
    }

    private fun roomToJson(r: RoomEntity) = JSONObject().apply {
        put("id", r.id)
        put("roomNumber", r.roomNumber)
        put("floor", r.floor)
        put("totalBeds", r.totalBeds)
        put("rentPerBed", r.rentPerBed)
        put("securityDeposit", r.securityDeposit)
        put("hasAc", r.hasAc)
        put("hasAttachedBath", r.hasAttachedBath)
        put("notes", r.notes)
        put("createdAt", r.createdAt)
    }

    private fun jsonToRoom(o: JSONObject) = RoomEntity(
        id = o.optLong("id", 0L),
        roomNumber = o.optString("roomNumber", ""),
        floor = o.optInt("floor", 1),
        totalBeds = o.optInt("totalBeds", 1).coerceAtLeast(1),
        rentPerBed = o.optInt("rentPerBed", 0).coerceAtLeast(0),
        securityDeposit = o.optInt("securityDeposit", 0).coerceAtLeast(0),
        hasAc = o.optBoolean("hasAc", false),
        hasAttachedBath = o.optBoolean("hasAttachedBath", true),
        notes = o.optString("notes", ""),
        createdAt = o.optLong("createdAt", System.currentTimeMillis())
    )

    private fun tenantToJson(t: TenantEntity) = JSONObject().apply {
        put("id", t.id)
        put("roomId", t.roomId)
        put("bedLabel", t.bedLabel)
        put("fullName", t.fullName)
        put("phone", t.phone)
        put("emergencyContact", t.emergencyContact)
        put("idProofType", t.idProofType)
        put("idProofNumber", t.idProofNumber)
        put("monthlyRent", t.monthlyRent)
        put("securityDeposit", t.securityDeposit)
        put("checkInDateMillis", t.checkInDateMillis)
        if (t.checkOutDateMillis != null) put("checkOutDateMillis", t.checkOutDateMillis) else put("checkOutDateMillis", JSONObject.NULL)
        put("isActive", t.isActive)
        put("notes", t.notes)
    }

    private fun jsonToTenant(o: JSONObject) = TenantEntity(
        id = o.optLong("id", 0L),
        roomId = o.optLong("roomId", 0L),
        bedLabel = o.optString("bedLabel", "Bed A"),
        fullName = o.optString("fullName", ""),
        phone = o.optString("phone", ""),
        emergencyContact = o.optString("emergencyContact", ""),
        idProofType = o.optString("idProofType", "Aadhaar"),
        idProofNumber = o.optString("idProofNumber", ""),
        monthlyRent = o.optInt("monthlyRent", 0).coerceAtLeast(0),
        securityDeposit = o.optInt("securityDeposit", 0).coerceAtLeast(0),
        checkInDateMillis = o.optLong("checkInDateMillis", System.currentTimeMillis()),
        checkOutDateMillis = if (o.isNull("checkOutDateMillis")) null else o.optLong("checkOutDateMillis"),
        isActive = o.optBoolean("isActive", true),
        notes = o.optString("notes", "")
    )

    private fun rentToJson(r: RentRecordEntity) = JSONObject().apply {
        put("id", r.id)
        put("tenantId", r.tenantId)
        put("roomId", r.roomId)
        put("billingMonth", r.billingMonth)
        put("baseRent", r.baseRent)
        put("electricityCharge", r.electricityCharge)
        put("extraAdjustment", r.extraAdjustment)
        put("lateFeeApplied", r.lateFeeApplied)
        put("lateFeeWaived", r.lateFeeWaived)
        put("amountDue", r.amountDue)
        put("amountPaid", r.amountPaid)
        put("status", r.status)
        put("paymentMode", r.paymentMode)
        if (r.paidDateMillis != null) put("paidDateMillis", r.paidDateMillis) else put("paidDateMillis", JSONObject.NULL)
        put("note", r.note)
        put("submittedAmount", r.submittedAmount)
        put("submittedMode", r.submittedMode)
        put("submittedRef", r.submittedRef)
        if (r.submittedAtMillis != null) put("submittedAtMillis", r.submittedAtMillis) else put("submittedAtMillis", JSONObject.NULL)
    }

    private fun jsonToRent(o: JSONObject) = RentRecordEntity(
        id = o.optLong("id", 0L),
        tenantId = o.optLong("tenantId", 0L),
        roomId = o.optLong("roomId", 0L),
        billingMonth = o.optString("billingMonth", ""),
        baseRent = o.optInt("baseRent", 0),
        electricityCharge = o.optInt("electricityCharge", 0),
        extraAdjustment = o.optInt("extraAdjustment", 0),
        lateFeeApplied = o.optInt("lateFeeApplied", 0).coerceAtLeast(0),
        lateFeeWaived = o.optBoolean("lateFeeWaived", false),
        amountDue = o.optInt("amountDue", 0).coerceAtLeast(0),
        amountPaid = o.optInt("amountPaid", 0).coerceAtLeast(0),
        status = o.optString("status", "PENDING"),
        paymentMode = o.optString("paymentMode", ""),
        paidDateMillis = if (o.isNull("paidDateMillis")) null else o.optLong("paidDateMillis"),
        note = o.optString("note", ""),
        submittedAmount = o.optInt("submittedAmount", 0).coerceAtLeast(0),
        submittedMode = o.optString("submittedMode", ""),
        submittedRef = o.optString("submittedRef", ""),
        submittedAtMillis = if (o.isNull("submittedAtMillis")) null else o.optLong("submittedAtMillis")
    )

    private fun paymentToJson(p: PaymentEntity) = JSONObject().apply {
        put("id", p.id)
        put("rentRecordId", p.rentRecordId)
        put("tenantId", p.tenantId)
        put("amount", p.amount)
        put("paymentMode", p.paymentMode)
        put("paidAtMillis", p.paidAtMillis)
        put("referenceNote", p.referenceNote)
    }

    private fun jsonToPayment(o: JSONObject) = PaymentEntity(
        id = o.optLong("id", 0L),
        rentRecordId = o.optLong("rentRecordId", 0L),
        tenantId = o.optLong("tenantId", 0L),
        amount = o.optInt("amount", 0).coerceAtLeast(0),
        paymentMode = o.optString("paymentMode", "Migrated Payment"),
        paidAtMillis = o.optLong("paidAtMillis", 0L),
        referenceNote = o.optString("referenceNote", "")
    )

    private fun moveOutToJson(m: MoveOutNoticeEntity) = JSONObject().apply {
        put("id", m.id)
        put("tenantId", m.tenantId)
        put("roomId", m.roomId)
        put("tenantName", m.tenantName)
        put("roomNumberLabel", m.roomNumberLabel)
        put("noticeDateMillis", m.noticeDateMillis)
        put("plannedVacateDateMillis", m.plannedVacateDateMillis)
        put("reason", m.reason)
        put("status", m.status)
        put("depositHeld", m.depositHeld)
        put("pendingRentDeducted", m.pendingRentDeducted)
        put("otherDeductions", m.otherDeductions)
        put("deductionNote", m.deductionNote)
        put("netRefundAmount", m.netRefundAmount)
        if (m.settledAtMillis != null) put("settledAtMillis", m.settledAtMillis) else put("settledAtMillis", JSONObject.NULL)
    }

    private fun jsonToMoveOut(o: JSONObject) = MoveOutNoticeEntity(
        id = o.optLong("id", 0L),
        tenantId = o.optLong("tenantId", 0L),
        roomId = o.optLong("roomId", 0L),
        tenantName = o.optString("tenantName", ""),
        roomNumberLabel = o.optString("roomNumberLabel", ""),
        noticeDateMillis = o.optLong("noticeDateMillis", System.currentTimeMillis()),
        plannedVacateDateMillis = o.optLong("plannedVacateDateMillis", System.currentTimeMillis()),
        reason = o.optString("reason", ""),
        status = o.optString("status", "REQUESTED"),
        depositHeld = o.optInt("depositHeld", 0).coerceAtLeast(0),
        pendingRentDeducted = o.optInt("pendingRentDeducted", 0).coerceAtLeast(0),
        otherDeductions = o.optInt("otherDeductions", 0).coerceAtLeast(0),
        deductionNote = o.optString("deductionNote", ""),
        netRefundAmount = o.optInt("netRefundAmount", 0).coerceAtLeast(0),
        settledAtMillis = if (o.isNull("settledAtMillis")) null else o.optLong("settledAtMillis")
    )

    private fun issueToJson(i: MaintenanceIssueEntity) = JSONObject().apply {
        put("id", i.id)
        if (i.roomId != null) put("roomId", i.roomId) else put("roomId", JSONObject.NULL)
        put("roomNumberLabel", i.roomNumberLabel)
        put("title", i.title)
        put("category", i.category)
        put("priority", i.priority)
        put("status", i.status)
        put("description", i.description)
        if (i.raisedByTenantId != null) put("raisedByTenantId", i.raisedByTenantId) else put("raisedByTenantId", JSONObject.NULL)
        put("raisedByName", i.raisedByName)
        put("createdAtMillis", i.createdAtMillis)
        if (i.resolvedAtMillis != null) put("resolvedAtMillis", i.resolvedAtMillis) else put("resolvedAtMillis", JSONObject.NULL)
    }

    private fun jsonToIssue(o: JSONObject) = MaintenanceIssueEntity(
        id = o.optLong("id", 0L),
        roomId = if (o.isNull("roomId")) null else o.optLong("roomId"),
        roomNumberLabel = o.optString("roomNumberLabel", "Common Area"),
        title = o.optString("title", ""),
        category = o.optString("category", "Plumbing"),
        priority = o.optString("priority", "MEDIUM"),
        status = o.optString("status", "OPEN"),
        description = o.optString("description", ""),
        raisedByTenantId = if (o.isNull("raisedByTenantId")) null else o.optLong("raisedByTenantId"),
        raisedByName = o.optString("raisedByName", ""),
        createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
        resolvedAtMillis = if (o.isNull("resolvedAtMillis")) null else o.optLong("resolvedAtMillis")
    )
}
