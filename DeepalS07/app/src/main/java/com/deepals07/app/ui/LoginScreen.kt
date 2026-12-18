package com.deepals07.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepals07.app.R
import com.deepals07.app.data.CarState
import com.deepals07.app.api.Environment
import com.deepals07.app.data.LoginMethod
import com.deepals07.app.ui.theme.LocalDarkTheme
import kotlinx.coroutines.delay

private val Accent = Color(0xFF3A6EA5)
private val ButtonBrush = Brush.linearGradient(listOf(Color(0xFF4F86C6), Color(0xFF2C5A8A)))
private const val CODE_BOXES = 6

/**
 * Login: your car at the top, then a frosted card. Step 1 asks for the email address (email code only);
 * step 2 asks for the code, one box per digit, with a resend countdown.
 */
@Composable
fun LoginScreen(vm: AppViewModel, car: CarState) {
    // European cars only: the app always uses Changan's European service.
    val env = Environment.EUROPE
    var country by rememberSaveable { mutableStateOf(car.country) }
    var editCountry by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var showTip by remember { mutableStateOf(false) }
    val busy = vm.loginBusy
    val dark = LocalDarkTheme.current

    Box(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // -------------------------------------------------- title and car
            Spacer(Modifier.height(36.dp))
            Text("DEEPAL", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp, color = Accent)
            Text("S07", fontSize = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
            Text("Your car, at a glance", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            CarWithReflection(vm)
            Spacer(Modifier.height(8.dp))

            // -------------------------------------------------- frosted card
            Column(
                Modifier.fillMaxWidth()
                    .shadow(20.dp, RoundedCornerShape(30.dp), ambientColor = Color(0x331E3250), spotColor = Color(0x331E3250))
                    .clip(RoundedCornerShape(30.dp))
                    .background(if (dark) Color(0xE61E222A) else Color(0xE6FFFFFF))
                    .border(1.dp, Color.White.copy(alpha = if (dark) 0.08f else 0.9f), RoundedCornerShape(30.dp))
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (!vm.codeSent) {
                    Column {
                        Text("Welcome", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Log in with your Deepal app account. We'll email you a code.",
                            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    OutlinedTextField(
                        value = email, onValueChange = { email = it.trim() },
                        placeholder = { Text("Email address") },
                        leadingIcon = { Icon(Icons.Filled.Email, null) },
                        singleLine = true, enabled = !busy,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Accent, unfocusedContainerColor = if (dark) Color(0xFF2A2F38) else Color.White, focusedContainerColor = if (dark) Color(0xFF2A2F38) else Color.White),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { if (email.contains('@') && country.length == 2) vm.sendCode(env, country, LoginMethod.EMAIL, email, "") }),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    )
                    // Region: always Europe; the country can be changed if login fails.
                    if (!editCountry) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Public, null, tint = Accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                buildAnnotatedString {
                                    append("Europe · ")
                                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)) { append(countryName(country)) }
                                },
                                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { editCountry = true }, enabled = !busy) { Text("Change", color = Accent, fontWeight = FontWeight.SemiBold) }
                        }
                    } else {
                        OutlinedTextField(
                            value = country, onValueChange = { country = it.take(2).uppercase(); vm.resetLogin() },
                            label = { Text("Country code") },
                            supportingText = { Text("Two letters, for example MT for Malta. If login fails, try GB.") },
                            singleLine = true, enabled = !busy, shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    BigButton(
                        if (busy) "Sending…" else "Send me a code",
                        enabled = !busy && email.contains('@') && country.length == 2,
                    ) { vm.sendCode(env, country, LoginMethod.EMAIL, email, "") }
                    Row(Modifier.clickable { showTip = true }, verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp).padding(top = 1.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            buildAnnotatedString {
                                append("Logging in here can sign your phone out of the official Deepal app. ")
                                withStyle(SpanStyle(color = Accent, fontWeight = FontWeight.SemiBold)) { append("How to avoid this") }
                            },
                            fontSize = 12.5.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    // -------------------------------------------------- step 2: the code
                    TextButton(onClick = { code = ""; vm.resetLogin() }, enabled = !busy, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Back", color = Accent)
                    }
                    Column {
                        Text("Check your email", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(
                            buildAnnotatedString {
                                append("Enter the code we sent to ")
                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)) { append(email) }
                            },
                            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    CodeBoxes(code, enabled = !busy) { code = it }
                    BigButton(if (busy) "Logging in…" else "Log in", enabled = !busy && code.length >= 4) {
                        vm.login(LoginMethod.EMAIL, email, "", code)
                    }
                    ResendLine(enabled = !busy) { code = ""; vm.sendCode(env, country, LoginMethod.EMAIL, email, "") }
                }

                if (busy) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Talking to the Changan cloud…", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                (vm.loginError ?: car.error)?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
            }
            Text(
                "Unofficial app, not made or supported by Changan or Deepal.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 14.dp, bottom = 28.dp),
            )
        }
    }

    if (showTip) {
        AlertDialog(
            containerColor = com.deepals07.app.ui.theme.DialogColor,
            onDismissRequest = { showTip = false },
            title = { Text("Keep the official app logged in") },
            text = {
                Text(
                    "Changan allows one login per account at a time, so logging in here can log your phone out of the official Deepal app. " +
                        "To avoid that, create a second Deepal account, share the car with it from the official app, and log in here with the second account.",
                )
            },
            confirmButton = { TextButton(onClick = { showTip = false }) { Text("OK") } },
        )
    }
}

