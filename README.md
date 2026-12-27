<p align="center"><img src="app/src/main/res/drawable-nodpi/nila_moon.png" width="92" alt="Nila crescent and coin"></p>

<h1 align="center">Nila Money</h1>
<p align="center">An offline monthly money manager for Android<br>Indian rupees · Kotlin · Jetpack Compose · SQLite</p>

## Start here

**On a phone** · Extract the handoff ZIP and open `local-install/NilaMoney-2.2.0.apk` for a trial. Open **Explore a sample month** on the first screen to try the app without entering personal data.

**For Muse** · Follow [MUSE_HANDOFF.md](MUSE_HANDOFF.md). Push this folder’s contents, including `.github/` and the wrapper, to the repository root. Local APKs are excluded from Git. The Android APK workflow builds a fresh test installer.

**In Android Studio** · Open the directory that contains `settings.gradle.kts`. Use SDK 35, Build Tools 35.0.0 and Gradle JDK 17 or 21. See [build, install and signing instructions](docs/BUILD.md).

## Version 2.2

**UPI duplicate check** · Add the 12-digit UPI / UTR reference when recording a payment (bank SMS, statement and Finvu imports fill it in automatically). Nila warns before saving a second entry with the same reference and amount, and **Settings → Duplicate check** lists every duplicate group.

**Account Aggregator hub** · Open **Bank & SMS → Account Aggregator** to learn how RBI-regulated consent managers work, open the official Finvu, OneMoney, CAMSfinserv or NADL sites to manage consents, or review a compatible Finvu file locally. Live AA sync needs a licensed Financial Information User and a backend, so it is not included; Nila never asks for bank passwords or OTPs. [Finvu file support](docs/IMPORTS.md)

Select **Settings → Appearance → AMOLED** for true black. Light, Dark and System remain available.

## New in version 2

| Feature | How to use it |
| --- | --- |
| Camera and image entry | Select **Camera** or **Image** on Home. Review the suggested amount, date, merchant and category. |
| Automatic payment recording | Open **Bank & SMS**, read the disclosure, then turn on **Auto-record SMS**. Only matching new alerts are saved automatically. |
| History | Select a period under **Earlier bank SMS**. Review the candidates and select which to add. |
| Manual alert | Paste a completed payment message to draft an entry without SMS access. |
| Bank statement import | Give each account a short label. Load supported CSV statements and confirm the selection. |
| Bank search | Open **Activity → Filters**. Select a bank label or an entry source. |
| Phone login | Activate **Settings → App lock** and confirm your phone credential. Android 11+ supports strong biometrics or the device credential. Older versions use the phone credential. |

**Migrating from v1** · The ARM64 preview has its own app ID. Export a JSON backup from the original installation and restore it in the new app before adding v2 data. A restore replaces the receiving ledger. Keep the old installation until you confirm the transferred entries.

This is an offline tracker. Live Open Banking and Account Aggregator feeds are unavailable. SMS features depend on Android permission eligibility and sender format. Verify records against bank statements. [Import formats and examples](docs/IMPORTS.md) · [Permissions and privacy](docs/PRIVACY.md)

## Screens

<p align="center">
  <img src="docs/screenshots/home-dark.png" alt="Dark dashboard" width="31%">
  <img src="docs/screenshots/insights-dark.png" alt="Cash flow and expense breakdown" width="31%">
  <img src="docs/screenshots/quick-entry.png" alt="Quick entry and bank alerts" width="31%">
</p>

[More previews and phone screenshot placeholders](docs/screenshots/)

## Daily use

| Task | Where to go |
| --- | --- |
| Log a purchase or payday | Tap **+**, select Expense or Income, enter an amount and choose the category, payment method and date. |
| Correct or remove an entry | Tap the row in Home or Activity. Delete asks for confirmation. |
| Change the month | Tap the date in the top bar. Use **This month** to return. |
| Find a payment | Go to Activity. Filter by type, category, method or all dates. Search notes, categories, methods and numeric amounts. |
| Plan monthly spending | Set a monthly budget in Budgets. Add category limits and carry forward missing limits from the previous month. |
| Review trends | Open Insights. Tap a month to change the period or tap a category row to open its transactions. |
| Add a category | Settings → Categories → Add new. Slide the icon and colour rows sideways for more options. |
| Set reminders | Settings → Daily check-in. Allow notifications and choose a local time. |
| Transfer data | Settings → Back up ledger. Move the JSON file privately and choose Restore backup on the destination phone. |
| Open a spreadsheet | Settings → Export transactions. CSV covers all dates. Restore accepts the Nila JSON format. |

**How totals work** · The dashboard shows the selected month’s income minus expenses. It does not include a starting bank balance. Limits are independent. Category spending also counts toward the overall budget once. Daily amount left divides the unspent monthly limit by the remaining days, including today. Overspending is marked separately.

## Data design

- Monetary values use whole paise in 64-bit integers, with Indian digit grouping for display. Per-entry and budget amounts range from ₹0.01 to ₹99,99,99,999.99.
- Records are stored in an app-private SQLite database. The data layer validates each modified snapshot before committing. Referential integrity protects categories in use.
- JSON backup version 3 adds the UPI / UTR reference, reads versions 1 and 2 and preserves transactions, category IDs, icons, colours, payment methods and monthly budgets. Restore validates the file and requires confirmation before a transaction replaces the ledger.
- Capacity limits are 25,000 transactions, 5,000 budgets, 256 categories and a 32 MiB backup input. The ledger is held in memory for offline summaries and filtering.
- No bank link, app network permission or remote backend. The OCR engine is bundled. Exported files contain visible data. [Read the privacy notes](docs/PRIVACY.md).

## Project layout

| Path | Contents |
| --- | --- |
| `app/src/main/java/dev/nila/money/` | Activity and lifecycle-aware app model |
| `…/capture/` | On-device OCR, transaction alert receiver, CSV parsing and duplicate review |
| `…/data/` | SQLite transactions and JSON/CSV codecs |
| `…/domain/` | Money arithmetic, filters, budgets and fictional example data |
| `…/reminders/` | Local scheduling, notification and reboot receiver |
| `…/ui/` | Theme, navigation, editors, Compose screens, animation and chart drawing |
| `app/src/main/res/` | Launcher art, vector notification icon, theme and backup rules |
| `app/src/test/` | JVM, SQLite and Compose screen tests |
| `gradle/wrapper/` | Pinned Gradle launcher and distribution checksum |
| `.github/workflows/` | Automated Android build, tests and APK artifacts |
| `docs/` | Build guide, privacy details, test notes, screenshots and license notices |

## Development

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug assemblePreview assembleRelease
```

On Windows use `gradlew.bat`. The project pins Gradle 8.11.1, Android Gradle Plugin 8.9.2, Kotlin 2.1.20 and the Compose 2025.04.01 BOM. Minimum API 26. Target API 35.

[Release notes](RELEASE_NOTES.md) · [Test notes](docs/TESTING.md) · [MIT license](LICENSE) · [Third-party notices](THIRD_PARTY_NOTICES.md)
