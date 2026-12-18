package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AccountEntity::class,
        CashMovementEntity::class,
        InstrumentEntity::class,
        TradeEntity::class,
        TradeLegEntity::class,
        TagEntity::class,
        ChecklistItemEntity::class,
        DailyReviewEntity::class,
        RiskRuleEntity::class,
        SettingEntity::class,
        ConsentEntity::class,
        LessonProgressEntity::class,
        BrokerProfileEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class TracerDatabase : RoomDatabase() {
    abstract fun tracerDao(): TracerDao

    companion object {
        @Volatile
        private var INSTANCE: TracerDatabase? = null

        fun getInstance(context: Context): TracerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TracerDatabase::class.java,
                    "tracer_local.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
