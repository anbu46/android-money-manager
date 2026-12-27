package dev.nila.money

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.core.content.edit
import dev.nila.money.capture.*
import dev.nila.money.ui.Editor
import dev.nila.money.ui.Page
import kotlinx.coroutines.flow.drop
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
    var minute by mutableIntStateOf(prefs.getInt("minute", -1))
        private set

    var lockEnabled by mutableStateOf(prefs.getBoolean("lock", false))
        private set
    var locked by mutableStateOf(lockEnabled)
    var auto by mutableStateOf(BankAlerts.active(app))
        private set
    var review by mutableStateOf<Review?>(null)
        private set
    var bankLabel by mutableStateOf("")
    var historyDays by mutableIntStateOf(90)
    var captureMessage by mutableStateOf("")
        private set
    private var reload = false

    init {
        load()
        viewModelScope.launch {
            BankAlerts.changes.drop(1).collect {
                if (busy) reload = true else load()
            }
        }
    }

    fun setLock(enabled: Boolean) {
        prefs.edit { putBoolean("lock", enabled) }
        lockEnabled = enabled
        locked = false
        notice = if (enabled) "App lock on" else "App lock off"
    }

    fun showError(message: String) { error = message }

    fun refreshCapture() {
        auto = BankAlerts.active(app)
        if (prefs.getBoolean("missed", false)) {
            prefs.edit { remove("missed") }
            notice = "An alert could not be saved. Check recent bank SMS."
        }
    }

    fun automatic(on: Boolean) {
        runCatching { BankAlerts.enable(app, on) }
            .onSuccess {
                auto = on
                notice = if (on) "Automatic bank SMS entries on" else "Automatic bank SMS entries off"
            }.onFailure { showError("SMS access unavailable. Paste an alert or import your bank CSV.") }
    }

    fun scan(uri: Uri, cleanup: () -> Unit = {}) {
        if (busy) { cleanup(); return }
        val data = ledger ?: run { cleanup(); return }
        captureMessage = "Reading the image on this device…"
        runTask("Couldn’t read this image. Try a clear photo with the total visible, or enter it manually.", {
            try { ReceiptReader.scan(app, uri) } finally { cleanup() }
        }) { receipt ->
            val seed = Payment(receipt.type, receipt.amount ?: 0L, receipt.date ?: nav.today,
                receipt.title, receipt.method, "", Source.PHOTO, newKey()).toEntry(data)
            nav.edit(Editor.Transaction(seed, draft = true, amounts = receipt.options))
        }
    }

    fun paste(text: String) {
        val data = ledger ?: return
        val draft = PaymentText.sms(null, text, System.currentTimeMillis(), manual = true)
        if (draft == null) {
            showError("No clear INR payment found. Skip codes and pending alerts, or add a manual entry.")
            return
        }
        if (data.entries.any { it.id == draft.id }) {
            showError("This alert is already in your ledger.")
            return
        }
        nav.edit(Editor.Transaction(draft.toEntry(data), draft = true))
    }

    private fun prepare(message: String, input: () -> Batch) {
        val data = ledger ?: return
        captureMessage = "Checking dates, amounts and duplicates…"
        runTask(message, { input().review(data) }) {
            review = it
            if (nav.page != Page.CAPTURE) nav.move(Page.CAPTURE)
        }
    }

    fun history() {
        val days = historyDays
        prepare("SMS history unavailable. Check permission or try a shorter range.") { BankAlerts.history(app, days) }
    }

    fun statement(uri: Uri) {
        val bank = bankLabel.trim()
        prepare("No readable transactions. Use a UTF-8 CSV with dates and debit/credit columns, or amount plus type. Limit 4 million characters.") {
            requireNotNull(app.contentResolver.openInputStream(uri)).use { Statement.read(it, bank) }
        }
    }

    fun finvu(uri: Uri) {
        prepare("Choose an authorised Finvu FIFetch JSON file with INR deposit transactions, up to 8 MiB. A consent receipt alone contains no payments.") {
            requireNotNull(app.contentResolver.openInputStream(uri)).use { Finvu.read(it) }
        }
    }

    fun discardReview() { review = null }

    fun accept(rows: List<Entry>) {
        if (rows.isEmpty()) return
        captureMessage = "Saving selected entries…"
        runTask("Import cancelled. Check available space and the 25,000-entry limit. No partial import was saved.",
            { store.append(rows) }) { (result, count) ->
            ledger = result
            review = null
            nav.month = YearMonth.from(rows.maxBy { it.date }.date)
            nav.activity()
            nav.filters = Filters(allDates = true, source = rows.first().source)
            notice = "Added $count transactions"
        }
    }

    fun load() = runTask("Couldn’t read local data. Your database hasn’t been reset.", { store.read() }) {
        ledger = it
        if (minute >= 0) Reminders.schedule(app)
    }

    fun setAppearance(value: ThemeChoice) {
        theme = value
        prefs.edit { putString("theme", value.name) }
    }

    fun toggleVisibility() {
        hidden = !hidden
        prefs.edit { putBoolean("hidden", hidden) }
    }

    fun reminder(minutes: Int) {
        minute = minutes
        prefs.edit { putInt("minute", minutes) }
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
                captureMessage = ""
                if (reload) {
                    reload = false
                    load()
                }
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
