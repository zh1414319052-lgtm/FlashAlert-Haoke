package fr.jnda.android.flashalert.ui

import android.content.Context
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.tools.AppLocaleManager


class FlashTile : TileService() {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(base))
    }

    override fun onClick() {
        super.onClick()
        updateTile(true)
    }

    override fun onTileAdded() {
        super.onTileAdded()
        updateTile(false)
    }

    override fun onStartListening() {
        super.onStartListening()
        updateTile(false)
    }

    private fun updateTile(inverse: Boolean) {
        val tile = qsTile ?: return
        val localizedCtx = AppLocaleManager.localizedContext(this)
        val preferenceManager = PreferenceManager.getDefaultSharedPreferences(this)
        val isPaused = fr.jnda.android.flashalert.tools.PauseManager.isPaused(this)
        var state = preferenceManager.getBoolean("isActivate", true) && !isPaused

        if (inverse) {
            if (isPaused) {
                fr.jnda.android.flashalert.tools.PauseManager.resumeNow(this)
                state = true
            } else {
                state = !state
            }
            preferenceManager.edit {
                putBoolean("isActivate", state)
            }
        }
        if (state) {
            tile.icon = Icon.createWithResource(this, R.drawable.ic_flash_enabled)
            tile.label = localizedCtx.getString(R.string.tile_enabled)
            tile.state = Tile.STATE_ACTIVE
        } else {
            tile.icon = Icon.createWithResource(this, R.drawable.ic_flash_disabled)
            tile.label = localizedCtx.getString(
                if (isPaused && !inverse) R.string.pause_tile_label else R.string.tile_disabled
            )
            tile.state = Tile.STATE_INACTIVE
        }

        tile.updateTile()
        FlashAlertWidget.updateAllWidgets(this)
        FlashAlertControlWidget.updateAllWidgets(this)
    }
}