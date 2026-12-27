package dev.nila.money.capture

import dev.nila.money.domain.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.util.Locale
import java.util.UUID

/** Extracted fields only. SMS bodies and full OCR output never go into the database. */
data class Payment(
    val type: FlowType,
    val amount: Long,
    val date: LocalDate,
    val label: String,
    val method: Method,
    val bank: String,
    val source: Source,
    val id: String,
    val time: Long = System.currentTimeMillis(),
    val ref: String = ""
) {
    fun toEntry(data: Ledger): Entry {
        val candidates = data.categories.filter { it.type == type }
        val preferred = if (type == FlowType.INCOME) {
            if (label.contains("salary", true)) "salary" else "extra"
        } else labels.firstOrNull { it.second.containsMatchIn(label) }?.first ?: "misc"
        val category = candidates.firstOrNull { it.id == preferred } ?: candidates.first()
        return Entry(id, amount, date, category.id, method, label.take(120), time, source, bank, ref.take(64))
    }
}

private val labels = listOf(
    "food" to Regex("restaurant|cafe|coffee|tea shop|grocer|supermarket|swiggy|zomato|biryani|bakery|dining", RegexOption.IGNORE_CASE),
    "travel" to Regex("petrol|fuel|metro|irctc|uber|rapido|railway|cab |ola cabs|toll", RegexOption.IGNORE_CASE),
    "bills" to Regex("broadband|electricity|tneb|airtel|recharge|jio|gas bill|mobile bill", RegexOption.IGNORE_CASE),
    "shopping" to Regex("amazon|flipkart|myntra|store|mart|meesho", RegexOption.IGNORE_CASE),
    "health" to Regex("clinic|hospital|pharmacy|medical|apollo", RegexOption.IGNORE_CASE),
    "fun" to Regex("cinema|movie|netflix|pvr|spotify", RegexOption.IGNORE_CASE),
    "home" to Regex("\\brent\\b", RegexOption.IGNORE_CASE)
)

fun stableId(vararg values: Any) = UUID.nameUUIDFromBytes(
    values.joinToString("\u001F").toByteArray(Charsets.UTF_8)
).toString()

data class Batch(val title: String, val items: List<Payment>, val skipped: Int = 0)
data class Review(val title: String, val rows: List<Entry>, val possible: Set<String>, val repeats: Int, val skipped: Int)

fun Batch.review(data: Ledger): Review {
    val existing = data.entries.mapTo(hashSetOf()) { it.id }
    val possible = hashSetOf<String>()
    val keys = data.entries.mapTo(hashSetOf()) { Triple(it.date, it.paise, data.isIncome(it)) }
    val refKeys = data.entries.filter { usableRef(it.ref) }
        .mapTo(hashSetOf()) { normalizeRef(it.ref) to it.paise }
    val rows = items.filter { existing.add(it.id) }.map {
        val key = Triple(it.date, it.amount, it.type == FlowType.INCOME)
        val sameDay = !keys.add(key)
        // Same UPI/UTR reference and same amount is a strong duplicate signal.
        val sameRef = usableRef(it.ref) && !refKeys.add(normalizeRef(it.ref) to it.amount)
        if (sameDay || sameRef) possible.add(it.id)
        it.toEntry(data)
    }
    return Review(title, rows, possible, items.size - rows.size, skipped)
}

object PaymentText {
    private const val PRICE = """(?:[0-9]{1,3}(?:,[0-9]{2,3})+|[0-9]{1,9})(?:\.[0-9]{1,2})?"""
    private val amount = Regex("""(?i)(?:₹|(?<![a-z])(?:INR|Rs\.?|rupees))\s*:?\s*($PRICE)(?![0-9,]|\.\d)""")
    private val bare = Regex("""(?<![0-9,.])($PRICE)(?![0-9,]|\.\d)""")
    private val invalid = Regex(
        """(?i)\b(otp|one[ -]?time|passcode|password|verification code|cvv|pin|failed|declined|unsuccessful|pending|rejected|reversed|reversal|cancelled|canceled|scheduled|requested|request to pay|will be|to be debited|not debited|not credited|due date|pre-approved|offer|limit increased|autopay mandate)\b"""
    )
    private val direction = Regex("""(?i)\b(debited|credited|spent|paid|sent|received|withdrawn|withdrawal|deducted|transferred|deposited|refunded|purchased|dr|cr)\b""")
    private val incoming = setOf("credited", "received", "deposited", "refunded", "cr")
    private val reference = Regex("""(?i)\b(?:UPI(?:\s*(?:ref(?:erence)?|txn|transaction))?|UTR|ref(?:erence)?|txn|transaction id|RRN)\s*(?:no\.?|number|id)?[\s.:#/-]*([0-9]{8,22})\b""")
    private val merchant = Regex("""(?i)\b(?:at|to|from|by)\s+([a-z][a-z0-9 .&'@_-]{1,48}?)(?=\s+(?:on|via|for|using|avl|ref|upi|a/c|bal|txn|rrn|value|utr)\b|[.;,\n]|$)""")
    private val datePattern = Regex("""(?i)(?<!\d)(?:\d{4}[-/]\d{1,2}[-/]\d{1,2}|\d{1,2}[-/. ](?:\d{1,2}|[a-z]{3,9})[-/., ]+\d{2,4})(?!\d)""")
    private val dates = listOf("d-M-uuuu", "d-M-uu", "uuuu-M-d", "d-MMM-uuuu", "d-MMM-uu", "d-MMMM-uuuu")
        .map { DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(it).toFormatter(Locale.ENGLISH)
            .withResolverStyle(ResolverStyle.STRICT) }

