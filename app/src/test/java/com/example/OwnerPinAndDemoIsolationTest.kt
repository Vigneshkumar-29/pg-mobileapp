package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.PgBackupBundle
import com.example.data.backup.PgBackupManager
import com.example.data.local.PgDatabase
import com.example.data.model.PgProfileEntity
import com.example.data.model.RoomEntity
import com.example.data.repository.PgRepository
import com.example.data.security.OwnerPinHasher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OwnerPinAndDemoIsolationTest {

    private lateinit var context: Context
    private lateinit var realDb: PgDatabase
    private lateinit var demoDb: PgDatabase
    private lateinit var realRepo: PgRepository
    private lateinit var demoRepo: PgRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        realDb = Room.inMemoryDatabaseBuilder(context, PgDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        demoDb = PgDatabase.createInMemoryDemoInstance(context)
        realRepo = PgRepository(realDb.pgDao(), isDemoSandbox = false)
        demoRepo = PgRepository(demoDb.pgDao(), isDemoSandbox = true)
    }

    @After
    fun tearDown() {
        demoDb.close()
        realDb.close()
    }

    @Test
    fun `owner pin hasher matches standard PBKDF2WithHmacSHA256 output`() {
        val salt = ByteArray(16) { (it + 1).toByte() }
        val iterations = 10_000
        val pin = "4927"

        val stored = OwnerPinHasher.hashPin(pin, salt = salt, iterations = iterations)
        assertTrue(OwnerPinHasher.isHashedPin(stored))
        assertTrue(OwnerPinHasher.verifyPin(pin, stored))
        assertFalse(OwnerPinHasher.verifyPin("4928", stored))
        assertFalse(OwnerPinHasher.verifyPin("1234", stored))
        assertFalse(OwnerPinHasher.verifyPin(pin, pin))

        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, 256)
        val expectedBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
        val actualHex = stored.split('$')[3]
        val expectedHex = expectedBytes.joinToString("") { "%02x".format(it) }
        assertEquals(expectedHex, actualHex)
    }

    @Test
    fun `same pin produces distinct salted hashes`() {
        val hashA = OwnerPinHasher.hashPin("8426")
        val hashB = OwnerPinHasher.hashPin("8426")
        assertNotEquals(hashA, hashB)
        assertTrue(OwnerPinHasher.verifyPin("8426", hashA))
        assertTrue(OwnerPinHasher.verifyPin("8426", hashB))
    }

    @Test
    fun `blank owner pin rejects default 1234 and requires first-launch setup`() = runTest {
        assertFalse(realRepo.loginOwner("1234"))

        val setupResult = realRepo.setupInitialOwnerPin("7391")
        assertTrue(setupResult.isSuccess)

        val storedProfile = realRepo.profile.first()
        assertTrue(storedProfile.hasOwnerPin)
        assertTrue(OwnerPinHasher.isHashedPin(storedProfile.ownerPin))
        assertNotEquals("7391", storedProfile.ownerPin)

        // Cannot overwrite an already-configured PIN via first-launch setup
        assertTrue(realRepo.setupInitialOwnerPin("5555").isFailure)

        assertFalse(realRepo.loginOwner("1234"))
        assertTrue(realRepo.loginOwner("7391"))
    }

    @Test
    fun `saveProfile never clears or overwrites stored hashed pin`() = runTest {
        realRepo.setupInitialOwnerPin("6142")
        val originalHash = realRepo.profile.first().ownerPin

        realRepo.saveProfile(
            PgProfileEntity(propertyName = "Sunrise PG", ownerPin = "0000")
        )
        assertEquals(originalHash, realRepo.profile.first().ownerPin)
        assertTrue(realRepo.loginOwner("6142"))
        assertFalse(realRepo.loginOwner("0000"))
    }

    @Test
    fun `demo customer login is blocked on real repository and isolated in demo sandbox`() = runTest {
        // Real DB has its own real room and Owner PIN
        realRepo.setupInitialOwnerPin("2468")
        realRepo.saveRoom(
            RoomEntity(
                roomNumber = "901",
                floor = 9,
                totalBeds = 1,
                rentPerBed = 19000,
                securityDeposit = 30000
            )
        )

        var threwOnRealRepo = false
        try {
            realRepo.loginDemoCustomer("2026-12")
        } catch (_: IllegalStateException) {
            threwOnRealRepo = true
        }
        assertTrue("Expected demo login to be blocked on non-sandbox repository", threwOnRealRepo)

        // Isolated demo sandbox runs freely without touching real data
        val demoTenant = demoRepo.loginDemoCustomer("2026-12")
        assertTrue(demoTenant.fullName.isNotBlank())
        assertTrue(demoRepo.rooms.first().any { it.roomNumber == "101" })
        assertFalse(demoRepo.rooms.first().any { it.roomNumber == "901" })

        val realRoomsAfterDemo = realRepo.rooms.first()
        assertEquals(1, realRoomsAfterDemo.size)
        assertEquals("901", realRoomsAfterDemo.first().roomNumber)
        assertTrue(realRepo.tenants.first().isEmpty())
        assertTrue(OwnerPinHasher.isHashedPin(realRepo.profile.first().ownerPin))
    }

    @Test
    fun `backup manager never defaults blank pin to 1234 and hashes legacy plaintext pin`() {
        val blankPinJson = PgBackupManager.serialize(
            PgBackupBundle(
                exportedAtMillis = 1L,
                schemaVersion = 1,
                profile = PgProfileEntity(propertyName = "Test PG", ownerPin = ""),
                rooms = emptyList(),
                tenants = emptyList(),
                rentRecords = emptyList(),
                moveOutNotices = emptyList(),
                issues = emptyList()
            )
        )
        val parsedBlank = PgBackupManager.parse(blankPinJson).getOrThrow()
        assertEquals("", parsedBlank.profile.ownerPin)

        val legacyJson = """
            {
              "app": "NestPG",
              "schemaVersion": 1,
              "exportedAtMillis": 1,
              "profile": {
                "propertyName": "Legacy PG",
                "ownerPin": "5824"
              },
              "rooms": [],
              "tenants": [],
              "rentRecords": [],
              "moveOutNotices": [],
              "issues": []
            }
        """.trimIndent()
        val parsedLegacy = PgBackupManager.parse(legacyJson).getOrThrow()
        assertTrue(OwnerPinHasher.isHashedPin(parsedLegacy.profile.ownerPin))
        assertTrue(OwnerPinHasher.verifyPin("5824", parsedLegacy.profile.ownerPin))
        assertNotEquals("5824", parsedLegacy.profile.ownerPin)
    }
}
