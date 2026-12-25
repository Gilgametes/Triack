package com.triack.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.triack.app.core.designsystem.audio.TriackSoundEngine
import com.triack.app.core.designsystem.theme.TriackTheme
import com.triack.app.core.designsystem.theme.TriackThemeTokens
import com.triack.app.data.auth.GlobalAuthCallbackCoordinator
import com.triack.app.domain.preferences.AppThemeMode
import com.triack.app.domain.preferences.UserPreferencesStore
import com.triack.app.presentation.navigation.TriackNavRoot
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var globalAuthCallbackCoordinator: GlobalAuthCallbackCoordinator

    @Inject
    lateinit var userPreferencesStore: UserPreferencesStore

    @Inject
    lateinit var soundEngine: TriackSoundEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        globalAuthCallbackCoordinator.ensureStarted()
        globalAuthCallbackCoordinator.handleIncomingIntentUri(intent?.data)

        setContent {
            val prefs by userPreferencesStore.preferencesFlow.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (prefs.themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> systemDark
            }

            LaunchedEffect(
                prefs.soundEffectsEnabled,
                prefs.soundProfile,
                prefs.soundVolume,
            ) {
                soundEngine.updateConfiguration(
                    enabled = prefs.soundEffectsEnabled,
                    profile = prefs.soundProfile,
                    volume = prefs.soundVolume,
                )
            }

            LaunchedEffect(useDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )
            }

            TriackTheme(
                darkTheme = useDarkTheme,
                preferences = prefs,
                soundController = soundEngine,
            ) {
                if (prefs.isLoaded) {
                    val initialRoute = remember { prefs.startTab.route }
                    TriackNavRoot(
                        initialTabRoute = initialRoute,
                        authFeedbackEvents = globalAuthCallbackCoordinator.events,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(TriackThemeTokens.palette.canvas),
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        globalAuthCallbackCoordinator.handleIncomingIntentUri(intent.data)
    }
}
