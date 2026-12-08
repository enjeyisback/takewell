package com.medreminder.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

private const val DOSE_WITH_MED = """
    SELECT d.*, m.name AS med_name, m.strength AS med_strength, m.strength_unit AS med_strength_unit,
           m.dose_unit AS med_dose_unit, m.meal_instruction AS med_meal,
           p.name AS profile_name, p.is_self AS profile_is_self
    FROM dose d JOIN medication m ON m.id = d.medication_id JOIN profile p ON p.id = d.profile_id
"""

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE is_self = 1 LIMIT 1")
    suspend fun self(): ProfileEntity?

    @Query("SELECT * FROM profile WHERE id = :id")
    suspend fun get(id: String): ProfileEntity?

    @Query("SELECT * FROM profile WHERE id = :id")
    fun observe(id: String): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE archived_at IS NULL ORDER BY is_self DESC, sort_order, created_at")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Insert suspend fun insert(p: ProfileEntity)
    @Update suspend fun update(p: ProfileEntity)
}

@Dao
interface MedicationDao {
    @Insert suspend fun insertMed(m: MedicationEntity)
    @Insert suspend fun insertSchedule(s: ScheduleEntity)
    @Insert suspend fun insertTimes(t: List<ScheduleTimeEntity>)
    @Insert suspend fun insertSteps(s: List<ScheduleStepEntity>)

    @Query("SELECT * FROM schedule_step WHERE schedule_id = :scheduleId ORDER BY step_order")
    suspend fun steps(scheduleId: String): List<ScheduleStepEntity>
    @Update suspend fun updateMed(m: MedicationEntity)

    @Query("DELETE FROM schedule WHERE medication_id = :medId")
    suspend fun deleteSchedule(medId: String)

    @Query("SELECT * FROM medication WHERE id = :id")
    suspend fun get(id: String): MedicationEntity?

    @Query("SELECT * FROM medication WHERE status = 'active'")
    suspend fun active(): List<MedicationEntity>

    @Query("SELECT COUNT(*) FROM medication WHERE profile_id = :profileId AND status != 'archived'")
    fun observeCount(profileId: String): Flow<Int>

    @Query("SELECT * FROM schedule WHERE medication_id = :medId")
    suspend fun schedule(medId: String): ScheduleEntity?

    @Query("SELECT * FROM schedule_time WHERE schedule_id = :scheduleId ORDER BY local_time")
    suspend fun times(scheduleId: String): List<ScheduleTimeEntity>

    @Transaction
    @Query("SELECT * FROM medication WHERE profile_id = :profileId AND status != 'archived' ORDER BY status, name COLLATE NOCASE")
    fun observeFullForProfile(profileId: String): Flow<List<MedicationFull>>

    @Transaction
    @Query("SELECT * FROM medication WHERE id = :id")
    fun observeFull(id: String): Flow<MedicationFull?>

    @Transaction
    @Query("SELECT * FROM medication WHERE id = :id")
    suspend fun getFull(id: String): MedicationFull?
}

@Dao
interface DoseDao {
    /** Generator writes: duplicates (same med + slot) are ignored, which makes regeneration safe. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(doses: List<DoseEntity>)

    @Insert suspend fun insert(dose: DoseEntity)

    @Query("SELECT * FROM dose WHERE id = :id")
    suspend fun get(id: String): DoseEntity?

    @Query("$DOSE_WITH_MED WHERE d.profile_id = :profileId AND d.local_date = :date ORDER BY COALESCE(d.scheduled_at, d.action_at)")
    fun observeDay(profileId: String, date: String): Flow<List<DoseWithMed>>

    @Query("$DOSE_WITH_MED WHERE d.profile_id = :profileId AND d.status = 'upcoming' AND d.scheduled_at > :after ORDER BY d.scheduled_at LIMIT 1")
    fun observeNextUpcoming(profileId: String, after: Long): Flow<DoseWithMed?>

    /** Today's scheduled doses that are past and still unanswered (open) or were recorded as missed. */
    @Query("""$DOSE_WITH_MED WHERE d.profile_id = :profileId AND d.local_date = :date AND d.kind = 'scheduled'
              AND d.scheduled_at < :before AND d.status IN ('upcoming','missed') ORDER BY d.scheduled_at""")
    fun observeUnanswered(profileId: String, date: String, before: Long): Flow<List<DoseWithMed>>

