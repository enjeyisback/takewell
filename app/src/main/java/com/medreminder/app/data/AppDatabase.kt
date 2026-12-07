package com.medreminder.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

private const val DOSE_WITH_MED = """
    SELECT d.*, m.name AS med_name, m.strength AS med_strength, m.strength_unit AS med_strength_unit,
           m.dose_unit AS med_dose_unit, m.meal_instruction AS med_meal
    FROM dose d JOIN medication m ON m.id = d.medication_id
"""

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE is_self = 1 LIMIT 1")
    suspend fun self(): ProfileEntity?

    @Query("SELECT * FROM profile WHERE id = :id")
    fun observe(id: String): Flow<ProfileEntity?>

    @Insert
    suspend fun insert(p: ProfileEntity)
}

@Dao
interface MedicationDao {
    @Insert suspend fun insertMed(m: MedicationEntity)
    @Insert suspend fun insertSchedule(s: ScheduleEntity)
    @Insert suspend fun insertTimes(t: List<ScheduleTimeEntity>)

    @Query("SELECT * FROM medication WHERE status = 'active'")
    suspend fun active(): List<MedicationEntity>

    @Query("SELECT COUNT(*) FROM medication WHERE profile_id = :profileId AND status != 'archived'")
    fun observeCount(profileId: String): Flow<Int>

    @Query("SELECT * FROM schedule WHERE medication_id = :medId")
    suspend fun schedule(medId: String): ScheduleEntity?

    @Query("SELECT * FROM schedule_time WHERE schedule_id = :scheduleId ORDER BY local_time")
    suspend fun times(scheduleId: String): List<ScheduleTimeEntity>
}

@Dao
interface DoseDao {
    /** Generator writes: duplicates (same med + slot) are ignored, which makes regeneration safe. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(doses: List<DoseEntity>)

    @Query("$DOSE_WITH_MED WHERE d.profile_id = :profileId AND d.local_date = :date ORDER BY COALESCE(d.scheduled_at, d.action_at)")
    fun observeDay(profileId: String, date: String): Flow<List<DoseWithMed>>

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

    @Query("""UPDATE dose SET status = 'snoozed', fire_at = :until, snooze_count = snooze_count + 1, updated_at = :now
              WHERE id = :id AND status IN ('upcoming','ringing','snoozed')""")
    suspend fun snooze(id: String, until: Long, now: Long): Int

    /** Ringing with no live service (process died mid-ring): hand back to the alarm to ring again. */
    @Query("UPDATE dose SET status = 'snoozed', fire_at = :at, updated_at = :at WHERE status = 'ringing' AND updated_at < :before")
    suspend fun requeueStaleRinging(before: Long, at: Long): Int

    @Query("DELETE FROM dose WHERE medication_id = :medId AND status = 'upcoming' AND scheduled_at > :after")
    suspend fun deleteFutureUpcoming(medId: String, after: Long)
}

@Database(
    entities = [ProfileEntity::class, MedicationEntity::class, ScheduleEntity::class, ScheduleTimeEntity::class, DoseEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profiles(): ProfileDao
    abstract fun medications(): MedicationDao
    abstract fun doses(): DoseDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "medreminder.db")
                // Pre-release only: no user data exists yet. Replace with real migrations before the first Play upload.
                .fallbackToDestructiveMigration()
                .build()
    }
}
