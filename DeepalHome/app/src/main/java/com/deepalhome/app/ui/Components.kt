package com.deepalhome.app.ui

import com.deepalhome.app.ui.theme.BatteryGreen
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.deepalhome.app.api.DeepalClient
import com.deepalhome.app.data.CarState
import com.deepalhome.app.data.CommandPhase
import com.deepalhome.app.ui.theme.LocalDarkTheme

/** True while a command is being sent or the car hasn't answered yet. */
val CarState.busy: Boolean
    get() = command?.phase == CommandPhase.SENDING || command?.phase == CommandPhase.WAITING

/** A readable version of an accent colour for text and icons on a light card. */
@Composable
fun accentText(accent: Color): Color =
    if (LocalDarkTheme.current) accent else Color(
        red = accent.red * 0.6f, green = accent.green * 0.6f, blue = accent.blue * 0.6f, alpha = 1f,
    )

/**
 * A white rounded card on the grey background, in the style of Apple's grouped lists:
 * a small coloured rounded-square icon (like the Settings app), a bold title, then the content.
 */
@Composable
fun SectionCard(
    title: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        // A thin bright edge makes the see-through card read as frosted glass.
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = if (LocalDarkTheme.current) 0.08f else 0.75f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(if (windowSize.narrow) 16.dp else 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    AppIcon(icon, accent, size = 30.dp)
                    Spacer(Modifier.width(10.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

/** A white glyph on a coloured rounded square, like the icons in Apple's Settings app. */
@Composable
fun AppIcon(icon: ImageVector, color: Color, size: androidx.compose.ui.unit.Dp = 30.dp) {
    Box(
        Modifier.size(size).background(color, RoundedCornerShape(size * 0.24f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.62f)) }
}

/** An Apple-style on/off switch: green when on, white knob that slides across. */
@Composable
fun IosSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    val t by androidx.compose.animation.core.animateFloatAsState(
        if (checked) 1f else 0f,
        androidx.compose.animation.core.spring(dampingRatio = 0.75f, stiffness = 600f),
        label = "switch",
    )
    val off = MaterialTheme.colorScheme.surfaceContainerHighest
    val track = androidx.compose.ui.graphics.lerp(off, BatteryGreen, t)
    Box(
        Modifier
            .size(width = 51.dp, height = 31.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(50))
            .background(track)
            .toggleable(value = checked, enabled = enabled, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = onCheckedChange)
            .padding(2.dp),
    ) {
        Box(
            Modifier
                .offset(x = 20.dp * t)
                .size(27.dp)
                .shadow(2.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

/** A label with an Apple-style switch on the right. */
@Composable
fun SwitchRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        IosSwitch(checked, onChange, enabled)
    }
}

/**
 * An Apple-style segmented control: a grey track with the chosen option on a white
 * raised segment. Used instead of rows of chips.
 */
@Composable
fun Segmented(
    options: List<String>,
    selected: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color? = null,
) {
    val dark = LocalDarkTheme.current
    Row(
        modifier
            .fillMaxWidth()
            .height(36.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .background(if (dark) Color(0x662C313B) else Color(0x1A3C506E), RoundedCornerShape(9.dp))
            .padding(2.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            val segColor = when {
                !on -> Color.Transparent
                accent != null -> accent
                dark -> Color(0xFF636366)
                else -> Color.White
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(if (on) Modifier.shadow(if (dark || accent != null) 0.dp else 1.dp, RoundedCornerShape(7.dp)) else Modifier)
                    .background(segColor, RoundedCornerShape(7.dp))
                    .clip(RoundedCornerShape(7.dp))
                    .selectable(selected = on, enabled = enabled, role = androidx.compose.ui.semantics.Role.Tab, onClick = { onSelect(i) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (on && accent != null) Color.White else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun InfoRow(label: String, value: String, valueColor: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium, color = valueColor, textAlign = TextAlign.End)
    }
}

@Composable
fun Banner(text: String, color: Color, onClose: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
        if (onClose != null) IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) { Icon(Icons.Filled.Close, "Dismiss") }
    }
}

/** A small coloured status label, such as "Locked" or "Charging". */
@Composable
fun StatusPill(text: String, accent: Color, icon: ImageVector? = null) {
    Row(
        Modifier.background(accent.copy(alpha = 0.15f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = accentText(accent), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = accentText(accent), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun ControlButton(
    label: String,
    icon: ImageVector?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = accent.copy(alpha = 0.15f), contentColor = accentText(accent)),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.height(52.dp).fillMaxWidth(),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, maxLines = 1)
    }
}

/** A small capsule choice, filled with the accent colour when chosen (Apple-style toggle pill). */
@Composable
fun AccentChip(label: String, selected: Boolean, accent: Color, enabled: Boolean = true, onClick: () -> Unit) {
    val dark = LocalDarkTheme.current
    Box(
        Modifier
            .height(34.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(50))
            .background(if (selected) accentText(accent) else if (dark) Color(0xFF2C2C2E) else Color(0x1F767680))
            .selectable(selected = selected, enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

data class PendingConfirm(
    val title: String,
    val text: String,
    val label: String,
    val action: (DeepalClient, String, String?) -> String,
)

@Composable
fun ConfirmDialog(pending: PendingConfirm?, onDismiss: () -> Unit, onConfirm: (PendingConfirm) -> Unit) {
    if (pending == null) return
    AlertDialog(
        containerColor = com.deepalhome.app.ui.theme.DialogColor,
        onDismissRequest = onDismiss,
        title = { Text(pending.title) },
        text = { Text(pending.text) },
        confirmButton = { Button(onClick = { onConfirm(pending) }) { Text(pending.label) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun TimeField(label: String, value: String, onChange: (String) -> Unit, valid: Boolean, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() || c == ':' }.take(5)) },
        label = { Text(label) },
        placeholder = { Text("HH:MM") },
        isError = !valid,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
fun SeatLevels(title: String, levels: List<Int?>, busy: Boolean, accent: Color, onPick: (Boolean, String, Int) -> Unit) {
    Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    listOf(true to "Driver", false to "Passenger").forEach { (driver, name) ->
        val current = levels[if (driver) 0 else 1]
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.width(if (windowSize.narrow) 80.dp else 96.dp))
            Segmented(
                listOf("Off", "1", "2", "3"), current, { level -> onPick(driver, name, level) },
                modifier = Modifier.weight(1f), enabled = !busy, accent = if (current != null && current > 0) accentText(accent) else null,
            )
        }
    }
}

/**
 * Lays a page out in two columns on a wide tablet and one column on a narrow
 * screen. Each column scrolls on its own when wide.
 */
@Composable
fun PageColumns(left: @Composable ColumnScope.() -> Unit, right: @Composable ColumnScope.() -> Unit) {
    val size = windowSize
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (maxWidth >= 840.dp) {
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                PageScroll(Modifier.weight(1f).padding(horizontal = 8.dp), left)
                PageScroll(Modifier.weight(1f).padding(horizontal = 8.dp), right)
            }
        } else {
            // One column: full width on a phone, kept to a readable width on a small tablet.
            PageScroll(
                Modifier.widthIn(max = 720.dp).fillMaxSize().padding(horizontal = if (size.compact) 12.dp else 16.dp),
            ) { left(); right() }
        }
    }
}

/** One centred, scrolling column for pages that read best as a single list. */
@Composable
fun PageSingle(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        PageScroll(Modifier.widthIn(max = 880.dp).fillMaxWidth().padding(horizontal = if (windowSize.compact) 12.dp else 16.dp), content)
    }
}

@Composable
private fun PageScroll(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        content()
        Spacer(Modifier.height(LocalBottomInset.current))
        Spacer(Modifier.height(8.dp))
    }
}
