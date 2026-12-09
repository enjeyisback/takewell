package com.medreminder.app.data

import androidx.room.withTransaction
import com.medreminder.app.domain.Occurrence
import com.medreminder.app.domain.ScheduleEngine
import com.medreminder.app.domain.ScheduleSpec
import com.medreminder.app.domain.TimeSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

/** Called after every write so the single pending system alarm always matches the data. */
fun interface Rearmer { suspend fun rearm() }

/** Posted when a medicine's count drops to its refill threshold (once per dip). */
fun interface StockAlerts { fun lowStock(medName: String, left: Double, unit: String) }

data class NewMedication(
    val name: String,
    val strength: Double?,
    val strengthUnit: String?,
    val doseUnit: String,
    val mealInstruction: String,
    val kind: String,                 // daily | weekdays | every_n_days | cycle | prn
    val times: List<Pair<LocalTime, Double>>,
    val weekdaysMask: Int? = null,
    val intervalN: Int? = null,
    val cycleOn: Int? = null,
    val cycleOff: Int? = null,
    val notes: String? = null,
    val stockEnabled: Boolean = false,
    val stockQty: Double? = null,
    val stockLowAt: Double? = null,
    val keepDoseSpacing: Boolean = false,
    val steps: List<Pair<Int, Double>> = emptyList(),   // tapering: (days, amount)
    val endDate: LocalDate? = null,                      // course length: last day with doses (inclusive)
)

/**
 * All dose writes go through here: one Mutex + one Room transaction per operation, then rearm().
 * The alarm receiver, a widget tap and the daily job can never interleave a read-modify-write.
 */
