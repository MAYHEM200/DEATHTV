package com.xupertv.androidtv

import android.app.PictureInPictureParams
import android.app.SearchManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.Coil
import coil.ImageLoader
import com.xupertv.androidtv.data.network.XuperHttpClient
import com.xupertv.androidtv.ui.screens.XuperTvApp
import com.xupertv.androidtv.ui.theme.LocalDeviceUiMode
import com.xupertv.androidtv.ui.theme.isTelevisionDevice
import com.xupertv.androidtv.ui.theme.rememberDeviceUiMode
import com.xupertv.androidtv.ui.theme.xuperDarkColorScheme

data class SystemPipState(
    val isInPipMode: Boolean = false,
    val setPlayerActive: (Boolean) -> Unit = {},
    val enterPip: () -> Unit = {}
)

val LocalSystemPipState = compositionLocalOf { SystemPipState() }

class MainActivity : ComponentActivity() {

    private val externalSearchQuery = mutableStateOf<String?>(null)
    private val isInPipModeState = mutableStateOf(false)
    private val isPlayerActiveForPip = mutableStateOf(false)
    private var isTvDeviceFlag = false

    private fun enterSystemPip(): Boolean {
        if (isTvDeviceFlag || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return try {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun extractSearchQuery(intent: Intent?): String? {
        if (intent == null) return null
        if (Intent.ACTION_SEARCH == intent.action) {
            return intent.getStringExtra(SearchManager.QUERY)?.trim()?.takeIf { it.isNotBlank() }
        }
        val uri = intent.data
        if (uri != null && uri.scheme == "deathtv") {
            return uri.getQueryParameter("q")?.trim()?.takeIf { it.isNotBlank() }
        }
        return null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val isTv = isTelevisionDevice(this)
        isTvDeviceFlag = isTv
        if (isTv) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        externalSearchQuery.value = extractSearchQuery(intent)
        Coil.setImageLoader(
            ImageLoader.Builder(this)
                .okHttpClient(XuperHttpClient.apiClient)
                .crossfade(true)
                .build()
        )
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (isTv) {
            WindowInsetsControllerCompat(window, window.decorView).apply {
                hide(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
        setContent {
            val deviceUiMode = rememberDeviceUiMode(isTvDevice = isTv)
            val pipState = SystemPipState(
                isInPipMode = isInPipModeState.value,
                setPlayerActive = { active -> isPlayerActiveForPip.value = active },
                enterPip = { enterSystemPip() }
            )
            CompositionLocalProvider(
                LocalDeviceUiMode provides deviceUiMode,
                LocalSystemPipState provides pipState
            ) {
                MaterialTheme(colorScheme = xuperDarkColorScheme()) {
                    XuperTvApp(initialSearchQuery = externalSearchQuery.value)
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isPlayerActiveForPip.value && !isTvDeviceFlag) {
            enterSystemPip()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState.value = isInPictureInPictureMode
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        extractSearchQuery(intent)?.let { externalSearchQuery.value = it }
    }
}
