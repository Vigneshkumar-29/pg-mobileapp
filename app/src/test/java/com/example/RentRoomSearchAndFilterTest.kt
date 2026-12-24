package com.example

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PgDatabase
import com.example.data.model.PaymentMode
import com.example.data.model.RentRecordEntity
import com.example.data.model.RentRecordWithDetails
import com.example.data.model.RentStatus
import com.example.data.model.RoomEntity
import com.example.data.model.RoomWithOccupancy
import com.example.data.model.TenantEntity
import com.example.data.repository.PgRepository
import com.example.ui.screens.RentScreen
import com.example.ui.screens.RoomsScreen
import com.example.ui.viewmodel.PgUiState
import com.example.ui.viewmodel.PgViewModel
import com.example.ui.viewmodel.RentFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RentRoomSearchAndFilterTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var db: PgDatabase
    private lateinit var repo: PgRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PgDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = PgRepository(db.pgDao(), isDemoSandbox = false)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `RentFilter UNPAID includes pending partial overdue and verifying and excludes paid`() = runTest {
        val month = "2026-10" // Past month relative to current 2026-12 so overdue logic triggers cleanly
        val r101 = repo.saveRoom(RoomEntity(roomNumber = "101", floor = 1, totalBeds = 4, rentPerBed = 9000, securityDeposit = 15000))
        val r202 = repo.saveRoom(RoomEntity(roomNumber = "202", floor = 2, totalBeds = 2, rentPerBed = 10000, securityDeposit = 15000))
        val oldCheckIn = java.util.Calendar.getInstance().apply {
            clear()
            set(2026, java.util.Calendar.JANUARY, 1, 10, 0)
        }.timeInMillis

        val tPending = repo.saveTenant(
            TenantEntity(roomId = r101, bedLabel = "Bed A", fullName = "Ananya Pending", phone = "9811100001", monthlyRent = 9000, securityDeposit = 15000, checkInDateMillis = oldCheckIn),
            autoCreateRentForMonth = null
        )
        val tPartial = repo.saveTenant(
            TenantEntity(roomId = r101, bedLabel = "Bed B", fullName = "Bala Partial", phone = "9822200002", monthlyRent = 9000, securityDeposit = 15000, checkInDateMillis = oldCheckIn),
            autoCreateRentForMonth = null
        )
        val tVerifying = repo.saveTenant(
            TenantEntity(roomId = r101, bedLabel = "Bed C", fullName = "Chitra Verify", phone = "9833300003", monthlyRent = 9000, securityDeposit = 15000, checkInDateMillis = oldCheckIn),
            autoCreateRentForMonth = null
        )
        val tOverdue = repo.saveTenant(
            TenantEntity(roomId = r202, bedLabel = "Bed A", fullName = "Deepak Overdue", phone = "9844400004", monthlyRent = 10000, securityDeposit = 15000, checkInDateMillis = oldCheckIn),
            autoCreateRentForMonth = null
        )
        val tPaid = repo.saveTenant(
            TenantEntity(roomId = r202, bedLabel = "Bed B", fullName = "Esha Paid", phone = "9855500005", monthlyRent = 10000, securityDeposit = 15000, checkInDateMillis = oldCheckIn),
            autoCreateRentForMonth = null
        )

        db.pgDao().insertRentRecord(RentRecordEntity(tenantId = tPending, roomId = r101, billingMonth = month, baseRent = 9000, amountDue = 9000, status = RentStatus.PENDING.name, note = "Balcony room"))
        val partialId = db.pgDao().insertRentRecord(RentRecordEntity(tenantId = tPartial, roomId = r101, billingMonth = month, baseRent = 9000, amountDue = 9000, status = RentStatus.PARTIAL.name, note = "AC meter 55"))
        repo.addPayment(partialId, 3000, PaymentMode.CASH.label, "Half")
        db.pgDao().insertRentRecord(RentRecordEntity(tenantId = tVerifying, roomId = r101, billingMonth = month, baseRent = 9000, amountDue = 9000, status = RentStatus.VERIFYING.name, note = "UTR submitted"))
        db.pgDao().insertRentRecord(RentRecordEntity(tenantId = tOverdue, roomId = r202, billingMonth = month, baseRent = 10000, amountDue = 10000, status = RentStatus.PENDING.name, note = "Follow up"))
        val paidId = db.pgDao().insertRentRecord(RentRecordEntity(tenantId = tPaid, roomId = r202, billingMonth = month, baseRent = 10000, amountDue = 10000, status = RentStatus.PAID.name, note = "Cleared early"))
        repo.addPayment(paidId, 10000, PaymentMode.UPI.label, "Full")

        val vm = PgViewModel(repo)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        vm.openRentMonthWithFilter(month, RentFilter.UNPAID)
        advanceUntilIdle()

        val unpaidState = vm.uiState.first { it.isLoaded && it.selectedBillingMonth == month && it.rentFilter == RentFilter.UNPAID }
        val unpaidNames = unpaidState.filteredRentRecords.map { it.tenantName }.toSet()
        assertEquals(
            setOf("Ananya Pending", "Bala Partial", "Chitra Verify", "Deepak Overdue"),
            unpaidNames
        )

        // Rent search matches name, room, phone, and note
        vm.setRentFilter(RentFilter.ALL)
        vm.setRentSearch("ananya")
        advanceUntilIdle()
        assertEquals(listOf("Ananya Pending"), vm.uiState.value.filteredRentRecords.map { it.tenantName })

        vm.setRentSearch("202")
        advanceUntilIdle()
        assertEquals(setOf("Deepak Overdue", "Esha Paid"), vm.uiState.value.filteredRentRecords.map { it.tenantName }.toSet())

        vm.setRentSearch("98333")
        advanceUntilIdle()
        assertEquals(listOf("Chitra Verify"), vm.uiState.value.filteredRentRecords.map { it.tenantName })

        vm.setRentSearch("meter 55")
        advanceUntilIdle()
        assertEquals(listOf("Bala Partial"), vm.uiState.value.filteredRentRecords.map { it.tenantName })

        // Rooms search matches room number, floor ("2" / "floor 2"), and active guest name
        vm.setRoomSearch("101")
        advanceUntilIdle()
        assertEquals(listOf("101"), vm.uiState.value.filteredRooms.map { it.room.roomNumber })

        vm.setRoomSearch("floor 2")
        advanceUntilIdle()
        assertEquals(listOf("202"), vm.uiState.value.filteredRooms.map { it.room.roomNumber })

        vm.setRoomSearch("chitra")
        advanceUntilIdle()
        assertEquals(listOf("101"), vm.uiState.value.filteredRooms.map { it.room.roomNumber })

        collector.cancel()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun `RentScreen and RoomsScreen render search bars and Unpaid tab and invoke callbacks`() {
        var lastRentSearch = ""
        var lastRentFilter: RentFilter? = null
        var lastRoomSearch = ""

        val room = RoomEntity(id = 1L, roomNumber = "101", floor = 1, totalBeds = 2, rentPerBed = 9000, securityDeposit = 15000)
        val tenant = TenantEntity(id = 1L, roomId = 1L, bedLabel = "Bed A", fullName = "Asha Menon", phone = "9876543210", monthlyRent = 9000, securityDeposit = 15000)
        val roomOcc = RoomWithOccupancy(room = room, activeTenants = listOf(tenant))
        val billDetails = RentRecordWithDetails(
            record = RentRecordEntity(id = 1L, tenantId = 1L, roomId = 1L, billingMonth = "2026-12", baseRent = 9000, amountDue = 9000),
            tenantName = "Asha Menon",
            tenantPhone = "9876543210",
            roomNumber = "101",
            bedLabel = "Bed A",
            isTenantActive = true,
            overdueDays = 0,
            suggestedLateFee = 0
        )

        composeRule.setContent {
            MaterialTheme {
                RentScreen(
                    uiState = PgUiState(
                        isLoaded = true,
                        rooms = listOf(roomOcc),
                        monthRentRecords = listOf(billDetails),
                        filteredRentRecords = listOf(billDetails),
                        rentSearchQuery = ""
                    ),
                    onSearchChange = { lastRentSearch = it },
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onGenerateDues = {},
                    onSelectFilter = { lastRentFilter = it },
                    onRecordPayment = {},
                    onQuickMarkPaid = {},
                    onApprovePayment = {},
                    onRejectPayment = {},
                    onEditBillCharges = {},
                    onApplyLateFees = {},
                    onWaiveLateFee = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rent_search_input").assertIsDisplayed().performTextInput("Asha")
        composeRule.onNodeWithTag("rent_filter_unpaid").assertIsDisplayed().performClick()
        assertEquals("Asha", lastRentSearch)
        assertEquals(RentFilter.UNPAID, lastRentFilter)
    }

    @Test
    fun `RoomsScreen search bar invokes search and clear callbacks`() {
        var lastRoomSearch = ""
        val room = RoomEntity(id = 1L, roomNumber = "202", floor = 2, totalBeds = 2, rentPerBed = 10000, securityDeposit = 15000)

        composeRule.setContent {
            MaterialTheme {
                RoomsScreen(
                    uiState = PgUiState(
                        isLoaded = true,
                        rooms = listOf(RoomWithOccupancy(room = room, activeTenants = emptyList())),
                        filteredRooms = listOf(RoomWithOccupancy(room = room, activeTenants = emptyList())),
                        roomSearchQuery = "202"
                    ),
                    onSearchChange = { lastRoomSearch = it },
                    onSelectFloor = {},
                    onToggleVacantOnly = {},
                    onAddRoom = {},
                    onSelectRoom = {},
                    onQuickCheckIn = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("room_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("room_search_clear_button").assertIsDisplayed().performClick()
        assertEquals("", lastRoomSearch)
    }
}
