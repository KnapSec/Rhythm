package com.knapsec.rhythm.data.repository

import com.knapsec.rhythm.core.model.Activity
import com.knapsec.rhythm.data.db.ActivityDao
import com.knapsec.rhythm.data.db.toDomain
import com.knapsec.rhythm.data.db.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ActivityRepository(private val dao: ActivityDao) {

    fun observeAll(): Flow<List<Activity>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    suspend fun enabled(): List<Activity> = dao.enabled().map { it.toDomain() }

    suspend fun all(): List<Activity> = dao.all().map { it.toDomain() }

    suspend fun byId(id: Long): Activity? = dao.byId(id)?.toDomain()

    /** Returns the assigned id, so a freshly created routine can be scheduled immediately. */
    suspend fun create(routine: Activity): Long = dao.insert(routine.copy(id = 0).toEntity())

    suspend fun update(routine: Activity) = dao.upsert(routine.toEntity())

    /**
     * Restore-from-backup, not create: every id is kept exactly as exported.
     *
     * `create()` deliberately zeroes the id so Room assigns a fresh one; that is wrong
     * here, because the imported occurrence history's `activityId` foreign keys were
     * captured against the *original* ids. Upserting by the original id is what keeps a
     * restored routine and its restored history pointing at each other.
     */
    suspend fun restoreAll(routines: List<Activity>) = dao.upsertAll(routines.map { it.toEntity() })

    suspend fun delete(id: Long) = dao.deleteById(id)

    suspend fun isEmpty(): Boolean = dao.count() == 0
}
