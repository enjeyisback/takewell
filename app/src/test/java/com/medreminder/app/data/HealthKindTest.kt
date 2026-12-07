package com.medreminder.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BUG-003: impossible readings must not be saved. */
class HealthKindTest {
    @Test fun bloodPressure() {
        assertTrue(HealthKind.BloodPressure.isPlausible(120.0, 80.0))
        assertFalse(HealthKind.BloodPressure.isPlausible(999.0, 5.0))
        assertFalse(HealthKind.BloodPressure.isPlausible(80.0, 120.0)) // diastolic above systolic: swapped fields
        assertFalse(HealthKind.BloodPressure.isPlausible(120.0, null))
    }

    @Test fun singleValues() {
        assertTrue(HealthKind.Temperature.isPlausible(37.2, null))
        assertFalse(HealthKind.Temperature.isPlausible(98.6, null)) // Fahrenheit typed into °C
        assertTrue(HealthKind.SpO2.isPlausible(97.0, null))
        assertFalse(HealthKind.SpO2.isPlausible(101.0, null))
        assertTrue(HealthKind.Glucose.isPlausible(110.0, null))
        assertFalse(HealthKind.Glucose.isPlausible(0.0, null))
        assertTrue(HealthKind.Weight.isPlausible(72.5, null))
        assertFalse(HealthKind.Weight.isPlausible(7250.0, null))
        assertFalse(HealthKind.Sleep.isPlausible(25.0, null))
    }
}
