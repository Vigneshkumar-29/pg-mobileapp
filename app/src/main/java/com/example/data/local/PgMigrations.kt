package com.example.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit, non-destructive Room migrations into schema version 8.
 *
 * Historical JSON schema snapshots for v1–v6 were not exported previously, so
 * each `MIGRATION_<from>_7` additively creates any missing tables (using the
 * exact DDL exported in `schemas/com.example.data.local.PgDatabase/7.json`) and
 * adds any missing columns via `ALTER TABLE ... ADD COLUMN` while keeping all
 * existing rows intact. Room then chains into `MIGRATION_7_8`, which creates
 * the `payments` table (per `8.json`) and migrates existing `amountPaid > 0`
 * values into individual payment rows, and `MIGRATION_8_9`, which adds the
 * persistent `lateFeeWaived` flag to `rent_records` (per `9.json`).
 */
object PgMigrations {

    val MIGRATION_1_7: Migration = object : Migration(1, 7) {
        override fun migrate(db: SupportSQLiteDatabase) = migrateToV7(db)
    }

    val MIGRATION_2_7: Migration = object : Migration(2, 7) {
        override fun migrate(db: SupportSQLiteDatabase) = migrateToV7(db)
    }

    val MIGRATION_3_7: Migration = object : Migration(3, 7) {
        override fun migrate(db: SupportSQLiteDatabase) = migrateToV7(db)
    }

    val MIGRATION_4_7: Migration = object : Migration(4, 7) {
        override fun migrate(db: SupportSQLiteDatabase) = migrateToV7(db)
    }

    val MIGRATION_5_7: Migration = object : Migration(5, 7) {
        override fun migrate(db: SupportSQLiteDatabase) = migrateToV7(db)
    }

