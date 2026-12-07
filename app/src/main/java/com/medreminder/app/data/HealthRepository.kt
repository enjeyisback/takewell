package com.medreminder.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** What each Health tile records. Units are fixed per kind for v1 (metric, as used in India). */
/** [range] (and [range2] for the bottom number of blood pressure) are what a person can actually measure; anything outside is a typo. */
enum class HealthKind(
    val key: String, val unit: String, val range: ClosedFloatingPointRange<Double>,
    val twoValues: Boolean = false, val range2: ClosedFloatingPointRange<Double>? = null,
) {
    Water("water", "ml", 1.0..5000.0),
    Mood("mood", "1-5", 1.0..5.0),
    Sleep("sleep", "h", 0.25..24.0),
    BloodPressure("bp", "mmHg", 50.0..300.0, twoValues = true, range2 = 20.0..200.0),
    Glucose("glucose", "mg/dL", 10.0..1000.0),
    HbA1c("hba1c", "%", 2.0..20.0),
    Weight("weight", "kg", 1.0..400.0),
    Temperature("temp", "°C", 30.0..45.0),
    SpO2("spo2", "%", 50.0..100.0);

    fun isPlausible(v: Double, v2: Double?): Boolean {
        if (v !in range) return false
        if (!twoValues) return true
        return v2 != null && v2 in range2!! && v2 < v
    }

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

    /** Water logged on [date], in ml (for the water reminder: stop once the goal is reached). */
    suspend fun waterOn(profileId: String, date: LocalDate): Double =
        dao.observeRange(profileId, date.toString(), date.toString()).first().filter { it.kind == HealthKind.Water.key }.sumOf { it.value }
}
