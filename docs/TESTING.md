# Verification

The handoff includes tests for the ledger, Android database and user interface. Run the suite from the project root with `./gradlew testDebugUnitTest`. On Windows use `gradlew.bat testDebugUnitTest`.

| Test file | Coverage |
| --- | --- |
| LedgerTest | Paise conversion, Indian number formatting, month boundaries, leap-day budget pacing, over-limit calculations, search, sort, JSON, CSV, invalid inputs and alarm scheduling |
| StorageTest | SQLite creation, reopening, editing, deletion, referential integrity, transaction rollback, backup restore and copying limits |
| ScreenTest | Compose transaction entry and saving, preview navigation, amount visibility, themes and charts in an Android 15 simulation |

Run `./gradlew lintDebug` for Android static analysis. The initial Android lint report contained zero errors and eight nonblocking warnings about component versions, Kotlin conventions and icon resource variants.

## Physical phone checklist

The automated checks do not replace a real-device test. Before publishing, use a separate test installation and example data.

1. Open the APK and explore the sample month. Switch to Insights, select a category, then exit the sample. The real ledger should be unchanged.
2. Add ₹10,000 income and ₹99.50 for food. Verify a ₹9,900.50 monthly balance. Set a ₹100 food limit. The remaining amount should be ₹0.50.
3. Edit food to ₹120. Verify that the category is ₹20 over. Test date navigation, all dates, amount search and payment method filters.
4. Switch themes, rotate, hide and reveal amounts. Close the app, reopen and verify the ledger.
5. Enable daily reminders and verify local notification delivery. Check the notification contains no amounts. Turn reminders off.
6. Export a JSON backup and CSV to a private folder. Confirm damaged JSON is rejected. Cancel a valid restore and check nothing changes. Restore the valid file and check totals and budgets.
7. Test at larger font settings and with both gesture and button navigation. Replace the device screenshot slots using sample records only.