    val senders = mapOf(
        "AXISBK" to "Axis Bank", "AXISB" to "Axis Bank", "AXISCC" to "Axis Bank",
        "HDFCBK" to "HDFC Bank", "HDFCCC" to "HDFC Bank", "ICICIB" to "ICICI Bank",
        "ICICIT" to "ICICI Bank", "ICICCC" to "ICICI Bank", "SBIINB" to "SBI",
        "SBIPSG" to "SBI", "SBIBNK" to "SBI", "SBICRD" to "SBI Card", "CANSMS" to "Canara Bank",
        "CANBNK" to "Canara Bank", "IDFCFB" to "IDFC FIRST Bank", "IDFCBK" to "IDFC FIRST Bank",
        "KOTAKB" to "Kotak Bank", "KOTAKM" to "Kotak Bank", "PNBSMS" to "PNB",
        "BOBSMS" to "Bank of Baroda", "BOBMSG" to "Bank of Baroda", "IOBCHN" to "IOB",
        "INDBNK" to "Indian Bank", "INDUSB" to "IndusInd Bank", "FEDBNK" to "Federal Bank",
        "YESBNK" to "YES BANK", "AUBANK" to "AU Bank", "UNIONB" to "Union Bank",
        "BOMALR" to "Bank of Maharashtra", "IDBIBK" to "IDBI Bank", "RBLBNK" to "RBL Bank",
        "KVBANK" to "Karur Vysya Bank", "EQUITB" to "Equitas", "FIJUPI" to "Federal Bank"
    )

    fun bank(address: String): String? {
        val match = Regex("""^(?:[A-Z]{2}-)?([A-Z]{5,6})(?:-[TS])?$""")
            .matchEntire(address.trim().uppercase(Locale.ROOT)) ?: return null
        return senders[match.groupValues[1]]
    }

    fun date(text: String): LocalDate? {
        val word = datePattern.find(text)?.value?.replace(Regex("""[-/., ]+"""), "-") ?: return null
        for (format in dates) {
            val value = runCatching { LocalDate.parse(word, format) }.getOrNull()
            if (value != null && value.year in 1900..2200) return value
        }
        return null
    }

    /** UPI / UTR reference mentioned in free text, when present. */
    fun referenceIn(text: String): String = reference.find(text)?.groupValues?.get(1)
        ?: Regex("(?i)\\bUPI[/\\-](\\d{8,22})\\b").find(text)?.groupValues?.get(1).orEmpty()

    fun method(text: String) = when {
        text.contains("upi", true) -> Method.UPI
        Regex("""(?i)\b(card|pos|visa|mastercard|rupay)\b""").containsMatchIn(text) -> Method.CARD
        Regex("""(?i)\b(cash|atm)\b""").containsMatchIn(text) -> Method.CASH
        else -> Method.BANK
    }

    fun clean(value: String) = value.replace(Regex("""\s+"""), " ")
        .filterNot(Char::isISOControl).replace(Regex("""\d{6,}"""), "••••").trim().take(100)

