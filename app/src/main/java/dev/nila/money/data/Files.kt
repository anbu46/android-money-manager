package dev.nila.money.data

import dev.nila.money.domain.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.LocalDate
import java.time.YearMonth

object Files {
    private const val VERSION = 3
    private const val MAX_BYTES = 32 * 1024 * 1024

    fun backup(data: Ledger): String = JSONObject().apply {
        put("format", "nila-money")
        put("version", VERSION)
        put("currency", "INR")
        put("categories", JSONArray().apply {
            for (c in data.categories) put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("type", c.type.name)
                put("icon", c.glyph.name)
                put("tint", c.tint)
            })
        })
        put("entries", JSONArray().apply {
            for (e in data.entries) put(JSONObject().apply {
                put("id", e.id)
                put("paise", e.paise)
                put("date", e.date.toString())
                put("category", e.category)
                put("method", e.method.name)
                put("note", e.note)
                put("created", e.created)
                put("source", e.source.name)
                put("bank", e.bank)
                put("ref", e.ref)
            })
        })
        put("budgets", JSONArray().apply {
            for (b in data.budgets) put(JSONObject().apply {
                put("month", b.month.toString())
                put("category", b.category)
                put("cap", b.cap)
            })
        })
    }.toString()

    private fun JSONObject.text(key: String) = get(key) as String
    private fun JSONObject.number(key: String): Long {
        val n = get(key)
        require(n is Long || n is Int)
        return (n as Number).toLong()
    }

    private fun <T> JSONObject.rows(name: String, limit: Int, map: (JSONObject) -> T): List<T> {
        val array = getJSONArray(name)
        require(array.length() <= limit)
        return List(array.length()) { map(array.getJSONObject(it)) }
    }

    fun read(input: InputStream): Ledger {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val length = input.read(buffer)
            if (length < 0) break
            require(output.size() + length <= MAX_BYTES)
            output.write(buffer, 0, length)
        }
        return decode(output.toString("UTF-8"))
    }

    fun decode(json: String): Ledger {
        // The format has a maximum depth of three. Reject deeply nested input before parsing.
        var quoted = false
        var escaped = false
        var depth = 0
        json.forEach { ch ->
            when {
                escaped -> escaped = false
                quoted && ch == '\\' -> escaped = true
                ch == '"' -> quoted = !quoted
                !quoted && (ch == '{' || ch == '[') -> require(++depth <= 3)
                !quoted && (ch == '}' || ch == ']') -> require(--depth >= 0)
            }
        }
        require(!quoted && depth == 0)
        val obj = JSONObject(json)
        val version = obj.number("version")
        require(obj.text("format") == "nila-money" && version in 1..VERSION.toLong())
        require(obj.text("currency") == "INR")
        val categories = obj.rows("categories", MAX_CATEGORIES) {
            val tint = it.number("tint")
            require(tint in 0..8)
            Category(it.text("id"), it.text("name"), FlowType.valueOf(it.text("type")),
                Glyph.valueOf(it.text("icon")), tint.toInt())
        }
        val entries = obj.rows("entries", MAX_ENTRIES) {
            Entry(it.text("id"), it.number("paise"), LocalDate.parse(it.text("date")),
                it.text("category"), Method.valueOf(it.text("method")), it.text("note"), it.number("created"),
                if (version == 1L) Source.MANUAL else Source.valueOf(it.text("source")),
                if (version == 1L) "" else it.text("bank"),
                if (version < 3L || !it.has("ref") || it.isNull("ref")) "" else it.text("ref"))
        }
        val budgets = obj.rows("budgets", MAX_BUDGETS) {
            Budget(YearMonth.parse(it.text("month")), it.text("category"), it.number("cap"))
        }
        return Ledger(categories, entries.sortedWith(newestFirst), budgets).validate()
    }

    private fun cell(value: String): String {
        val prefix = if (value.trimStart().firstOrNull() in setOf('=', '+', '-', '@')) "'" else ""
        return "\"" + prefix + value.replace("\"", "\"\"") + "\""
    }

    fun csv(data: Ledger) = buildString {
        append("\uFEFFDate,Type,Amount (INR),Category,Method,Note,Source,Bank,Reference\r\n")
        for (entry in data.entries) {
            val category = data.category(entry)
            append(entry.date).append(',').append(category.type.label).append(',')
            append(decimal(entry.paise)).append(',').append(cell(category.name)).append(',')
            append(entry.method.label).append(',').append(cell(entry.note)).append(',').append(entry.source.label)
            append(',').append(cell(entry.bank)).append(',').append(cell(entry.ref)).append("\r\n")
        }
    }
}
