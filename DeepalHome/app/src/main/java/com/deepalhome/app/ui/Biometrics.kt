package com.deepalhome.app.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Fingerprint / face unlock through Android's own BiometricPrompt. Android calls
 * face unlock and fingerprint "biometrics"; whichever the tablet or phone has set up
 * is offered. "Weak" class is allowed so that camera face unlock works on more devices
 * (this only unlocks the app's screen; it doesn't decrypt anything).
 */
object Biometrics {

    /** Null when ready to use, otherwise a short reason it can't be used. */
    fun unavailableReason(context: Context): String? =
        when (BiometricManager.from(context).canAuthenticate(BIOMETRIC_WEAK)) {
            BiometricManager.BIOMETRIC_SUCCESS -> null
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                "No fingerprint or face is set up on this device. Add one in Android Settings → Security first."
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "This device has no fingerprint reader or face unlock."
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "The fingerprint reader or face unlock isn't available right now."
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> "Android needs a security update before this can be used."
            else -> "Fingerprint and face unlock aren't supported on this device."
        }

    fun prompt(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFail: (String?) -> Unit = {},
    ) {
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                    onFail(if (cancelled) null else errString.toString())
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(BIOMETRIC_WEAK)
            .setNegativeButtonText("Use passcode")
            .setConfirmationRequired(false)
            .build()
        prompt.authenticate(info)
    }
}

/** The FragmentActivity behind a Compose context (needed by BiometricPrompt). */
tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
