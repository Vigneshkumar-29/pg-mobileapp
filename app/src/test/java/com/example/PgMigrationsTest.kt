package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PgDatabase
import com.example.data.local.PgMigrations
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PgMigrationsTest {

    @Test
    fun `exported v7 v8 and v9 schema json files exist and v9 contains payments and lateFeeWaived`() {
        fun findSchema(version: Int): File? = listOf(
            File("schemas/com.example.data.local.PgDatabase/$version.json"),
            File("app/schemas/com.example.data.local.PgDatabase/$version.json")
        ).firstOrNull { it.exists() }

        assertNotNull("Expected historical Room schema 7.json under app/schemas/", findSchema(7))
        assertNotNull("Expected historical Room schema 8.json under app/schemas/", findSchema(8))

        val v9File = findSchema(9)
        assertNotNull("Expected exported Room schema 9.json under app/schemas/", v9File)

        val root = JSONObject(v9File!!.readText())
        val db = root.getJSONObject("database")
        assertEquals(9, db.getInt("version"))

        val entities = db.getJSONArray("entities")
        val tableNames = (0 until entities.length())
            .map { entities.getJSONObject(it).getString("tableName") }
            .toSet()

        assertEquals(
            setOf(
                "user_session",
                "pg_profile",
                "rooms",
                "tenants",
                "rent_records",
                "payments",
                "move_out_notices",
                "maintenance_issues"
            ),
            tableNames
        )

        val rentEntity = (0 until entities.length())
            .map { entities.getJSONObject(it) }
            .first { it.getString("tableName") == "rent_records" }
        val rentColumns = rentEntity.getJSONArray("fields")
        val hasLateFeeWaived = (0 until rentColumns.length())
            .any { rentColumns.getJSONObject(it).getString("columnName") == "lateFeeWaived" }
        assertTrue("Expected lateFeeWaived column in rent_records", hasLateFeeWaived)

        val paymentsEntity = (0 until entities.length())
            .map { entities.getJSONObject(it) }
            .first { it.getString("tableName") == "payments" }
        val indices = paymentsEntity.getJSONArray("indices")
        val indexNames = (0 until indices.length())
            .map { indices.getJSONObject(it).getString("name") }
            .toSet()
        assertEquals(
            setOf("index_payments_rentRecordId", "index_payments_tenantId"),
            indexNames
        )
    }

    @Test
    fun `migrations from versions 1 through 6 preserve existing rows and migrate amountPaid into payments`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()

        for (legacyVersion in 1..6) {
            val dbName = "test_legacy_v$legacyVersion.db"
            context.deleteDatabase(dbName)
            val dbFile = context.getDatabasePath(dbName)
            dbFile.parentFile?.mkdirs()

            // Create a minimal legacy schema missing newer tables and columns
            val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
            rawDb.execSQL(
                "CREATE TABLE `pg_profile` (`id` INTEGER NOT NULL, `propertyName` TEXT NOT NULL, `address` TEXT NOT NULL, PRIMARY KEY(`id`))"
            )
            rawDb.execSQL(
                "CREATE TABLE `rooms` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `roomNumber` TEXT NOT NULL, `floor` INTEGER NOT NULL, `totalBeds` INTEGER NOT NULL, `rentPerBed` INTEGER NOT NULL)"
            )
            rawDb.execSQL(
                "CREATE TABLE `tenants` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `roomId` INTEGER NOT NULL, `fullName` TEXT NOT NULL, `phone` TEXT NOT NULL, `monthlyRent` INTEGER NOT NULL)"
            )
            rawDb.execSQL(
                "CREATE TABLE `rent_records` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `tenantId` INTEGER NOT NULL, `roomId` INTEGER NOT NULL, `billingMonth` TEXT NOT NULL, `amountDue` INTEGER NOT NULL, `amountPaid` INTEGER NOT NULL, `status` TEXT NOT NULL)"
            )

            // Seed real pre-existing data that MUST survive migration
            rawDb.execSQL(
                "INSERT INTO `pg_profile` (`id`, `propertyName`, `address`) VALUES (1, 'Legacy Haven PG', 'Koramangala 4th Block')"
            )
            rawDb.execSQL(
                "INSERT INTO `rooms` (`id`, `roomNumber`, `floor`, `totalBeds`, `rentPerBed`) VALUES (10, '304', 3, 2, 12500)"
            )
            rawDb.execSQL(
                "INSERT INTO `tenants` (`id`, `roomId`, `fullName`, `phone`, `monthlyRent`) VALUES (20, 10, 'Vikram Joshi', '+91 98450 99887', 12500)"
            )
            rawDb.execSQL(
                "INSERT INTO `rent_records` (`id`, `tenantId`, `roomId`, `billingMonth`, `amountDue`, `amountPaid`, `status`) VALUES (30, 20, 10, '2026-11', 12500, 4000, 'PARTIAL')"
            )
            rawDb.version = legacyVersion
            rawDb.close()

            // Open strictly with explicit migrations (NO fallbackToDestructiveMigration!)
            val migratedDb = Room.databaseBuilder(context, PgDatabase::class.java, dbName)
                .addMigrations(*PgMigrations.ALL_MIGRATIONS)
                .allowMainThreadQueries()
                .build()

            try {
                val dao = migratedDb.pgDao()
                val profile = dao.getProfileOnce()
                assertNotNull("v$legacyVersion profile lost", profile)
                assertEquals("Legacy Haven PG", profile!!.propertyName)
                assertEquals("Koramangala 4th Block", profile.address)
                assertEquals("₹", profile.currencySymbol)
                assertEquals("", profile.ownerPin) // Never defaults to plaintext 1234
                assertEquals("SYSTEM", profile.themeMode)

                val rooms = dao.getAllRoomsOnce()
                assertEquals("v$legacyVersion rooms lost", 1, rooms.size)
                assertEquals(10L, rooms[0].id)
                assertEquals("304", rooms[0].roomNumber)
                assertEquals(12500, rooms[0].rentPerBed)

                val tenants = dao.getAllTenantsOnce()
                assertEquals("v$legacyVersion tenants lost", 1, tenants.size)
                assertEquals(20L, tenants[0].id)
                assertEquals("Vikram Joshi", tenants[0].fullName)
                assertTrue(tenants[0].isActive)

                val rents = dao.getAllRentRecordsOnce()
                assertEquals("v$legacyVersion rent records lost", 1, rents.size)
                assertEquals(30L, rents[0].id)
                assertEquals(12500, rents[0].baseRent) // Backfilled from amountDue
                assertEquals(12500, rents[0].amountDue)
                assertEquals(4000, rents[0].amountPaid)
                assertEquals(false, rents[0].lateFeeWaived)
                assertEquals("PARTIAL", rents[0].status)

                val payments = dao.getPaymentsForRentRecordOnce(30L)
                assertEquals("v$legacyVersion payment not migrated", 1, payments.size)
                assertEquals(4000, payments[0].amount)
                assertEquals(20L, payments[0].tenantId)
                assertEquals("Migrated Payment", payments[0].paymentMode)

                // Newer tables exist and are queryable
                assertTrue(dao.getAllMoveOutNoticesOnce().isEmpty())
                assertTrue(dao.getAllIssuesOnce().isEmpty())
                assertEquals(null, dao.observeSession().first())
            } finally {
                migratedDb.close()
                context.deleteDatabase(dbName)
            }
        }
    }

    @Test
    fun `migration 7 through 9 migrates payments and defaults lateFeeWaived to false`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migrate_v7_to_v9.db"
        context.deleteDatabase(dbName)
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create an authentic v7 database matching 7.json
        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        val v7Schema = listOf(
            File("schemas/com.example.data.local.PgDatabase/7.json"),
            File("app/schemas/com.example.data.local.PgDatabase/7.json")
        ).first { it.exists() }.readText()
        val v7Json = JSONObject(v7Schema).getJSONObject("database")
        val v7Entities = v7Json.getJSONArray("entities")
        for (i in 0 until v7Entities.length()) {
            val entity = v7Entities.getJSONObject(i)
            val tableName = entity.getString("tableName")
            val sql = entity.getString("createSql").replace("\${TABLE_NAME}", tableName)
            rawDb.execSQL(sql)
        }
        val fakeHash = "pbkdf2_sha256\$100000\$0102030405060708090a0b0c0d0e0f10\$" + "aa".repeat(32)
        rawDb.execSQL(
            "INSERT INTO `pg_profile` (`id`, `propertyName`, `address`, `managerName`, `managerPhone`, `currencySymbol`, `rentDueDay`, `ownerPin`, `upiId`, `lateFeeEnabled`, `lateFeeGraceDays`, `lateFeeType`, `lateFeeAmount`, `themeMode`) " +
                "VALUES (1, 'Existing V7 PG', 'Indiranagar', 'Raghav', '9999999999', '₹', 5, '$fakeHash', 'pg@okaxis', 0, 3, 'FLAT', 100, 'SYSTEM')"
        )
        rawDb.execSQL(
            "INSERT INTO `rent_records` (`id`, `tenantId`, `roomId`, `billingMonth`, `baseRent`, `electricityCharge`, `extraAdjustment`, `lateFeeApplied`, `amountDue`, `amountPaid`, `status`, `paymentMode`, `paidDateMillis`, `note`, `submittedAmount`, `submittedMode`, `submittedRef`, `submittedAtMillis`) " +
                "VALUES (1, 10, 100, '2026-10', 10000, 500, 0, 0, 10500, 10500, 'PAID', 'UPI', 1700000000000, 'GPay #123', 0, '', '', NULL)"
        )
        rawDb.execSQL(
            "INSERT INTO `rent_records` (`id`, `tenantId`, `roomId`, `billingMonth`, `baseRent`, `electricityCharge`, `extraAdjustment`, `lateFeeApplied`, `amountDue`, `amountPaid`, `status`, `paymentMode`, `paidDateMillis`, `note`, `submittedAmount`, `submittedMode`, `submittedRef`, `submittedAtMillis`) " +
                "VALUES (2, 10, 100, '2026-11', 10000, 0, 0, 0, 10000, 3500, 'PARTIAL', 'Cash', NULL, '', 0, '', '', NULL)"
        )
        rawDb.execSQL(
            "INSERT INTO `rent_records` (`id`, `tenantId`, `roomId`, `billingMonth`, `baseRent`, `electricityCharge`, `extraAdjustment`, `lateFeeApplied`, `amountDue`, `amountPaid`, `status`, `paymentMode`, `paidDateMillis`, `note`, `submittedAmount`, `submittedMode`, `submittedRef`, `submittedAtMillis`) " +
                "VALUES (3, 11, 100, '2026-12', 9000, 0, 0, 0, 9000, 0, 'PENDING', '', NULL, '', 0, '', '', NULL)"
        )
        rawDb.version = 7
        rawDb.close()

        val migratedDb = Room.databaseBuilder(context, PgDatabase::class.java, dbName)
            .addMigrations(*PgMigrations.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = migratedDb.pgDao()
            val profile = dao.getProfileOnce()!!
            assertEquals("Existing V7 PG", profile.propertyName)
            assertEquals(fakeHash, profile.ownerPin)

            val allPayments = dao.getAllPaymentsOnce()
            assertEquals(2, allPayments.size)

            val p1 = dao.getPaymentsForRentRecordOnce(1L).single()
            assertEquals(10L, p1.tenantId)
            assertEquals(10500, p1.amount)
            assertEquals("UPI", p1.paymentMode)
            assertEquals(1700000000000L, p1.paidAtMillis)
            assertEquals("GPay #123", p1.referenceNote)

            val p2 = dao.getPaymentsForRentRecordOnce(2L).single()
            assertEquals(10L, p2.tenantId)
            assertEquals(3500, p2.amount)
            assertEquals("Cash", p2.paymentMode)
            assertEquals(0L, p2.paidAtMillis)
            assertEquals("Migrated from rent record", p2.referenceNote)

            // Unpaid bill creates zero payment rows
            assertTrue(dao.getPaymentsForRentRecordOnce(3L).isEmpty())
            assertEquals(10500, dao.getTotalPaidForRentRecord(1L))
            assertEquals(3500, dao.getTotalPaidForRentRecord(2L))
            assertEquals(0, dao.getTotalPaidForRentRecord(3L))
            assertTrue(dao.getAllRentRecordsOnce().all { !it.lateFeeWaived })
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `migration 8 to 9 preserves payments and adds lateFeeWaived column defaulting to false`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migrate_v8_to_v9.db"
        context.deleteDatabase(dbName)
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        val v8Schema = listOf(
            File("schemas/com.example.data.local.PgDatabase/8.json"),
            File("app/schemas/com.example.data.local.PgDatabase/8.json")
        ).first { it.exists() }.readText()
        val v8Entities = JSONObject(v8Schema).getJSONObject("database").getJSONArray("entities")
        for (i in 0 until v8Entities.length()) {
            val entity = v8Entities.getJSONObject(i)
            val tableName = entity.getString("tableName")
            rawDb.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", tableName))
            val indices = entity.optJSONArray("indices") ?: continue
            for (j in 0 until indices.length()) {
                rawDb.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", tableName))
            }
        }
        rawDb.execSQL(
            "INSERT INTO `rent_records` (`id`, `tenantId`, `roomId`, `billingMonth`, `baseRent`, `electricityCharge`, `extraAdjustment`, `lateFeeApplied`, `amountDue`, `amountPaid`, `status`, `paymentMode`, `paidDateMillis`, `note`, `submittedAmount`, `submittedMode`, `submittedRef`, `submittedAtMillis`) " +
                "VALUES (5, 20, 100, '2026-11', 8000, 0, 0, 200, 8200, 2000, 'PARTIAL', 'UPI', 1700000000000, '', 0, '', '', NULL)"
        )
        rawDb.execSQL(
            "INSERT INTO `payments` (`id`, `rentRecordId`, `tenantId`, `amount`, `paymentMode`, `paidAtMillis`, `referenceNote`) " +
                "VALUES (1, 5, 20, 2000, 'UPI', 1700000000000, 'Part payment')"
        )
        rawDb.version = 8
        rawDb.close()

        val migratedDb = Room.databaseBuilder(context, PgDatabase::class.java, dbName)
            .addMigrations(*PgMigrations.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = migratedDb.pgDao()
            val rec = dao.getRentRecordById(5L)!!
            assertEquals(8200, rec.amountDue)
            assertEquals(200, rec.lateFeeApplied)
            assertEquals(false, rec.lateFeeWaived)
            assertEquals(2000, dao.getTotalPaidForRentRecord(5L))
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }
}
