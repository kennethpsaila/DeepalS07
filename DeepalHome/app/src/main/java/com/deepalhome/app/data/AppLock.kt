package com.deepalhome.app.data

import android.content.Context
import android.os.SystemClock
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Passcode and fingerprint/face lock for the app itself (separate from the car's
 * remote-control PIN). The passcode is never stored: only a salted PBKDF2 hash.
 * Too many wrong tries lock the keypad for a while, doubling each time.
 */
object AppLock {
    private const val PREFS = "app_lock"
    private const val ITERATIONS = 120_000
    const val MAX_TRIES = 5

    /** Choices for "Lock after", in seconds the app has been in the background. 0 = every time. */
    val LOCK_AFTER_CHOICES = listOf(0, 60, 300, 900)

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(c: Context) = prefs(c).getString("hash", null) != null
    fun biometricEnabled(c: Context) = isEnabled(c) && prefs(c).getBoolean("biometric", false)
    fun lockAfterSeconds(c: Context) = prefs(c).getInt("lockAfter", 0)
    fun passcodeLength(c: Context) = prefs(c).getInt("length", 4)

    fun setBiometric(c: Context, on: Boolean) = prefs(c).edit().putBoolean("biometric", on).apply()
    fun setLockAfter(c: Context, seconds: Int) = prefs(c).edit().putInt("lockAfter", seconds).apply()

    fun setPasscode(c: Context, code: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs(c).edit()
            .putString("salt", salt.toHex())
            .putString("hash", hash(code, salt).toHex())
            .putInt("length", code.length)
            .putInt("fails", 0)
            .putLong("lockoutUntil", 0)
            .apply()
    }

    /** Turns the lock off completely (also used by "Forgot passcode", which logs out too). */
    fun clear(c: Context) = prefs(c).edit().clear().apply()

    sealed class Result {
        object Ok : Result()
        data class Wrong(val triesLeft: Int) : Result()
        data class LockedOut(val seconds: Int) : Result()
    }

    /** Seconds until the keypad can be used again, or 0. */
    fun lockoutSecondsLeft(c: Context): Int {
        val until = prefs(c).getLong("lockoutUntil", 0)
        val now = System.currentTimeMillis()
        return if (until > now) ((until - now + 999) / 1000).toInt() else 0
    }

    fun check(c: Context, code: String): Result {
        lockoutSecondsLeft(c).let { if (it > 0) return Result.LockedOut(it) }
        val p = prefs(c)
        val salt = p.getString("salt", null)?.fromHex() ?: return Result.Ok
        val stored = p.getString("hash", null)?.fromHex() ?: return Result.Ok
        if (MessageDigest.isEqual(hash(code, salt), stored)) {
            p.edit().putInt("fails", 0).putInt("lockouts", 0).putLong("lockoutUntil", 0).apply()
            return Result.Ok
        }
        val fails = p.getInt("fails", 0) + 1
        if (fails >= MAX_TRIES) {
            val lockouts = p.getInt("lockouts", 0) + 1
            val seconds = (30L shl (lockouts - 1).coerceAtMost(6)).toInt() // 30 s, 1 min, 2 min … up to 32 min
            p.edit().putInt("fails", 0).putInt("lockouts", lockouts)
                .putLong("lockoutUntil", System.currentTimeMillis() + seconds * 1000L).apply()
            return Result.LockedOut(seconds)
        }
        p.edit().putInt("fails", fails).apply()
        return Result.Wrong(MAX_TRIES - fails)
    }

    // ---- when to lock again -------------------------------------------------------------

    private var backgroundSince: Long = 0L

    /** Set just before opening the photo picker, so coming back from it doesn't ask for the passcode. */
    @Volatile var skipNextRelock = false

    /** Goes up by one each time the app should lock again; the screen watches it. */
    val relockRequests = MutableStateFlow(0)

    fun onAppBackground() { backgroundSince = SystemClock.elapsedRealtime() }

    fun onAppForeground(c: Context) {
        if (skipNextRelock) { skipNextRelock = false; return }
        if (!isEnabled(c) || backgroundSince == 0L) return
        val away = (SystemClock.elapsedRealtime() - backgroundSince) / 1000
        if (away >= lockAfterSeconds(c)) relockRequests.value += 1
    }

    // ---- helpers -------------------------------------------------------------------------

    private fun hash(code: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(code.toCharArray(), salt, ITERATIONS, 256)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
    private fun String.fromHex() = ByteArray(length / 2) { substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}
