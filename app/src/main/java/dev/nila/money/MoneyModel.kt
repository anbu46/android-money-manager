package dev.nila.money

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.nila.money.data.Files
import dev.nila.money.data.LedgerStore
import dev.nila.money.domain.*
import dev.nila.money.reminders.PREFS
import dev.nila.money.reminders.Reminders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

class MoneyModel(private val app: Application) : AndroidViewModel(app) {
    private val store = LedgerStore(app)
    val nav = dev.nila.money.ui.Navigation()
    private val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    var ledger by mutableStateOf<Ledger?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var notice by mutableStateOf<String?>(null)
        private set
    var pending by mutableStateOf<Ledger?>(null)
        private set
    var theme by mutableStateOf(ThemeChoice.entries.find { it.name == prefs.getString("theme", null) } ?: ThemeChoice.SYSTEM)
        private set
    var hidden by mutableStateOf(prefs.getBoolean("hidden", false))
        private set
    var minute by mutableStateOf(prefs.getInt("minute", -1))
        private set

    init { load() }

    fun load() = runTask("Couldn’t read local data. Your database hasn’t been reset.", { store.read() }) {
        ledger = it
        if (minute >= 0) Reminders.schedule(app)
    }

    fun setAppearance(value: ThemeChoice) {
        theme = value
        prefs.edit().putString("theme", value.name).apply()
    }

    fun toggleVisibility() {
        hidden = !hidden
        prefs.edit().putBoolean("hidden", hidden).apply()
    }

    fun reminder(minutes: Int) {
        minute = minutes
        prefs.edit().putInt("minute", minutes).apply()
        Reminders.schedule(app)
        notice = if (minutes < 0) "Daily check-in off" else "Daily check-in saved"
    }

    fun clearError() { error = null }
    fun clearNotice() { notice = null }
    fun cancelRestore() { pending = null }

    // Only one storage operation at a time. A double tap cannot submit two writes.
    private fun <T> runTask(failure: String, action: () -> T, success: (T) -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                val value = withContext(Dispatchers.IO) { action() }
                success(value)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = failure
            } finally {
                busy = false
            }
        }
    }

    private fun mutate(message: String, done: () -> Unit, action: () -> Ledger) =
        runTask("Change couldn’t be saved. Check your entries, limits and free storage.", action) {
            ledger = it
            notice = message
            done()
        }

    fun save(item: Entry, done: () -> Unit) = mutate("Transaction saved", done) { store.save(item) }
    fun save(group: Category, done: () -> Unit) = mutate("Category saved", done) { store.save(group) }
    fun save(limit: Budget, done: () -> Unit) = mutate("Budget saved", done) { store.save(limit) }
    fun remove(item: Entry, done: () -> Unit) = mutate("Transaction deleted", done) { store.delete(item) }
    fun remove(group: Category, done: () -> Unit) = mutate("Category removed", done) { store.delete(group) }
    fun remove(limit: Budget, done: () -> Unit) = mutate("Budget removed", done) { store.delete(limit) }
    fun copyLimits(month: YearMonth) = mutate("Missing limits copied", {}) { store.copyLimits(month) }

    fun export(uri: Uri, csv: Boolean) {
        val data = ledger ?: return
        runTask("Couldn’t save the file. Try another destination.", {
            val content = if (csv) Files.csv(data) else Files.backup(data)
            val stream = requireNotNull(app.contentResolver.openOutputStream(uri, "wt"))
            stream.bufferedWriter(Charsets.UTF_8).use { it.write(content) }
        }) { notice = if (csv) "CSV saved" else "Backup saved" }
    }

    fun preview(uri: Uri) {
        runTask("Can’t read this backup. Choose an intact Nila JSON file up to 32 MB. Your data is unchanged.", {
            requireNotNull(app.contentResolver.openInputStream(uri)).use { Files.read(it) }
        }) { pending = it }
    }

    fun restore(done: () -> Unit) {
        val data = pending ?: return
        mutate("Backup restored", {
            pending = null
            done()
        }) { store.restore(data) }
    }

    override fun onCleared() { store.close() }
}
