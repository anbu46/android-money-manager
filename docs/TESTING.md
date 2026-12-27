# Verification

The handoff includes tests for the ledger, Android database and user interface. Run the suite from the project root with `./gradlew testDebugUnitTest`. On Windows use `gradlew.bat testDebugUnitTest`.

| Test file | Coverage |
| --- | --- |
| CaptureTest | Indian bank sender formats, credit and debit recognition, masked balances, sensitive and failed message rejection, receipt totals, CSV dialects, duplicate matching and v1 backup compatibility |
| LedgerTest | Paise conversion, Indian number formatting, month boundaries, leap-day budget pacing, over-limit calculations, search, sort, JSON, CSV, invalid inputs and alarm scheduling |
| StorageTest | SQLite creation, reopening, editing, deletion, referential integrity, transaction rollback, backup restore and copying limits |
| ScreenTest | Compose transaction entry and saving, preview navigation, amount visibility, themes and charts in an Android 15 simulation |

Run `./gradlew lintDebug` for Android static analysis. The tests use fictional data and an Android 15 simulation. They do not exercise live bank feeds or guarantee receipt recognition on a real camera.

## Previous 2.0 preview checks

The ARM64 preview build, Android lint and all 22 tests completed successfully. The run covered eight parser tests, eight ledger tests, three SQLite tests and three Android UI tests. Android lint returned zero errors and ten warnings including pinned dependency versions, launcher assets, ARM64 targeting and Kotlin style suggestions. The signed preview passed APK signature and alignment checks. Camera recognition, actual bank SMS delivery and device authentication require a physical phone for end-to-end testing.

## 2.1 checks

FinvuTest uses synthetic deposit records to check parsing, duplicate review, backup round trips and invalid data. ScreenTest also covers the AMOLED picker, stored preference and Finvu options. No physical phone or live Finvu connection was used.

## Physical phone checklist

The automated checks do not replace a real-device test. Before publishing, use a separate test installation and example data.

1. Open the APK and explore the sample month. Switch to Insights, select a category, then exit the sample. The real ledger should be unchanged.
2. Add ₹10,000 income and ₹99.50 for food. Verify a ₹9,900.50 monthly balance. Set a ₹100 food limit. The remaining amount should be ₹0.50.
3. Edit food to ₹120. Verify that the category is ₹20 over. Test date navigation, all dates, amount search and payment method filters.
4. Switch themes, rotate, hide and reveal amounts. Close the app, reopen and verify the ledger.
5. Enable daily reminders and verify local notification delivery. Check the notification contains no amounts. Turn reminders off.
6. Export a JSON backup and CSV to a private folder. Confirm damaged JSON is rejected. Cancel a valid restore and check nothing changes. Restore the valid file and check totals and budgets.
7. Test at larger font settings and with both gesture and button navigation. Replace the device screenshot slots using sample records only.

8. Try the sample CSV in IMPORTS.md. Import it again and verify repeated records are skipped. Test two same-value purchases and confirm that you can explicitly include both.
9. Photograph a fictional bill and select a synthetic payment screenshot. Compare each draft with its original. Cancel one and verify no row is added.
10. On a personal test device, confirm that lock, biometric cancellation and device credential fallback work. Reopen the app after switching to the camera.
11. Check Android permission refusal for each SMS feature. Paste a fictional completed alert as a fallback. If permission is available, check a real transaction notification against the statement. Revoke access and disable the feature after testing.
