// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * A tile in the quick settings that opens the app to record. It never starts by itself: Android allows a recording only while
 * the app is visible, and the app may have to ask first.
 */
class RecordingTile : TileService() {
    override fun onStartListening() {
        if (!appRuns) return
        val tile = qsTile ?: return
        tile.state = if (app.recording.active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = inAppLanguage().getString(R.string.tile_record)
        tile.updateTile()
    }

    override fun onClick() {
        if (!appRuns) return
        openApp(
            if (app.recording.active) Intent(this, AppActivity::class.java).setAction(AppActivity.ACTION_SHOW_RECORDING)
            else Intent().setClassName(this, AppActivity.RECORD_ENTRY),
        )
    }

    private fun openApp(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }
}
