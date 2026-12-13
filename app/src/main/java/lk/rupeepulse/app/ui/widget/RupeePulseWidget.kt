package lk.rupeepulse.app.ui.widget

import android.content.Context
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.components.FilledButton
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import lk.rupeepulse.app.R
import lk.rupeepulse.app.core.domain.applyReimbursements
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.ui.dashboard.monthWindow
import lk.rupeepulse.app.ui.format.formatLkr
import java.time.Instant

class RupeePulseWidget : GlanceAppWidget() {
    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val snapshot = loadSnapshot(context)
        provideContent {
            GlanceTheme(
                colors =
                    ColorProviders(
                        darkColorScheme(
                            primary = IncomeGreen,
                            onPrimary = OledBlack,
                            background = OledBlack,
                            onBackground = PrimaryText,
                            surface = OledBlack,
                            onSurface = PrimaryText,
                        ),
                    ),
            ) {
                RupeePulseWidgetContent(snapshot)
            }
        }
    }
}

class ToggleBalanceMaskAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val privacy = widgetEntry(context).privacyPreferences()
        val hidden = privacy.hideBalances.first()
        privacy.setHideBalances(!hidden)
    }
}

private suspend fun loadSnapshot(context: Context): WidgetSnapshot {
    val entry = widgetEntry(context)
    val clock = entry.clock()
    val now = clock.now()
    val zone = clock.zone()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val window = monthWindow(now, zone)
    val rawDebits = entry.transactionDao().observeMonthlyDebits(window.startInclusive, window.endExclusive).first()
    val reimbursed =
        entry
            .splitDao()
            .observeReimbursedShares()
            .first()
            .associate { share -> share.transactionId to share.reimbursedCents }
    return widgetSnapshot(
        accounts = entry.accountDao().getAll(),
        categories = entry.categoryDao().getAll(),
        debits = applyReimbursements(rawDebits, reimbursed),
        today = today,
        zone = zone,
        hidden = entry.privacyPreferences().hideBalances.first(),
    )
}

private fun widgetEntry(context: Context): WidgetEntryPoint =
    EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)

@Composable
private fun RupeePulseWidgetContent(snapshot: WidgetSnapshot) {
    val amountColor = ColorProvider(PrimaryText)
    Column(
        modifier =
            GlanceModifier
                .fillMaxSize()
                .cornerRadius(20.dp)
                .background(ImageProvider(R.drawable.widget_oled_background))
                .padding(14.dp),
        verticalAlignment = Alignment.Vertical.Top,
        horizontalAlignment = Alignment.Horizontal.Start,
    ) {
        Column(
            modifier =
                GlanceModifier
                    .fillMaxWidth()
                    .clickable(actionRunCallback<ToggleBalanceMaskAction>()),
        ) {
            Text(
                text = "Liquid balance",
                style = TextStyle(color = ColorProvider(SecondaryText), fontSize = 12.sp),
                maxLines = 1,
            )
            Text(
                text = formatLkr(snapshot.liquidCents, hidden = snapshot.hidden),
                style =
                    TextStyle(
                        color = amountColor,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                maxLines = 1,
            )
            Text(
                text = if (snapshot.hidden) "Tap to show" else "Tap to hide",
                style = TextStyle(color = ColorProvider(SecondaryText), fontSize = 11.sp),
                maxLines = 1,
            )
        }
        Spacer(modifier = GlanceModifier.height(10.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Stat(
                label = "Today",
                cents = snapshot.todaySpendCents,
                hidden = snapshot.hidden,
                tone = ExpenseRed,
                modifier = GlanceModifier.defaultWeight(),
            )
            Stat(
                label = "Left this month",
                cents = snapshot.monthlyRemainingCents,
                hidden = snapshot.hidden,
                tone = if (snapshot.monthlyRemainingCents < 0) ExpenseRed else IncomeGreen,
                modifier = GlanceModifier.defaultWeight(),
            )
        }
        Spacer(modifier = GlanceModifier.height(12.dp))
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            FilledButton(
                text = "+ Expense",
                onClick = actionStartActivity(widgetLaunchIntent(WIDGET_HOST_EXPENSE)),
                modifier = GlanceModifier.defaultWeight(),
                colors = widgetButtonColors(),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            FilledButton(
                text = "Paste SMS",
                onClick = actionStartActivity(widgetLaunchIntent(WIDGET_HOST_PASTE)),
                modifier = GlanceModifier.defaultWeight(),
                colors = widgetButtonColors(),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun widgetButtonColors() =
    ButtonDefaults.buttonColors(
        backgroundColor = ColorProvider(ElevatedContainer),
        contentColor = ColorProvider(PrimaryText),
    )

@Composable
private fun Stat(
    label: String,
    cents: Long,
    hidden: Boolean,
    tone: Color,
    modifier: GlanceModifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = TextStyle(color = ColorProvider(SecondaryText), fontSize = 12.sp),
            maxLines = 1,
        )
        Text(
            text = formatLkr(cents, hidden = hidden),
            style =
                TextStyle(
                    color = ColorProvider(if (hidden) PrimaryText else tone),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
            maxLines = 1,
        )
    }
}
