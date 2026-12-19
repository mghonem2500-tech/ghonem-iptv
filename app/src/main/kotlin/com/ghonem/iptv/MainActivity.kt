package com.ghonem.iptv

import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.runtime.LaunchedEffect
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.ui.Root
import com.ghonem.iptv.ui.theme.GhonemTheme

class MainActivity : ComponentActivity() {

    private val state: AppState by lazy { AppState(applicationContext) }

    /** The chosen language is applied before anything is inflated or composed. */
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onStop() {
        // Defensive only: nothing in this build starts the DNS tunnel, and the service is
        // no longer declared in the manifest, so this can never actually stop anything.
        com.ghonem.iptv.dns.FastDnsVpnService.stop(this)
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        // 1.0.34 and 1.0.35 could leave this flag on, and it used to start the tunnel by
        // itself on every launch. Clear it so no stored state can revive the feature.
        com.ghonem.iptv.data.Store(applicationContext).saveFastDns(false)
        super.onCreate(savedInstanceState)
        // The screen must not sleep while the app is open, on every screen and not only
        // during playback.
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Dark theme everywhere, so the status and navigation icons must be light.
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        val tv = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK) ==
            android.content.res.Configuration.UI_MODE_TYPE_TELEVISION ||
            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
        // A box can report touch mode even with a remote in hand. In touch mode the window
        // refuses focus, so no key event ever reaches Compose and the arrows do nothing.
        if (tv) {
            window.decorView.isFocusableInTouchMode = true
            window.decorView.requestFocus()
        }
        setContent {
            // Landscape by default on a phone, so lists and cards get the width they need. The
            // settings switch is the one thing that overrides it, and a TV never sees it.
            val portrait = state.portrait
            LaunchedEffect(portrait, tv) {
                if (!tv) {
                    requestedOrientation = if (portrait) {
                        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    } else {
                        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                }
            }
            val inputMode = LocalInputModeManager.current
            LaunchedEffect(tv) {
                if (tv) inputMode.requestInputMode(InputMode.Keyboard)
            }
            GhonemTheme {
                androidx.compose.runtime.CompositionLocalProvider(com.ghonem.iptv.ui.LocalTv provides tv) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Root(state)
                    }
                }
                }
            }
        }
    }
}
