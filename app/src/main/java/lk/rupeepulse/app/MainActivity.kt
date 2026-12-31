package lk.rupeepulse.app

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.util.Consumer
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.domain.refreshRupeePulseWidget
import lk.rupeepulse.app.core.security.BiometricLockManager
import lk.rupeepulse.app.core.security.LockGate
import lk.rupeepulse.app.core.security.PrivacyPreferences
import lk.rupeepulse.app.core.security.ShakeDetector
import lk.rupeepulse.app.core.theme.RupeePulseTheme
import lk.rupeepulse.app.service.NotificationAccessHelper
import lk.rupeepulse.app.service.consumeQuickCalculator
import lk.rupeepulse.app.ui.format.LocalHideBalances
import lk.rupeepulse.app.ui.navigation.RupeePulseNavHost
import lk.rupeepulse.app.ui.security.BiometricGate
import lk.rupeepulse.app.ui.widget.WidgetOpen
import lk.rupeepulse.app.ui.widget.takeWidgetOpen
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var lockManager: BiometricLockManager

    @Inject lateinit var privacyPreferences: PrivacyPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )
        val shake =
            ShakeDetector(this) {
                lifecycleScope.launch { privacyPreferences.setHideBalances(true) }
            }
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) = shake.start()

                override fun onStop(owner: LifecycleOwner) = shake.stop()
            },
        )
        NotificationAccessHelper.rebindIfGranted(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val initialOpen = intent.takeWidgetOpen()
        val initialQuick = intent.consumeQuickCalculator()
        setContent {
            val scope = rememberCoroutineScope()
            val hidden by privacyPreferences.hideBalances.collectAsStateWithLifecycle(initialValue = false)
            val daylight by privacyPreferences.frostedDaylight.collectAsStateWithLifecycle(initialValue = false)
            val gate by lockManager.lockGate.collectAsStateWithLifecycle()
            var widgetOpen by remember { mutableStateOf(initialOpen) }
            var widgetTicket by remember { mutableIntStateOf(0) }
            var pendingQuick by remember { mutableStateOf(initialQuick) }
            val activity = this@MainActivity
            DisposableEffect(activity) {
                val observer =
                    LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_STOP) {
                            activity.lifecycleScope.launch { refreshRupeePulseWidget(activity) }
                        }
                    }
                activity.lifecycle.addObserver(observer)
                onDispose { activity.lifecycle.removeObserver(observer) }
            }
            RupeePulseTheme(daylight = daylight) {
                val navController = rememberNavController()
                DisposableEffect(navController) {
                    val listener =
                        Consumer<Intent> { incoming ->
                            val open = incoming.takeWidgetOpen()
                            val quick = incoming.consumeQuickCalculator()
                            setIntent(incoming)
                            navController.handleDeepLink(incoming)
                            if (open != null) {
                                widgetOpen = open
                                widgetTicket += 1
                            }
                            if (quick) pendingQuick = true
                        }
                    addOnNewIntentListener(listener)
                    onDispose { removeOnNewIntentListener(listener) }
                }
                LaunchedEffect(navController) {
                    navController.handleDeepLink(intent)
                }
                LaunchedEffect(gate, pendingQuick) {
                    if (pendingQuick && gate == LockGate.Open) {
                        widgetOpen = WidgetOpen.QuickCalculator
                        widgetTicket += 1
                        pendingQuick = false
                    }
                }
                CompositionLocalProvider(LocalHideBalances provides hidden) {
                    BiometricGate(lockManager) {
                        RupeePulseNavHost(
                            navController = navController,
                            onToggleHideBalances = {
                                scope.launch { privacyPreferences.setHideBalances(!hidden) }
                            },
                            widgetOpen = widgetOpen,
                            widgetTicket = widgetTicket,
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        NotificationAccessHelper.rebindIfGranted(this)
    }
}
