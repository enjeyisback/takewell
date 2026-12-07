package com.medreminder.app.data

import androidx.room.withTransaction
import com.medreminder.app.domain.ScheduleEngine
import com.medreminder.app.domain.ScheduleSpec
import com.medreminder.app.domain.TimeSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

/** Called after every write so the single pending system alarm always matches the data. */
fun interface Rearmer { suspend fun rearm() }

data class NewMedication(
    val name: String,
    val strength: Double?,
    val strengthUnit: String?,
    val doseUnit: String,
    val mealInstruction: String,
    val kind: String,                 // daily | weekdays | every_n_days | prn
    val times: List<Pair<LocalTime, Double>>,
    val weekdaysMask: Int? = null,
    val intervalN: Int? = null,
)

/**
 * All dose writes go through here: one Mutex + one Room transaction per operation, then rearm().
 * The alarm receiver, a widget tap and the daily job can never interleave a read-modify-write.
 */
class DoseRepository(
    private val db: AppDatabase,
    private val rearmer: Rearmer,
    private val now: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val lock = Mutex()
    private val doses get() = db.doses()
    private val meds get() = db.medications()

    private suspend fun <T> write(block: suspend () -> T): T {
        val result = lock.withLock { db.withTransaction { block() } }
        rearmer.rearm()
        return result
    }

    private fun id() = UUID.randomUUID().toString()

    // ---- reads ----
    fun observeDay(profileId: String, date: LocalDate): Flow<List<DoseWithMed>> = doses.observeDay(profileId, date.toString())
    fun observeRinging(): Flow<List<DoseWithMed>> = doses.observeRinging()
    fun observeMedCount(profileId: String): Flow<Int> = meds.observeCount(profileId)
    fun today(): LocalDate = Instant.ofEpochMilli(now()).atZone(zone()).toLocalDate()

    suspend fun ensureSelf(): ProfileEntity = lock.withLock {
        db.profiles().self() ?: ProfileEntity(id(), "Me", isSelf = true, createdAt = now(), updatedAt = now())
            .also { db.profiles().insert(it) }
    }

    // ---- writes ----
    suspend fun createMedication(profileId: String, m: NewMedication): String = write {
        val t = now()
        val medId = id()
        val schedId = id()
        meds.insertMed(MedicationEntity(medId, profileId, m.name.trim(), strength = m.strength, strengthUnit = m.strengthUnit,
            doseUnit = m.doseUnit, mealInstruction = m.mealInstruction, createdAt = t, updatedAt = t))
        meds.insertSchedule(ScheduleEntity(schedId, medId, m.kind, intervalN = m.intervalN, weekdaysMask = m.weekdaysMask,
            startDate = today().toString(), createdAt = t, updatedAt = t))
        meds.insertTimes(m.times.distinctBy { it.first }.map { (time, amt) -> ScheduleTimeEntity(id(), schedId, "%02d:%02d".format(time.hour, time.minute), amt) })
        generateFor(meds.active().first { it.id == medId })
        medId
    }

    /** Daily job, boot and app start: top up the rolling window for every active medication. */
    suspend fun regenerateAll() = write { meds.active().forEach { generateFor(it) } }

    /** Time zone or clock changed: rebuild future upcoming doses in the new zone. History is untouched. */
    suspend fun onClockChanged() = write {
        val t = now()
        meds.active().forEach { doses.deleteFutureUpcoming(it.id, t); generateFor(it) }
    }

    private suspend fun generateFor(med: MedicationEntity) {
        val sched = meds.schedule(med.id) ?: return
        val times = meds.times(sched.id).map { TimeSpec(LocalTime.parse(it.localTime), it.amount) }
        val spec = ScheduleSpec(
            sched.kind, LocalDate.parse(sched.startDate), sched.endDate?.let(LocalDate::parse),
            sched.intervalN, sched.weekdaysMask, sched.cycleOnDays, sched.cycleOffDays,
        )
        val t = now()
        val z = zone()
        val from = Instant.ofEpochMilli(t - 60_000)
        val to = Instant.ofEpochMilli(t).atZone(z).toLocalDate().plusDays(WINDOW_DAYS + 1).atStartOfDay(z).toInstant()
        val rows = ScheduleEngine.occurrences(spec, times, from, to, z).map { o ->
            DoseEntity(id(), med.id, med.profileId, scheduledAt = o.at.toEpochMilli(), localDate = o.localDate.toString(),
                amount = o.amount, fireAt = o.at.toEpochMilli(), createdAt = t, updatedAt = t)
        }
        doses.insertIgnore(rows)
    }

    /** Alarm fired: everything due now rings together. Returns how many are ringing. */
    suspend fun fireDue(): Int = write {
        val t = now()
        val due = doses.dueBy(t + 30_000).filter { (it.fireAt ?: 0) > t - STALE_MS }
        if (due.isNotEmpty()) doses.setRinging(due.map { it.id }, t)
        doses.ringing().size
    }

    suspend fun take(ids: List<String>, source: String) = write { ids.forEach { doses.close(it, DoseStatus.TAKEN, now(), source) } }
    suspend fun skip(ids: List<String>, source: String) = write { ids.forEach { doses.close(it, DoseStatus.SKIPPED, now(), source) } }
    suspend fun snooze(ids: List<String>, minutes: Int) = write { val t = now(); ids.forEach { doses.snooze(it, t + minutes * 60_000L, t) } }
    suspend fun snoozeUntil(ids: List<String>, until: Long) = write { val t = now(); ids.forEach { doses.snooze(it, until, t) } }

    /**
     * Ringing went unanswered: re-ring later, and after [MAX_ROUNDS] rounds record it as missed
     * (the original's "countdown restarts", plus the auto-dismiss reviewers asked for).
     */
    suspend fun unanswered(reRingMinutes: Int) = write {
        val t = now()
        doses.ringing().forEach { d ->
            if (d.snoozeCount + 1 >= MAX_ROUNDS) doses.close(d.id, DoseStatus.MISSED, t, "auto_dismiss")
            else doses.snooze(d.id, t + reRingMinutes * 60_000L, t)
        }
    }

    /** App start: doses left 'ringing' by a dead process ring again in a few seconds. */
    suspend fun recoverStaleRinging() = write { val t = now(); doses.requeueStaleRinging(before = t - 30_000, at = t + 5_000) }

    suspend fun ringingIds(): List<String> = doses.ringing().map { it.id }

    companion object {
        const val WINDOW_DAYS = 2L
        const val MAX_ROUNDS = 3
        /** Doses older than this are left for the missed-dose sweep instead of ringing late. */
        const val STALE_MS = 6 * 60 * 60 * 1000L
    }
}
