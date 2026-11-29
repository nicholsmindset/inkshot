package com.deenhustle.app

import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.deenhustle.app.data.DisplaySettingsStore
import com.deenhustle.app.health.HealthViewModel
import com.deenhustle.app.oem.OemGuideRepository
import com.deenhustle.app.onboarding.OnboardingViewModel
import com.deenhustle.app.profiles.ProfileRefresher
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.deenhustle.app.ui.theme.DeenHustleTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val health: HealthViewModel by viewModels()
    private val onboarding: OnboardingViewModel by viewModels()

    @Inject lateinit var oemGuides: OemGuideRepository
    @Inject lateinit var displaySettings: DisplaySettingsStore
    @Inject lateinit var profileRefresher: ProfileRefresher

    /** Pending app-shortcut action (FR-13), consumed by AppNavigation. */
    private val deepLink = MutableStateFlow<DeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) deepLink.value = DeepLink.from(intent)
        setContent {
            DeenHustleTheme {
                val link by deepLink.collectAsState()
                AppNavigation(health, onboarding, oemGuides, displaySettings, deepLink = link, onDeepLinkHandled = { deepLink.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        deepLink.value = DeepLink.from(intent)
    }

    /** FR-07: re-check alarm health every time the app comes back (e.g. from Settings). */
    override fun onResume() {
        super.onResume()
        health.refresh()
        // FR-09: remember which Wi-Fi this connection is while we can read its name (foreground only).
        lifecycleScope.launch { runCatching { profileRefresher.refresh() } }
    }
}