    fun sms(address: String?, body: String, millis: Long, manual: Boolean = false): Payment? {
        val institution = address?.let { bank(it) } ?: if (manual) "Pasted alert" else return null
        if (body.length !in 5..2500 || invalid.containsMatchIn(body) || millis <= 0) return null
        val text = body.replace(Regex("""\s+"""), " ").trim()
        val part = text.split(Regex("""(?i)\b(?:avail(?:able)?\.?|avl\.?|closing|remaining|new)?\s*bal(?:ance)?\b"""), 2).first()
        val action = direction.find(part) ?: return null
        val transfer = action.value.lowercase()
        val type = if (transfer in incoming) FlowType.INCOME else FlowType.EXPENSE
        val prices = amount.findAll(part).toList()
        if (prices.size != 1) return null
        val price = prices.single()
        if (Regex("""(?i)(could be|will|to be|would be|is due|if you|not yet|declined|being processed)\s+(?:credited|debited|paid|sent|spent)""").containsMatchIn(part)) return null
        if (kotlin.math.abs(price.range.first - action.range.first) > 100) return null
        val paise = parsePaise(price.groupValues[1].replace(",", "")) ?: return null
        val fallback = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
        val day = date(part)?.takeIf { kotlin.math.abs(it.toEpochDay() - fallback.toEpochDay()) < 8 } ?: fallback
        if (day.year !in 1900..2200) return null
        val ref = reference.find(part)?.groupValues?.get(1)
        val who = merchant.findAll(part).map { clean(it.groupValues[1]) }.firstOrNull {
            val lower = it.lowercase()
            !lower.startsWith("your") && !lower.startsWith("account") &&
                !lower.startsWith("rs ") && !lower.startsWith("inr ") &&
                lower !in setOf("rs", "inr", "upi", "neft", "imps", "the", "bank") && it.length >= 2
        }
        val method = method(part)
        val title = who ?: when {
            part.contains("salary", true) -> "Salary"
            type == FlowType.INCOME -> "${method.label} credit"
            else -> "${method.label} payment"
        }
        val signature = if (ref != null) "ref-$ref" else "${millis / 60000}-${text.lowercase()}"
        return Payment(type, paise, day, title, method, institution, Source.SMS,
            stableId("sms", institution, type, paise, signature), millis, ref.orEmpty())
    }

    data class Receipt(val amount: Long?, val date: LocalDate?, val title: String, val method: Method,
                       val options: List<Long>, val type: FlowType)

    fun receipt(raw: String): Receipt {
        require(raw.isNotBlank())
        require(!Regex("""(?i)\b(otp|passcode|password|verification code|transaction failed|payment failed|payment pending|declined)\b""").containsMatchIn(raw))
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.take(300).toList()
        val choices = mutableListOf<Pair<Int, Long>>()
        var next = 0
        for (line in lines) {
            val low = line.lowercase()
            val priority = when {
                Regex("""\b(grand total|amount paid|net payable|total paid|amount payable|paid to|total amount|bill total|net amount|you paid)\b""").containsMatchIn(low) -> 100
                Regex("""\b(sub[ -]?total|balance|tax|cgst|sgst|gst|discount|change|savings|cash tendered|mrp|qty|tip)\b""").containsMatchIn(low) -> -1
                Regex("""\b(total|paid|payable|received|debited|credited)\b""").containsMatchIn(low) -> 85
                else -> next
            }
            next = 0
            if (priority < 0 || date(line) != null || Regex("""(?i)\b(ref|txn|invoice no|phone|utr|rrn)\b""").containsMatchIn(line)) continue
            val hits = amount.findAll(line).toList()
            val values = if (hits.isNotEmpty()) hits else bare.findAll(line)
                .filter { it.value.contains(".") || priority > 0 }.toList()
            val value = values.lastOrNull()?.groupValues?.get(1)?.replace(",", "")?.let(::parsePaise)
            if (value != null) choices.add(maxOf(priority, if (hits.isEmpty()) 10 else 40) to value)
            else if (priority >= 85) next = priority
        }
        val ordered = choices.sortedWith(compareByDescending<Pair<Int, Long>> { it.first }.thenByDescending { it.second })
            .map { it.second }.distinct().take(6)
        val payee = Regex("""(?im)^(?:paid to|payment to|received from|sent to|to)\s*:?\s*([^\r\n]+)""")
            .find(raw)?.groupValues?.get(1)
        val first = lines.firstOrNull { it.length in 3..56 && it.any(Char::isLetter) &&
            !Regex("""(?i)invoice|receipt|transaction|payment|successful|total|tax|paid|received|upi|gst|\d{6}|@""").containsMatchIn(it) }
        val income = Regex("""(?i)\b(received from|credited to|money received)\b""").containsMatchIn(raw)
        return Receipt(ordered.firstOrNull(), date(raw), clean(payee ?: first ?: "Receipt"),
            method(raw).takeUnless { it == Method.BANK } ?: Method.OTHER, ordered,
            if (income) FlowType.INCOME else FlowType.EXPENSE)
    }
}
