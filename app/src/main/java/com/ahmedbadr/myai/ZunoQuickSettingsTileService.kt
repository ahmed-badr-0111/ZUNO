package com.ahmedbadr.myai

import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat

@RequiresApi(Build.VERSION_CODES.N)
class ZunoQuickSettingsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = "ZUNO"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = "Open chat"
            }
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_LAUNCH_FROM_QUICK_TILE
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                REQUEST_CODE_LAUNCH,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(launchIntent)
        }
    }

    companion object {
        const val ACTION_LAUNCH_FROM_QUICK_TILE =
            "com.ahmedbadr.myai.action.LAUNCH_FROM_QUICK_TILE"
        private const val REQUEST_CODE_LAUNCH = 4101
    }
}

object QuickSettingsTileManager {

    fun isSupported(sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
        sdkInt >= Build.VERSION_CODES.N

    fun supportsOneTapAddPrompt(sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
        sdkInt >= Build.VERSION_CODES.TIRAMISU

    fun componentName(context: Context): ComponentName =
        ComponentName(context.applicationContext, ZunoQuickSettingsTileService::class.java)

    fun isEnabled(context: Context): Boolean {
        if (!isSupported()) return false
        return context.applicationContext.packageManager.getComponentEnabledSetting(componentName(context)) ==
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        if (!isSupported()) return
        val newState = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        context.applicationContext.packageManager.setComponentEnabledSetting(
            componentName(context),
            newState,
            PackageManager.DONT_KILL_APP
        )
    }

    fun requestAddTile(context: Context, onResult: (Int) -> Unit = {}) {
        if (!supportsOneTapAddPrompt()) return
        val statusBarManager = context.getSystemService(StatusBarManager::class.java) ?: return
        statusBarManager.requestAddTileService(
            componentName(context),
            "ZUNO",
            Icon.createWithResource(context, R.drawable.ic_zuno_tile),
            ContextCompat.getMainExecutor(context)
        ) { resultCode ->
            onResult(resultCode)
        }
    }
}
