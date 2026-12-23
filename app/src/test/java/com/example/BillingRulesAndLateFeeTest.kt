package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.PgBackupManager
import com.example.data.local.PgDatabase
import com.example.data.model.LateFeeType
import com.example.data.model.PaymentMode
import com.example.data.model.PgProfileEntity
import com.example.data.model.RentRecordWithDetails
import com.example.data.model.RentStatus
import com.example.data.model.RoomEntity
import com.example.data.model.TenantEntity
import com.example.data.repository.PgRepository
import com.example.ui.util.BillingMonthUtil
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
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BillingRulesAndLateFeeTest {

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

    private fun dateMillis(year: Int, monthOneBased: Int, day: Int): Long {
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthOneBased - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 10)
        }.timeInMillis
    }

    private suspend fun seedRoom(rentPerBed: Int = 12000): Long {
        return repo.saveRoom(
            RoomEntity(
                roomNumber = "201",
                floor = 2,
                totalBeds = 2,
                rentPerBed = rentPerBed,
                securityDeposit = 20000
            )
        )
    }

    @Test
    fun `first month rent is prorated inclusively from check-in date and full afterwards`() {
        // 30-day month (November 2026)
        val day1 = BillingMonthUtil.calculateRentForMonth(12000, "2026-11", dateMillis(2026, 11, 1))
        assertEquals(12000, day1.baseRent)
        assertFalse(day1.isProrated)
        assertEquals("", day1.note)

        val day16 = BillingMonthUtil.calculateRentForMonth(12000, "2026-11", dateMillis(2026, 11, 16))
        assertEquals(6000, day16.baseRent) // 15/30 days inclusive
        assertEquals(15, day16.billableDays)
        assertEquals(30, day16.totalDays)
        assertTrue(day16.isProrated)
        assertEquals("Pro-rated: 15/30 days from check-in", day16.note)

        val day30 = BillingMonthUtil.calculateRentForMonth(12000, "2026-11", dateMillis(2026, 11, 30))
        assertEquals(400, day30.baseRent) // 1/30 day
        assertTrue(day30.isProrated)

        // Following month is always full rent
        val nextMonth = BillingMonthUtil.calculateRentForMonth(12000, "2026-12", dateMillis(2026, 11, 16))
        assertEquals(12000, nextMonth.baseRent)
        assertFalse(nextMonth.isProrated)

        // Leap-year February (29 days in 2024): check in Feb 20 -> 10/29 days
        val leapFeb = BillingMonthUtil.calculateRentForMonth(14500, "2024-02", dateMillis(2024, 2, 20))
        assertEquals(29, leapFeb.totalDays)
        assertEquals(10, leapFeb.billableDays)
        assertEquals(5000, leapFeb.baseRent) // round(14500 * 10 / 29) = 5000
    }

    @Test
    fun `bill is never overdue before or on check-in date`() {
        val checkInNov12 = dateMillis(2026, 11, 12)

        // Bill before check-in month is never overdue
        assertEquals(
            0,
            BillingMonthUtil.daysOverdue(
                billingMonth = "2026-10",
                rentDueDay = 5,
                checkInDateMillis = checkInNov12,
                todayMillis = dateMillis(2026, 11, 20)
            )
        )

        // Check-in on Nov 12 with due day 5: NOT overdue on Nov 10 or Nov 12
        assertEquals(
            0,
            BillingMonthUtil.daysOverdue(
                billingMonth = "2026-11",
                rentDueDay = 5,
                checkInDateMillis = checkInNov12,
                todayMillis = dateMillis(2026, 11, 10)
            )
        )
        assertEquals(
            0,
            BillingMonthUtil.daysOverdue(
                billingMonth = "2026-11",
                rentDueDay = 5,
                checkInDateMillis = checkInNov12,
                todayMillis = dateMillis(2026, 11, 12)
            )
        )

        // Strictly after check-in date counts from effective due date (max of dueDay=5, checkIn=12)
        assertEquals(
            3,
            BillingMonthUtil.daysOverdue(
                billingMonth = "2026-11",
                rentDueDay = 5,
                checkInDateMillis = checkInNov12,
                todayMillis = dateMillis(2026, 11, 15)
            )
        )

        // Subsequent month uses the regular rentDueDay (5)
        assertEquals(
            4,
            BillingMonthUtil.daysOverdue(
                billingMonth = "2026-12",
                rentDueDay = 5,
                checkInDateMillis = checkInNov12,
                todayMillis = dateMillis(2026, 12, 9)
            )
        )
    }

    @Test
    fun `saveTenant bills only real current month full for earlier checkin prorated for current and skips future`() = runTest {
        val roomId = seedRoom(rentPerBed = 15000)

        // Case 1: Check-in in an earlier month (Oct 2026) when current month is Dec 2026
        // -> bills ONLY Dec 2026 at FULL rent (no Oct, no Nov, no future bill)
        val tEarlierId = repo.saveTenant(
            TenantEntity(
                roomId = roomId,
                bedLabel = "Bed A",
                fullName = "Riya Sharma",
                phone = "+91 98000 11111",
                monthlyRent = 15000,
                securityDeposit = 20000,
                checkInDateMillis = dateMillis(2026, 10, 15)
            ),
            autoCreateRentForMonth = "2027-01",
            currentMonthKey = "2026-12"
        )
        val earlierBills = db.pgDao().getRentRecordsForTenantOnce(tEarlierId)
        assertEquals(listOf("2026-12"), earlierBills.map { it.billingMonth })
        assertEquals(15000, earlierBills[0].baseRent)
        assertEquals(15000, earlierBills[0].amountDue)
        assertEquals("", earlierBills[0].note)

        // Case 2: Check-in in the real current month (Nov 21, 2026) when current month is Nov 2026
        // -> bills ONLY Nov 2026 pro-rated (10/30 = 5000), ignoring future selected month Dec 2026
        val tCurrentId = repo.saveTenant(
            TenantEntity(
                roomId = roomId,
                bedLabel = "Bed B",
                fullName = "Neha Verma",
                phone = "+91 98000 22222",
                monthlyRent = 15000,
                securityDeposit = 20000,
                checkInDateMillis = dateMillis(2026, 11, 21)
            ),
            autoCreateRentForMonth = "2026-12",
            currentMonthKey = "2026-11"
        )
        val currentBills = db.pgDao().getRentRecordsForTenantOnce(tCurrentId)
        assertEquals(listOf("2026-11"), currentBills.map { it.billingMonth })
        assertEquals(5000, currentBills[0].baseRent)
        assertEquals(5000, currentBills[0].amountDue)
        assertTrue(currentBills[0].note.contains("Pro-rated: 10/30"))

        // Case 3: Check-in in a future month (Jan 2027) when current month is Dec 2026
        // -> creates NO bill at all
        val tFutureId = repo.saveTenant(
            TenantEntity(
                roomId = roomId,
                bedLabel = "Bed C",
                fullName = "Amit Patel",
                phone = "+91 98000 33333",
                monthlyRent = 15000,
                securityDeposit = 20000,
                checkInDateMillis = dateMillis(2027, 1, 5)
            ),
            autoCreateRentForMonth = "2027-01",
            currentMonthKey = "2026-12"
        )
        assertTrue(db.pgDao().getRentRecordsForTenantOnce(tFutureId).isEmpty())

        // generateMonthlyRentDues still skips months before check-in
        assertEquals(0, repo.generateMonthlyRentDues("2026-09"))
    }

    @Test
    fun `generateMonthlyRentDues prorates check-in month and skips pre-check-in tenants`() = runTest {
        val roomId = seedRoom(rentPerBed = 9000)
        // Insert directly to test generateMonthlyRentDues independently
        db.pgDao().insertTenant(
            TenantEntity(
                roomId = roomId,
                bedLabel = "Bed A",
                fullName = "Before Checkin",
                phone = "+91 98000 44444",
                monthlyRent = 9000,
                securityDeposit = 15000,
                checkInDateMillis = dateMillis(2026, 11, 16) // 15/30 = 4500
            )
        )

        assertEquals(0, repo.generateMonthlyRentDues("2026-10"))
        assertEquals(1, repo.generateMonthlyRentDues("2026-11"))
        val novBill = db.pgDao().getRentRecordsForMonthOnce("2026-11").single()
        assertEquals(4500, novBill.baseRent)
        assertEquals(4500, novBill.amountDue)

        assertEquals(1, repo.generateMonthlyRentDues("2026-12"))
        val decBill = db.pgDao().getRentRecordsForMonthOnce("2026-12").single()
        assertEquals(9000, decBill.baseRent)
        assertEquals(9000, decBill.amountDue)
    }

    @Test
    fun `waived late fees stay waived when applyLateFeesToOverdue runs again and survive backup`() = runTest {
        repo.saveProfile(
            PgProfileEntity(
                propertyName = "Nest PG",
                rentDueDay = 5,
                lateFeeEnabled = true,
                lateFeeGraceDays = 2,
                lateFeeType = LateFeeType.PER_DAY.name,
                lateFeeAmount = 100
            )
        )
        val roomId = seedRoom(rentPerBed = 10000)
        val earlyCheckIn = dateMillis(2026, 10, 1)
        val lateCheckIn = dateMillis(2026, 11, 20)

        val tEarlyId = repo.saveTenant(
            TenantEntity(
                roomId = roomId,
                bedLabel = "Bed A",
                fullName = "Early Resident",
                phone = "+91 98000 55555",
                monthlyRent = 10000,
                securityDeposit = 15000,
                checkInDateMillis = earlyCheckIn
            ),
            currentMonthKey = "2026-11"
        )
        val tLateId = repo.saveTenant(
            TenantEntity(
                roomId = roomId,
                bedLabel = "Bed B",
                fullName = "Late Resident",
                phone = "+91 98000 66666",
                monthlyRent = 10000,
                securityDeposit = 15000,
                checkInDateMillis = lateCheckIn
            ),
            currentMonthKey = "2026-11"
        )

        // On Nov 12: early resident is 7 days overdue (5 chargeable days = ₹500 fee);
        // late resident hasn't even checked in yet (Nov 20) -> MUST NOT get a late fee!
        val appliedNov12 = repo.applyLateFeesToOverdue("2026-11", todayMillis = dateMillis(2026, 11, 12))
        assertEquals(1, appliedNov12)

        val earlyNov = db.pgDao().getRentRecordsForTenantOnce(tEarlyId).first { it.billingMonth == "2026-11" }
        val lateNov = db.pgDao().getRentRecordsForTenantOnce(tLateId).first { it.billingMonth == "2026-11" }
        assertEquals(500, earlyNov.lateFeeApplied)
        assertEquals(10500, earlyNov.amountDue)
        assertEquals(0, lateNov.lateFeeApplied)

        // Waive the early resident's late fee
        repo.waiveLateFee(earlyNov)
        val waived = db.pgDao().getRentRecordById(earlyNov.id)!!
        assertEquals(0, waived.lateFeeApplied)
        assertTrue(waived.lateFeeWaived)
        assertEquals(10000, waived.amountDue)

        // UI helper pendingLateFeeDelta must be 0 when waived
        val details = RentRecordWithDetails(
            record = waived,
            tenantName = "Early Resident",
            tenantPhone = "",
            roomNumber = "201",
            bedLabel = "Bed A",
            isTenantActive = true,
            overdueDays = 10,
            suggestedLateFee = 800
        )
        assertEquals(0, details.pendingLateFeeDelta)

        // Even later on Nov 20 (15 days overdue = ₹1300 fee), waived bill stays waived!
        val reapplied = repo.applyLateFeesToOverdue("2026-11", todayMillis = dateMillis(2026, 11, 20))
        assertEquals(0, reapplied)
        val afterReapply = db.pgDao().getRentRecordById(earlyNov.id)!!
        assertEquals(0, afterReapply.lateFeeApplied)
        assertTrue(afterReapply.lateFeeWaived)
        assertEquals(10000, afterReapply.amountDue)

        // Paying ₹10,000 marks it PAID cleanly
        repo.recordRentPayment(afterReapply, 10000, PaymentMode.UPI, "Settled without late fee")
        val paid = db.pgDao().getRentRecordById(earlyNov.id)!!
        assertEquals(RentStatus.PAID.name, paid.status)
        assertTrue(paid.lateFeeWaived)

        // Backup round-trip preserves lateFeeWaived
        val backupJson = repo.exportBackupJson()
        val parsed = PgBackupManager.parse(backupJson).getOrThrow()
        assertTrue(parsed.rentRecords.first { it.id == earlyNov.id }.lateFeeWaived)
        assertFalse(parsed.rentRecords.first { it.id == lateNov.id }.lateFeeWaived)
    }
}
