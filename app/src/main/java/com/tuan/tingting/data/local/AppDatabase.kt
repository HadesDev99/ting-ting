package com.tuan.tingting.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TransactionEntity::class, AppRuleEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun appRuleDao(): AppRuleDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN eventType TEXT NOT NULL DEFAULT 'INCOMING'"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS app_rules (" +
                        "packageName TEXT NOT NULL, " +
                        "appName TEXT NOT NULL, " +
                        "isEnabled INTEGER NOT NULL, " +
                        "modeName TEXT NOT NULL, " +
                        "includeKeywordsCsv TEXT NOT NULL, " +
                        "excludeKeywordsCsv TEXT NOT NULL, " +
                        "playChime INTEGER NOT NULL, " +
                        "readContent INTEGER NOT NULL, " +
                        "isCustomApp INTEGER NOT NULL, " +
                        "PRIMARY KEY(packageName))"
                )
            }
        }

        fun create(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "tingting.db"
            )
                .addMigrations(MIGRATION_1_2)
                .build()
        }
    }
}
