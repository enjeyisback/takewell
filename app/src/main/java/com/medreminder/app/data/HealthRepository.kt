package com.medreminder.app.data

import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** What each Health tile records. Units are fixed per kind for v1 (metric, as used in India). */
enum class HealthKind(val key: String, val unit: String, val twoValues: Boolean = false) {
    Water("water", "ml"),
    Mood("mood", "1-5"),
    Sleep("sleep", "h"),
    BloodPressure("bp", "mmHg", twoValues = true),
    Glucose("glucose", "mg/dL"),
    HbA1c("hba1c", "%"),
    Weight("weight", "kg"),
    Temperature("temp", "°C"),
    SpO2("spo2", "%");

    companion object { fun of(key: String) = entries.first { it.key == key } }
}

/** Health readings (S13–S14). No alarms involved, so no lock or rearm. */
class HealthRepository(private val db: AppDatabase, private val zone: () -> ZoneId = ZoneId::systemDefault) {
    private val dao get() = db.health()

    fun observeRange(profileId: String, from: LocalDate, to: LocalDate): Flow<List<HealthReadingEntity>> =
        dao.observeRange(profileId, from.toString(), to.toString())

    fun observeKind(profileId: String, kind: HealthKind, limit: Int = 100) = dao.observeKind(profileId, kind.key, limit)

    suspend fun log(profileId: String, kind: HealthKind, value: Double, value2: Double? = null, at: Long = System.currentTimeMillis()) {
        dao.insert(HealthReadingEntity(
            UUID.randomUUID().toString(), profileId, kind.key, value, value2, kind.unit, at,
            Instant.ofEpochMilli(at).atZone(zone()).toLocalDate().toString(), createdAt = at, updatedAt = at,
        ))
    }

    suspend fun delete(id: String) = dao.delete(id)
}
