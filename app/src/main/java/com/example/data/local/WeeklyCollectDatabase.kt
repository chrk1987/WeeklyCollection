package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CustomerEntity::class,
        FinanceAccountEntity::class,
        PaymentEntity::class,
        AgentProfileEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class WeeklyCollectDatabase : RoomDatabase() {
    abstract fun weeklyCollectDao(): WeeklyCollectDao

    companion object {
        @Volatile
        private var INSTANCE: WeeklyCollectDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE payments ADD COLUMN receiptNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE payments SET receiptNumber = 'RCP-' || (1000 + id) WHERE receiptNumber = ''")
            }
        }

        fun getInstance(context: Context): WeeklyCollectDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WeeklyCollectDatabase::class.java,
                    "weekly_collect_db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
        }
    }
}
