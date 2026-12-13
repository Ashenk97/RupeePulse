package lk.rupeepulse.app.core.security

import android.os.Build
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

        fun onStop() {
            if (prompting) return
            sessionOpen = false
            if (lockEnabled) {
                gate.value = LockGate.Locked
            }
        }

        suspend fun onForeground() {
            lockEnabled = preferences.biometricLockEnabled.first()
            gate.value = if (shouldLock(lockEnabled, sessionOpen)) LockGate.Locked else LockGate.Open
        }

        fun onAuthenticated() {
            sessionOpen = true
            prompting = false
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
