package com.medreminder.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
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
import com.medreminder.app.update.UpdateWorker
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
    fun of(tab: Tab) = when (tab) { Tab.Today -> TODAY; Tab.Meds -> MEDS; Tab.Record -> RECORD; Tab.Health -> HEALTH; Tab.Care -> CARE }
    fun tabOf(route: String?) = when (route) { TODAY -> Tab.Today; MEDS -> Tab.Meds; RECORD -> Tab.Record; HEALTH -> Tab.Health; CARE -> Tab.Care; else -> null }
}

class MainActivity : ComponentActivity() {
    /** Set when opened from the "update available" notification: Today -> Settings, and check right away. */
    private val openUpdates = androidx.compose.runtime.mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen() // plain white system splash until the first frame, then the animated intro
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        debugSeed()
        openUpdates.value = intent.getBooleanExtra(UpdateWorker.EXTRA_OPEN_UPDATES, false) && savedInstanceState == null
        val coldStart = savedInstanceState == null
        setContent {
            val app = application as App
            val mode by app.container.settings.flow.collectAsStateWithLifecycle(initialValue = null)
            val dark = when (mode?.themeMode) { "light" -> false; "dark" -> true; else -> androidx.compose.foundation.isSystemInDarkTheme() }
            val view = androidx.compose.ui.platform.LocalView.current
            androidx.compose.runtime.SideEffect {
                // Status / navigation bar icons follow the app's theme, not only the phone's.
                androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark
                }
            }
            AppTheme(darkTheme = dark) {
                var intro by rememberSaveable { mutableStateOf(coldStart) }
                androidx.compose.foundation.layout.Box {
                    AppRoot(openUpdates.value, onUpdatesOpened = { openUpdates.value = false })
                    if (intro) com.medreminder.app.ui.onboarding.IntroSplash(onFinished = { intro = false })
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(UpdateWorker.EXTRA_OPEN_UPDATES, false)) openUpdates.value = true
    }

    /** Debug only: `adb shell am start -n com.medreminder.app/.MainActivity --ei seed_alarm_in 2` adds a dose N minutes from now. */
    override fun onResume() {
        super.onResume()
        (application as App).container.checkForUpdateOnOpen() // "Takewell x.y is available" banner on Today
    }

    private fun debugSeed() {
        if (BuildConfig.DEBUG) intent.getIntExtra("catch_up_after_min", -1).takeIf { it >= 0 }?.let { com.medreminder.app.ui.today.CatchUp.afterMs = it * 60_000L }
        val minutes = intent.getIntExtra("seed_alarm_in", -1)
        if (!BuildConfig.DEBUG || minutes < 0) return
        val repo = (application as App).container.repo
        lifecycleScope.launch {
            val me = repo.ensureSelf()
            val at = LocalTime.now().plusMinutes(minutes.toLong()).withSecond(0).withNano(0)
            val unit = intent.getStringExtra("seed_unit") ?: "tablet" // e.g. --es seed_unit ml
            repo.createMedication(me.id, NewMedication("Test dose ${at}", 10.0, "mg", unit, "none", "daily", listOf(at to 1.0)))
        }
    }
}

@Composable
private fun AppRoot(openUpdates: Boolean, onUpdatesOpened: () -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val tab = Routes.tabOf(entry?.destination?.route)

    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as App
    val settings by app.container.settings.flow.collectAsStateWithLifecycle(initialValue = null)
    val start = settings?.let { if (it.onboarded) Routes.TODAY else Routes.WELCOME } ?: return // first frame: settings load from disk
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    fun goTab(t: Tab) = nav.navigate(Routes.of(t)) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    LaunchedEffect(openUpdates, settings?.onboarded) {
        if (openUpdates && settings?.onboarded == true) { nav.navigate("${Routes.SETTINGS}?check=true") { launchSingleTop = true }; onUpdatesOpened() }
    }

    Column(Modifier.fillMaxSize().background(AppTheme.colors.bg)) {
      // One periwinkle wash behind every page, so all screens share the same look.
      androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
        com.medreminder.app.ui.components.ScreenBackdrop()
        NavHost(nav, startDestination = remember { start }, modifier = Modifier.fillMaxSize()) {
            composable(Routes.WELCOME) {
                WelcomeScreen(onDone = {
                    scope.launch { app.container.settings.setOnboarded() }
                    nav.navigate(Routes.TODAY) { popUpTo(Routes.WELCOME) { inclusive = true } }
                })
            }
            composable(Routes.TODAY) { TodayScreen(onAddMedicine = { nav.navigate(Routes.ADD) }, onOpenMed = { nav.navigate(Routes.med(it)) }, onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                onOpenUpdates = { nav.navigate("${Routes.SETTINGS}?check=true") { launchSingleTop = true } }) }
            composable(Routes.RECORD) { RecordScreen() }
            composable(Routes.HEALTH) { HealthScreen(onViewAll = { nav.navigate("health/${it.key}") }) }
            composable("health/{kind}") { e -> HealthHistoryScreen(e.arguments?.getString("kind")!!, onBack = { nav.popBackStack() }) }
            composable(Routes.CARE) {
                CareScreen(onOpenMeds = { goTab(Tab.Meds) }, onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                    onSwitched = { nav.navigate(Routes.TODAY) { popUpTo(nav.graph.findStartDestination().id); launchSingleTop = true } })
            }
            composable("${Routes.SETTINGS}?check={check}", arguments = listOf(androidx.navigation.navArgument("check") {
                type = androidx.navigation.NavType.BoolType; defaultValue = false })) { e ->
                SettingsScreen(onBack = { nav.popBackStack() }, checkUpdatesOnOpen = e.arguments?.getBoolean("check") == true)
            }
            composable(Routes.ADD) { AddMedicationScreen(onDone = { nav.popBackStack() }) }
            composable(Routes.MEDS) { MedicinesScreen(onOpen = { nav.navigate(Routes.med(it)) }, onAdd = { nav.navigate(Routes.ADD) }) }
            composable(Routes.MED) { e -> val id = e.arguments?.getString("id")!!; MedicationDetailScreen(id, onBack = { nav.popBackStack() }, onEdit = { nav.navigate(Routes.edit(id)) }) }
            composable(Routes.EDIT) { e -> AddMedicationScreen(medId = e.arguments?.getString("id"), onDone = { nav.popBackStack() }) }
        }
      }
        if (tab != null) AppBottomNav(selected = tab, onSelect = ::goTab)
    }
}