    @Query("$DOSE_WITH_MED WHERE d.profile_id = :profileId AND d.local_date BETWEEN :from AND :to ORDER BY COALESCE(d.scheduled_at, d.action_at)")
    fun observeRange(profileId: String, from: String, to: String): Flow<List<DoseWithMed>>

    @Query("$DOSE_WITH_MED WHERE d.medication_id = :medId AND d.status IN ('taken','skipped','missed') ORDER BY COALESCE(d.action_at, d.scheduled_at) DESC LIMIT :limit")
    fun observeHistoryForMed(medId: String, limit: Int): Flow<List<DoseWithMed>>

    @Query("$DOSE_WITH_MED WHERE d.status = 'ringing' ORDER BY d.scheduled_at")
    fun observeRinging(): Flow<List<DoseWithMed>>

    @Query("SELECT * FROM dose WHERE status = 'ringing'")
    suspend fun ringing(): List<DoseEntity>

    /** The single next alarm: earliest open dose with a fire time. */
    @Query("SELECT MIN(fire_at) FROM dose WHERE status IN ('upcoming','snoozed') AND fire_at IS NOT NULL AND fire_at > :after")
    suspend fun nextFireAt(after: Long): Long?

    @Query("SELECT * FROM dose WHERE status IN ('upcoming','snoozed') AND fire_at IS NOT NULL AND fire_at <= :until")
    suspend fun dueBy(until: Long): List<DoseEntity>

    @Query("UPDATE dose SET status = 'ringing', updated_at = :now WHERE id IN (:ids) AND status IN ('upcoming','snoozed')")
    suspend fun setRinging(ids: List<String>, now: Long): Int

    /** Guarded: only an open dose can be closed, so a second tap (alarm + widget) is a no-op. */
    @Query("""UPDATE dose SET status = :status, action_at = :at, action_source = :source, fire_at = NULL, updated_at = :at
              WHERE id = :id AND status IN ('upcoming','ringing','snoozed')""")
    suspend fun close(id: String, status: String, at: Long, source: String): Int

    /** Catch-up: a dose recorded as missed can still be answered later as taken or skipped. */
    @Query("""UPDATE dose SET status = :status, action_at = :at, action_source = :source, updated_at = :at
              WHERE id = :id AND status = 'missed'""")
    suspend fun amendMissed(id: String, status: String, at: Long, source: String): Int

    @Query("""UPDATE dose SET status = 'snoozed', fire_at = :until, snooze_count = snooze_count + 1, updated_at = :now
              WHERE id = :id AND status IN ('upcoming','ringing','snoozed')""")
    suspend fun snooze(id: String, until: Long, now: Long): Int

    /** Missed-dose sweep: open doses whose slot is long past (never rang, phone off, permission missing). */
    @Query("""UPDATE dose SET status = 'missed', action_at = :now, action_source = 'backfill', fire_at = NULL, updated_at = :now
              WHERE status IN ('upcoming','snoozed') AND scheduled_at < :cutoff""")
    suspend fun markMissedBefore(cutoff: Long, now: Long): Int

    /** Ringing with no live service (process died mid-ring): hand back to the alarm to ring again. */
    @Query("UPDATE dose SET status = 'snoozed', fire_at = :at, updated_at = :at WHERE status = 'ringing' AND updated_at < :before")
    suspend fun requeueStaleRinging(before: Long, at: Long): Int

    @Query("SELECT * FROM dose WHERE medication_id = :medId AND status IN ('upcoming','snoozed') AND scheduled_at > :after ORDER BY scheduled_at LIMIT 1")
    suspend fun nextOpenAfter(medId: String, after: Long): DoseEntity?

    @Query("UPDATE dose SET scheduled_at = :at, fire_at = :at, updated_at = :now WHERE id = :id AND status IN ('upcoming','snoozed')")
    suspend fun shift(id: String, at: Long, now: Long): Int

    /** Muted = open dose with no fire time. Unmuting puts the alarm back at the planned time. */
    @Query("""UPDATE dose SET fire_at = CASE WHEN :muted THEN NULL ELSE scheduled_at END, updated_at = :now
              WHERE id = :id AND status IN ('upcoming','snoozed')""")
    suspend fun setMuted(id: String, muted: Boolean, now: Long): Int

    @Query("DELETE FROM dose WHERE medication_id = :medId AND status IN ('upcoming','snoozed') AND scheduled_at > :after")
    suspend fun deleteFutureUpcoming(medId: String, after: Long)

