package com.medreminder.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.medreminder.app.data.NewMedication
import com.medreminder.app.ui.addmed.AddMedicationScreen
import com.medreminder.app.ui.components.AppBottomNav
import com.medreminder.app.ui.components.Tab
import com.medreminder.app.ui.care.CareScreen
import com.medreminder.app.ui.health.HealthHistoryScreen
import com.medreminder.app.ui.health.HealthScreen
import com.medreminder.app.ui.onboarding.WelcomeScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.remember
import com.medreminder.app.ui.meds.MedicationDetailScreen
import com.medreminder.app.ui.settings.SettingsScreen
import com.medreminder.app.ui.meds.MedicinesScreen
import com.medreminder.app.ui.record.RecordScreen
import com.medreminder.app.ui.stub.StubScreen
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.today.TodayScreen
import kotlinx.coroutines.launch
import java.time.LocalTime

object Routes {
    const val TODAY = "today"
    const val RECORD = "record"
    const val HEALTH = "health"
    const val CARE = "care"
    const val ADD = "med/new"
    const val MEDS = "meds"
    const val SETTINGS = "settings"
    const val WELCOME = "welcome"
    const val MED = "med/{id}"
    const val EDIT = "med/{id}/edit"
    fun med(id: String) = "med/$id"
    fun edit(id: String) = "med/$id/edit"
    fun of(tab: Tab) = when (tab) { Tab.Today -> TODAY; Tab.Record -> RECORD; Tab.Health -> HEALTH; Tab.Care -> CARE }
    fun tabOf(route: String?) = when (route) { TODAY -> Tab.Today; RECORD -> Tab.Record; HEALTH -> Tab.Health; CARE -> Tab.Care; else -> null }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        debugSeed()
        setContent { AppTheme { AppRoot() } }
    }

    /** Debug only: `adb shell am start -n com.medreminder.app/.MainActivity --ei seed_alarm_in 2` adds a dose N minutes from now. */
    private fun debugSeed() {
        val minutes = intent.getIntExtra("seed_alarm_in", -1)
        if (!BuildConfig.DEBUG || minutes < 0) return
        val repo = (application as App).container.repo
        lifecycleScope.launch {
            val me = repo.ensureSelf()
            val at = LocalTime.now().plusMinutes(minutes.toLong()).withSecond(0).withNano(0)
            repo.createMedication(me.id, NewMedication("Test dose ${at}", 10.0, "mg", "tablet", "none", "daily", listOf(at to 1.0)))
        }
    }
}

@Composable
private fun AppRoot() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val tab = Routes.tabOf(entry?.destination?.route)

    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as App
    val settings by app.container.settings.flow.collectAsStateWithLifecycle(initialValue = null)
    val start = settings?.let { if (it.onboarded) Routes.TODAY else Routes.WELCOME } ?: return // first frame: settings load from disk
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(AppTheme.colors.bg)) {
        NavHost(nav, startDestination = remember { start }, modifier = Modifier.weight(1f)) {
            composable(Routes.WELCOME) {
                WelcomeScreen(onDone = {
                    scope.launch { app.container.settings.setOnboarded() }
                    nav.navigate(Routes.TODAY) { popUpTo(Routes.WELCOME) { inclusive = true } }
                })
            }
            composable(Routes.TODAY) { TodayScreen(onAddMedicine = { nav.navigate(Routes.ADD) }, onOpenMed = { nav.navigate(Routes.med(it)) }) }
            composable(Routes.RECORD) { RecordScreen() }
            composable(Routes.HEALTH) { HealthScreen(onViewAll = { nav.navigate("health/${it.key}") }) }
            composable("health/{kind}") { e -> HealthHistoryScreen(e.arguments?.getString("kind")!!, onBack = { nav.popBackStack() }) }
            composable(Routes.CARE) {
                CareScreen(onOpenMeds = { nav.navigate(Routes.MEDS) }, onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                    onSwitched = { nav.navigate(Routes.TODAY) { popUpTo(nav.graph.findStartDestination().id); launchSingleTop = true } })
            }
            composable(Routes.SETTINGS) { SettingsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.ADD) { AddMedicationScreen(onDone = { nav.popBackStack() }) }
            composable(Routes.MEDS) { MedicinesScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(Routes.med(it)) }, onAdd = { nav.navigate(Routes.ADD) }) }
            composable(Routes.MED) { e -> val id = e.arguments?.getString("id")!!; MedicationDetailScreen(id, onBack = { nav.popBackStack() }, onEdit = { nav.navigate(Routes.edit(id)) }) }
            composable(Routes.EDIT) { e -> AddMedicationScreen(medId = e.arguments?.getString("id"), onDone = { nav.popBackStack() }) }
        }
        if (tab != null) {
            AppBottomNav(
                selected = tab,
                onSelect = { t ->
                    nav.navigate(Routes.of(t)) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onAdd = { nav.navigate(Routes.ADD) },
            )
        }
    }
}
