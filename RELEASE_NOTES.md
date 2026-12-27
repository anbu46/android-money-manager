# Nila Money 2.2.0

28 December 2026 · Version code 4 · ARM64 preview

- **UPI duplicate check.** Entries now carry an optional UPI / UTR reference number, captured automatically from bank SMS, statement CSV and Finvu imports, or typed in the editor. Nila warns live in the editor and asks for confirmation before saving a second entry with the same reference and the same amount. Settings → Duplicate check (and an Activity shortcut) lists every duplicate group, plus references reused with different amounts. Search and CSV export include the reference. Existing data is preserved; backups now write format version 3 and still read versions 1 and 2.
- **Cleaner, more premium feel.** Gradient hero card with a soft sheen sweep, count-up balance, springy screen transitions, staggered list entrances, animated gradient budget bars and press feedback throughout. Light, Dark, System and AMOLED themes are unchanged.
- **Account Aggregator hub.** Bank & SMS → Account Aggregator explains how RBI-regulated consent managers work, links to the official Finvu, OneMoney, CAMSfinserv and NADL sites for managing consents, and keeps local Finvu FIFetch JSON import. Live AA sync is not included: it requires a licensed Financial Information User and a secure backend, and Nila never asks for bank passwords, PINs or OTPs. Imported data stays on this device.
- The package ID is unchanged from the 2.1 preview, so this installs as an update. Back up your ledger before updating.

# Nila Money 2.1.0

27 December 2026 · Version code 3 · ARM64 preview

- Select AMOLED in Settings → Appearance for pure black pages and cards.
- Home groups camera, image and bank shortcuts. Tab changes, budget progress, balances and filter results use shorter animations.
- Bank & SMS → Finvu opens the external consent portal and accepts compatible FIFetch JSON files for local review. No automatic Finvu sync or bank login is included.
- The package ID is unchanged from the 2.0 preview. Back up your ledger before updating.

# Nila Money 2.0.0

27 December 2026 · Version code 2 · Android 8.0+

## Faster entry

- Take a bill photo or select a payment screenshot. Bundled on-device recognition suggests the merchant, amount, payment method, date and category. Review the editable draft before saving.
- Turn on Auto-record SMS to save recognised new INR payments. Review 30 days, 90 days, a year or all available history separately. Paste an alert manually if permissions are unavailable.
- Import supported CSV files from different banks. Review records and skip possible duplicates before writing the selected batch.
- Find payments by source or bank in Activity. Open a bank’s rows directly from Bank & SMS.
- Use Settings → App lock to require Android authentication when reopening Nila.
- Restore v1 JSON backups. New backups retain the bank and source fields.

## Scope

The ARM64 preview installs separately from v1. Use a JSON backup to transfer data. Live banking and universal coverage are unavailable. Alerts and recognition can miss transactions or suggest incorrect entries. Confirm totals against your statements. Only import data you are authorized to use.

The original budgeting, dashboard, chart, search, category, reminder, sample ledger and export features remain available.
