package dev.nila.money.ui

import android.Manifest
import androidx.activity.compose.LocalActivity
import dev.nila.money.MainActivity
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings as DeviceSettings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.nila.money.MoneyModel
import dev.nila.money.domain.*
import dev.nila.money.reminders.Reminders
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun Settings(model: MoneyModel, data: Ledger) {
    val nav = model.nav
    val activity = LocalActivity.current as MainActivity
    var expanded by rememberSaveable { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = gap) {
        item {
            Panel {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    AppearancePicker(model.theme, model::setAppearance)
                }
            }
        }
        item {
            Panel {
                Option(Mark.Lock, "App lock", if (model.lockEnabled) "On · tap to disable" else "Use fingerprint or phone lock") {
                    activity.authenticate(if (model.lockEnabled) "disable" else "enable")
                }
                Option(Mark.Bank, "Bank & SMS", "Account Aggregator, statements and payment alerts", colors.secondary) {
                    nav.previous = Page.HOME
                    nav.page = Page.CAPTURE
                }
                val dupes = remember(data) { data.duplicates().size }
                Option(Mark.Search, "Duplicate check",
                    if (dupes > 0) "$dupes possible duplicate ${if (dupes == 1) "group" else "groups"} by UPI reference"
                    else "Find repeats by UPI / UTR reference and amount",
                    if (dupes > 0) colors.tertiary else colors.primary) {
                    nav.move(Page.DUPLICATES)
                }
            }
        }
        item { DailyCheckIn(model) }
        item {
            Column {
                Heading("Your data")
                Panel {
                    Option(Mark.Save, "Back up ledger", "JSON · transactions, categories and budgets") {
                        activity.exportJson()
                    }
                    Option(Mark.Open, "Restore backup", "Review a Nila JSON file before replacing data", colors.secondary) {
                        activity.restoreJson()
                    }
                    Option(Mark.Ledger, "Export transactions", "CSV · all dates, for spreadsheets", colors.tertiary) {
                        activity.exportCsv()
                    }
                }
                Caption("Exports contain visible, unencrypted amounts and notes. Save them somewhere private.",
                    Modifier.padding(start = 4.dp, top = 10.dp))
            }
        }
        item {
            Column {
                Heading("Categories", if (data.categories.size < MAX_CATEGORIES) "Add new" else null) {
                    nav.edit(Editor.Group())
                }
                Panel {
                    Option(Mark.Tag, "${data.categories.size} categories", if (expanded) "Hide list" else "Show and edit categories") {
                        expanded = !expanded
                    }
                }
            }
        }
        if (expanded) items(data.categories, key = { it.id }) { category ->
            Panel {
                Option(category.glyph.mark(), category.name, category.type.label, tint(category.tint)) {
                    nav.edit(Editor.Group(category))
                }
            }
        }
        item {
            Panel { Option(Mark.Play, "Explore a sample month", "Read-only preview", colors.secondary) { nav.setDemo(true) } }
            Caption("Nila Money 2.2.0  ·  INR  ·  Stored on this device", Modifier.padding(12.dp))
        }
    }
}

@Composable
private fun DailyCheckIn(model: MoneyModel) {
    val context = LocalContext.current
    var blocked by remember { mutableStateOf(!Reminders.allowed(context)) }
    var permissionInfo by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        blocked = !Reminders.allowed(context)
        onPauseOrDispose {}
    }
    fun chooseTime() {
        val minute = model.minute.takeIf { it >= 0 } ?: 1260
        TimePickerDialog(context, { _, h, m -> model.reminder(h * 60 + m) },
            minute / 60, minute % 60, DateFormat.is24HourFormat(context)).show()
    }
    val permission = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        blocked = !Reminders.allowed(context)
        if (granted && !blocked) chooseTime() else permissionInfo = true
    }
    fun enable() {
        when {
            Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ->
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            !Reminders.allowed(context) -> permissionInfo = true
            else -> chooseTime()
        }
    }
    if (permissionInfo) {
        AlertDialog(onDismissRequest = { permissionInfo = false }, title = { Text("Notifications are off") },
            text = { Text("Allow notifications for Nila, then set your check-in time.") },
            confirmButton = {
                TextButton({
                    permissionInfo = false
                    val request = Intent(DeviceSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(DeviceSettings.EXTRA_APP_PACKAGE, context.packageName)
                    runCatching { context.startActivity(request) }
                }) { Text("Open settings") }
            }, dismissButton = { TextButton({ permissionInfo = false }) { Text("Later") } })
    }
    val enabled = model.minute >= 0
    val time = if (enabled) LocalTime.of(model.minute / 60, model.minute % 60)
        .format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)) else ""
    Panel {
        Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Token(Mark.Bell, colors.secondary, 40)
            Column(Modifier.weight(1f)) {
                Text("Daily check-in")
                Caption(if (!enabled) "Optional reminder" else if (blocked) "Notifications blocked" else "Around $time")
            }
            Switch(checked = enabled, onCheckedChange = { if (it) enable() else model.reminder(-1) })
        }
        if (enabled) TextButton({ enable() }, Modifier.padding(horizontal = 14.dp)) {
            Text(if (blocked) "Allow notifications" else "Change time")
        }
    }
}

@Composable
private fun AppearancePicker(current: ThemeChoice, pick: (ThemeChoice) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        ThemeChoice.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                pair.forEach { mode ->
                    val active = mode == current
                    val ink by animateColorAsState(
                        if (active) colors.primary else colors.outlineVariant, tween(170), label = "Theme outline"
                    )
                    val reveal by animateFloatAsState(if (active) 1f else 0f, tween(170), label = "Theme check")
                    val sample = when (mode) {
                        ThemeChoice.SYSTEM -> listOf(Color.White, Color.White, Night, Night)
                        ThemeChoice.LIGHT -> listOf(Color.White, Color(0xFFDBE9F9))
                        ThemeChoice.DARK -> listOf(Color(0xFF323C75), Night)
                        ThemeChoice.AMOLED -> listOf(Color.Black, Color.Black)
                    }
                    Row(Modifier.weight(1f).clip(SmallShape)
                        .background(if (active) colors.primary.copy(alpha = .085f) else colors.surface)
                        .border(1.dp, ink, SmallShape)
                        .selectable(active, role = Role.RadioButton) { pick(mode) }
                        .heightIn(min = 54.dp).padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(22.dp).clip(CircleShape).background(Brush.linearGradient(sample))
                            .border(1.dp, colors.outline, CircleShape), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(22.dp).graphicsLayer {
                                alpha = reveal
                                scaleX = reveal
                                scaleY = reveal
                            }.background(colors.primary, CircleShape), contentAlignment = Alignment.Center) {
                                Symbol(Mark.Check, colors.onPrimary, 16.dp)
                            }
                        }
                        Text(mode.label, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                            color = if (active) colors.primary else colors.onSurface)
                    }
                }
            }
        }
    }
}
