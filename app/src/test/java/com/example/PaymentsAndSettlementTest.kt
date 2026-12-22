package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.PgBackupManager
import com.example.data.local.PgDatabase
import com.example.data.model.MoveOutNoticeEntity
import com.example.data.model.MoveOutStatus
import com.example.data.model.PAYMENT_MODE_DEPOSIT_DEDUCTION
import com.example.data.model.PaymentMode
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
    fun `recordRentPayment appends delta without duplicating rows and resets on zero`() = runTest {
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
        assertEquals(1, db.pgDao().getPaymentsForRentRecordOnce(recordId).size)

        // Raising total to 12000 inserts a delta row of 7000
        repo.recordRentPayment(rec, 12000, PaymentMode.CASH, "Settled balance")
        rec = db.pgDao().getRentRecordById(recordId)!!
        assertEquals(12000, rec.amountPaid)
        assertEquals(RentStatus.PAID.name, rec.status)
        assertEquals(listOf(5000, 7000), db.pgDao().getPaymentsForRentRecordOnce(recordId).map { it.amount })

        // Saving same total updates note without inserting a zero-amount row
        repo.recordRentPayment(rec, 12000, PaymentMode.CASH, "Updated receipt note")
        assertEquals(2, db.pgDao().getPaymentsForRentRecordOnce(recordId).size)

        // Downward correction keeps payments sum equal to amountPaid
        repo.recordRentPayment(rec, 8000, PaymentMode.UPI, "Corrected entry")
        rec = db.pgDao().getRentRecordById(recordId)!!
        assertEquals(8000, rec.amountPaid)
        assertEquals(RentStatus.PARTIAL.name, rec.status)
        assertEquals(8000, db.pgDao().getTotalPaidForRentRecord(recordId))

        // Setting paid to zero clears all payment rows
        repo.recordRentPayment(rec, 0, PaymentMode.UPI, "Reverted")
        rec = db.pgDao().getRentRecordById(recordId)!!
        assertEquals(0, rec.amountPaid)
        assertEquals(RentStatus.PENDING.name, rec.status)
        assertTrue(db.pgDao().getPaymentsForRentRecordOnce(recordId).isEmpty())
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
}
