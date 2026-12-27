package dev.nila.money.data

import android.content.ContentValues
import android.content.Context
import androidx.core.database.sqlite.transaction
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import dev.nila.money.domain.*
import java.time.LocalDate
import java.time.YearMonth

/** The only writer. Validate the resulting ledger before allowing each transaction to commit. */
class LedgerStore(context: Context, file: String? = "nila.db") : SQLiteOpenHelper(context, file, null, 3) {
    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE categories(
            id TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL, kind TEXT NOT NULL,
            glyph TEXT NOT NULL, tint INTEGER NOT NULL, UNIQUE(name COLLATE NOCASE, kind))""")
        db.execSQL("""CREATE TABLE entries(
            id TEXT PRIMARY KEY NOT NULL, amount INTEGER NOT NULL CHECK(amount > 0),
            day TEXT NOT NULL, category TEXT NOT NULL REFERENCES categories(id),
            method TEXT NOT NULL, note TEXT NOT NULL, created INTEGER NOT NULL,
            source TEXT NOT NULL DEFAULT 'MANUAL', bank TEXT NOT NULL DEFAULT '', ref TEXT NOT NULL DEFAULT '')""")
        db.execSQL("CREATE INDEX entries_day ON entries(day DESC, created DESC)")
        // NULL means the overall limit. The expression index enforces one per month.
        db.execSQL("""CREATE TABLE budgets(
            month TEXT NOT NULL, category TEXT REFERENCES categories(id),
            cap INTEGER NOT NULL CHECK(cap > 0))""")
        db.execSQL("CREATE UNIQUE INDEX budget_key ON budgets(month, COALESCE(category,'*'))")
        starterCategories.forEach { db.insertOrThrow("categories", null, it.values()) }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Additive columns only; existing rows are preserved.
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE entries ADD COLUMN source TEXT NOT NULL DEFAULT 'MANUAL'")
            db.execSQL("ALTER TABLE entries ADD COLUMN bank TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE entries ADD COLUMN ref TEXT NOT NULL DEFAULT ''")
        }
    }

    fun read(): Ledger = readableDatabase.snapshot()

    private fun SQLiteDatabase.snapshot(): Ledger {
        val categories = rawQuery("SELECT id,name,kind,glyph,tint FROM categories ORDER BY rowid", null).use { c ->
            buildList {
                while (c.moveToNext()) add(Category(c.getString(0), c.getString(1),
                    FlowType.valueOf(c.getString(2)), Glyph.valueOf(c.getString(3)), c.getInt(4)))
            }
        }
        val entries = rawQuery("""SELECT id,amount,day,category,method,note,created,source,bank,ref FROM entries
            ORDER BY day DESC,created DESC,id""", null).use { c ->
            buildList {
                while (c.moveToNext()) add(Entry(c.getString(0), c.getLong(1), LocalDate.parse(c.getString(2)),
                    c.getString(3), Method.valueOf(c.getString(4)), c.getString(5), c.getLong(6), Source.valueOf(c.getString(7)), c.getString(8), c.getString(9)))
            }
        }
        val budgets = rawQuery("SELECT month,category,cap FROM budgets ORDER BY rowid", null).use { c ->
            buildList {
                while (c.moveToNext()) add(Budget(YearMonth.parse(c.getString(0)),
                    if (c.isNull(1)) OVERALL else c.getString(1), c.getLong(2)))
            }
        }
        return Ledger(categories, entries, budgets).validate()
    }

    private fun write(block: SQLiteDatabase.() -> Unit): Ledger {
        val db = writableDatabase
        return db.transaction {
            block()
            snapshot()
        }
    }

    /** Ignore repeated IDs without overwriting entries the owner has edited. */
    fun append(items: List<Entry>): Pair<Ledger, Int> {
        var added = 0
        val updated = write {
            for (item in items) {
                val row = insertWithOnConflict("entries", null, item.values(), SQLiteDatabase.CONFLICT_IGNORE)
                if (row != -1L) added++
            }
        }
        return updated to added
    }

    fun save(item: Entry) = write { replaceOrThrow("entries", null, item.values()) }

    fun save(group: Category) = write {
        if (update("categories", group.values(), "id=? AND kind=?", arrayOf(group.id, group.type.name)) == 0) {
            insertOrThrow("categories", null, group.values())
        }
    }

    fun save(limit: Budget) = write { replaceOrThrow("budgets", null, limit.values()) }

    fun delete(item: Entry) = write { delete("entries", "id=?", arrayOf(item.id)) }

    fun delete(group: Category) = write { delete("categories", "id=?", arrayOf(group.id)) }

    fun delete(limit: Budget) = write {
        delete("budgets", "month=? AND COALESCE(category,'*')=?",
            arrayOf(limit.month.toString(), limit.category))
    }

    fun copyLimits(month: YearMonth) = write {
        execSQL("""INSERT OR IGNORE INTO budgets(month,category,cap)
            SELECT ?,category,cap FROM budgets WHERE month=?""",
            arrayOf(month.toString(), month.minusMonths(1).toString()))
    }

    fun restore(ledger: Ledger): Ledger {
        ledger.validate()
        return write {
            delete("entries", null, null)
            delete("budgets", null, null)
            delete("categories", null, null)
            ledger.categories.forEach { insertOrThrow("categories", null, it.values()) }
            ledger.entries.forEach { insertOrThrow("entries", null, it.values()) }
            ledger.budgets.forEach { insertOrThrow("budgets", null, it.values()) }
        }
    }
}

private fun Entry.values() = ContentValues().apply {
    put("id", id)
    put("amount", paise)
    put("day", date.toString())
    put("category", category)
    put("method", method.name)
    put("note", note)
    put("created", created)
    put("source", source.name)
    put("bank", bank)
    put("ref", ref)
}

private fun Category.values() = ContentValues().apply {
    put("id", id)
    put("name", name)
    put("kind", type.name)
    put("glyph", glyph.name)
    put("tint", tint)
}

private fun Budget.values() = ContentValues().apply {
    put("month", month.toString())
    put("category", category.takeUnless { it == OVERALL })
    put("cap", cap)
}
