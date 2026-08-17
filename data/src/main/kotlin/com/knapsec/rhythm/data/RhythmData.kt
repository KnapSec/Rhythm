package com.knapsec.rhythm.data

import android.content.Context
import com.knapsec.rhythm.data.db.RhythmDatabase
import com.knapsec.rhythm.data.repository.ActivityRepository
import com.knapsec.rhythm.data.repository.AlarmRepository
import com.knapsec.rhythm.data.repository.GamificationRepository
import com.knapsec.rhythm.data.repository.OccurrenceRepository
import com.knapsec.rhythm.data.repository.ReliabilityRepository
import com.knapsec.rhythm.data.settings.SettingsRepository

/**
 * The only way into Rhythm's persistence.
 *
 * The database itself is private on purpose. Room is an `implementation` dependency of
 * this module, so `RoomDatabase` is not even on the compile classpath of anything above
 * — which means a UI screen or a broadcast receiver *cannot* obtain a DAO and issue its
 * own query, however tempting that is at 2am. The compiler enforces the boundary rather
 * than a code review.
 *
 * Construction is lazy throughout, because broadcast receivers build this on a cold
 * start while the device is waking from Doze. Opening a database a given receiver will
 * never touch is wasted time in a budget measured in seconds.
 */
class RhythmData(context: Context) {

    private val appContext = context.applicationContext
    private val database by lazy { RhythmDatabase.get(appContext) }

    val activities by lazy { ActivityRepository(database.activityDao()) }
    val occurrences by lazy { OccurrenceRepository(database.occurrenceDao()) }
    val gamification by lazy { GamificationRepository(database.badgeDao()) }
    val alarms by lazy { AlarmRepository(database.alarmDao()) }
    val reliability by lazy { ReliabilityRepository(database.reliabilityDao()) }
    val settings by lazy { SettingsRepository(appContext) }
}
