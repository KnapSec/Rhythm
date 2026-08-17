package com.knapsec.rhythm.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ActivityEntity::class,
        OccurrenceEntity::class,
        BadgeUnlockEntity::class,
        ScheduledAlarmEntity::class,
        ReliabilityLogEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class RhythmDatabase : RoomDatabase() {

    abstract fun activityDao(): ActivityDao
    abstract fun occurrenceDao(): OccurrenceDao
    abstract fun badgeDao(): BadgeDao
    abstract fun alarmDao(): AlarmDao
    abstract fun reliabilityDao(): ReliabilityDao

    companion object {
        const val NAME = "rhythm.db"

        @Volatile
        private var instance: RhythmDatabase? = null

        fun get(context: Context): RhythmDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context.applicationContext).also { instance = it }
            }

        private fun build(context: Context): RhythmDatabase =
            Room.databaseBuilder(context, RhythmDatabase::class.java, NAME)
                // Deliberately NOT calling fallbackToDestructiveMigration().
                //
                // That convenience wipes the user's entire history on any schema change
                // the developer forgot to write a migration for — silently, and in a
                // local-only app there is no cloud copy to restore from. Every version
                // bump must ship a real migration and a test that runs it against the
                // committed previous schema. If that means a build fails loudly here,
                // that is the correct outcome.
                .build()
    }
}
