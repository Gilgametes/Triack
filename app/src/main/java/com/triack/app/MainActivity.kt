package com.triack.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.triack.app.core.designsystem.theme.TriackTheme
import com.triack.app.data.auth.AniListDeepLinkBus
import com.triack.app.data.auth.GoogleOAuthDeepLinkBus
import com.triack.app.domain.preferences.AppThemeMode
import com.triack.app.domain.preferences.UserPreferencesStore
import com.triack.app.domain.sync.CloudSyncRepository
import com.triack.app.presentation.navigation.TriackNavRoot
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var aniListDeepLinkBus: AniListDeepLinkBus

    @Inject
    lateinit var googleOAuthDeepLinkBus: GoogleOAuthDeepLinkBus

    @Inject
    lateinit var cloudSyncRepository: CloudSyncRepository

    @Inject
    lateinit var userPreferencesStore: UserPreferencesStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        aniListDeepLinkBus.dispatchIfAniListAuthUri(intent?.data)
        googleOAuthDeepLinkBus.dispatchIfGoogleAuthUri(intent?.data)

        lifecycleScope.launch {
            googleOAuthDeepLinkBus.authRedirectUris.collect { redirectUri ->
                cloudSyncRepository.handleGoogleAuthCallbackUri(redirectUri)
            }
        }

        setContent {
            val prefs by userPreferencesStore.preferencesFlow.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (prefs.themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> systemDark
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

            TriackTheme(darkTheme = useDarkTheme) {
                TriackNavRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        aniListDeepLinkBus.dispatchIfAniListAuthUri(intent.data)
        googleOAuthDeepLinkBus.dispatchIfGoogleAuthUri(intent.data)
    }
}
