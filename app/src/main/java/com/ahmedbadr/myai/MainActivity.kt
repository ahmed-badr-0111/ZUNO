package com.ahmedbadr.myai

import android.os.Bundle
import android.content.Intent
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    private var pendingSharePayload by mutableStateOf<IncomingSharePayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = AndroidColor.BLACK
        window.navigationBarColor = AndroidColor.BLACK
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        handleIncomingIntent(intent)
        setContent {
            MyAiApp(
                incomingShare = pendingSharePayload,
                onConsumeIncomingShare = { consumedId ->
                    if (pendingSharePayload?.id == consumedId) pendingSharePayload = null
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == ZunoQuickSettingsTileService.ACTION_LAUNCH_FROM_QUICK_TILE) {
            intent.action = Intent.ACTION_MAIN
            return
        }
        val payload = extractIncomingShare(intent, contentResolver)
        if (payload != null) {
            pendingSharePayload = payload
            intent.action = Intent.ACTION_MAIN
        }
    }
}
