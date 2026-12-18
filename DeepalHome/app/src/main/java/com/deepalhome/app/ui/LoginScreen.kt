package com.deepalhome.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.deepalhome.app.api.Environment
import com.deepalhome.app.data.CarState
import com.deepalhome.app.data.LoginMethod

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(vm: AppViewModel, car: CarState) {
    // European cars only: the app always uses Changan's European service.
    val env = Environment.EUROPE
    var country by rememberSaveable { mutableStateOf(car.country) }
    var method by rememberSaveable { mutableStateOf(LoginMethod.EMAIL) }
    var email by rememberSaveable { mutableStateOf("") }
    var dial by rememberSaveable { mutableStateOf("356") }
    var phone by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    val id = if (method == LoginMethod.EMAIL) email else phone
    val busy = vm.loginBusy

    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Big app tile and title, centred, like an Apple sign-in screen.
            Column(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(72.dp).background(
                        androidx.compose.ui.graphics.Brush.linearGradient(listOf(androidx.compose.ui.graphics.Color(0xFF3A6EA5), androidx.compose.ui.graphics.Color(0xFF8FB4E0))),
                        androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                    ),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.DirectionsCar, null, Modifier.size(42.dp), tint = androidx.compose.ui.graphics.Color.White) }
                Spacer(Modifier.size(14.dp))
                Text("Deepal S07", style = MaterialTheme.typography.headlineLarge)
                Text("Log in with your Deepal app account", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)) {
                Row(Modifier.padding(16.dp)) {
                    Icon(Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Tip: logging in here can log your phone out of the official Deepal app. " +
                            "To avoid that, create a second account, share the car with it from the official app, " +
                            "and log in here with the second account.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            OutlinedTextField(
                value = country,
                onValueChange = { country = it.take(2).uppercase(); vm.resetLogin() },
                label = { Text("Country code") },
                supportingText = { Text("Two letters, for example MT for Malta. If login fails, try GB.") },
                singleLine = true,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Log in with", style = MaterialTheme.typography.titleSmall)
            Segmented(
                listOf("Email code", "SMS code"), if (method == LoginMethod.EMAIL) 0 else 1,
                { method = if (it == 0) LoginMethod.EMAIL else LoginMethod.SMS; vm.resetLogin() }, enabled = !busy,
            )

            if (method == LoginMethod.EMAIL) {
                OutlinedTextField(
                    value = email, onValueChange = { email = it }, label = { Text("Email address") },
                    singleLine = true, enabled = !busy && !vm.codeSent,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dial, onValueChange = { dial = it.filter(Char::isDigit).take(4) }, label = { Text("Dial code") },
                        prefix = { Text("+") }, singleLine = true, enabled = !busy && !vm.codeSent,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(120.dp),
                    )
                    OutlinedTextField(
                        value = phone, onValueChange = { phone = it.filter { c -> c.isDigit() } }, label = { Text("Phone number") },
                        singleLine = true, enabled = !busy && !vm.codeSent,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (!vm.codeSent) {
                Button(
                    onClick = { vm.sendCode(env, country, method, id, dial) },
                    enabled = !busy && id.isNotBlank() && country.length == 2,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("Send me a code") }
            } else {
                Text(
                    if (method == LoginMethod.EMAIL) "We sent a code to $email." else "We sent a code by SMS to +$dial $phone.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = code, onValueChange = { code = it.trim().take(8) }, label = { Text("Code") },
                    singleLine = true, enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { vm.login(method, id, dial, code) },
                    enabled = !busy && code.length >= 4,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("Log in") }
                TextButton(onClick = { code = ""; vm.resetLogin() }, enabled = !busy) { Text("Change details or resend the code") }
            }

            if (busy) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Talking to the Changan cloud…")
                }
            }
            (vm.loginError ?: car.error)?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            Text(
                "Unofficial app. It uses the same online service as the official Deepal app; Changan may change that service at any time.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
