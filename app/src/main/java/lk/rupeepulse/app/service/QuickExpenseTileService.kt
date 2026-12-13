package lk.rupeepulse.app.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import lk.rupeepulse.app.MainActivity
import lk.rupeepulse.app.R

const val EXTRA_OPEN_QUICK_CALCULATOR = "lk.rupeepulse.app.EXTRA_OPEN_QUICK_CALCULATOR"

fun Intent.consumeQuickCalculator(): Boolean {
    val open = getBooleanExtra(EXTRA_OPEN_QUICK_CALCULATOR, false)
    if (open) removeExtra(EXTRA_OPEN_QUICK_CALCULATOR)
    return open
}

class QuickExpenseTileService : TileService() {
    override fun onTileAdded() {
        publish()
    }

    override fun onStartListening() {
        publish()
    }

    override fun onClick() {
        val launch = calculatorIntent()
        val pending =
            PendingIntent.getActivity(
                this,
                REQUEST_CODE,
                launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        collapse(launch, pending)
    }

    private fun publish() {
        val tile = qsTile ?: return
        tile.label = TILE_LABEL
        tile.state = Tile.STATE_INACTIVE
        tile.icon =
            android.graphics.drawable.Icon
                .createWithResource(this, R.drawable.ic_notification_pulse)
        tile.updateTile()
    }

    private fun calculatorIntent(): Intent =
        Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_QUICK_CALCULATOR, true)
        }

    @Suppress("DEPRECATION")
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun collapse(
        launch: Intent,
        pending: PendingIntent,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(pending)
        } else {
            startActivityAndCollapse(launch)
        }
    }

    private companion object {
        const val TILE_LABEL = "Log Expense"
        const val REQUEST_CODE = 7
    }
}
