package com.deenhustle.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.deenhustle.app.health.AlarmHealthScreen
import com.deenhustle.app.health.HealthViewModel
import com.deenhustle.app.home.HomeScreen
import com.deenhustle.app.oem.OemGuideRepository
import com.deenhustle.app.oem.OemGuideScreen
import com.deenhustle.app.oem.oemDisplayName
import com.deenhustle.app.onboarding.OnboardingScreen
import com.deenhustle.app.onboarding.OnboardingViewModel

private object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val HEALTH = "health"
    const val OEM = "oem"
}

@Composable
fun AppNavigation(health: HealthViewModel, onboarding: OnboardingViewModel, oemGuides: OemGuideRepository) {
    val completed by onboarding.completed.collectAsState()
    val healthState by health.health.collectAsState()
    Scaffold { padding ->
        val done = completed ?: run {
            Box(Modifier.fillMaxSize().padding(padding)) // loading the onboarding flag (a few ms)
            return@Scaffold
        }
        val nav = rememberNavController()
        NavHost(nav, startDestination = if (done) Routes.HOME else Routes.ONBOARDING, modifier = Modifier.padding(padding)) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    onboarding = onboarding,
                    health = health,
                    onOpenOemGuide = { nav.navigate(Routes.OEM) },
                    onFinished = { nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } } },
                )
            }
            composable(Routes.HOME) {
                HomeScreen(
                    needsAttention = healthState?.needsAttention == true,
                    onOpenHealth = { nav.navigate(Routes.HEALTH) },
                    onOpenOemGuide = { nav.navigate(Routes.OEM) },
                )
            }
            composable(Routes.HEALTH) {
                AlarmHealthScreen(health, onOpenOemGuide = { nav.navigate(Routes.OEM) }, oemName = oemDisplayName(oemGuides.oem))
            }
            composable(Routes.OEM) {
                OemGuideScreen(oemGuides.guideForThisPhone(), oemGuides.reviewedOn)
            }
        }
    }
}
