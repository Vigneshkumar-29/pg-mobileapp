package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PgDatabase
import com.example.data.model.MoveOutNoticeEntity
import com.example.data.model.MoveOutStatus
import com.example.data.model.PAYMENT_MODE_DEPOSIT_DEDUCTION
import com.example.data.model.PAYMENT_MODE_REVERSAL
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMode
import com.example.data.model.RoomEntity
import com.example.data.model.RoomWithOccupancy
import com.example.data.model.TenantEntity
import com.example.data.repository.PgRepository
import com.example.ui.components.RecordPaymentDialog
import com.example.ui.components.SettleMoveOutDialog
import com.example.ui.components.TenantFormScreen
import com.example.ui.util.BillingMonthUtil
import java.util.Calendar
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PaymentSettlementAndCheckInUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `RecordPaymentDialog defaults to balance due adds new payment and triggers reverse action`() {
        var addedAmount = -1
        var addedMode: PaymentMode? = null
        var reversedPayment: PaymentEntity? = null

        val activePayment = PaymentEntity(
            id = 11L,
            rentRecordId = 1L,
            tenantId = 1L,
            amount = 4000,
            paymentMode = PaymentMode.UPI.label,
            paidAtMillis = 1_760_000_000_000L,
            referenceNote = "Part 1"
        )
        val reversedOriginal = PaymentEntity(
            id = 10L,
            rentRecordId = 1L,
            tenantId = 1L,
            amount = 2000,
            paymentMode = PaymentMode.CASH.label,
            paidAtMillis = 1_759_900_000_000L,
            referenceNote = "Mistake"
        )
        val reversalRow = PaymentEntity(
            id = 12L,
            rentRecordId = 1L,
            tenantId = 1L,
            amount = -2000,
            paymentMode = PAYMENT_MODE_REVERSAL,
            paidAtMillis = 1_759_950_000_000L,
            referenceNote = "Reversal of #10"
        )
        val depositDeductionRow = PaymentEntity(
            id = 13L,
            rentRecordId = 1L,
            tenantId = 1L,
            amount = 1000,
            paymentMode = PAYMENT_MODE_DEPOSIT_DEDUCTION,
            paidAtMillis = 1_760_050_000_000L,
            referenceNote = "Deposit adjustment"
        )

        composeRule.setContent {
            MaterialTheme {
                RecordPaymentDialog(
                    tenantName = "Asha Menon",
                    roomNumber = "101",
                    amountDue = 10000,
                    currentAmountPaid = 4000,
                    initialModeLabel = PaymentMode.UPI.label,
                    initialNote = "Old note",
                    currencySymbol = "₹",
                    existingPayments = listOf(reversedOriginal, reversalRow, activePayment, depositDeductionRow),
                    onReversePayment = { reversedPayment = it },
                    onDismiss = {},
                    onConfirm = { amount, mode, _ ->
                        addedAmount = amount
                        addedMode = mode
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Default input equals remaining balance (10000 - 4000 = 6000)
        composeRule.onNodeWithTag("payment_amount_input").assertTextContains("6000")
        composeRule.onNodeWithText("Add Payment").assertIsDisplayed()

        // Active payment shows Reverse button; already-reversed shows "Reversed"; Deposit Deduction shows "Locked" and no Reverse button
        composeRule.onNodeWithTag("reverse_payment_button_11").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(11L, reversedPayment?.id)
        composeRule.onNodeWithText("Reversed").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Locked").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("reverse_payment_button_13").assertDoesNotExist()

        // Entering an amount larger than balance (7000 > 6000) shows error and disables Add Payment
        composeRule.onNodeWithTag("payment_amount_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("payment_amount_input").performTextInput("7000")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("payment_amount_error_text", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_payment_button").assertIsNotEnabled()

        // Enter a partial NEW payment of 2500 and confirm
        composeRule.onNodeWithTag("payment_amount_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("payment_amount_input").performTextInput("2500")
        composeRule.onNodeWithTag("confirm_payment_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(2500, addedAmount)
        assertEquals(PaymentMode.UPI, addedMode)
    }

    @Test
    fun `SettleMoveOutDialog enforces deposit cap and shows remaining amount tenant still owes`() {
        var settledRent = -1
        var settledOther = -1
        val notice = MoveOutNoticeEntity(
            id = 1L,
            tenantId = 1L,
            roomId = 1L,
            tenantName = "Rohan Kulkarni",
            roomNumberLabel = "202 · Bed A",
            noticeDateMillis = 1_760_000_000_000L,
            plannedVacateDateMillis = 1_762_000_000_000L,
            depositHeld = 15000,
            pendingRentDeducted = 24000,
            status = MoveOutStatus.REQUESTED.name
        )

        composeRule.setContent {
            MaterialTheme {
                SettleMoveOutDialog(
                    notice = notice,
                    currentPendingRent = 24000,
                    currencySymbol = "₹",
                    onDismiss = {},
                    onApproveOnly = {},
                    onSettleAndVacate = { rent, other, _ ->
                        settledRent = rent
                        settledOther = other
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Defaults pending rent deduction to deposit cap (15000) and displays 9000 still owed
        composeRule.onNodeWithTag("settle_pending_rent_input").assertTextContains("15000", substring = true)
        composeRule.onNodeWithTag("settle_tenant_still_owes_text").performScrollTo().assertTextContains("9,000", substring = true)
        composeRule.onNodeWithTag("confirm_settle_moveout_button").assertIsEnabled()

        // Entering 3000 other deductions pushes total to 18000 > 15000 deposit -> blocked
        composeRule.onNodeWithTag("settle_other_deductions_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("settle_other_deductions_input").performTextInput("3000")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settle_deduction_error_text").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_settle_moveout_button").assertIsNotEnabled()

        // Reducing rent deduction to 12000 makes total = 15000 -> enabled, still owes 12000
        composeRule.onNodeWithTag("settle_pending_rent_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("settle_pending_rent_input").performTextInput("12000")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settle_tenant_still_owes_text").performScrollTo().assertTextContains("12,000", substring = true)
        composeRule.onNodeWithTag("confirm_settle_moveout_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(12000, settledRent)
        assertEquals(3000, settledOther)
    }

    @Test
    fun `TenantFormScreen displays check-in date picker defaulting to today and saves selected date`() = runTest {
        var savedTenant: TenantEntity? = null
        val room = RoomEntity(
            id = 1L,
            roomNumber = "101",
            floor = 1,
            totalBeds = 2,
            rentPerBed = 10000,
            securityDeposit = 15000
        )
        val todayFormatted = BillingMonthUtil.formatDate(System.currentTimeMillis())

        composeRule.setContent {
            MaterialTheme {
                TenantFormScreen(
                    rooms = listOf(RoomWithOccupancy(room = room, activeTenants = emptyList())),
                    currencySymbol = "₹",
                    onDismiss = {},
                    onSave = { savedTenant = it }
                )
            }
        }
        composeRule.waitForIdle()

        // Grouped cards are displayed
        composeRule.onNodeWithText("GUEST").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("ROOM & RENT").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("ID & CONTACT").performScrollTo().assertIsDisplayed()

        // Defaults to today and shows first-month preview
        composeRule.onNodeWithTag("tenant_checkin_date_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(todayFormatted).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tenant_prorated_preview_text").performScrollTo().assertIsDisplayed()

        // Open and confirm the Material 3 DatePickerDialog
        composeRule.onNodeWithTag("tenant_checkin_date_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_checkin_date_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tenant_name_input").performScrollTo().performTextInput("Meera Nair")
        composeRule.onNodeWithTag("tenant_phone_input").performScrollTo().performTextInput("9876543210")
        composeRule.onNodeWithTag("save_tenant_button").performClick()
        composeRule.waitForIdle()

        assertNotNull(savedTenant)
        assertEquals(todayFormatted, BillingMonthUtil.formatDate(savedTenant!!.checkInDateMillis))

        // Saving a tenant with a mid-month check-in date creates a pro-rated bill for that month
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PgDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = PgRepository(db.pgDao(), isDemoSandbox = false)
            val savedRoomId = repo.saveRoom(room.copy(id = 0L))
            val checkInNov16 = Calendar.getInstance().apply {
                clear()
                set(2026, Calendar.NOVEMBER, 16, 10, 0) // 15 of 30 days billable = 5000
            }.timeInMillis
            val tenantId = repo.saveTenant(
                savedTenant.copy(id = 0L, roomId = savedRoomId, checkInDateMillis = checkInNov16),
                currentMonthKey = "2026-11"
            )
            val bill = db.pgDao().getRentRecordsForMonthOnce("2026-11").single { it.tenantId == tenantId }
            assertEquals(5000, bill.baseRent)
            assertEquals(5000, bill.amountDue)
            assertTrue(bill.note.contains("15/30"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `TenantFormScreen shows inline errors and only prompts discard when edited`() {
        var dismissedCount = 0
        val room = RoomEntity(
            id = 1L,
            roomNumber = "101",
            floor = 1,
            totalBeds = 2,
            rentPerBed = 10000,
            securityDeposit = 15000
        )

        composeRule.setContent {
            MaterialTheme {
                TenantFormScreen(
                    rooms = listOf(RoomWithOccupancy(room = room, activeTenants = emptyList())),
                    currencySymbol = "₹",
                    onDismiss = { dismissedCount++ },
                    onSave = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Closing untouched form dismisses immediately with no discard dialog
        composeRule.onNodeWithTag("tenant_form_close_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissedCount)
        composeRule.onNodeWithTag("confirm_discard_tenant_button").assertDoesNotExist()

        // Submit empty form -> inline field errors appear
        composeRule.onNodeWithTag("tenant_rent_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("save_tenant_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tenant_name_input").performScrollTo()
        composeRule.onNodeWithTag("tenant_name_error", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("tenant_phone_error", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("tenant_rent_input").performScrollTo()
        composeRule.onNodeWithTag("tenant_rent_error", useUnmergedTree = true).assertIsDisplayed()

        // Now form is dirty -> closing opens discard dialog; Keep Editing retains form; Discard closes
        composeRule.onNodeWithTag("tenant_form_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_discard_tenant_button").assertIsDisplayed()
        composeRule.onNodeWithTag("keep_editing_tenant_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissedCount)

        composeRule.onNodeWithTag("tenant_form_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_discard_tenant_button").performClick()
        composeRule.waitForIdle()
        assertEquals(2, dismissedCount)
    }

    @Test
    fun `TenantFormScreen preserves entered fields across state restoration`() {
        val restorationTester = StateRestorationTester(composeRule)
        val room = RoomEntity(
            id = 1L,
            roomNumber = "202",
            floor = 2,
            totalBeds = 2,
            rentPerBed = 11000,
            securityDeposit = 20000
        )

        restorationTester.setContent {
            MaterialTheme {
                TenantFormScreen(
                    rooms = listOf(RoomWithOccupancy(room = room, activeTenants = emptyList())),
                    currencySymbol = "₹",
                    onDismiss = {},
                    onSave = {}
                )
            }
        }

        composeRule.onNodeWithTag("tenant_name_input").performScrollTo().performTextInput("Vikram Rao")
        composeRule.onNodeWithTag("tenant_phone_input").performScrollTo().performTextInput("9845099887")
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tenant_name_input").performScrollTo().assertTextContains("Vikram Rao")
        composeRule.onNodeWithTag("tenant_phone_input").performScrollTo().assertTextContains("9845099887")
    }
}
