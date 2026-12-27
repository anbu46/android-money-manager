package dev.nila.money.capture

import dev.nila.money.domain.*
import java.io.InputStream

/** Handles quoted CSV fields, embedded line breaks, statement preambles and common Indian exports. */
object Statement {
    private const val MAX_FILE = 4 * 1024 * 1024

    fun read(input: InputStream, bank: String): Batch {
        val reader = input.bufferedReader(Charsets.UTF_8)
        val buffer = CharArray(8192)
        val text = StringBuilder()
        while (true) {
            val n = reader.read(buffer)
            if (n < 0) break
            require(text.length + n <= MAX_FILE)
            text.append(buffer, 0, n)
        }
        return parse(text.toString(), bank)
    }

    private fun split(text: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        fun finish() {
            require(row.size < 100)
            row.add(field.toString().trim())
            field.clear()
        }
        while (i < text.length) {
            val ch = text[i++]
            when {
                ch == '"' && quoted && text.getOrNull(i) == '"' -> { field.append('"'); i++ }
                ch == '"' -> quoted = !quoted
                quoted -> field.append(ch)
                ch == delimiter -> finish()
                ch == '\n' || ch == '\r' -> {
                    finish()
                    if (row.any { it.isNotBlank() }) rows.add(row)
                    require(rows.size <= MAX_ENTRIES + 100)
                    row = mutableListOf()
                }
                else -> field.append(ch)
            }
            require(field.length < 16384)
        }
        require(!quoted)
        finish()
        if (row.any { it.isNotBlank() }) rows.add(row)
        return rows
    }

    private fun cleanHeader(value: String) = value.lowercase().replace(Regex("[^a-z]"), "")
        .removeSuffix("inr").removeSuffix("rs")

    private fun number(value: String): Long? {
        val stripped = value.replace(Regex("""(?i)₹|inr|rs\.?|\s|(?:dr|cr)\.?$"""), "")
            .trim('(', ')').removePrefix("+").removePrefix("-")
        if (!stripped.matches(Regex("""(?:\d+|\d{1,3}(?:,\d{2,3})+)(?:\.\d{1,2})?"""))) return null
        return parsePaise(stripped.replace(",", ""))
    }

    fun parse(text: String, bank: String): Batch {
        val lines = text.removePrefix("\uFEFF")
        val first = lines.lineSequence().take(80).firstOrNull {
            it.contains("date", true) && listOf("amount", "amt", "withdraw", "deposit", "debit", "credit", "dr/cr")
                .any { key -> it.contains(key, true) }
        } ?: error("Missing statement header")
        val separator = listOf(',', ';', '\t').maxBy { ch -> first.count { it == ch } }
        val list = split(lines, separator)
        val dateKeys = setOf("date", "transactiondate", "txndate", "trandate", "postingdate", "valuedate", "txndatetime", "transactiondatetime")
        val start = list.indexOfFirst { row -> row.any { cleanHeader(it) in dateKeys } && row.size >= 3 }
        require(start >= 0)
        val header = list[start].map(::cleanHeader)
        fun col(vararg names: String) = names.firstNotNullOfOrNull { name -> header.indexOf(name).takeIf { it >= 0 } } ?: -1
        val dateColumn = col("date", "transactiondate", "txndate", "trandate", "postingdate", "transactiondatetime", "txndatetime", "valuedate")
        val debit = col("debit", "withdrawal", "withdrawals", "withdrawalamt", "withdrawalamount", "debitamount", "debitamt", "dr", "dramount", "amountdr")
        val credit = col("credit", "deposit", "deposits", "depositamt", "depositamount", "creditamount", "creditamt", "cr", "cramount", "amountcr")
        val amount = col("amount", "transactionamount", "amt", "txnamt", "signedamount")
        val type = col("type", "drcr", "crdr", "debitcredit", "creditdebit", "transactiontype", "debitcreditindicator")
        val memo = col("narration", "description", "particulars", "particula", "transactionremarks", "remarks", "transactiondetails", "details", "note", "merchant", "payee")
        val reference = col("transactionid", "refno", "referenceno", "chqrefno", "utr", "refnochqno", "chequeno", "refnumber")
        val bankColumn = col("bank", "bankname")
        require(amount >= 0 || credit >= 0 || debit >= 0)
        val repeats = mutableMapOf<String, Int>()
        val items = mutableListOf<Payment>()
        var skipped = 0
        fun rowPayment(row: List<String>): Payment? {
            fun get(i: Int) = row.getOrNull(i).orEmpty()
            val day = PaymentText.date(get(dateColumn)) ?: return null
            val out = number(get(debit))
            val incoming = number(get(credit))
            if (out != null && incoming != null) return null
            val raw = get(amount)
            val value = out ?: incoming ?: number(raw) ?: return null
            val sign = get(type).lowercase()
            val flow = when {
                out != null -> FlowType.EXPENSE
                incoming != null -> FlowType.INCOME
                sign in setOf("debit", "dr", "d", "withdrawal", "expense") -> FlowType.EXPENSE
                sign in setOf("credit", "cr", "c", "deposit", "income") -> FlowType.INCOME
                raw.endsWith("DR", true) || raw.startsWith("-") || raw.startsWith("(") -> FlowType.EXPENSE
                raw.endsWith("CR", true) || raw.startsWith("+") || header.getOrNull(amount) == "signedamount" -> FlowType.INCOME
                else -> return null
            }
            val institution = PaymentText.clean(get(bankColumn).ifBlank { bank }).take(40).ifBlank { "Bank" }
            val note = get(memo).ifBlank { "Statement entry" }
            val ref = get(reference).replace(Regex("[^A-Za-z0-9]"), "").take(64)
                .ifBlank { PaymentText.referenceIn(note) }
            val key = stableId("bank", institution.lowercase(), day, value, flow, ref, note.lowercase())
            val index = repeats.getOrDefault(key, 0)
            repeats[key] = index + 1
            return Payment(flow, value, day, PaymentText.clean(note), PaymentText.method(note),
                institution, Source.STATEMENT, stableId(key, index), ref = ref)
        }
        for (row in list.drop(start + 1)) {
            val payment = rowPayment(row)
            if (payment == null) skipped++ else items.add(payment)
        }
        require(items.isNotEmpty() && items.size <= MAX_ENTRIES)
        return Batch("Bank statement", items, skipped)
    }
}
