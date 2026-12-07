package com.medreminder.app.data

import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject

/**
 * Backup file: every table as a JSON array, plus a format version. Restore replaces everything on the phone.
 * Written by hand (org.json, no extra library) so the format is explicit and stable across app versions.
 */
object Backup {
    const val FORMAT = 1

    suspend fun export(db: AppDatabase): String {
        val b = db.backup()
        return JSONObject().apply {
            put("app", "medreminder"); put("format", FORMAT); put("schema", 2); put("exportedAt", System.currentTimeMillis())
            put("profile", arr(b.profiles()) { JSONObject().put("id", it.id).put("name", it.name).put("avatar", it.avatar).put("kind", it.kind)
                .put("is_self", it.isSelf).put("sort_order", it.sortOrder).put("archived_at", it.archivedAt).put("created_at", it.createdAt).put("updated_at", it.updatedAt) })
            put("medication", arr(b.medications()) { JSONObject().put("id", it.id).put("profile_id", it.profileId).put("name", it.name).put("form", it.form)
                .put("strength", it.strength).put("strength_unit", it.strengthUnit).put("dose_unit", it.doseUnit).put("meal_instruction", it.mealInstruction)
                .put("notes", it.notes).put("colour", it.colour).put("status", it.status).put("stock_enabled", it.stockEnabled).put("stock_qty", it.stockQty)
                .put("stock_low_at", it.stockLowAt).put("stock_alerted_at", it.stockAlertedAt).put("reminder_type", it.reminderType).put("ringtone_uri", it.ringtoneUri)
                .put("created_at", it.createdAt).put("updated_at", it.updatedAt) })
            put("schedule", arr(b.schedules()) { JSONObject().put("id", it.id).put("medication_id", it.medicationId).put("kind", it.kind).put("interval_n", it.intervalN)
                .put("weekdays_mask", it.weekdaysMask).put("cycle_on_days", it.cycleOnDays).put("cycle_off_days", it.cycleOffDays).put("start_date", it.startDate)
                .put("end_date", it.endDate).put("keep_dose_spacing", it.keepDoseSpacing).put("prn_min_gap_min", it.prnMinGapMin).put("prn_max_per_day", it.prnMaxPerDay)
                .put("created_at", it.createdAt).put("updated_at", it.updatedAt) })
            put("schedule_time", arr(b.times()) { JSONObject().put("id", it.id).put("schedule_id", it.scheduleId).put("local_time", it.localTime).put("amount", it.amount) })
            put("schedule_step", arr(b.steps()) { JSONObject().put("id", it.id).put("schedule_id", it.scheduleId).put("step_order", it.stepOrder)
                .put("duration_days", it.durationDays).put("amount", it.amount) })
            put("dose", arr(b.doses()) { JSONObject().put("id", it.id).put("medication_id", it.medicationId).put("profile_id", it.profileId).put("kind", it.kind)
                .put("scheduled_at", it.scheduledAt).put("local_date", it.localDate).put("amount", it.amount).put("status", it.status).put("fire_at", it.fireAt)
                .put("snooze_count", it.snoozeCount).put("action_at", it.actionAt).put("action_source", it.actionSource).put("note", it.note)
                .put("created_at", it.createdAt).put("updated_at", it.updatedAt) })
            put("health_reading", arr(b.readings()) { JSONObject().put("id", it.id).put("profile_id", it.profileId).put("kind", it.kind).put("value", it.value)
                .put("value2", it.value2).put("unit", it.unit).put("measured_at", it.measuredAt).put("local_date", it.localDate).put("note", it.note)
                .put("created_at", it.createdAt).put("updated_at", it.updatedAt) })
        }.toString()
    }

