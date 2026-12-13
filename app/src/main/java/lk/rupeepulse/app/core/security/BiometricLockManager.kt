package lk.rupeepulse.app.core.security

import android.os.Build
import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

enum class LockGate { Checking, Locked, Open }

@Singleton
class BiometricLockManager
    @Inject
    constructor(
        private val preferences: PrivacyPreferences,
    ) {
        private val gate = MutableStateFlow(LockGate.Checking)
        val lockGate: StateFlow<LockGate> = gate
        private var sessionOpen = false
        private var prompting = false
        private var lockEnabled = true
        private var graceMinutes = DEFAULT_LOCK_GRACE_MINUTES
        private var backgroundedAtElapsed = 0L

        fun onStop() {
            if (prompting) return
            backgroundedAtElapsed = SystemClock.elapsedRealtime()
        }

        suspend fun onForeground() {
            lockEnabled = preferences.biometricLockEnabled.first()
            graceMinutes = preferences.lockGraceMinutes.first()
            val awayMs =
                if (backgroundedAtElapsed == 0L) {
                    Long.MAX_VALUE
                } else {
                    SystemClock.elapsedRealtime() - backgroundedAtElapsed
                }
            val unlocked =
                resumeUnlocked(
                    enabled = lockEnabled,
                    sessionOpen = sessionOpen,
                    awayMs = awayMs,
                    graceMs = graceMinutes.toLong() * MINUTE_MS,
                )
            if (unlocked) {
                gate.value = LockGate.Open
            } else {
                sessionOpen = false
                gate.value = LockGate.Locked
            }
        }

        fun onAuthenticated() {
            sessionOpen = true
            prompting = false
            backgroundedAtElapsed = 0L
            gate.value = LockGate.Open
        }

        fun authenticate(activity: FragmentActivity) {
            val authenticators =
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            val can = BiometricManager.from(activity).canAuthenticate(authenticators)
            if (can != BiometricManager.BIOMETRIC_SUCCESS) {
                sessionOpen = true
                prompting = false
                gate.value = LockGate.Open
                return
            }
            prompting = true
            val prompt =
                BiometricPrompt(
                    activity,
                    ContextCompat.getMainExecutor(activity),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            onAuthenticated()
                        }

                        override fun onAuthenticationError(
                            errorCode: Int,
                            errString: CharSequence,
                        ) {
                            prompting = false
                            if (errorCode == BiometricPrompt.ERROR_NO_BIOMETRICS ||
                                errorCode == BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL ||
                                errorCode == BiometricPrompt.ERROR_HW_NOT_PRESENT
                            ) {
                                sessionOpen = true
                                gate.value = LockGate.Open
                            } else {
                                sessionOpen = false
                                gate.value = LockGate.Locked
                            }
                        }
                    },
                )
            val builder =
                BiometricPrompt.PromptInfo
                    .Builder()
                    .setTitle("Unlock RupeePulse")
                    .setSubtitle("Use biometrics or your device PIN")
            val info =
                if (Build.VERSION.SDK_INT >= 30) {
                    builder.setAllowedAuthenticators(authenticators).build()
                } else {
                    @Suppress("DEPRECATION")
                    builder.setDeviceCredentialAllowed(true).build()
                }
            prompt.authenticate(info)
        }
    }

internal fun shouldLock(
    enabled: Boolean,
    sessionOpen: Boolean,
): Boolean = enabled && !sessionOpen

internal fun resumeUnlocked(
    enabled: Boolean,
    sessionOpen: Boolean,
    awayMs: Long,
    graceMs: Long,
): Boolean = !enabled || (sessionOpen && awayMs < graceMs)

internal const val DEFAULT_LOCK_GRACE_MINUTES = 5
internal const val LOCK_GRACE_IMMEDIATE_MINUTES = 0
internal const val LOCK_GRACE_SHORT_MINUTES = 5
internal const val LOCK_GRACE_LONG_MINUTES = 15
private const val MINUTE_MS = 60_000L
