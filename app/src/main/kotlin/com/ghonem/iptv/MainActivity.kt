package com.ghonem.iptv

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

    override fun onStart() {
        super.onStart()
        // Re-arm the DNS tunnel only while the app is on screen, and never on the main
        // thread: the consent lookup is a system call and this is the activity lifecycle.
        val app = applicationContext
        Thread {
            try {
                if (com.ghonem.iptv.data.Store(app).fastDns() &&
                    com.ghonem.iptv.dns.FastDnsVpnService.consentIntent(app) == null
                ) {
                    com.ghonem.iptv.dns.FastDnsVpnService.start(app)
                }
            } catch (e: Exception) {
                android.util.Log.w("GhonemIPTV", "fast dns re-arm failed: " + e.message)
            }
        }.start()
    }

    override fun onStop() {
        // A picture in picture window still counts as the app being in use.
        if (!isInPictureInPictureMode) {
            com.ghonem.iptv.dns.FastDnsVpnService.stop(this)
        }
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Dark theme everywhere, so the status and navigation icons must be light.
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            GhonemTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Root(state)
                    }
                }
            }
        }
    }
}
