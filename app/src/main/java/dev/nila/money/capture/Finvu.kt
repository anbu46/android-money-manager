package dev.nila.money.capture

import dev.nila.money.domain.*
import org.json.JSONObject
import java.io.InputStream
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

/** Reads the deposit portion of a permitted Finsense FIU v1 FIFetch response.
 * No login data, account profiles, balances or sessions are written to the ledger.
 */
object Finvu {
    const val CONSENT_PORTAL = "https://aaweb.finvu.in/"
    const val REVOKE_PORTAL = "https://revokeconsentlive.finvu.in/"
    private const val MAX_BYTES = 8 * 1024 * 1024
    private val india = ZoneId.of("Asia/Kolkata")
    private val offset = Regex("""([+-]\d{2})(\d{2})$""")

    fun read(input: InputStream): Batch {
        val buf = ByteArray(8192)
        val out = java.io.ByteArrayOutputStream()
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            require(out.size() + n <= MAX_BYTES)
            out.write(buf, 0, n)
        }
        return parse(out.toString("UTF-8").removePrefix("\uFEFF"))
    }

    private fun JSONObject.field(name: String) = if (isNull(name)) "" else optString(name).trim()

    private fun day(row: JSONObject): LocalDate? {
        val time = row.field("transactionTimestamp").ifBlank { row.field("valueDate") }
        return runCatching {
            if (time.length == 10) LocalDate.parse(time)
            else OffsetDateTime.parse(time.replace(offset, "$1:$2")).atZoneSameInstant(india).toLocalDate()
        }.getOrNull()?.takeIf { it.year in 1900..2200 }
    }

    private fun payment(row: JSONObject, bank: String, scope: String): Payment? {
        val type = when (row.field("type").uppercase()) {
            "DEBIT" -> FlowType.EXPENSE
            "CREDIT" -> FlowType.INCOME
            else -> return null
        }
        if (row.field("currency").uppercase() !in setOf("", "INR")) return null
        if (row.field("status").uppercase() !in setOf("", "SUCCESS", "POSTED", "COMPLETED", "SETTLED")) return null
        val amount = parsePaise(row.field("amount")) ?: return null
        val date = day(row) ?: return null
        val reference = row.field("txnId").ifBlank { row.field("reference") }
        if (reference.isBlank() || reference.length > 256) return null
        val note = PaymentText.clean(row.field("narration")).ifBlank { "Bank transaction" }
        val method = PaymentText.method(row.field("mode") + " " + note)
        val upiRef = PaymentText.referenceIn(note)
            .ifBlank { reference.replace(Regex("[^A-Za-z0-9]"), "").take(64) }
        return Payment(type, amount, date, note, method, bank, Source.FINVU,
            stableId("finvu", scope, reference, type, amount, date), ref = upiRef)
    }

    fun parse(json: String): Batch {
        // Limit nesting before invoking Android's recursive JSON decoder on a picked file.
        var quoted = false
        var escaped = false
        var depth = 0
        for (ch in json) when {
            escaped -> escaped = false
            quoted && ch == '\\' -> escaped = true
            ch == '"' -> quoted = !quoted
            !quoted && ch in "[{" -> require(++depth <= 16)
            !quoted && ch in "]}" -> require(--depth >= 0)
            !quoted && ch in "'/#" -> error("Invalid JSON")
        }
        require(depth == 0 && !quoted)
        val providers = JSONObject(json).getJSONArray("body")
        val payments = mutableListOf<Payment>()
        var skipped = 0
        for (i in 0 until providers.length()) {
            val provider = providers.getJSONObject(i)
            val fip = provider.field("fipId")
            require(fip.length in 1..100)
            val accounts = provider.getJSONArray("fiObjects")
            for (j in 0 until accounts.length()) {
                val account = accounts.getJSONObject(j)
                val rows = account.optJSONObject("Transactions")?.optJSONArray("Transaction") ?: continue
                require(payments.size + skipped + rows.length() <= MAX_ENTRIES)
                val currency = account.optJSONObject("Summary")?.field("currency").orEmpty()
                    .ifBlank { account.field("currency") }
                val mask = account.field("maskedAccNumber")
                val ref = account.field("linkedAccRef").ifBlank { mask }
                if (!account.field("type").equals("DEPOSIT", true) || !currency.equals("INR", true)
                    || ref.isBlank() || ref.length > 256) {
                    skipped += rows.length()
                    continue
                }
                val suffix = mask.takeLast(4).takeIf { it.length == 4 && it.all(Char::isDigit) }
                val name = PaymentText.clean(provider.field("fipName").ifBlank { fip }).take(32)
                val bank = name + (suffix?.let { " ··$it" } ?: "")
                val scope = stableId(fip, ref)
                for (k in 0 until rows.length()) {
                    val item = rows.optJSONObject(k)?.let { payment(it, bank, scope) }
                    if (item == null) skipped++ else payments.add(item)
                }
            }
        }
        require(payments.isNotEmpty())
        return Batch("Finvu transactions", payments, skipped)
    }
}