    /** Throws IllegalArgumentException with a readable message if the file is not a backup from this app. */
    suspend fun restore(db: AppDatabase, json: String) {
        val o = runCatching { JSONObject(json) }.getOrElse { throw IllegalArgumentException("Not a backup file") }
        require(o.optString("app") == "medreminder") { "This file isn't a backup from this app" }
        require(o.optInt("format") in 1..FORMAT) { "This backup was made by a newer version of the app" }
        val b = db.backup()
        val profiles = list(o, "profile") { ProfileEntity(it.getString("id"), it.getString("name"), it.str("avatar"), it.optString("kind", "person"),
            it.getBoolean("is_self"), it.optInt("sort_order"), it.long("archived_at"), it.getLong("created_at"), it.getLong("updated_at")) }
        val meds = list(o, "medication") { MedicationEntity(it.getString("id"), it.getString("profile_id"), it.getString("name"), it.optString("form", "tablet"),
            it.dbl("strength"), it.str("strength_unit"), it.optString("dose_unit", "tablet"), it.optString("meal_instruction", "none"), it.str("notes"), it.str("colour"),
            it.optString("status", "active"), it.optBoolean("stock_enabled"), it.dbl("stock_qty"), it.dbl("stock_low_at"), it.long("stock_alerted_at"),
            it.str("reminder_type"), it.str("ringtone_uri"), it.getLong("created_at"), it.getLong("updated_at")) }
        val schedules = list(o, "schedule") { ScheduleEntity(it.getString("id"), it.getString("medication_id"), it.getString("kind"), it.int("interval_n"),
            it.int("weekdays_mask"), it.int("cycle_on_days"), it.int("cycle_off_days"), it.getString("start_date"), it.str("end_date"),
            it.optBoolean("keep_dose_spacing"), it.int("prn_min_gap_min"), it.dbl("prn_max_per_day"), it.getLong("created_at"), it.getLong("updated_at")) }
        val times = list(o, "schedule_time") { ScheduleTimeEntity(it.getString("id"), it.getString("schedule_id"), it.getString("local_time"), it.getDouble("amount")) }
        val steps = list(o, "schedule_step") { ScheduleStepEntity(it.getString("id"), it.getString("schedule_id"), it.getInt("step_order"), it.getInt("duration_days"), it.getDouble("amount")) }
        val doses = list(o, "dose") { DoseEntity(it.getString("id"), it.getString("medication_id"), it.getString("profile_id"), it.optString("kind", "scheduled"),
            it.long("scheduled_at"), it.getString("local_date"), it.getDouble("amount"), it.getString("status"), it.long("fire_at"), it.optInt("snooze_count"),
            it.long("action_at"), it.str("action_source"), it.str("note"), it.getLong("created_at"), it.getLong("updated_at")) }
        val readings = list(o, "health_reading") { HealthReadingEntity(it.getString("id"), it.getString("profile_id"), it.getString("kind"), it.getDouble("value"),
            it.dbl("value2"), it.getString("unit"), it.getLong("measured_at"), it.getString("local_date"), it.str("note"), it.getLong("created_at"), it.getLong("updated_at")) }
        // One transaction: if anything in the file is bad, the phone keeps its current data untouched.
        db.withTransaction {
            b.clearDoses(); b.clearSteps(); b.clearTimes(); b.clearSchedules(); b.clearReadings(); b.clearMedications(); b.clearProfiles()
            b.insertProfiles(profiles); b.insertMedications(meds); b.insertSchedules(schedules); b.insertTimes(times)
            b.insertSteps(steps); b.insertDoses(doses); b.insertReadings(readings)
        }
    }

    private fun <T> arr(items: List<T>, f: (T) -> JSONObject) = JSONArray().apply { items.forEach { put(f(it)) } }
    private fun <T> list(o: JSONObject, key: String, f: (JSONObject) -> T): List<T> {
        val a = o.optJSONArray(key) ?: return emptyList()
        return (0 until a.length()).map { f(a.getJSONObject(it)) }
    }
    private fun JSONObject.str(k: String): String? = if (isNull(k) || !has(k)) null else getString(k)
    private fun JSONObject.long(k: String): Long? = if (isNull(k) || !has(k)) null else getLong(k)
    private fun JSONObject.int(k: String): Int? = if (isNull(k) || !has(k)) null else getInt(k)
    private fun JSONObject.dbl(k: String): Double? = if (isNull(k) || !has(k)) null else getDouble(k)
}