    /** Correction: a recorded dose (taken / skipped / missed) changed to another recorded answer. */
    @Query("""UPDATE dose SET status = :status, action_at = :at, action_source = 'edit', fire_at = NULL, updated_at = :now
              WHERE id = :id AND status IN ('taken','skipped','missed')""")
    suspend fun amend(id: String, status: String, at: Long, now: Long): Int

    /** Correction: a recorded dose goes back to not answered, with its alarm at [fireAt]. */
    @Query("""UPDATE dose SET status = 'upcoming', action_at = NULL, action_source = NULL, snooze_count = 0, fire_at = :fireAt, updated_at = :now
              WHERE id = :id AND status IN ('taken','skipped','missed')""")
    suspend fun reopen(id: String, fireAt: Long?, now: Long): Int

    /** Only as-needed / extra doses (no slot) can be deleted; scheduled ones are corrected instead. */
    @Query("DELETE FROM dose WHERE id = :id AND scheduled_at IS NULL")
    suspend fun deleteUnscheduled(id: String): Int
}

@Dao
interface HealthDao {
    @Insert suspend fun insert(r: HealthReadingEntity)

    @Query("DELETE FROM health_reading WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM health_reading WHERE profile_id = :profileId AND local_date BETWEEN :from AND :to ORDER BY measured_at")
    fun observeRange(profileId: String, from: String, to: String): Flow<List<HealthReadingEntity>>

    @Query("SELECT * FROM health_reading WHERE profile_id = :profileId AND kind = :kind ORDER BY measured_at DESC LIMIT :limit")
    fun observeKind(profileId: String, kind: String, limit: Int): Flow<List<HealthReadingEntity>>
}

/** Whole-database read and write for backup / restore. */
@Dao
interface BackupDao {
    @Query("SELECT * FROM profile") suspend fun profiles(): List<ProfileEntity>
    @Query("SELECT * FROM medication") suspend fun medications(): List<MedicationEntity>
    @Query("SELECT * FROM schedule") suspend fun schedules(): List<ScheduleEntity>
    @Query("SELECT * FROM schedule_time") suspend fun times(): List<ScheduleTimeEntity>
    @Query("SELECT * FROM schedule_step") suspend fun steps(): List<ScheduleStepEntity>
    @Query("SELECT * FROM dose") suspend fun doses(): List<DoseEntity>
    @Query("SELECT * FROM health_reading") suspend fun readings(): List<HealthReadingEntity>

    // Children first, so foreign keys are never violated mid-restore.
    @Query("DELETE FROM dose") suspend fun clearDoses()
    @Query("DELETE FROM schedule_step") suspend fun clearSteps()
    @Query("DELETE FROM schedule_time") suspend fun clearTimes()
    @Query("DELETE FROM schedule") suspend fun clearSchedules()
    @Query("DELETE FROM health_reading") suspend fun clearReadings()
    @Query("DELETE FROM medication") suspend fun clearMedications()
    @Query("DELETE FROM profile") suspend fun clearProfiles()

    @Insert suspend fun insertProfiles(x: List<ProfileEntity>)
    @Insert suspend fun insertMedications(x: List<MedicationEntity>)
    @Insert suspend fun insertSchedules(x: List<ScheduleEntity>)
    @Insert suspend fun insertTimes(x: List<ScheduleTimeEntity>)
    @Insert suspend fun insertSteps(x: List<ScheduleStepEntity>)
    @Insert suspend fun insertDoses(x: List<DoseEntity>)
    @Insert suspend fun insertReadings(x: List<HealthReadingEntity>)
}

@Database(
    entities = [ProfileEntity::class, MedicationEntity::class, ScheduleEntity::class, ScheduleTimeEntity::class, DoseEntity::class,
        ScheduleStepEntity::class, HealthReadingEntity::class],
    version = 2,
    exportSchema = true,
    // v1 -> v2 only adds tables (tapering steps, health readings): Room generates it from the exported schemas.
    autoMigrations = [androidx.room.AutoMigration(from = 1, to = 2)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profiles(): ProfileDao
    abstract fun medications(): MedicationDao
    abstract fun doses(): DoseDao
    abstract fun health(): HealthDao
    abstract fun backup(): BackupDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "medreminder.db")
                // Pre-release only: no user data exists yet. Replace with real migrations before the first Play upload.
                .fallbackToDestructiveMigration()
                .build()
    }
}
