package app.safetykeyboard.connect

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.safetykeyboard.R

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

    companion object {
        /** Android 13 and later ask the person and put it there. Before that they have to drag it in, so [say] how. */
        fun offer(context: Context, say: (String) -> Unit) {
            val byHand = "Swipe down twice, tap the pencil, and drag it in"
            if (Build.VERSION.SDK_INT < 33) return say(byHand)
            context.getSystemService(StatusBarManager::class.java).requestAddTileService(
                ComponentName(context, CheckTile::class.java), context.getString(R.string.tile_label), Icon.createWithResource(context, R.drawable.ic_shield_check), context.mainExecutor,
            ) {
                when (it) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> say("Added. Swipe down to see it")
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> say("It’s there already. Swipe down to see it")
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> Unit   // they said no
                    else -> say(byHand)
                }
            }
        }
    }
}
