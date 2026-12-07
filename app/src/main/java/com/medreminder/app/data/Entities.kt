package com.medreminder.app.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Mirrors replica/schema.sql. Instants are epoch millis UTC; local_time 'HH:MM'; local_date 'YYYY-MM-DD'.

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val avatar: String? = null,
    val kind: String = "person",                     // person | pet
    @ColumnInfo(name = "is_self") val isSelf: Boolean = false,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "archived_at") val archivedAt: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "medication",
    foreignKeys = [ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profile_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("profile_id", "status", "name")],
)
data class MedicationEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "profile_id") val profileId: String,
    val name: String,
    val form: String = "tablet",
    val strength: Double? = null,
    @ColumnInfo(name = "strength_unit") val strengthUnit: String? = null,
    @ColumnInfo(name = "dose_unit") val doseUnit: String = "tablet",
    @ColumnInfo(name = "meal_instruction") val mealInstruction: String = "none",
    val notes: String? = null,
    val colour: String? = null,
    val status: String = "active",                   // active | paused | archived
    @ColumnInfo(name = "stock_enabled") val stockEnabled: Boolean = false,
    @ColumnInfo(name = "stock_qty") val stockQty: Double? = null,
    @ColumnInfo(name = "stock_low_at") val stockLowAt: Double? = null,
    @ColumnInfo(name = "stock_alerted_at") val stockAlertedAt: Long? = null,
    @ColumnInfo(name = "reminder_type") val reminderType: String? = null,
    @ColumnInfo(name = "ringtone_uri") val ringtoneUri: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "schedule",
    foreignKeys = [ForeignKey(entity = MedicationEntity::class, parentColumns = ["id"], childColumns = ["medication_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("medication_id", unique = true)],
)
data class ScheduleEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "medication_id") val medicationId: String,
    val kind: String,                                // daily | weekdays | every_n_days | cycle | prn | ...
    @ColumnInfo(name = "interval_n") val intervalN: Int? = null,
    @ColumnInfo(name = "weekdays_mask") val weekdaysMask: Int? = null,
    @ColumnInfo(name = "cycle_on_days") val cycleOnDays: Int? = null,
    @ColumnInfo(name = "cycle_off_days") val cycleOffDays: Int? = null,
    @ColumnInfo(name = "start_date") val startDate: String,
    @ColumnInfo(name = "end_date") val endDate: String? = null,
    @ColumnInfo(name = "keep_dose_spacing") val keepDoseSpacing: Boolean = false,
    @ColumnInfo(name = "prn_min_gap_min") val prnMinGapMin: Int? = null,
    @ColumnInfo(name = "prn_max_per_day") val prnMaxPerDay: Double? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "schedule_time",
    foreignKeys = [ForeignKey(entity = ScheduleEntity::class, parentColumns = ["id"], childColumns = ["schedule_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("schedule_id", "local_time", unique = true)],
)
data class ScheduleTimeEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "schedule_id") val scheduleId: String,
    @ColumnInfo(name = "local_time") val localTime: String,
    val amount: Double = 1.0,
)

object DoseStatus {
    const val UPCOMING = "upcoming"
    const val RINGING = "ringing"
    const val SNOOZED = "snoozed"
    const val TAKEN = "taken"
    const val SKIPPED = "skipped"
    const val MISSED = "missed"
    val OPEN = listOf(UPCOMING, RINGING, SNOOZED)
}

@Entity(
    tableName = "dose",
    foreignKeys = [
        ForeignKey(entity = MedicationEntity::class, parentColumns = ["id"], childColumns = ["medication_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profile_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [
        // Idempotency: one row per (medication, slot). NULL scheduled_at (PRN) rows never collide.
        Index("medication_id", "scheduled_at", unique = true),
        Index("profile_id", "local_date"),
        Index("fire_at"),
    ],
)
data class DoseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "medication_id") val medicationId: String,
    @ColumnInfo(name = "profile_id") val profileId: String,
    val kind: String = "scheduled",                  // scheduled | prn | extra
    @ColumnInfo(name = "scheduled_at") val scheduledAt: Long?,
    @ColumnInfo(name = "local_date") val localDate: String,
    val amount: Double,
    val status: String = DoseStatus.UPCOMING,
    @ColumnInfo(name = "fire_at") val fireAt: Long?,
    @ColumnInfo(name = "snooze_count") val snoozeCount: Int = 0,
    @ColumnInfo(name = "action_at") val actionAt: Long? = null,
    @ColumnInfo(name = "action_source") val actionSource: String? = null,
    val note: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/** A dose joined with what the UI needs from its medication. */
data class DoseWithMed(
    @Embedded val dose: DoseEntity,
    @ColumnInfo(name = "med_name") val medName: String,
    @ColumnInfo(name = "med_strength") val strength: Double?,
    @ColumnInfo(name = "med_strength_unit") val strengthUnit: String?,
    @ColumnInfo(name = "med_dose_unit") val doseUnit: String,
    @ColumnInfo(name = "med_meal") val mealInstruction: String,
    @ColumnInfo(name = "profile_name") val profileName: String,
    @ColumnInfo(name = "profile_is_self") val profileIsSelf: Boolean,
)

data class ScheduleWithTimes(
    @Embedded val schedule: ScheduleEntity,
    @androidx.room.Relation(parentColumn = "id", entityColumn = "schedule_id") val times: List<ScheduleTimeEntity>,
)

/** A medication with its schedule and times, for the cabinet, detail and edit screens. */
data class MedicationFull(
    @Embedded val med: MedicationEntity,
    @androidx.room.Relation(entity = ScheduleEntity::class, parentColumn = "id", entityColumn = "medication_id") val schedule: ScheduleWithTimes?,
)
