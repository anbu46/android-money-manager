# Data and privacy

Nila keeps categories, transactions and budgets in the application’s private SQLite database. Appearance, amount visibility and reminder time are local preferences. The database uses Android app storage with no additional app-level encryption or PIN. Hiding amounts masks money labels on the dashboard and reports. It does not hide charts, category names, notes, dates, edit forms or exports.

The manifest omits Internet, SMS, contacts and shared-storage permissions. The app has no login, analytics, advertising or network integration. Android may ask for notification permission if you enable a daily reminder. The boot receiver schedules the next reminder after a restart. Alarms are inexact, use local time and contain no financial details.

Automatic backup is disabled and the project excludes app data from Android backup and transfer rules. Use Settings to export a JSON copy before uninstalling, clearing app storage or switching phones. Restore previews record counts and asks for confirmation before replacing the entire ledger. Theme and reminder preferences remain on the current device.

Transaction CSV files are spreadsheet exports only. The backup format is Nila JSON version 1. Exports are unencrypted and include all ledger dates even when amounts are hidden. The selected file provider may sync them elsewhere. Store backups privately and delete unneeded copies. No backup files or real financial data belong in the GitHub repository.

To erase the local ledger, clear Nila’s storage in Android settings or uninstall it. Delete saved exports separately.
