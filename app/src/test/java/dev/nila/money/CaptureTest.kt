package dev.nila.money

import dev.nila.money.capture.*
import dev.nila.money.data.Files
import dev.nila.money.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CaptureTest {
    private val day = LocalDate.of(2026, 12, 27)
    private val time = day.atTime(12, 45).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test fun debitNotBalanceAndRepeatReference() {
        val body = "A/c XX1234 debited by Rs. 1,249.50 to Marina Cafe on 27-12-26 UPI Ref No. 123456789012. Avl Bal INR 18,700.00"
        val item = PaymentText.sms("AX-AXISBK-S", body, time)!!
        assertEquals(124950L, item.amount)
        assertEquals("Axis Bank", item.bank)
        assertEquals(FlowType.EXPENSE, item.type)
        assertEquals(Method.UPI, item.method)
        assertEquals("food", item.toEntry(Ledger()).category)
        assertEquals(item.id, PaymentText.sms("VM-AXISBK", body, time + 600000)!!.id)
        assertFalse(item.label.contains("123456789012"))
    }

    @Test fun incomeCardAndCash() {
        val credit = PaymentText.sms("AD-CANSMS", "INR 15,000.00 credited to your account on 27/12/2026 by NEFT salary", time)!!
        assertEquals(FlowType.INCOME, credit.type)
        assertEquals(1500000L, credit.amount)
        assertEquals("Canara Bank", credit.bank)
        val spent = PaymentText.sms("HDFCBK", "Rs.411 spent on HDFC Bank Card XX1234 at SUPERMARKET on 27/12/26", time)!!
        assertEquals(Method.CARD, spent.method)
        assertEquals(41100L, spent.amount)
        assertEquals(Method.CASH, PaymentText.sms("AD-SBIPSG", "Cash withdrawal INR 750.00 at ATM", time)!!.method)
        assertEquals(9000L, PaymentText.sms("VM-IDFCFB-T", "A/c X9999 debited ₹90 on 27 Dec 2026 via UPI", time)!!.amount)
    }

    @Test fun rejectsSensitiveOrUncertainAlerts() {
        val text = "INR 1,000 debited from your account"
        assertNull(PaymentText.sms("+919900000000", text, time))
        assertNull(PaymentText.sms("VM-UNKBNK", text, time))
        listOf("OTP", "pending", "failed", "reversed", "declined", "PIN", "scheduled", "INR 50").forEach {
            assertNull(it, PaymentText.sms("AXISBK", "$it $text", time))
        }
        assertNull(PaymentText.sms("AXISBK", "Available balance Rs 80000", time))
        assertNull(PaymentText.sms("AXISBK", "Your account will be debited by Rs 9999", time))
        assertNull(PaymentText.sms("AXISBK", "Your account was not debited by Rs 9999", time))
        assertNull(PaymentText.sms("AXISBK", "Spent USD 450", time))
    }

    @Test fun receiptPrefersGrandTotalAndUnderstandsScreenshot() {
        val receipt = PaymentText.receipt("Marina Cafe\n27/12/2026\nSubtotal 440.00\nGST 22.00\nGRAND TOTAL ₹462.00\nCash tendered 500.00\nChange 38.00")
        assertEquals("Marina Cafe", receipt.title)
        assertEquals(46200L, receipt.amount)
        assertEquals(day, receipt.date)
        val screenshot = PaymentText.receipt("Paid to Test Merchant\n₹1,52,250.05\nUPI Ref No 999999999999")
        assertEquals(15225005L, screenshot.amount)
        assertEquals("Test Merchant", screenshot.title)
        assertEquals(Method.UPI, screenshot.method)
        assertNull(PaymentText.receipt("Unclear receipt\nNo total").amount)
        assertTrue(runCatching { PaymentText.receipt("OTP 900000\nPaid to Shop\n₹500") }.isFailure)
    }

    @Test fun csvHandlesPreambleNewlinesAndQuotedIndianNumbers() {
        val csv = """Example bank
            |Date,Narration,Chq./Ref.No.,Value Dt,Withdrawal Amt.,Deposit Amt.,Closing Balance
            |27/12/26,"Coffee, cake",R1,27/12/26,"1,234.50",,10000
            |26/12/26,"My
            |salary",R2,26/12/26,,"1,50,000.00",11000
            |31/02/26,Invalid,X,0,550,,0
            |26/12/26,Ambiguous,X,0,400,400,0
        """.trimMargin()
        val result = Statement.parse(csv, "My Bank")
        assertEquals(2, result.skipped)
        assertEquals(2, result.items.size)
        assertEquals(123450L, result.items.first().amount)
        assertEquals("Coffee, cake", result.items.first().label)
        assertEquals(15000000L, result.items.last().amount)
        assertEquals(FlowType.INCOME, result.items.last().type)
        assertEquals("salary", result.items.last().toEntry(Ledger()).category)
    }

    @Test fun signedCsvAndDuplicateReview() {
        val batch = Statement.parse("Date;Description;Signed Amount\n2026-12-27;Lunch;-100\n2026-12-27;Lunch;-100\n2026-12-27;Refund;100", "A")
        val preview = batch.review(Ledger())
        assertEquals(3, preview.rows.size)
        assertEquals(1, preview.possible.size)
        val existing = Ledger(entries = preview.rows)
        assertEquals(3, batch.review(existing).repeats)
        assertEquals(0, batch.review(existing).rows.size)
        val one = existing.copy(entries = listOf(preview.rows.first()))
        assertEquals(one, Files.decode(Files.backup(one)))
        assertEquals(1, one.search(java.time.YearMonth.from(day), Filters(source = Source.STATEMENT, bank = "A")).size)
        val raw = "INR 100 debited from your account"
        assertEquals(1, Batch("Alert", listOf(PaymentText.sms("AXISBK", raw, time)!!)).review(one).possible.size)
    }

    @Test fun positiveAmountRequiresDirectionAndDate() {
        val csv = "Transaction Date,Particulars,Amount,Dr/Cr\n27-Dec-2026,Test,299.00,DR\n27-Dec-2026,Salary,3000,CR"
        val items = Statement.parse(csv, "B").items
        assertEquals(listOf(FlowType.EXPENSE, FlowType.INCOME), items.map { it.type })
        assertTrue(runCatching { Statement.parse("Date,Note,Amount\n27/12/26,Ambiguous,100", "B") }.isFailure)
        assertTrue(runCatching { Statement.parse("garbage", "B") }.isFailure)
    }

    @Test fun v1BackupStillOpens() {
        val old = Files.backup(Ledger(entries = listOf(Entry("test", 312, day, "food", Method.CASH, "Meal"))))
            .replace("\"version\":3", "\"version\":1").replace(",\"source\":\"MANUAL\"", "").replace(",\"bank\":\"\"", "").replace(",\"ref\":\"\"", "")
        val entry = Files.decode(old).entries.single()
        assertEquals(Source.MANUAL, entry.source)
        assertEquals("", entry.bank)
    }
}