    val MIGRATION_6_7: Migration = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) = migrateToV7(db)
    }

    val MIGRATION_7_8: Migration = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) = migrateV7ToV8(db)
    }

    val MIGRATION_8_9: Migration = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) = migrateV8ToV9(db)
    }

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(
        MIGRATION_1_7,
        MIGRATION_2_7,
        MIGRATION_3_7,
        MIGRATION_4_7,
        MIGRATION_5_7,
        MIGRATION_6_7,
        MIGRATION_7_8,
        MIGRATION_8_9
    )

    private fun migrateToV7(db: SupportSQLiteDatabase) {
        // 1. Ensure all v7 tables exist verbatim per exported 7.json schema
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `user_session` (`id` INTEGER NOT NULL, `role` TEXT NOT NULL, `loggedInTenantId` INTEGER, PRIMARY KEY(`id`))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `pg_profile` (`id` INTEGER NOT NULL, `propertyName` TEXT NOT NULL, `address` TEXT NOT NULL, `managerName` TEXT NOT NULL, `managerPhone` TEXT NOT NULL, `currencySymbol` TEXT NOT NULL, `rentDueDay` INTEGER NOT NULL, `ownerPin` TEXT NOT NULL, `upiId` TEXT NOT NULL, `lateFeeEnabled` INTEGER NOT NULL, `lateFeeGraceDays` INTEGER NOT NULL, `lateFeeType` TEXT NOT NULL, `lateFeeAmount` INTEGER NOT NULL, `themeMode` TEXT NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `rooms` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `roomNumber` TEXT NOT NULL, `floor` INTEGER NOT NULL, `totalBeds` INTEGER NOT NULL, `rentPerBed` INTEGER NOT NULL, `securityDeposit` INTEGER NOT NULL, `hasAc` INTEGER NOT NULL, `hasAttachedBath` INTEGER NOT NULL, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `tenants` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `roomId` INTEGER NOT NULL, `bedLabel` TEXT NOT NULL, `fullName` TEXT NOT NULL, `phone` TEXT NOT NULL, `emergencyContact` TEXT NOT NULL, `idProofType` TEXT NOT NULL, `idProofNumber` TEXT NOT NULL, `monthlyRent` INTEGER NOT NULL, `securityDeposit` INTEGER NOT NULL, `checkInDateMillis` INTEGER NOT NULL, `checkOutDateMillis` INTEGER, `isActive` INTEGER NOT NULL, `notes` TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `rent_records` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `tenantId` INTEGER NOT NULL, `roomId` INTEGER NOT NULL, `billingMonth` TEXT NOT NULL, `baseRent` INTEGER NOT NULL, `electricityCharge` INTEGER NOT NULL, `extraAdjustment` INTEGER NOT NULL, `lateFeeApplied` INTEGER NOT NULL, `amountDue` INTEGER NOT NULL, `amountPaid` INTEGER NOT NULL, `status` TEXT NOT NULL, `paymentMode` TEXT NOT NULL, `paidDateMillis` INTEGER, `note` TEXT NOT NULL, `submittedAmount` INTEGER NOT NULL, `submittedMode` TEXT NOT NULL, `submittedRef` TEXT NOT NULL, `submittedAtMillis` INTEGER)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `move_out_notices` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `tenantId` INTEGER NOT NULL, `roomId` INTEGER NOT NULL, `tenantName` TEXT NOT NULL, `roomNumberLabel` TEXT NOT NULL, `noticeDateMillis` INTEGER NOT NULL, `plannedVacateDateMillis` INTEGER NOT NULL, `reason` TEXT NOT NULL, `status` TEXT NOT NULL, `depositHeld` INTEGER NOT NULL, `pendingRentDeducted` INTEGER NOT NULL, `otherDeductions` INTEGER NOT NULL, `deductionNote` TEXT NOT NULL, `netRefundAmount` INTEGER NOT NULL, `settledAtMillis` INTEGER)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `maintenance_issues` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `roomId` INTEGER, `roomNumberLabel` TEXT NOT NULL, `title` TEXT NOT NULL, `category` TEXT NOT NULL, `priority` TEXT NOT NULL, `status` TEXT NOT NULL, `description` TEXT NOT NULL, `raisedByTenantId` INTEGER, `raisedByName` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, `resolvedAtMillis` INTEGER)"
        )

        // 2. Add any columns missing from pre-v7 table definitions without touching existing rows
        ensureColumns(
            db,
            table = "user_session",
            columns = listOf(
                "role" to "TEXT NOT NULL DEFAULT 'NONE'",
                "loggedInTenantId" to "INTEGER"
            )
        )

        ensureColumns(
            db,
            table = "pg_profile",
            columns = listOf(
                "propertyName" to "TEXT NOT NULL DEFAULT 'My PG Residence'",
                "address" to "TEXT NOT NULL DEFAULT ''",
                "managerName" to "TEXT NOT NULL DEFAULT ''",
                "managerPhone" to "TEXT NOT NULL DEFAULT ''",
                "currencySymbol" to "TEXT NOT NULL DEFAULT '₹'",
                "rentDueDay" to "INTEGER NOT NULL DEFAULT 5",
                "ownerPin" to "TEXT NOT NULL DEFAULT ''",
                "upiId" to "TEXT NOT NULL DEFAULT ''",
                "lateFeeEnabled" to "INTEGER NOT NULL DEFAULT 0",
                "lateFeeGraceDays" to "INTEGER NOT NULL DEFAULT 3",
                "lateFeeType" to "TEXT NOT NULL DEFAULT 'FLAT'",
                "lateFeeAmount" to "INTEGER NOT NULL DEFAULT 100",
                "themeMode" to "TEXT NOT NULL DEFAULT 'SYSTEM'"
            )
        )

        ensureColumns(
            db,
            table = "rooms",
            columns = listOf(
                "roomNumber" to "TEXT NOT NULL DEFAULT ''",
                "floor" to "INTEGER NOT NULL DEFAULT 1",
                "totalBeds" to "INTEGER NOT NULL DEFAULT 1",
                "rentPerBed" to "INTEGER NOT NULL DEFAULT 0",
                "securityDeposit" to "INTEGER NOT NULL DEFAULT 0",
                "hasAc" to "INTEGER NOT NULL DEFAULT 0",
                "hasAttachedBath" to "INTEGER NOT NULL DEFAULT 1",
                "notes" to "TEXT NOT NULL DEFAULT ''",
                "createdAt" to "INTEGER NOT NULL DEFAULT 0"
            )
        )

        ensureColumns(
            db,
            table = "tenants",
            columns = listOf(
                "roomId" to "INTEGER NOT NULL DEFAULT 0",
                "bedLabel" to "TEXT NOT NULL DEFAULT ''",
                "fullName" to "TEXT NOT NULL DEFAULT ''",
                "phone" to "TEXT NOT NULL DEFAULT ''",
                "emergencyContact" to "TEXT NOT NULL DEFAULT ''",
                "idProofType" to "TEXT NOT NULL DEFAULT 'Aadhaar'",
                "idProofNumber" to "TEXT NOT NULL DEFAULT ''",
                "monthlyRent" to "INTEGER NOT NULL DEFAULT 0",
                "securityDeposit" to "INTEGER NOT NULL DEFAULT 0",
                "checkInDateMillis" to "INTEGER NOT NULL DEFAULT 0",
                "checkOutDateMillis" to "INTEGER",
                "isActive" to "INTEGER NOT NULL DEFAULT 1",
                "notes" to "TEXT NOT NULL DEFAULT ''"
            )
        )

        val rentAdded = ensureColumns(
            db,
            table = "rent_records",
            columns = listOf(
                "tenantId" to "INTEGER NOT NULL DEFAULT 0",
                "roomId" to "INTEGER NOT NULL DEFAULT 0",
                "billingMonth" to "TEXT NOT NULL DEFAULT ''",
                "baseRent" to "INTEGER NOT NULL DEFAULT 0",
                "electricityCharge" to "INTEGER NOT NULL DEFAULT 0",
                "extraAdjustment" to "INTEGER NOT NULL DEFAULT 0",
                "lateFeeApplied" to "INTEGER NOT NULL DEFAULT 0",
                "amountDue" to "INTEGER NOT NULL DEFAULT 0",
                "amountPaid" to "INTEGER NOT NULL DEFAULT 0",
                "status" to "TEXT NOT NULL DEFAULT 'PENDING'",
                "paymentMode" to "TEXT NOT NULL DEFAULT ''",
                "paidDateMillis" to "INTEGER",
                "note" to "TEXT NOT NULL DEFAULT ''",
                "submittedAmount" to "INTEGER NOT NULL DEFAULT 0",
                "submittedMode" to "TEXT NOT NULL DEFAULT ''",
                "submittedRef" to "TEXT NOT NULL DEFAULT ''",
                "submittedAtMillis" to "INTEGER"
            )
        )
        if ("baseRent" in rentAdded) {
            db.execSQL(
                """
                UPDATE `rent_records`
                SET `baseRent` = MAX(`amountDue` - `electricityCharge` - `extraAdjustment` - `lateFeeApplied`, 0)
                WHERE `baseRent` = 0 AND `amountDue` > 0
                """.trimIndent()
            )
        }

        ensureColumns(
            db,
            table = "move_out_notices",
            columns = listOf(
                "tenantId" to "INTEGER NOT NULL DEFAULT 0",
                "roomId" to "INTEGER NOT NULL DEFAULT 0",
                "tenantName" to "TEXT NOT NULL DEFAULT ''",
                "roomNumberLabel" to "TEXT NOT NULL DEFAULT ''",
                "noticeDateMillis" to "INTEGER NOT NULL DEFAULT 0",
                "plannedVacateDateMillis" to "INTEGER NOT NULL DEFAULT 0",
                "reason" to "TEXT NOT NULL DEFAULT ''",
                "status" to "TEXT NOT NULL DEFAULT 'REQUESTED'",
                "depositHeld" to "INTEGER NOT NULL DEFAULT 0",
                "pendingRentDeducted" to "INTEGER NOT NULL DEFAULT 0",
                "otherDeductions" to "INTEGER NOT NULL DEFAULT 0",
                "deductionNote" to "TEXT NOT NULL DEFAULT ''",
                "netRefundAmount" to "INTEGER NOT NULL DEFAULT 0",
                "settledAtMillis" to "INTEGER"
            )
        )

        ensureColumns(
            db,
            table = "maintenance_issues",
            columns = listOf(
                "roomId" to "INTEGER",
                "roomNumberLabel" to "TEXT NOT NULL DEFAULT 'Common Area'",
                "title" to "TEXT NOT NULL DEFAULT ''",
                "category" to "TEXT NOT NULL DEFAULT 'Plumbing'",
                "priority" to "TEXT NOT NULL DEFAULT 'MEDIUM'",
                "status" to "TEXT NOT NULL DEFAULT 'OPEN'",
                "description" to "TEXT NOT NULL DEFAULT ''",
                "raisedByTenantId" to "INTEGER",
                "raisedByName" to "TEXT NOT NULL DEFAULT ''",
                "createdAtMillis" to "INTEGER NOT NULL DEFAULT 0",
                "resolvedAtMillis" to "INTEGER"
            )
        )
    }

    private fun migrateV7ToV8(db: SupportSQLiteDatabase) {
        // Exact DDL exported in schemas/com.example.data.local.PgDatabase/8.json
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `payments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `rentRecordId` INTEGER NOT NULL, `tenantId` INTEGER NOT NULL, `amount` INTEGER NOT NULL, `paymentMode` TEXT NOT NULL, `paidAtMillis` INTEGER NOT NULL, `referenceNote` TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_payments_rentRecordId` ON `payments` (`rentRecordId`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_payments_tenantId` ON `payments` (`tenantId`)"
        )
        // Migrate any existing paid/partial rent_records amounts into one payment row per bill
        db.execSQL(
            """
            INSERT INTO `payments` (`rentRecordId`, `tenantId`, `amount`, `paymentMode`, `paidAtMillis`, `referenceNote`)
            SELECT
                `id`,
                `tenantId`,
                `amountPaid`,
                CASE WHEN `paymentMode` != '' THEN `paymentMode` ELSE 'Migrated Payment' END,
                COALESCE(`paidDateMillis`, 0),
                CASE WHEN `note` != '' THEN `note` ELSE 'Migrated from rent record' END
            FROM `rent_records`
            WHERE `amountPaid` > 0
              AND NOT EXISTS (SELECT 1 FROM `payments` p WHERE p.`rentRecordId` = `rent_records`.`id`)
            """.trimIndent()
        )
    }

    private fun migrateV8ToV9(db: SupportSQLiteDatabase) {
        ensureColumns(
            db,
            table = "rent_records",
            columns = listOf(
                "lateFeeWaived" to "INTEGER NOT NULL DEFAULT 0"
            )
        )
    }

    private fun ensureColumns(
        db: SupportSQLiteDatabase,
        table: String,
        columns: List<Pair<String, String>>
    ): Set<String> {
        val existing = getExistingColumns(db, table)
        val added = mutableSetOf<String>()
        for ((columnName, columnDef) in columns) {
            if (columnName !in existing) {
                db.execSQL("ALTER TABLE `$table` ADD COLUMN `$columnName` $columnDef")
                added.add(columnName)
            }
        }
        return added
    }

    private fun getExistingColumns(db: SupportSQLiteDatabase, table: String): Set<String> {
        val columns = mutableSetOf<String>()
        db.query("PRAGMA table_info(`$table`)").use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            if (nameIdx >= 0) {
                while (cursor.moveToNext()) {
                    columns.add(cursor.getString(nameIdx))
                }
            }
        }
        return columns
    }
}
