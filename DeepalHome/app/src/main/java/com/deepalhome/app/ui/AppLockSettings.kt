package com.deepalhome.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.deepalhome.app.data.AppLock
import com.deepalhome.app.ui.theme.Caution
import com.deepalhome.app.ui.theme.Good
import com.deepalhome.app.ui.theme.HeatRed

private enum class LockDialog { NONE, NEW, VERIFY_FOR_CHANGE, VERIFY_FOR_OFF }

/** Settings card: passcode lock, fingerprint/face unlock and when to lock. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppLockCard(vm: AppViewModel) {
    val context = LocalContext.current
    var dialog by remember { mutableStateOf(LockDialog.NONE) }
    var bioMessage by remember { mutableStateOf<String?>(null) }
    val bioProblem = remember(vm.lockEnabled) { Biometrics.unavailableReason(context) }

    SectionCard("App lock", accent = HeatRed, icon = Icons.Filled.Fingerprint) {
        Text(
            "Ask for a passcode, or your fingerprint or face, before the app opens. " +
                "This is separate from the car's remote-control PIN.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LockSwitch("Passcode lock", vm.lockEnabled) { on ->
            dialog = if (on) LockDialog.NEW else LockDialog.VERIFY_FOR_OFF
        }
        if (vm.lockEnabled) {
            Text("The app is locked with a ${AppLock.passcodeLength(context)}-digit passcode.", color = Good)
            OutlinedButton(onClick = { dialog = LockDialog.VERIFY_FOR_CHANGE }) { Text("Change passcode") }

            LockSwitch(
                "Unlock with fingerprint or face",
                vm.lockBiometric,
                enabled = bioProblem == null,
            ) { on ->
                if (!on) vm.changeLockBiometric(false)
                else {
                    // Make sure it actually works on this device before switching it on.
                    val activity = context.findFragmentActivity()
                    if (activity != null) {
                        Biometrics.prompt(
                            activity, "Turn on fingerprint or face unlock", "Confirm it's you",
                            onSuccess = { vm.changeLockBiometric(true); bioMessage = null },
                            onFail = { err -> bioMessage = err },
                        )
                    }
                }
            }
            (bioProblem ?: bioMessage)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = Caution)
            }

            Text("Lock again after leaving the app", style = MaterialTheme.typography.bodyMedium)
            Segmented(
                AppLock.LOCK_AFTER_CHOICES.map { if (it == 0) "At once" else "${it / 60} min" },
                AppLock.LOCK_AFTER_CHOICES.indexOf(vm.lockAfterSeconds).takeIf { it >= 0 },
                { vm.setLockAfter(AppLock.LOCK_AFTER_CHOICES[it]) },
            )
            Text(
                "The home-screen widget and alerts still show the battery and lock status without the passcode. " +
                    "Remove the widget if you don't want that on show. Forgetting the passcode means logging in again.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    when (dialog) {
        LockDialog.NEW -> NewPasscodeDialog(
            onDismiss = { dialog = LockDialog.NONE },
            onSave = { vm.setPasscode(it); dialog = LockDialog.NONE },
        )
        LockDialog.VERIFY_FOR_CHANGE -> VerifyPasscodeDialog(
            vm, title = "Change passcode",
            onDismiss = { dialog = LockDialog.NONE },
            onOk = { dialog = LockDialog.NEW },
        )
        LockDialog.VERIFY_FOR_OFF -> VerifyPasscodeDialog(
            vm, title = "Turn off the passcode lock",
            onDismiss = { dialog = LockDialog.NONE },
            onOk = { vm.disableLock(); dialog = LockDialog.NONE },
        )
        LockDialog.NONE -> Unit
    }
}

@Composable
private fun LockSwitch(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        IosSwitch(checked, onChange, enabled)
    }
}

@Composable
private fun PasscodeField(label: String, value: String, onChange: (String) -> Unit, error: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit).take(8)) },
        label = { Text(label) },
        singleLine = true,
        isError = error,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun NewPasscodeDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    val mismatch = second.isNotEmpty() && second.length >= first.length && second != first
    val ok = first.length in 4..8 && first == second
    AlertDialog(
        containerColor = com.deepalhome.app.ui.theme.DialogColor,
        onDismissRequest = onDismiss,
        title = { Text("Choose a passcode") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("4 to 8 digits. Avoid easy ones like 1234 or your birthday.")
                PasscodeField("New passcode", first, { first = it })
                PasscodeField("Type it again", second, { second = it }, error = mismatch)
                if (mismatch) Text("The two don't match.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { Button(onClick = { onSave(first) }, enabled = ok) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun VerifyPasscodeDialog(vm: AppViewModel, title: String, onDismiss: () -> Unit, onOk: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        containerColor = com.deepalhome.app.ui.theme.DialogColor,
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PasscodeField("Current passcode", code, { code = it; error = null }, error = error != null)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when (val r = vm.verifyPasscode(code)) {
                        AppLock.Result.Ok -> onOk()
                        is AppLock.Result.Wrong -> { error = "Wrong passcode. ${r.triesLeft} left."; code = "" }
                        is AppLock.Result.LockedOut -> { error = "Too many wrong tries. Wait ${r.seconds} s."; code = "" }
                    }
                },
                enabled = code.length >= 4,
            ) { Text("Continue") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
