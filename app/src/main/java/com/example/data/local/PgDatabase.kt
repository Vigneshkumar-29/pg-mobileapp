package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.MaintenanceIssueEntity
import com.example.data.model.MoveOutNoticeEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.PgProfileEntity
import com.example.data.model.RentRecordEntity
import com.example.data.model.RoomEntity
import com.example.data.model.TenantEntity
import com.example.data.model.UserSessionEntity

@Database(
    entities = [
        UserSessionEntity::class,
        PgProfileEntity::class,
        RoomEntity::class,
        TenantEntity::class,
        RentRecordEntity::class,
        PaymentEntity::class,
        MoveOutNoticeEntity::class,
        MaintenanceIssueEntity::class
    ],
    version = 9,
    exportSchema = true
)
abstract class PgDatabase : RoomDatabase() {
    abstract fun pgDao(): PgDao

    companion object {
        @Volatile
        private var INSTANCE: PgDatabase? = null

        fun getInstance(context: Context): PgDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PgDatabase::class.java,
                    "nestpg_database.db"
                )
                    .addMigrations(*PgMigrations.ALL_MIGRATIONS)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        /**
         * Creates an ephemeral, isolated in-memory Room database for debug-only demo sessions
         * so demo reads and writes can never touch `nestpg_database.db`.
         */
        fun createInMemoryDemoInstance(context: Context): PgDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                PgDatabase::class.java
            ).build()
        }
    }
}
