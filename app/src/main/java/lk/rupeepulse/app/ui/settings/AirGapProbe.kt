package lk.rupeepulse.app.ui.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import lk.rupeepulse.app.core.security.AirGapCheck
import lk.rupeepulse.app.core.security.KeystoreBacking
import lk.rupeepulse.app.core.security.airGapChecks
import java.io.File

internal fun readAirGapChecks(
    context: Context,
    backing: KeystoreBacking,
    listenerEnabled: Boolean,
): List<AirGapCheck> {
    val header = databaseHeader(context.getDatabasePath("rupee_pulse.db"))
    val requested = requestedPermissions(context)
    val activity = context.findActivity()
    val flagSecure =
        activity
            ?.window
            ?.attributes
            ?.flags
            ?.and(WindowManager.LayoutParams.FLAG_SECURE) != 0
    return airGapChecks(header, backing, requested, flagSecure, listenerEnabled)
}

private fun databaseHeader(file: File): ByteArray? {
    if (!file.exists() || file.length() == 0L) return null
    return file.inputStream().use { stream ->
        val buffer = ByteArray(16)
        val read = stream.read(buffer)
        if (read <= 0) null else buffer.copyOf(read)
    }
}

private fun requestedPermissions(context: Context): Array<String>? {
    val info =
        if (Build.VERSION.SDK_INT >= 33) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        }
    return info.requestedPermissions
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
