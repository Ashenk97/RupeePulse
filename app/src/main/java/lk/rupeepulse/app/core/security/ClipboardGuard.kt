package lk.rupeepulse.app.core.security

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ClipboardGuard
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : ClipboardScrubber {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private var pending: Job? = null

        override fun onBankAlertRead() {
            pending?.cancel()
            pending =
                scope.launch {
                    delay(CLEAR_AFTER_MS)
                    clearPrimaryClip(context)
                }
        }

        private companion object {
            const val CLEAR_AFTER_MS = 30_000L
        }
    }

internal fun clearPrimaryClip(context: Context) {
    val manager = context.getSystemService(ClipboardManager::class.java) ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        manager.clearPrimaryClip()
    } else {
        manager.setPrimaryClip(ClipData.newPlainText("", ""))
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ClipboardGuardModule {
    @Binds
    @Singleton
    abstract fun bind(impl: ClipboardGuard): ClipboardScrubber
}
