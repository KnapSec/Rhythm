package com.knapsec.rhythm.data.repository

import com.knapsec.rhythm.core.model.Routine
import com.knapsec.rhythm.data.db.RoutineDao
import com.knapsec.rhythm.data.db.toDomain
import com.knapsec.rhythm.data.db.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoutineRepository(private val dao: RoutineDao) {

    fun observeAll(): Flow<List<Routine>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    suspend fun enabled(): List<Routine> = dao.enabled().map { it.toDomain() }

    suspend fun all(): List<Routine> = dao.all().map { it.toDomain() }

    suspend fun byId(id: Long): Routine? = dao.byId(id)?.toDomain()

    /** Returns the assigned id, so a freshly created routine can be scheduled immediately. */
    suspend fun create(routine: Routine): Long = dao.insert(routine.copy(id = 0).toEntity())

    suspend fun update(routine: Routine) = dao.upsert(routine.toEntity())

    suspend fun delete(id: Long) = dao.deleteById(id)

    suspend fun isEmpty(): Boolean = dao.count() == 0
}