/** Your car (or the picture you chose) with a soft glow and a faint reflection underneath. */
@Composable
private fun CarWithReflection(vm: AppViewModel) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val w = minOf(maxWidth, 380.dp)
        Box(Modifier.width(w).align(Alignment.Center)) {
            Box(
                Modifier.matchParentSize().padding(top = w * 0.25f)
                    .background(Brush.radialGradient(listOf(Accent.copy(alpha = 0.22f), Color.Transparent)))
            )
            Column {
                val photo = vm.banner
                if (photo != null) {
                    Image(photo, contentDescription = "Your car", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().aspectRatio(1400f / 675f))
                } else {
                    Image(painterResource(R.drawable.home_car), contentDescription = "Your car", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().aspectRatio(1400f / 675f))
                    // Reflection: the photo flipped and faded.
                    // Reflection: the bottom of the photo, flipped, fading out downwards.
                    Image(
                        painterResource(R.drawable.home_car), contentDescription = null,
                        contentScale = ContentScale.Crop, alignment = Alignment.BottomCenter,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1400f / 675f / 0.35f)
                            .graphicsLayer { scaleY = -1f; alpha = 0.16f; compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                // after the flip, the top of this box is drawn at the bottom: fade that end out
                                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun BigButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled,
        shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, disabledContainerColor = Color.Transparent),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        modifier = Modifier.fillMaxWidth().height(54.dp),
    ) {
        Box(
            Modifier.fillMaxSize().alpha(if (enabled) 1f else 0.5f).background(ButtonBrush, RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center,
        ) { Text(text, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
    }
}

/** One box per digit. The real input is a hidden text field, so pasting a code works too. */
@Composable
private fun CodeBoxes(code: String, enabled: Boolean, onChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val dark = LocalDarkTheme.current
    val boxes = maxOf(CODE_BOXES, code.length)
    BasicTextField(
        value = code,
        onValueChange = { onChange(it.filter(Char::isLetterOrDigit).take(8)) },
        enabled = enabled, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Code from the email" },
        decorationBox = { _ ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(boxes) { i ->
                    val active = i == code.length || (i == boxes - 1 && code.length >= boxes)
                    Box(
                        Modifier.weight(1f).height(58.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (dark) Color(0xFF2A2F38) else Color.White)
                            .border(BorderStroke(if (active) 2.dp else 1.5.dp, if (active) Accent else (if (dark) Color(0xFF3A404B) else Color(0xFFD5DDE7))), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(code.getOrNull(i)?.toString() ?: "", fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
    )
}

/** "Didn't get it? Resend code", available again after a 60-second countdown. */
@Composable
private fun ResendLine(enabled: Boolean, onResend: () -> Unit) {
    var left by remember { mutableIntStateOf(60) }
    var round by remember { mutableIntStateOf(0) }
    LaunchedEffect(round) {
        left = 60
        while (left > 0) { delay(1000); left-- }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text("Didn't get it? ", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (left > 0) {
            Text("Resend code in 0:${left.toString().padStart(2, '0')}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            TextButton(onClick = { round++; onResend() }, enabled = enabled, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp)) {
                Text("Resend code", color = Accent, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
    }
}

private fun countryName(code: String): String {
    val name = runCatching { java.util.Locale("", code).getDisplayCountry(java.util.Locale.ENGLISH) }.getOrNull()
    return if (!name.isNullOrBlank() && name != code) "$name ($code)" else code.ifBlank { "Choose a country" }
}
