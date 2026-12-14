package com.karuhundeveloper.teddyguard.tile

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.karuhundeveloper.teddyguard.MainActivity
import com.karuhundeveloper.teddyguard.R
import com.karuhundeveloper.teddyguard.core.RuntimeState
import com.karuhundeveloper.teddyguard.vpn.TeddyGuardVpnService

/**
 * Quick Settings tile: one tap to turn the filter on or off without opening
 * the app. If VPN consent is still missing, the activity handles it.
 */
class TeddyGuardTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val active = RuntimeState.running.value
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.app_name)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(if (active) R.string.tile_on else R.string.tile_off)
        }
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile)
        tile.updateTile()
    }

    override fun onClick() {
        if (RuntimeState.running.value) {
            TeddyGuardVpnService.stop(this)
            qsTile?.apply {
                state = Tile.STATE_INACTIVE
                updateTile()
            }
            return
        }

        val consent = VpnServiceCompat.prepare(this)
        if (consent == null) {
            TeddyGuardVpnService.start(this)
            qsTile?.apply {
                state = Tile.STATE_ACTIVE
                updateTile()
            }
        } else {
            val intent = Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_AUTO_START, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    2,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
    }

    private object VpnServiceCompat {
        fun prepare(service: TileService) = android.net.VpnService.prepare(service)
    }
}
