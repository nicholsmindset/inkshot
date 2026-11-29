package com.deenhustle.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.deenhustle.app.data.DisplaySettings
import com.deenhustle.app.data.DisplaySettingsStore
import com.deenhustle.app.fajrrise.FajrRiseScreen
import com.deenhustle.app.health.AlarmHealthScreen
import com.deenhustle.app.profiles.ProfilesScreen
import com.deenhustle.app.health.HealthViewModel
import com.deenhustle.app.oem.OemGuideRepository
import com.deenhustle.app.oem.OemGuideScreen
import com.deenhustle.app.oem.oemDisplayName
import com.deenhustle.app.onboarding.OnboardingScreen
import com.deenhustle.app.onboarding.OnboardingViewModel
import com.deenhustle.app.settings.AlarmsTab
import com.deenhustle.app.settings.MoreTab
import com.deenhustle.app.qibla.QiblaScreen
import com.deenhustle.app.today.TodayScreen
import com.deenhustle.app.track.TrackScreen
import com.deenhustle.app.ui.AppIcons

object Routes {
    const val ONBOARDING = "onboarding"
    const val TODAY = "today"
    const val TRACK = "track"
    const val QIBLA = "qibla"
    const val ALARMS = "alarms"
    const val MORE = "more"
    const val HEALTH = "health"
    const val OEM = "oem"
    const val FAJR_RISE = "fajr_rise"
    const val PROFILES = "profiles"
}

/** Bottom navigation: icon AND text label on every tab (FR-03). */
enum class Tab(val route: String, val label: Int, val icon: ImageVector) {
    TODAY(Routes.TODAY, R.string.tab_today, AppIcons.Today),
    TRACK(Routes.TRACK, R.string.tab_track, AppIcons.Track),
    QIBLA(Routes.QIBLA, R.string.tab_qibla, AppIcons.Qibla),
    ALARMS(Routes.ALARMS, R.string.tab_alarms, AppIcons.Alarms),
    MORE(Routes.MORE, R.string.tab_more, AppIcons.More),
}

@Composable
fun BottomBar(currentRoute: String?, onSelect: (Tab) -> Unit) {
    NavigationBar {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = currentRoute == tab.route,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, contentDescription = null) }, // the visible label names it
                label = { Text(stringResource(tab.label)) },
                alwaysShowLabel = true,
            )
        }
    }
}

@Composable
fun AppNavigation(
    health: HealthViewModel,
    onboarding: OnboardingViewModel,
    oemGuides: OemGuideRepository,
    displaySettings: DisplaySettingsStore,
) {
    val completed by onboarding.completed.collectAsState()
    val healthState by health.health.collectAsState()
    val display by displaySettings.settings.collectAsState(initial = DisplaySettings())
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route

    Scaffold(
        bottomBar = {
            if (Tab.entries.any { it.route == route }) BottomBar(route) { tab -> nav.selectTab(tab) }
        },
    ) { padding ->
        val done = completed ?: run {
            Box(Modifier.fillMaxSize().padding(padding)) // loading the onboarding flag (a few ms)
            return@Scaffold
        }
        NavHost(nav, startDestination = if (done) Routes.TODAY else Routes.ONBOARDING, modifier = Modifier.padding(padding)) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    onboarding = onboarding,
                    health = health,
                    onOpenOemGuide = { nav.navigate(Routes.OEM) },
                    onFinished = { nav.navigate(Routes.TODAY) { popUpTo(Routes.ONBOARDING) { inclusive = true } } },
                )
            }
            composable(Routes.TODAY) {
                TodayScreen(hiltViewModel(), needsAttention = healthState?.needsAttention == true, onOpenHealth = { nav.navigate(Routes.HEALTH) })
            }
            composable(Routes.TRACK) { TrackScreen(hiltViewModel()) }
            composable(Routes.QIBLA) { QiblaScreen(hiltViewModel()) }
            composable(Routes.ALARMS) {
                AlarmsTab(
                    hiltViewModel(),
                    onOpenHealth = { nav.navigate(Routes.HEALTH) },
                    onOpenOemGuide = { nav.navigate(Routes.OEM) },
                    onOpenFajrRise = { nav.navigate(Routes.FAJR_RISE) },
                    onOpenProfiles = { nav.navigate(Routes.PROFILES) },
                )
            }
            composable(Routes.MORE) {
                MoreTab(hiltViewModel(), onOpenHealth = { nav.navigate(Routes.HEALTH) }, onOpenOemGuide = { nav.navigate(Routes.OEM) })
            }
            composable(Routes.HEALTH) {
                AlarmHealthScreen(health, onOpenOemGuide = { nav.navigate(Routes.OEM) }, oemName = oemDisplayName(oemGuides.oem), nameStyle = display.nameStyle)
            }
            composable(Routes.FAJR_RISE) { FajrRiseScreen(hiltViewModel()) }
            composable(Routes.PROFILES) { ProfilesScreen(hiltViewModel()) }
            composable(Routes.OEM) {
                OemGuideScreen(oemGuides.guideForThisPhone(), oemGuides.reviewedOn)
            }
        }
    }
}

private fun NavHostController.selectTab(tab: Tab) = navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
