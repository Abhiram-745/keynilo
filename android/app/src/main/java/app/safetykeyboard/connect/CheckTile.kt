package app.safetykeyboard.connect

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** "Check copied text" in Android's Quick Settings, one swipe away in every app. */
class CheckTile : TileService() {
    override fun onStartListening() {
        qsTile?.apply {
            state = Tile.STATE_INACTIVE   // a button, and not something that is on or off
            subtitle = "Copy, then tap"
            updateTile()
        }
    }

    override fun onClick() = if (isLocked) unlockAndRun(::check) else check()

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun check() {
        val sheet = Intent(this, CheckCopiedActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 0, sheet, PendingIntent.FLAG_IMMUTABLE))
        else @Suppress("DEPRECATION") startActivityAndCollapse(sheet)
    }
}