class DoseRepository(
    private val db: AppDatabase,
    private val rearmer: Rearmer,
    private val alerts: StockAlerts = StockAlerts { _, _, _ -> },
    private val now: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val lock = Mutex()
    private val doses get() = db.doses()
    private val meds get() = db.medications()
    private val profiles get() = db.profiles()

    private suspend fun <T> write(block: suspend () -> T): T {
        val result = lock.withLock { db.withTransaction { block() } }
        rearmer.rearm()
        return result
    }

    private fun id() = UUID.randomUUID().toString()
    private fun localDate(epoch: Long): LocalDate = Instant.ofEpochMilli(epoch).atZone(zone()).toLocalDate()

    // ---- reads ----
    fun observeDay(profileId: String, date: LocalDate): Flow<List<DoseWithMed>> = doses.observeDay(profileId, date.toString())
    /** The next dose still to come after [after] (stored ones only, i.e. within [WINDOW_DAYS]). */
    fun observeNextUpcoming(profileId: String, after: Long): Flow<DoseWithMed?> = doses.observeNextUpcoming(profileId, after)
    fun observeRange(profileId: String, from: LocalDate, to: LocalDate) = doses.observeRange(profileId, from.toString(), to.toString())
    fun observeHistoryForMed(medId: String, limit: Int = 20) = doses.observeHistoryForMed(medId, limit)
    fun observeRinging(): Flow<List<DoseWithMed>> = doses.observeRinging()
    fun observeMedCount(profileId: String): Flow<Int> = meds.observeCount(profileId)
    fun observeMeds(profileId: String): Flow<List<MedicationFull>> = meds.observeFullForProfile(profileId)
    fun observeMed(medId: String): Flow<MedicationFull?> = meds.observeFull(medId)
    fun observeProfiles(): Flow<List<ProfileEntity>> = profiles.observeAll()
    suspend fun getMed(medId: String): MedicationFull? = meds.getFull(medId)
    suspend fun getProfile(id: String): ProfileEntity? = profiles.get(id)
    fun today(): LocalDate = localDate(now())

    suspend fun ensureSelf(): ProfileEntity = lock.withLock {
        profiles.self() ?: ProfileEntity(id(), "Me", isSelf = true, createdAt = now(), updatedAt = now())
            .also { profiles.insert(it) }
    }

    /** Me tab: the person types their own name (or a family member's) in place of "Me". */
    suspend fun renameProfile(id: String, name: String) = lock.withLock {
        val clean = name.trim().take(40)
        if (clean.isEmpty()) return@withLock
        profiles.get(id)?.let { profiles.update(it.copy(name = clean, updatedAt = now())) }
    }

    suspend fun createProfile(name: String, kind: String): String = lock.withLock {
        val t = now()
        id().also { profiles.insert(ProfileEntity(it, name.trim(), kind = kind, createdAt = t, updatedAt = t)) }
    }

    // ---- medications ----
    suspend fun createMedication(profileId: String, m: NewMedication): String = write {
        val t = now()
        val medId = id()
        meds.insertMed(MedicationEntity(medId, profileId, m.name.trim(), createdAt = t, updatedAt = t).withFields(m, t))
        insertSchedule(medId, m, t)
        generateFor(meds.get(medId)!!)
        medId
    }

    /** Edit: fields change in place; the schedule is replaced and future upcoming doses rebuilt. History is never rewritten. */
    suspend fun updateMedication(medId: String, m: NewMedication) = write {
        val t = now()
        val old = meds.get(medId) ?: return@write
        meds.updateMed(old.copy(name = m.name.trim()).withFields(m, t))
        meds.deleteSchedule(medId)
        insertSchedule(medId, m, t)
        doses.deleteFutureUpcoming(medId, t)
        if (old.status == "active") generateFor(meds.get(medId)!!)
    }

    private fun MedicationEntity.withFields(m: NewMedication, t: Long) = copy(
        strength = m.strength, strengthUnit = m.strengthUnit, doseUnit = m.doseUnit, mealInstruction = m.mealInstruction,
        notes = m.notes?.trim()?.ifEmpty { null }, stockEnabled = m.stockEnabled,
        stockQty = if (m.stockEnabled) m.stockQty else null, stockLowAt = if (m.stockEnabled) m.stockLowAt else null,
        stockAlertedAt = if (m.stockEnabled && (m.stockQty ?: 0.0) > (m.stockLowAt ?: -1.0)) null else stockAlertedAt,
        updatedAt = t,
    )

    private suspend fun insertSchedule(medId: String, m: NewMedication, t: Long) {
        val schedId = id()
        meds.insertSchedule(ScheduleEntity(schedId, medId, m.kind, intervalN = m.intervalN, weekdaysMask = m.weekdaysMask,
            cycleOnDays = m.cycleOn, cycleOffDays = m.cycleOff, keepDoseSpacing = m.keepDoseSpacing, startDate = today().toString(),
            endDate = m.endDate?.toString(), createdAt = t, updatedAt = t))
        meds.insertTimes(m.times.distinctBy { it.first }.map { (time, amt) -> ScheduleTimeEntity(id(), schedId, "%02d:%02d".format(time.hour, time.minute), amt) })
        if (m.steps.isNotEmpty()) meds.insertSteps(m.steps.mapIndexed { i, (days, amt) -> ScheduleStepEntity(id(), schedId, i, days, amt) })
    }

    /** Pause / resume / archive. Archive is how "delete" works: the medicine disappears, its history stays. */
    suspend fun setStatus(medId: String, status: String) = write {
        val t = now()
        val med = meds.get(medId) ?: return@write
        meds.updateMed(med.copy(status = status, updatedAt = t))
        if (status == "active") generateFor(med.copy(status = status)) else doses.deleteFutureUpcoming(medId, t)
    }

    /** Pause or resume every medicine of a profile (Meds tab). Archived ones are left alone. */
    suspend fun setAllPaused(profileId: String, paused: Boolean) {
        val from = if (paused) "active" else "paused"
        meds.observeFullForProfile(profileId).first().filter { it.med.status == from }.forEach { setStatus(it.med.id, if (paused) "paused" else "active") }
    }

    /** Catch-up answer for a past dose: closes an open one, or corrects one already recorded as missed. */
    suspend fun answerPast(id: String, taken: Boolean) = write {
        val t = now(); val status = if (taken) DoseStatus.TAKEN else DoseStatus.SKIPPED
        val changed = doses.close(id, status, t, "catch_up") == 1 || doses.amendMissed(id, status, t, "catch_up") == 1
        if (changed && taken) doses.get(id)?.let { useStock(it.medicationId, it.amount) }
    }

    fun observeUnanswered(profileId: String, before: Long): Flow<List<DoseWithMed>> = doses.observeUnanswered(profileId, today().toString(), before)

    suspend fun refill(medId: String, add: Double) = write {
        val med = meds.get(medId) ?: return@write
        meds.updateMed(med.copy(stockEnabled = true, stockQty = (med.stockQty ?: 0.0) + add, stockAlertedAt = null, updatedAt = now()))
    }

    /** Daily job, boot and app start: record long-past doses as missed, then top up the window. */
    suspend fun regenerateAll() = write {
        val t = now()
        doses.markMissedBefore(cutoff = t - STALE_MS, now = t)
        meds.active().forEach { generateFor(it) }
    }

    /** Time zone or clock changed: rebuild future upcoming doses in the new zone. History is untouched. */
    suspend fun onClockChanged() = write {
        val t = now()
        meds.active().forEach { doses.deleteFutureUpcoming(it.id, t); generateFor(it) }
    }

    private suspend fun specFor(med: MedicationEntity): Pair<ScheduleSpec, List<TimeSpec>>? {
        val sched = meds.schedule(med.id) ?: return null
        val times = meds.times(sched.id).map { TimeSpec(LocalTime.parse(it.localTime), it.amount) }
        return ScheduleSpec(
            sched.kind, LocalDate.parse(sched.startDate), sched.endDate?.let(LocalDate::parse),
            sched.intervalN, sched.weekdaysMask, sched.cycleOnDays, sched.cycleOffDays,
            meds.steps(sched.id).map { it.durationDays to it.amount },
        ) to times
    }

    /** Doses a future day will have, computed but not stored (rows exist only [WINDOW_DAYS] ahead). Read-only. */
    suspend fun previewDay(profileId: String, date: LocalDate): List<Pair<MedicationEntity, Occurrence>> = previewRange(profileId, date, date)

    /** Like [previewDay] for every day from [first] to [last], inclusive. */
    suspend fun previewRange(profileId: String, first: LocalDate, last: LocalDate): List<Pair<MedicationEntity, Occurrence>> {
        val z = zone()
        val from = first.atStartOfDay(z).toInstant(); val to = last.plusDays(1).atStartOfDay(z).toInstant()
        return meds.active().filter { it.profileId == profileId && it.status == "active" }.flatMap { med ->
            val (spec, times) = specFor(med) ?: return@flatMap emptyList()
            ScheduleEngine.occurrences(spec, times, from, to, z).map { med to it }
        }.sortedBy { it.second.at }
    }

    private suspend fun generateFor(med: MedicationEntity) {
        if (med.status != "active") return
        val (spec, times) = specFor(med) ?: return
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

    // ---- doses ----
    /** Alarm fired: everything due now rings together. Returns how many are ringing. */
    suspend fun fireDue(): Int = write {
        val t = now()
        val due = doses.dueBy(t + 30_000).filter { (it.fireAt ?: 0) > t - STALE_MS }
        if (due.isNotEmpty()) doses.setRinging(due.map { it.id }, t)
        doses.ringing().size
    }

    suspend fun take(ids: List<String>, source: String) = write {
        ids.forEach { id ->
            if (doses.close(id, DoseStatus.TAKEN, now(), source) == 1) doses.get(id)?.let { useStock(it.medicationId, it.amount); keepSpacing(it) }
        }
    }

    /** "Keep dose spacing": a dose taken late pushes the next one of the same medicine back by the same amount. */
    private suspend fun keepSpacing(taken: DoseEntity) {
        val sched = meds.schedule(taken.medicationId) ?: return
        val planned = taken.scheduledAt ?: return
        val late = (taken.actionAt ?: return) - planned
        if (!sched.keepDoseSpacing || late <= 60_000) return
        val next = doses.nextOpenAfter(taken.medicationId, planned) ?: return
        val at = (next.scheduledAt ?: return) + late
        doses.shift(next.id, at, now())
    }

    /** Mute one dose: it stays on Today and counts, but its alarm does not ring. Unmute restores the alarm. */
    suspend fun setMuted(id: String, muted: Boolean) = write { doses.setMuted(id, muted, now()) }

    suspend fun skip(ids: List<String>, source: String) = write { ids.forEach { doses.close(it, DoseStatus.SKIPPED, now(), source) } }
    suspend fun snooze(ids: List<String>, minutes: Int) = write { val t = now(); ids.forEach { doses.snooze(it, t + minutes * 60_000L, t) } }
    suspend fun snoozeUntil(ids: List<String>, until: Long) = write { val t = now(); ids.forEach { doses.snooze(it, until, t) } }

    /** As-needed or extra dose: a taken row with no slot. Returns minutes since the previous one, if any. */
    suspend fun logDose(medId: String, amount: Double, kind: String = "prn") = write {
        val t = now()
        val med = meds.get(medId) ?: return@write
        doses.insert(DoseEntity(id(), medId, med.profileId, kind = kind, scheduledAt = null, localDate = localDate(t).toString(),
            amount = amount, status = DoseStatus.TAKEN, fireAt = null, actionAt = t, actionSource = "today", createdAt = t, updatedAt = t))
        useStock(medId, amount)
    }

    /**
     * Fix a mistake on a recorded scheduled dose: taken, skipped, or back to not answered
     * ([DoseStatus.UPCOMING], only while its time is still ahead). Stock follows the change.
     */
    suspend fun correct(id: String, status: String) = write {
        val d = doses.get(id) ?: return@write
        if (d.status == status || d.status in DoseStatus.OPEN) return@write
        val t = now()
        val changed = if (status == DoseStatus.UPCOMING) {
            val at = d.scheduledAt ?: return@write
            if (at <= t) return@write
            doses.reopen(id, at, t)
        } else {
            // Taken after the fact: record it at its planned time when that has passed.
            val at = if (status == DoseStatus.TAKEN) minOf(t, d.scheduledAt ?: t) else t
            doses.amend(id, status, at, t)
        }
        if (changed != 1) return@write
        val wasTaken = d.status == DoseStatus.TAKEN; val isTaken = status == DoseStatus.TAKEN
        if (wasTaken && !isTaken) returnStock(d.medicationId, d.amount)
        if (!wasTaken && isTaken) useStock(d.medicationId, d.amount)
    }

    /** Delete an as-needed or extra dose logged by mistake; its stock goes back. */
    suspend fun deleteExtra(id: String) = write {
        val d = doses.get(id) ?: return@write
        if (doses.deleteUnscheduled(id) == 1 && d.status == DoseStatus.TAKEN) returnStock(d.medicationId, d.amount)
    }

    private suspend fun returnStock(medId: String, amount: Double) {
        val med = meds.get(medId) ?: return
        if (!med.stockEnabled || med.stockQty == null) return
        val left = med.stockQty + amount
        val low = med.stockLowAt != null && left <= med.stockLowAt
        meds.updateMed(med.copy(stockQty = left, stockAlertedAt = if (low) med.stockAlertedAt else null, updatedAt = now()))
    }

    private suspend fun useStock(medId: String, amount: Double) {
        val med = meds.get(medId) ?: return
        if (!med.stockEnabled || med.stockQty == null) return
        val left = (med.stockQty - amount).coerceAtLeast(0.0)
        val low = med.stockLowAt != null && left <= med.stockLowAt
        meds.updateMed(med.copy(stockQty = left, stockAlertedAt = if (low) (med.stockAlertedAt ?: now()) else null, updatedAt = now()))
        if (low && med.stockAlertedAt == null) alerts.lowStock(med.name, left, med.doseUnit)
    }

    /**
     * Ringing went unanswered: re-ring later, and after [MAX_ROUNDS] rounds record it as missed
     * (the original's "countdown restarts", plus the auto-dismiss reviewers asked for).
     */
    suspend fun unanswered(reRingMinutes: Int, maxRounds: Int = MAX_ROUNDS) = write {
        val t = now()
        doses.ringing().forEach { d ->
            if (d.snoozeCount + 1 >= maxRounds) doses.close(d.id, DoseStatus.MISSED, t, "auto_dismiss")
            else doses.snooze(d.id, t + reRingMinutes * 60_000L, t)
        }
    }

    /** App start: doses left 'ringing' by a dead process ring again in a few seconds. */
    suspend fun recoverStaleRinging() = write { val t = now(); doses.requeueStaleRinging(before = t - 30_000, at = t + 5_000) }

    suspend fun ringingIds(): List<String> = doses.ringing().map { it.id }

    suspend fun exportBackup(): String = lock.withLock { Backup.export(db) }

    /** Replaces everything with the backup, then rebuilds upcoming doses and re-arms. */
    suspend fun restoreBackup(json: String) {
        lock.withLock { Backup.restore(db, json) }
        regenerateAll()
    }

    /** Settings → Delete all data. */
    suspend fun deleteAll() {
        lock.withLock { db.clearAllTables() } // not allowed inside a transaction
        rearmer.rearm()
    }

    companion object {
        const val WINDOW_DAYS = 2L
        const val MAX_ROUNDS = 3
        /** Doses older than this are recorded as missed instead of ringing late. */
        const val STALE_MS = 6 * 60 * 60 * 1000L
    }
}
