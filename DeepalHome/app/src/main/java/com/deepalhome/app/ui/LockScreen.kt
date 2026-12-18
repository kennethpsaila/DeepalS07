package com.deepalhome.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepalhome.app.data.AppLock
import com.deepalhome.app.ui.theme.ChargeBlue
import com.deepalhome.app.ui.theme.EnergyCyan
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Shown instead of the app while it is locked. Rearranges itself for phones, tablets and landscape. */
@Composable
fun LockScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val length = remember { AppLock.passcodeLength(context) }
    var entered by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var lockout by remember { mutableIntStateOf(AppLock.lockoutSecondsLeft(context)) }
    var forgot by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val bioOn = vm.lockBiometric && Biometrics.unavailableReason(context) == null

    fun askBiometric() {
        val activity = context.findFragmentActivity() ?: return
        Biometrics.prompt(
            activity, "Unlock Deepal S07", "Use your fingerprint or face",
            onSuccess = { vm.unlock() },
            onFail = { err -> if (err != null) message = err },
        )
    }

    // Offer fingerprint/face straight away.
    LaunchedEffect(Unit) { if (bioOn && lockout == 0) askBiometric() }

    // Count down a lockout.
    LaunchedEffect(lockout > 0) {
        while (lockout > 0) {
            delay(1000)
            lockout = AppLock.lockoutSecondsLeft(context)
        }
        if (message?.startsWith("Too many") == true) message = null
    }

    fun press(d: Char) {
        if (lockout > 0 || entered.length >= length) return
        entered += d
        if (entered.length == length) {
            when (val r = vm.tryUnlock(entered)) {
                AppLock.Result.Ok -> Unit
                is AppLock.Result.Wrong -> {
                    message = "Wrong passcode. ${r.triesLeft} ${if (r.triesLeft == 1) "try" else "tries"} left."
                    scope.launch {
                        for (x in listOf(18f, -16f, 12f, -8f, 4f, 0f)) shake.animateTo(x, tween(45))
                        entered = ""
                    }
                }
                is AppLock.Result.LockedOut -> {
                    entered = ""
                    lockout = r.seconds
                    message = "Too many wrong tries."
                }
            }
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val shortScreen = maxHeight < 520.dp
            // Phone on its side, or a tablet in landscape: title on the left, keypad on the right.
            val landscapePhone = maxWidth > maxHeight * 1.2f && (shortScreen || maxWidth >= 840.dp)
            val key: Dp = when {
                shortScreen -> 52.dp
                maxWidth < 400.dp -> 68.dp
                maxWidth < 600.dp -> 74.dp
                else -> 84.dp
            }
            val header: @Composable () -> Unit = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(if (shortScreen) 48.dp else 64.dp)
                            .background(Brush.linearGradient(listOf(Color(0xFF3A6EA5), Color(0xFF8FB4E0))), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.DirectionsCar, null, tint = Color.White, modifier = Modifier.size(if (shortScreen) 28.dp else 36.dp)) }
                    Spacer(Modifier.height(if (shortScreen) 8.dp else 16.dp))
                    Text("Deepal S07", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Enter your passcode", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(if (shortScreen) 12.dp else 24.dp))
                    Row(
                        Modifier.offset { IntOffset(shake.value.dp.roundToPx(), 0) },
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        repeat(length) { i ->
                            val filled = i < entered.length
                            Box(
                                Modifier.size(16.dp).background(
                                    if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    CircleShape,
                                ),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    val text = if (lockout > 0) "Too many wrong tries. Try again in ${formatWait(lockout)}." else message
                    Text(
                        text ?: " ", color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(300.dp),
                    )
                    TextButton(onClick = { forgot = true }) { Text("Forgot passcode?") }
                }
            }
            val pad: @Composable () -> Unit = {
                Keypad(
                    keySize = key,
                    enabled = lockout == 0,
                    showBiometric = bioOn,
                    onDigit = ::press,
                    onDelete = { if (entered.isNotEmpty()) entered = entered.dropLast(1) },
                    onBiometric = ::askBiometric,
                )
            }
            if (landscapePhone) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (shortScreen) 48.dp else 96.dp)) {
                    header(); pad()
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                    header(); Spacer(Modifier.height(8.dp)); pad()
                }
            }
        }
    }

    if (forgot) {
        AlertDialog(
            containerColor = com.deepalhome.app.ui.theme.DialogColor,
            onDismissRequest = { forgot = false },
            title = { Text("Forgot your passcode?") },
            text = {
                Text(
                    "To reset it, the app logs out and removes the passcode, your login, the remote-control PIN and " +
                        "saved car data from this device. You can then log in to your Changan account again.",
                )
            },
            confirmButton = {
                Button(
                    onClick = { forgot = false; vm.forgotPasscode() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Log out and reset") }
            },
            dismissButton = { TextButton(onClick = { forgot = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Keypad(
    keySize: Dp,
    enabled: Boolean,
    showBiometric: Boolean,
    onDigit: (Char) -> Unit,
    onDelete: () -> Unit,
    onBiometric: () -> Unit,
) {
    val gap = keySize * 0.28f
    Column(verticalArrangement = Arrangement.spacedBy(gap * 0.6f), horizontalAlignment = Alignment.CenterHorizontally) {
        listOf("123", "456", "789").forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { d -> DigitKey(d, keySize, enabled) { onDigit(d) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(keySize), contentAlignment = Alignment.Center) {
                if (showBiometric) {
                    FilledTonalIconButton(onClick = onBiometric, enabled = enabled, modifier = Modifier.size(keySize)) {
                        Icon(Icons.Filled.Fingerprint, "Use fingerprint or face", Modifier.size(keySize * 0.45f))
                    }
                }
            }
            DigitKey('0', keySize, enabled) { onDigit('0') }
            Box(Modifier.size(keySize), contentAlignment = Alignment.Center) {
                TextButton(onClick = onDelete, enabled = enabled, modifier = Modifier.size(keySize), shape = CircleShape) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, "Delete", Modifier.size(keySize * 0.36f))
                }
            }
        }
    }
}

@Composable
private fun DigitKey(d: Char, size: Dp, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        modifier = Modifier.size(size),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            // Solid keys so the numbers stand out clearly.
            containerColor = if (com.deepalhome.app.ui.theme.LocalDarkTheme.current) Color(0xFF2C313B) else Color.White,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp, pressedElevation = 0.dp),
    ) { Text(d.toString(), fontSize = (size.value * 0.38f).sp, fontWeight = FontWeight.Medium) }
}

private fun formatWait(seconds: Int) =
    if (seconds < 60) "$seconds s" else "${seconds / 60} min ${seconds % 60} s"
