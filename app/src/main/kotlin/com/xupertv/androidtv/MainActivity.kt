package com.xupertv.androidtv

import android.app.SearchManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.Coil
import coil.ImageLoader
import com.xupertv.androidtv.data.network.XuperHttpClient
import com.xupertv.androidtv.ui.screens.XuperTvApp
import com.xupertv.androidtv.ui.theme.XuperDarkColorScheme

class MainActivity : ComponentActivity() {

    private val externalSearchQuery = mutableStateOf<String?>(null)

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
        val isTv = packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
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
            MaterialTheme(colorScheme = XuperDarkColorScheme) {
                XuperTvApp(initialSearchQuery = externalSearchQuery.value)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        extractSearchQuery(intent)?.let { externalSearchQuery.value = it }
    }
}
