package lk.rupeepulse.app.ui.widget

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import lk.rupeepulse.app.MainActivity

enum class WidgetOpen {
    Expense,
    Paste,
    QuickCalculator,
}

internal const val WIDGET_SCHEME: String = "rupeepulse"
internal const val WIDGET_HOST_EXPENSE: String = "expense"
internal const val WIDGET_HOST_PASTE: String = "paste"

internal fun widgetLaunchIntent(host: String): Intent {
    val activity = MainActivity::class.java
    return Intent(Intent.ACTION_VIEW, Uri.parse("$WIDGET_SCHEME://$host")).apply {
        component = ComponentName(activity.name.substringBeforeLast('.'), activity.name)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
}

/** Reads a widget deep link and clears it so a later resume does not open the sheet again. */
internal fun Intent.takeWidgetOpen(): WidgetOpen? {
    val open =
        if (data?.scheme == WIDGET_SCHEME) {
            when (data?.host) {
                WIDGET_HOST_EXPENSE -> WidgetOpen.Expense
                WIDGET_HOST_PASTE -> WidgetOpen.Paste
                else -> null
            }
        } else {
            null
        }
    if (open != null) data = null
    return open
}
