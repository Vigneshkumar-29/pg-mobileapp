package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.PgBackupManager
import com.example.data.local.PgDatabase
import com.example.data.model.MoveOutNoticeEntity
import com.example.data.model.MoveOutStatus
import com.example.data.model.PAYMENT_MODE_DEPOSIT_DEDUCTION
import com.example.data.model.PAYMENT_MODE_REVERSAL
import com.example.data.model.PaymentMode
import com.example.data.model.parseReversedPaymentId
import com.example.data.model.stripFlaggedNote
import com.example.data.model.withFlaggedNote
import com.example.data.model.RentRecordEntity
import com.example.data.model.RentStatus
import com.example.data.model.RoomEntity
import com.example.data.model.TenantEntity
import com.example.data.repository.PgRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PaymentsAndSettlementTest {

    private lateinit var context: Context
    private lateinit var db: PgDatabase
    private lateinit var repo: PgRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PgDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = PgRepository(db.pgDao(), isDemoSandbox = false)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun seedRoomAndTenant(
        monthlyRent: Int = 10000,
        securityDeposit: Int = 20000
    ): Pair<Long, TenantEntity> {
        val roomId = repo.saveRoom(
            RoomEntity(
                roomNumber = "101",
                floor = 1,
                totalBeds = 2,
                rentPerBed = monthlyRent,
                securityDeposit = securityDeposit
            )
        )
        val tenantId = repo.saveTenant(
            TenantEntity(
                roomId = roomId,
                bedLabel = "Bed A",
                fullName = "Asha Menon",
                phone = "+91 98450 11223",
                monthlyRent = monthlyRent,
                securityDeposit = securityDeposit,
                checkInDateMillis = java.util.Calendar.getInstance().apply {
                    clear()
                    set(2026, 0, 1, 10, 0)
                }.timeInMillis
            ),
            autoCreateRentForMonth = null
        )
        db.pgDao().deleteRentRecordsForTenant(tenantId)
        return roomId to db.pgDao().getTenantById(tenantId)!!
    }

    @Test
    fun `multiple partial payments store one row each and sum to amountPaid`() = runTest {
        val (roomId, tenant) = seedRoomAndTenant(monthlyRent = 10000)
        val recordId = db.pgDao().insertRentRecord(
            RentRecordEntity(
                tenantId = tenant.id,
                roomId = roomId,
                billingMonth = "2026-10",
                baseRent = 10000,
                amountDue = 10000
            )
        )

        val afterFirst = repo.addPayment(recordId, 4000, PaymentMode.UPI.label, "Part 1")!!
        assertEquals(4000, afterFirst.amountPaid)
        assertEquals(RentStatus.PARTIAL.name, afterFirst.status)

        val afterSecond = repo.addPayment(recordId, 2500, PaymentMode.CASH.label, "Part 2")!!
        assertEquals(6500, afterSecond.amountPaid)
        assertEquals(RentStatus.PARTIAL.name, afterSecond.status)

        val afterThird = repo.addPayment(recordId, 3500, PaymentMode.BANK_TRANSFER.label, "Final")!!
        assertEquals(10000, afterThird.amountPaid)
        assertEquals(RentStatus.PAID.name, afterThird.status)

        val rows = db.pgDao().getPaymentsForRentRecordOnce(recordId)
        assertEquals(3, rows.size)
        assertEquals(listOf(4000, 2500, 3500), rows.map { it.amount })
        assertEquals(10000, db.pgDao().getTotalPaidForRentRecord(recordId))
    }

    @Test
    fun `recordRentPayment is strictly additive and rejects non-positive amounts`() = runTest {
        val (roomId, tenant) = seedRoomAndTenant(monthlyRent = 12000)
        val recordId = db.pgDao().insertRentRecord(
            RentRecordEntity(
                tenantId = tenant.id,
                roomId = roomId,
                billingMonth = "2026-11",
                baseRent = 12000,
                amountDue = 12000
            )
        )

        var rec = db.pgDao().getRentRecordById(recordId)!!
        repo.recordRentPayment(rec, 5000, PaymentMode.UPI, "Advance")
        rec = db.pgDao().getRentRecordById(recordId)!!
        assertEquals(5000, rec.amountPaid)
        assertEquals(RentStatus.PARTIAL.name, rec.status)
        val firstRowId = db.pgDao().getPaymentsForRentRecordOnce(recordId).single().id

        // Entering 7000 adds a NEW payment of 7000 (total becomes 12000) and preserves earlier row
        repo.recordRentPayment(rec, 7000, PaymentMode.CASH, "Balance settled")
        rec = db.pgDao().getRentRecordById(recordId)!!
        assertEquals(12000, rec.amountPaid)
        assertEquals(RentStatus.PAID.name, rec.status)
        val rows = db.pgDao().getPaymentsForRentRecordOnce(recordId)
        assertEquals(2, rows.size)
        assertEquals(firstRowId, rows[0].id)
        assertEquals(listOf(5000, 7000), rows.map { it.amount })

        // Zero or negative amounts are rejected without deleting any payment rows
        var zeroRejected = false
        try {
            repo.recordRentPayment(rec, 0, PaymentMode.UPI, "Invalid zero")
        } catch (_: IllegalArgumentException) {
            zeroRejected = true
        }
        assertTrue(zeroRejected)

        var negativeRejected = false
        try {
            repo.recordRentPayment(rec, -1000, PaymentMode.UPI, "Invalid negative")
        } catch (_: IllegalArgumentException) {
            negativeRejected = true
        }
        assertTrue(negativeRejected)
        assertEquals(2, db.pgDao().getPaymentsForRentRecordOnce(recordId).size)
        assertEquals(12000, db.pgDao().getTotalPaidForRentRecord(recordId))
    }

    @Test
    fun `reversePayment preserves original row appends offsetting entry and blocks double reversal`() = runTest {
        val (roomId, tenant) = seedRoomAndTenant(monthlyRent = 12000)
        val recordId = db.pgDao().insertRentRecord(
            RentRecordEntity(
                tenantId = tenant.id,
                roomId = roomId,
                billingMonth = "2026-11",
                baseRent = 12000,
                amountDue = 12000
            )
        )

        var rec = db.pgDao().getRentRecordById(recordId)!!
        repo.recordRentPayment(rec, 5000, PaymentMode.UPI, "Advance")
        rec = db.pgDao().getRentRecordById(recordId)!!
        repo.recordRentPayment(rec, 7000, PaymentMode.CASH, "Balance")

        val initialRows = db.pgDao().getPaymentsForRentRecordOnce(recordId)
        val firstPayment = initialRows[0]
        val secondPayment = initialRows[1]

        // Reverse second payment -> bill returns to PARTIAL (5000 paid), original rows preserved
        val afterFirstReverse = repo.reversePayment(secondPayment.id, "Duplicate entry").getOrThrow()
        assertEquals(5000, afterFirstReverse.amountPaid)
        assertEquals(RentStatus.PARTIAL.name, afterFirstReverse.status)
        assertEquals(PaymentMode.UPI.label, afterFirstReverse.paymentMode)

        val rowsAfterFirst = db.pgDao().getPaymentsForRentRecordOnce(recordId)
        assertEquals(3, rowsAfterFirst.size)
        assertTrue(rowsAfterFirst.any { it.id == secondPayment.id && it.amount == 7000 })
        val reversalRow = rowsAfterFirst.last()
        assertEquals(-7000, reversalRow.amount)
        assertEquals(PAYMENT_MODE_REVERSAL, reversalRow.paymentMode)
        assertEquals(secondPayment.id, parseReversedPaymentId(reversalRow))
        assertTrue(reversalRow.referenceNote.contains("Duplicate entry"))

        // Double reversal of same original payment fails cleanly
        assertTrue(repo.reversePayment(secondPayment.id).isFailure)
        // Reversing a reversal row fails cleanly
        assertTrue(repo.reversePayment(reversalRow.id).isFailure)
        assertEquals(3, db.pgDao().getPaymentsForRentRecordOnce(recordId).size)

        // Reverse remaining payment -> bill returns to PENDING (0 paid), all 4 rows preserved
        val afterSecondReverse = repo.reversePayment(firstPayment.id).getOrThrow()
        assertEquals(0, afterSecondReverse.amountPaid)
        assertEquals(RentStatus.PENDING.name, afterSecondReverse.status)
        assertEquals(4, db.pgDao().getPaymentsForRentRecordOnce(recordId).size)

        // Negative reversal rows round-trip cleanly through JSON backup v2
        val json = repo.exportBackupJson()
        val parsed = PgBackupManager.parse(json).getOrThrow()
        assertEquals(4, parsed.payments.size)
        assertTrue(parsed.payments.any { it.amount == -7000 && it.paymentMode == PAYMENT_MODE_REVERSAL })
        repo.restoreBackup(parsed)
        assertEquals(0, db.pgDao().getTotalPaidForRentRecord(recordId))
        assertEquals(4, db.pgDao().getPaymentsForRentRecordOnce(recordId).size)
    }

    @Test
    fun `createOrUpdateRentPaymentForTenant appends payment without deleting prior rows`() = runTest {
        val (_, tenant) = seedRoomAndTenant(monthlyRent = 10000)

        repo.createOrUpdateRentPaymentForTenant(tenant, "2026-12", 4000, PaymentMode.UPI, "Part 1")
        repo.createOrUpdateRentPaymentForTenant(tenant, "2026-12", 6000, PaymentMode.CASH, "Part 2")

        val bill = db.pgDao().getRentRecordsForMonthOnce("2026-12").single()
        assertEquals(10000, bill.amountPaid)
        assertEquals(RentStatus.PAID.name, bill.status)
        assertEquals(listOf(4000, 6000), db.pgDao().getPaymentsForRentRecordOnce(bill.id).map { it.amount })

        var rejected = false
        try {
            repo.createOrUpdateRentPaymentForTenant(tenant, "2026-12", 0, PaymentMode.CASH, "Zero")
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test
    fun `adding a payment never overwrites the rent record note`() = runTest {
        val (roomId, tenant) = seedRoomAndTenant(monthlyRent = 10000)
        val recordId = db.pgDao().insertRentRecord(
            RentRecordEntity(
                tenantId = tenant.id,
                roomId = roomId,
                billingMonth = "2026-12",
                baseRent = 10000,
                amountDue = 10000,
                note = "Pro-rated + AC meter 40 units"
            )
        )

        val record = db.pgDao().getRentRecordById(recordId)!!
        repo.recordRentPayment(record, 4000, PaymentMode.UPI, "UPI ref 1234")
        val afterFirst = db.pgDao().getRentRecordById(recordId)!!
        assertEquals("Pro-rated + AC meter 40 units", afterFirst.note)
        assertEquals("UPI ref 1234", db.pgDao().getPaymentsForRentRecordOnce(recordId).last().referenceNote)

        repo.addPayment(recordId, 2000, PaymentMode.CASH.label, "Cash handed to warden")
        val afterSecond = db.pgDao().getRentRecordById(recordId)!!
        assertEquals("Pro-rated + AC meter 40 units", afterSecond.note)
        assertEquals("Cash handed to warden", db.pgDao().getPaymentsForRentRecordOnce(recordId).last().referenceNote)

        repo.createOrUpdateRentPaymentForTenant(tenant, "2026-12", 1000, PaymentMode.BANK_TRANSFER, "NEFT 5678")
        val afterQuick = db.pgDao().getRentRecordById(recordId)!!
        assertEquals("Pro-rated + AC meter 40 units", afterQuick.note)
        assertEquals("NEFT 5678", db.pgDao().getPaymentsForRentRecordOnce(recordId).last().referenceNote)

        // Customer proof approval saves verification note only on payment row, keeping bill note intact
        repo.submitCustomerRentPayment(tenant, "2026-12", PaymentMode.UPI, "UTR5555").getOrThrow()
        repo.approveCustomerRentPayment(db.pgDao().getRentRecordById(recordId)!!)
        val afterApprove = db.pgDao().getRentRecordById(recordId)!!
        assertEquals("Pro-rated + AC meter 40 units", afterApprove.note)
        assertEquals("Verified · UTR5555", db.pgDao().getPaymentsForRentRecordOnce(recordId).last().referenceNote)
    }

    @Test
    fun `payments larger than balance due are rejected without leaving rows or orphan bills`() = runTest {
        val (roomId, tenant) = seedRoomAndTenant(monthlyRent = 10000)
        val recordId = db.pgDao().insertRentRecord(
            RentRecordEntity(
                tenantId = tenant.id,
                roomId = roomId,
                billingMonth = "2026-11",
                baseRent = 10000,
                amountDue = 10000
            )
        )

        repo.addPayment(recordId, 6000, PaymentMode.UPI.label, "Partial")
        val rec = db.pgDao().getRentRecordById(recordId)!!

        // Balance is 4000; attempting to add 4001 fails cleanly
        var addRejected = false
        try {
            repo.recordRentPayment(rec, 4001, PaymentMode.CASH, "Too much")
        } catch (_: IllegalArgumentException) {
            addRejected = true
        }
        assertTrue(addRejected)
        assertEquals(1, db.pgDao().getPaymentsForRentRecordOnce(recordId).size)
        assertEquals(6000, db.pgDao().getRentRecordById(recordId)!!.amountPaid)

        // Attempting to overpay on a brand-new bill rolls back transaction (no orphan bill)
        var quickRejected = false
        try {
            repo.createOrUpdateRentPaymentForTenant(tenant, "2026-12", 10500, PaymentMode.UPI, "Overpay")
        } catch (_: IllegalArgumentException) {
            quickRejected = true
        }
        assertTrue(quickRejected)
        assertTrue(db.pgDao().getRentRecordsForMonthOnce("2026-12").isEmpty())
    }

    @Test
    fun `reversing a deposit deduction payment is blocked`() = runTest {
        val (roomId, tenant) = seedRoomAndTenant(monthlyRent = 10000, securityDeposit = 15000)
        val billId = db.pgDao().insertRentRecord(
            RentRecordEntity(
                tenantId = tenant.id,
                roomId = roomId,
                billingMonth = "2026-11",
                baseRent = 10000,
                amountDue = 10000,
                status = RentStatus.PENDING.name
            )
        )
        val noticeId = repo.submitMoveOutNotice(
            tenant = tenant,
            roomNumber = "101",
            plannedVacateDateMillis = System.currentTimeMillis() + 86_400_000L * 10,
            reason = "Moving out"
        ).getOrThrow()
        val notice = repo.moveOutNotices.first().first { it.id == noticeId }
        repo.settleMoveOutAndVacate(notice, pendingRentDeducted = 10000, otherDeductions = 0, deductionNote = "Settled")

        val depositPayment = db.pgDao().getPaymentsForRentRecordOnce(billId).single()
        assertEquals(PAYMENT_MODE_DEPOSIT_DEDUCTION, depositPayment.paymentMode)

        val result = repo.reversePayment(depositPayment.id, "Attempted reversal")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertEquals(1, db.pgDao().getPaymentsForRentRecordOnce(billId).size)
        assertEquals(10000, db.pgDao().getRentRecordById(billId)!!.amountPaid)
        assertEquals(RentStatus.PAID.name, db.pgDao().getRentRecordById(billId)!!.status)
    }

    @Test
    fun `approving customer payment inserts payment row and updates bill from payments`() = runTest {
        val (roomId, tenant) = seedRoomAndTenant(monthlyRent = 9000)
        val recordId = db.pgDao().insertRentRecord(
            RentRecordEntity(
                tenantId = tenant.id,
                roomId = roomId,
                billingMonth = "2026-12",
                baseRent = 9000,
                amountDue = 9000
            )
        )
        // Simulate an earlier partial payment of 3000
        repo.addPayment(recordId, 3000, PaymentMode.CASH.label, "Cash token")

        val submitResult = repo.submitCustomerRentPayment(
            tenant = tenant,
            billingMonth = "2026-12",
            paymentMode = PaymentMode.UPI,
            referenceNote = "UTR998877"
        )
        assertTrue(submitResult.isSuccess)

        val verifyingRecord = db.pgDao().getRentRecordById(recordId)!!
        assertEquals(6000, verifyingRecord.submittedAmount)
        assertEquals(RentStatus.VERIFYING.name, verifyingRecord.status)

        repo.approveCustomerRentPayment(verifyingRecord)

        val paidRecord = db.pgDao().getRentRecordById(recordId)!!
        assertEquals(9000, paidRecord.amountPaid)
        assertEquals(RentStatus.PAID.name, paidRecord.status)

        val payments = db.pgDao().getPaymentsForRentRecordOnce(recordId)
        assertEquals(2, payments.size)
        assertEquals(listOf(3000, 6000), payments.map { it.amount })
        assertTrue(payments[1].referenceNote.contains("UTR998877"))
    }

    @Test
    fun `move-out settlement records deposit deduction payments oldest-first against unpaid bills`() = runTest {
        val (roomId, tenant) = seedRoomAndTenant(monthlyRent = 10000, securityDeposit = 25000)

        val octBillId = db.pgDao().insertRentRecord(
            RentRecordEntity(
                tenantId = tenant.id,
                roomId = roomId,
                billingMonth = "2026-10",
                baseRent = 10000,
                amountDue = 10000,
                status = RentStatus.PENDING.name
            )
        )
        val novBillId = db.pgDao().insertRentRecord(
            RentRecordEntity(
                tenantId = tenant.id,
                roomId = roomId,
                billingMonth = "2026-11",
                baseRent = 10000,
                amountDue = 10000,
                status = RentStatus.PENDING.name
            )
        )
        val decBillId = db.pgDao().insertRentRecord(
            RentRecordEntity(
                tenantId = tenant.id,
                roomId = roomId,
                billingMonth = "2026-12",
                baseRent = 10000,
                amountDue = 10000,
                status = RentStatus.PENDING.name
            )
        )
        // Tenant already paid 4000 toward Oct bill -> Oct balance = 6000
        repo.addPayment(octBillId, 4000, PaymentMode.UPI.label, "Oct partial")

        val noticeId = repo.submitMoveOutNotice(
            tenant = tenant,
            roomNumber = "101",
            plannedVacateDateMillis = System.currentTimeMillis() + 86_400_000L * 15,
            reason = "Job relocation"
        ).getOrThrow()
        val notice = repo.moveOutNotices.first().first { it.id == noticeId }
        // Total unpaid = 6000 (Oct) + 10000 (Nov) + 10000 (Dec) = 26000
        assertEquals(26000, notice.pendingRentDeducted)

        // Deduct 18000 for rent + 2000 cleaning from 25000 deposit -> refund 5000
        // Allocation oldest-first: Oct gets 6000 (PAID), Nov gets 10000 (PAID), Dec gets 2000 (PARTIAL)
        repo.settleMoveOutAndVacate(
            notice = notice,
            pendingRentDeducted = 18000,
            otherDeductions = 2000,
            deductionNote = "Rent adjustment & deep cleaning"
        )

        val octAfter = db.pgDao().getRentRecordById(octBillId)!!
        val novAfter = db.pgDao().getRentRecordById(novBillId)!!
        val decAfter = db.pgDao().getRentRecordById(decBillId)!!

        assertEquals(10000, octAfter.amountPaid)
        assertEquals(RentStatus.PAID.name, octAfter.status)
        assertEquals(10000, novAfter.amountPaid)
        assertEquals(RentStatus.PAID.name, novAfter.status)
        assertEquals(2000, decAfter.amountPaid)
        assertEquals(RentStatus.PARTIAL.name, decAfter.status)

        val octPayments = db.pgDao().getPaymentsForRentRecordOnce(octBillId)
        assertEquals(2, octPayments.size)
        assertEquals(6000, octPayments[1].amount)
        assertEquals(PAYMENT_MODE_DEPOSIT_DEDUCTION, octPayments[1].paymentMode)

        val novPayments = db.pgDao().getPaymentsForRentRecordOnce(novBillId)
        assertEquals(1, novPayments.size)
        assertEquals(10000, novPayments[0].amount)
        assertEquals(PAYMENT_MODE_DEPOSIT_DEDUCTION, novPayments[0].paymentMode)

        val decPayments = db.pgDao().getPaymentsForRentRecordOnce(decBillId)
        assertEquals(1, decPayments.size)
        assertEquals(2000, decPayments[0].amount)
        assertEquals(PAYMENT_MODE_DEPOSIT_DEDUCTION, decPayments[0].paymentMode)

        val settledNotice = repo.moveOutNotices.first().first { it.id == noticeId }
        assertEquals(MoveOutStatus.SETTLED.name, settledNotice.status)
        assertEquals(5000, settledNotice.netRefundAmount)

        val vacatedTenant = db.pgDao().getTenantById(tenant.id)!!
        assertFalse(vacatedTenant.isActive)
    }

    @Test
    fun `move-out settlement caps rent plus other deductions at deposit and keeps remaining rent unpaid`() = runTest {
        val (roomId, tenant) = seedRoomAndTenant(monthlyRent = 12000, securityDeposit = 20000)

        val octBillId = db.pgDao().insertRentRecord(
            RentRecordEntity(
                tenantId = tenant.id,
                roomId = roomId,
                billingMonth = "2026-10",
                baseRent = 12000,
                amountDue = 12000,
                status = RentStatus.PENDING.name
            )
        )
        val novBillId = db.pgDao().insertRentRecord(
            RentRecordEntity(
                tenantId = tenant.id,
                roomId = roomId,
                billingMonth = "2026-11",
                baseRent = 12000,
                amountDue = 12000,
                status = RentStatus.PENDING.name
            )
        )

        val noticeId = repo.submitMoveOutNotice(
            tenant = tenant,
            roomNumber = "101",
            plannedVacateDateMillis = System.currentTimeMillis() + 86_400_000L * 10,
            reason = "Moving out"
        ).getOrThrow()
        val notice = repo.moveOutNotices.first().first { it.id == noticeId }
        assertEquals(24000, notice.pendingRentDeducted)

        // Caller tries to deduct full 24000 rent + 5000 other against a 20000 deposit
        // Cap must restrict other=5000, rent=15000 (sum=20000), netRefund=0, remaining unpaid rent=9000
        repo.settleMoveOutAndVacate(
            notice = notice,
            pendingRentDeducted = 24000,
            otherDeductions = 5000,
            deductionNote = "Deposit exhausted"
        )

        val octAfter = db.pgDao().getRentRecordById(octBillId)!!
        val novAfter = db.pgDao().getRentRecordById(novBillId)!!
        assertEquals(12000, octAfter.amountPaid)
        assertEquals(RentStatus.PAID.name, octAfter.status)
        assertEquals(3000, novAfter.amountPaid)
        assertEquals(RentStatus.PARTIAL.name, novAfter.status)
        assertEquals(9000, novAfter.amountDue - novAfter.amountPaid)

        val settledNotice = repo.moveOutNotices.first().first { it.id == noticeId }
        assertEquals(MoveOutStatus.SETTLED.name, settledNotice.status)
        assertEquals(15000, settledNotice.pendingRentDeducted)
        assertEquals(5000, settledNotice.otherDeductions)
        assertEquals(0, settledNotice.netRefundAmount)
        assertFalse(db.pgDao().getTenantById(tenant.id)!!.isActive)
    }

    @Test
    fun `deleting rent record or tenant deletes linked payments`() = runTest {
        val (roomId, tenant) = seedRoomAndTenant(monthlyRent = 8000)
        val bill1Id = db.pgDao().insertRentRecord(
            RentRecordEntity(tenantId = tenant.id, roomId = roomId, billingMonth = "2026-11", baseRent = 8000, amountDue = 8000)
        )
        val bill2Id = db.pgDao().insertRentRecord(
            RentRecordEntity(tenantId = tenant.id, roomId = roomId, billingMonth = "2026-12", baseRent = 8000, amountDue = 8000)
        )
        repo.addPayment(bill1Id, 3000, PaymentMode.UPI.label, "B1")
        repo.addPayment(bill2Id, 4000, PaymentMode.CASH.label, "B2")

        repo.deleteRentRecord(db.pgDao().getRentRecordById(bill1Id)!!)
        assertTrue(db.pgDao().getPaymentsForRentRecordOnce(bill1Id).isEmpty())
        assertEquals(1, db.pgDao().getPaymentsForRentRecordOnce(bill2Id).size)

        repo.deleteTenant(tenant)
        assertTrue(db.pgDao().getAllPaymentsOnce().isEmpty())
        assertTrue(db.pgDao().getAllRentRecordsOnce().isEmpty())
    }

    @Test
    fun `backup v2 preserves payments and legacy v1 backup synthesizes payment rows`() = runTest {
        val (roomId, tenant) = seedRoomAndTenant(monthlyRent = 10000)
        val billId = db.pgDao().insertRentRecord(
            RentRecordEntity(tenantId = tenant.id, roomId = roomId, billingMonth = "2026-12", baseRent = 10000, amountDue = 10000)
        )
        repo.addPayment(billId, 4000, PaymentMode.UPI.label, "Part 1")
        repo.addPayment(billId, 6000, PaymentMode.BANK_TRANSFER.label, "Part 2")

        val json = repo.exportBackupJson()
        val parsed = PgBackupManager.parse(json).getOrThrow()
        assertEquals(PgBackupManager.SCHEMA_VERSION, parsed.schemaVersion)
        assertEquals(2, parsed.payments.size)
        assertEquals(listOf(4000, 6000), parsed.payments.map { it.amount })

        // Clear and restore v2 bundle
        repo.deleteTenant(tenant)
        assertTrue(db.pgDao().getAllPaymentsOnce().isEmpty())
        repo.restoreBackup(parsed)
        assertEquals(2, db.pgDao().getAllPaymentsOnce().size)
        assertEquals(10000, db.pgDao().getTotalPaidForRentRecord(billId))

        // Legacy v1 JSON without "payments" array synthesizes rows from amountPaid > 0
        val legacyJson = """
            {
              "app": "NestPG",
              "schemaVersion": 1,
              "exportedAtMillis": 1000,
              "profile": { "propertyName": "Legacy PG" },
              "rooms": [
                { "id": 1, "roomNumber": "101", "floor": 1, "totalBeds": 1, "rentPerBed": 9000, "securityDeposit": 15000 }
              ],
              "tenants": [
                { "id": 10, "roomId": 1, "bedLabel": "Bed A", "fullName": "Kiran", "phone": "9999988888", "monthlyRent": 9000, "securityDeposit": 15000 }
              ],
              "rentRecords": [
                { "id": 100, "tenantId": 10, "roomId": 1, "billingMonth": "2026-10", "amountDue": 9000, "amountPaid": 5500, "status": "PARTIAL", "paymentMode": "Cash", "paidDateMillis": 5000, "note": "Token" },
                { "id": 101, "tenantId": 10, "roomId": 1, "billingMonth": "2026-11", "amountDue": 9000, "amountPaid": 0, "status": "PENDING" }
              ],
              "moveOutNotices": [],
              "issues": []
            }
        """.trimIndent()
        val legacyBundle = PgBackupManager.parse(legacyJson).getOrThrow()
        assertEquals(1, legacyBundle.payments.size)
        assertEquals(100L, legacyBundle.payments[0].rentRecordId)
        assertEquals(5500, legacyBundle.payments[0].amount)
        assertEquals("Cash", legacyBundle.payments[0].paymentMode)

        repo.restoreBackup(legacyBundle)
        assertEquals(5500, db.pgDao().getTotalPaidForRentRecord(100L))
        assertEquals(0, db.pgDao().getTotalPaidForRentRecord(101L))
    }

    @Test
    fun `sample pg data seeds matching payment rows for every paid rent record`() = runTest {
        repo.loadSamplePgData("2026-12")
        val records = db.pgDao().getAllRentRecordsOnce()
        val payments = db.pgDao().getAllPaymentsOnce()

        val paidRecords = records.filter { it.amountPaid > 0 }
        assertEquals(3, paidRecords.size)
        assertEquals(3, payments.size)
        for (rec in paidRecords) {
            assertEquals(rec.amountPaid, db.pgDao().getTotalPaidForRentRecord(rec.id))
        }
    }

    @Test
    fun `updateRentBillBreakdown and waiveLateFee derive status from payments table`() = runTest {
        val (roomId, tenant) = seedRoomAndTenant(monthlyRent = 10000)
        val recordId = db.pgDao().insertRentRecord(
            RentRecordEntity(
                tenantId = tenant.id,
                roomId = roomId,
                billingMonth = "2026-12",
                baseRent = 10000,
                lateFeeApplied = 500,
                amountDue = 10500,
                status = RentStatus.PARTIAL.name
            )
        )
        // Pay 10000 directly into payments table
        repo.addPayment(recordId, 10000, PaymentMode.UPI.label, "Rent only")

        // Waiving the 500 late fee should transition the bill to PAID using payments sum (10000 >= 10000)
        val staleRecord = db.pgDao().getRentRecordById(recordId)!!.copy(amountPaid = 0)
        repo.waiveLateFee(staleRecord)
        val afterWaive = db.pgDao().getRentRecordById(recordId)!!
        assertEquals(10000, afterWaive.amountPaid)
        assertEquals(RentStatus.PAID.name, afterWaive.status)

        // Adding 1000 electricity charge should transition back to PARTIAL
        repo.updateRentBillBreakdown(afterWaive.copy(amountPaid = 0), 10000, 1000, 0, "Added meter charge")
        val afterBreakdown = db.pgDao().getRentRecordById(recordId)!!
        assertEquals(11000, afterBreakdown.amountDue)
        assertEquals(10000, afterBreakdown.amountPaid)
        assertEquals(RentStatus.PARTIAL.name, afterBreakdown.status)
    }

    @Test
    fun `flagged payment note is stripped on approve and direct pay while other bill notes remain`() = runTest {
        assertEquals(
            "Pro-rated: 15/30 days | AC meter 40",
            stripFlaggedNote("Pro-rated: 15/30 days | Payment flagged: UTR mismatch | AC meter 40")
        )
        assertEquals("", stripFlaggedNote("Payment flagged: Screenshot unclear"))
        assertEquals(
            "Pro-rated: 15/30 days | Payment flagged: Wrong UTR",
            withFlaggedNote("Pro-rated: 15/30 days | Payment flagged: Old reason", "Wrong UTR")
        )

        val (roomId, tenant) = seedRoomAndTenant(monthlyRent = 10000)

        // Case 1: Bill with existing note -> customer submits -> owner flags -> customer resubmits -> owner approves
        val approvedBillId = db.pgDao().insertRentRecord(
            RentRecordEntity(
                tenantId = tenant.id,
                roomId = roomId,
                billingMonth = "2026-11",
                baseRent = 10000,
                amountDue = 10000,
                note = "Pro-rated: 15/30 days | AC meter 40"
            )
        )
        repo.submitCustomerRentPayment(tenant, "2026-11", PaymentMode.UPI, "UTR111").getOrThrow()
        repo.rejectCustomerRentPayment(db.pgDao().getRentRecordById(approvedBillId)!!, "UTR mismatch")
        val flagged = db.pgDao().getRentRecordById(approvedBillId)!!
        assertTrue(flagged.note.contains("Payment flagged: UTR mismatch"))
        assertTrue(flagged.note.contains("Pro-rated: 15/30 days"))
        assertTrue(flagged.note.contains("AC meter 40"))

        repo.submitCustomerRentPayment(tenant, "2026-11", PaymentMode.UPI, "UTR222").getOrThrow()
        repo.approveCustomerRentPayment(db.pgDao().getRentRecordById(approvedBillId)!!)
        val afterApprove = db.pgDao().getRentRecordById(approvedBillId)!!
        assertEquals(RentStatus.PAID.name, afterApprove.status)
        assertEquals("Pro-rated: 15/30 days | AC meter 40", afterApprove.note)
        assertFalse(afterApprove.note.contains("Payment flagged:", ignoreCase = true))

        // Case 2: Flagged bill paid directly by owner (partial payment also clears the flag note)
        val directBillId = db.pgDao().insertRentRecord(
            RentRecordEntity(
                tenantId = tenant.id,
                roomId = roomId,
                billingMonth = "2026-12",
                baseRent = 10000,
                amountDue = 10000,
                note = "Payment flagged: Amount short"
            )
        )
        repo.recordRentPayment(db.pgDao().getRentRecordById(directBillId)!!, 4000, PaymentMode.CASH, "Partial cash")
        val afterDirect = db.pgDao().getRentRecordById(directBillId)!!
        assertEquals(RentStatus.PARTIAL.name, afterDirect.status)
        assertEquals("", afterDirect.note)
        assertEquals("Partial cash", db.pgDao().getPaymentsForRentRecordOnce(directBillId).single().referenceNote)
    }
}
