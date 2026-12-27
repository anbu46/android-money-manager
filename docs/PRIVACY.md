# How Nila handles data

## Bank SMS

Nila has two separate optional features. Automatic recording requires access to incoming SMS. Reviewing older alerts requires access to the SMS inbox. The app explains the requested access and waits for your action before displaying the Android permission prompt. Android may grant related permissions together.

Automatic recording starts disabled. Once enabled, the receiver can see incoming message content even when the screen is locked or the activity is closed. It checks sender and payment patterns locally, ignores known verification and failed-payment patterns and saves the extracted ledger fields for matching messages. A sender label alone is not proof that a payment took place. The app does not authenticate bank alerts.

The history option queries inbox messages from the requested period. It reads the body of messages with recognised sender labels and shows candidate transactions. Only selected candidates are added. A stable record ID supports duplicate detection. The app does not keep raw SMS bodies. An extracted merchant name, memo or label may contain personal data. Avoid pasting codes, PINs or credentials.

To stop automatic entries, turn off **Bank & SMS → Auto-record SMS**. To remove SMS permissions entirely, use the phone’s app permission settings. This does not remove transactions previously added.

## Receipts and files

Photos are processed with the bundled Latin-script text recognition model. The system camera writes a temporary file to private cache. Nila requests deletion after processing or cancellation, and cleans up stale camera files on a later launch. Gallery originals remain in their original location. Full OCR output is discarded after drafting a transaction. The system camera and file provider may have their own retention and cloud settings.

CSV and JSON files are chosen in Android’s file picker. Exports are **unencrypted** and include amounts, dates, notes, bank labels and source, even when hiding amounts in the UI. Save them privately. The app holds pending review data in memory until you discard it or complete the import.

## Storage and lock

Nila uses private SQLite storage and local preferences. There is no separate application-level database encryption. App lock uses the system authentication prompt and requests screen-capture protection for the main window. It does not store a fingerprint, biometric template, password or phone PIN. Anyone with an enrolled credential for the phone may be able to unlock the app. The separate visibility toggle hides money labels only.

The merged app manifest excludes Internet and network state access. Nila does not upload payments, images or messages or ask for net-banking credentials. There is no financial institution connection. Reminder notifications contain no payment details. Boot access schedules the next reminder. The Android backup configuration excludes app data. Export a private JSON backup before moving devices.

Clear Nila’s app storage or uninstall to remove the local ledger. Delete exported copies separately. Do not commit financial records or signing keys to Git.

## Distribution

Android can restrict [SMS permissions](https://developer.android.com/reference/android/Manifest.permission#RECEIVE_SMS). Google Play requires a [permissions declaration and review](https://support.google.com/googleplay/android-developer/answer/10208820) for SMS-based money management. This preview has no Play approval. Verify current distribution requirements and eligibility before publishing.
