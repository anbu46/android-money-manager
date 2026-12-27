package dev.nila.money.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings as DeviceSettings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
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
    val backup = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) model.export(uri, false)
    }
    val csv = rememberLauncherForActivityResult(CreateDocument("text/csv")) { uri ->
        if (uri != null) model.export(uri, true)
    }
    val restore = rememberLauncherForActivityResult(OpenDocument()) { uri -> if (uri != null) model.preview(uri) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = gap) {
        item {
            Panel {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    Rail {
                        ThemeChoice.entries.forEach { theme ->
                            Choice(theme.label, model.theme == theme) { model.setAppearance(theme) }
                        }
                    }
                }
            }
        }
        item { DailyCheckIn(model) }
        item {
            Column {
                Heading("Your data")
                Panel {
                    Option(Mark.Save, "Back up ledger", "JSON · transactions, categories and budgets") {
                        if (!model.busy) backup.launch("Nila-${nav.today}.json")
                    }
                    Option(Mark.Open, "Restore backup", "Review a Nila JSON file before replacing data", colors.secondary) {
                        if (!model.busy) restore.launch(arrayOf("*/*"))
                    }
                    Option(Mark.Ledger, "Export transactions", "CSV · all dates, for spreadsheets", colors.tertiary) {
                        if (!model.busy) csv.launch("Nila-activity-${nav.today}.csv")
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
            Caption("Nila Money 1.0.0  ·  INR  ·  Stored on this device", Modifier.padding(12.dp))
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
