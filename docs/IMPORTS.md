# Adding entries

## Bills and screenshots

On Home, choose **Camera** for a new photo or **Image** for an existing receipt or UPI screenshot. Use a clear, upright image with one payment, a readable total and minimal background. The Latin-script model works best on English text and digits. Nila suggests a total, highlights other detected values and fills the date when recognised. Check the date, amount, merchant, payment direction, category and method. If a date is missing, the draft uses today. Tap **Save transaction** to commit or close the sheet to discard.

## Bank alerts

Open **Bank & SMS**. Enable automatic recording only if you want new matching alerts saved without confirmation. This is separate from reading the inbox. Verify alerts under **Activity → Filters → Entry source → Bank SMS**. The parser recognises selected sender headers, including examples used by Axis, HDFC, SBI, ICICI, Canara, IDFC FIRST and others. Some templates, real payments, refunds and reversals may be skipped. Incorrect entries can be edited or removed.

Choose a period under **Earlier bank SMS** to preview older alerts. The app ignores unsupported senders. Some Android installations restrict SMS access. In that case use **Paste an alert**, **Image** or CSV import. Do not disable Android security features.

## Statements from multiple banks

Use a UTF-8 text CSV, including comma, semicolon or tab-delimited files. Enter a bank label, choose the file and review each candidate. Use a distinct label for each account and reuse the same spelling on later imports. If a file contains a Bank column, the row label takes priority.

Common date headings include Date, Transaction Date, Txn Date and Value Date. Day-first dates such as 27/12/2026, 27-Dec-2026 and ISO dates such as 2026-12-27 work. Numeric columns can be separate Debit and Credit or Withdrawal and Deposit. Alternatively provide Amount with Type or Dr/Cr. A Signed Amount column uses positive for credits and negative for debits. Ambiguous unsigned amounts without a direction are skipped.

Try the following fictitious CSV by copying the block into a UTF-8 text file with a .csv extension.

```csv
Date,Description,Debit,Credit,Reference
27/12/2026,Metro recharge,500.00,,DEMO1
27/12/2026,Salary,,"25,000.00",DEMO2
27/12/2026,Marina Cafe,249.50,,DEMO3
```

Files are limited to about four million characters. The ledger supports 25,000 entries. PDF statements, Excel workbooks, encrypted exports and foreign currencies are unsupported. Export CSV from the bank directly when possible.

## Matching

Repeated stable import IDs are removed. An item with the same day, amount and direction as another entry starts unchecked in a batch. Select it if it is genuinely separate. A repeated SMS reference from the same institution and direction normally maps to the same entry. Without a matching reference, time or format differences can produce duplicates. Unconfirmed transfers between your own accounts can show up as both income and spending. Review those manually.

## Finvu

Select **Bank & SMS → Finvu**. The consent button opens [Finvu](https://revokeconsent.finvu.in/) in your browser. Nila receives no credentials, authorisation or transactions from that page.

If an authorised provider supplied a [Finsense FIU v1 FIFetch](https://finvu.github.io/sandbox/finvu_fiu_integration) response that you may store, choose its UTF-8 JSON file of up to 8 MiB. Only supported INR deposit accounts are read. Each account needs a provider ID, an account reference or mask, currency and a transaction list. Review the dates, directions and possible duplicates, then add the selected payments. Use Activity filters to find Finvu rows. No live connection is included.

## Live account access

Nila has no live API connection or bank-login page. An Indian Account Aggregator integration requires an eligible regulated financial information user or partner, an enrolled backend, consent management and production approval. See the [Sahamati FIU onboarding guide](https://sahamati.org.in/financial-information-user-fiu/). Never put a provider secret, bank password or OTP into the Android source or GitHub repository.
