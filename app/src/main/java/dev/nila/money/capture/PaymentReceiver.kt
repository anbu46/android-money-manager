package dev.nila.money.capture

import android.Manifest
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import dev.nila.money.data.LedgerStore
import dev.nila.money.reminders.PREFS
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executors

object BankAlerts {
    val changes = MutableStateFlow(0L)
    fun active(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("auto", false) &&
            context.checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED

    fun enable(context: Context, enabled: Boolean) {
        if (enabled) check(context.checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED)
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context, PaymentReceiver::class.java),
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("auto", enabled).apply()
    }

    fun history(context: Context, days: Int): Batch {
        check(context.checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED)
        val since = if (days <= 0) 0L else System.currentTimeMillis() - days * 86_400_000L
        val records = mutableListOf<Payment>()
        var skipped = 0
        val query = context.contentResolver.query(Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf("address", "body", "date"), "date >= ?", arrayOf(since.toString()), "date DESC")
        requireNotNull(query).use { cursor ->
            while (cursor.moveToNext()) {
                val address = cursor.getString(0) ?: continue
                if (PaymentText.bank(address) == null) continue
                val item = PaymentText.sms(address, cursor.getString(1) ?: continue, cursor.getLong(2))
                if (item == null) skipped++ else records.add(item)
                require(records.size <= 25000)
            }
        }
        return Batch("Bank alerts", records, skipped)
    }
}

class PaymentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION || !BankAlerts.active(context)) return
        val parts = runCatching { Telephony.Sms.Intents.getMessagesFromIntent(intent) }.getOrNull() ?: return
        val sender = parts.firstOrNull()?.originatingAddress ?: return
        if (parts.any { it.originatingAddress != sender }) return
        val alert = PaymentText.sms(sender, parts.joinToString("") { it.messageBody.orEmpty() },
            System.currentTimeMillis()) ?: return
        val token = goAsync()
        val app = context.applicationContext
        executor.execute {
            try {
                if (!BankAlerts.active(app)) return@execute
                LedgerStore(app).use { store ->
                    val ledger = store.read()
                    val review = Batch("SMS", listOf(alert)).review(ledger)
                    val entry = review.rows.singleOrNull() ?: return@use
                    if (entry.id in review.possible && ledger.entries.any {
                        it.source != entry.source && it.date == entry.date && it.paise == entry.paise &&
                            ledger.isIncome(it) == (alert.type == dev.nila.money.domain.FlowType.INCOME)
                    }) return@use
                    if (store.append(listOf(entry)).second == 1) BankAlerts.changes.update { it + 1 }
                }
            } catch (_: Exception) {
                // A stopped device or full database must not leak any SMS text to a log.
                app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("missed", true).apply()
            } finally {
                token.finish()
            }
        }
    }

    private companion object { val executor = Executors.newSingleThreadExecutor() }
}
