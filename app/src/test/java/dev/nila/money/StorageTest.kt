package dev.nila.money

import dev.nila.money.data.Files
import dev.nila.money.data.LedgerStore
import dev.nila.money.domain.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StorageTest {
    private val date = LocalDate.of(2025, 10, 18)
    private val month = YearMonth.from(date)

    @Test fun batchCannotOverwriteEditedEntries() {
        LedgerStore(RuntimeEnvironment.getApplication(), null).use { store ->
            val record = Entry("import", 1955, date, "food", Method.UPI, "Tea", 12L, Source.SMS, "Axis")
            assertEquals(1, store.append(listOf(record, record)).second)
            store.save(record.copy(note = "Corrected"))
            val (data, added) = store.append(listOf(record))
            assertEquals(0, added)
            assertEquals("Corrected", data.entries.single().note)
            assertEquals("Axis", data.entries.single().bank)
            assertEquals(Source.SMS, data.entries.single().source)
        }
    }

    @Test fun createEditDeleteAndReopen() {
        val context = RuntimeEnvironment.getApplication()
        val group = Category("tea", "Tea", FlowType.EXPENSE, Glyph.COFFEE, 4)
        val entry = Entry(paise = 1550, date = date, category = group.id, method = Method.CASH, note = "Chai")
        val name = "crud.db"
        context.deleteDatabase(name)
        LedgerStore(context, name).use { store ->
            assertEquals(Ledger(), store.read())
            store.save(group)
            store.save(entry)
            val updated = store.save(entry.copy(paise = 2000))
            assertEquals(2000L, updated.entries.single().paise)
            assertTrue(runCatching { store.delete(group) }.isFailure)
            assertTrue(runCatching { store.save(entry.copy(paise = -1)) }.isFailure)
            assertTrue(runCatching { store.save(entry.copy(note = "a".repeat(121))) }.isFailure)
            assertEquals(updated, store.read())
        }
        LedgerStore(context, name).use { store ->
            assertEquals(2000L, store.read().summary(month).expenses)
            store.delete(entry)
            assertEquals(Ledger(), store.delete(group))
        }
    }

    @Test fun copiesOnlyMissingLimitsAndPreservesDataOnBadRestore() {
        LedgerStore(RuntimeEnvironment.getApplication(), null).use { store ->
            val sample = exampleLedger(date)
            val data = store.restore(Files.decode(Files.backup(sample)))
            assertEquals(sample, data)
            val next = month.plusMonths(1)
            store.save(Budget(next, OVERALL, 555))
            store.save(Budget(next, OVERALL, 1500))
            val after = store.copyLimits(next)
            assertEquals(1500L, after.summary(next).overall!!.cap)
            assertEquals(sample.budgets.size, after.summary(next).limits.size)
            assertEquals(after, store.copyLimits(next))
            assertTrue(runCatching { store.restore(Ledger(categories = emptyList())) }.isFailure)
            assertEquals(after, store.read())
        }
    }
}
