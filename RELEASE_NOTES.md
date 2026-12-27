# Nila Money 1.0.0

27 December 2026 · Android · Version code 1

## First release

- A monthly dashboard with an animated crescent, net balance, amount visibility control, income, expenses and recent activity.
- Income and expense entry, editing and deletion with UPI, cash, card, bank and other payment methods.
- Expense limits by month and category, over-budget indicators, daily amount left and copy-forward for missing limits.
- Six months of cash flow and a spending breakdown with transaction drill-down.
- Search by merchant, note, category, amount or payment method. Filter by month, type, category and payment method or search all dates.
- Category names, icons and colours. Light, dark and system appearance.
- Daily local reminders, private SQLite storage, JSON backup and restore, and CSV export.
- A read-only sample ledger, Gradle wrapper, automated tests and GitHub Actions build.

## Scope

INR only. Entries are added manually. Limits are tracked independently, and future-dated entries count in their selected month. Monthly balance equals that month’s income less expenses. The app has no bank sync, investment advice or cloud account.

User-selected exports are plain text. Back up before uninstalling or changing signing keys. Reminders follow the device’s time zone and may be delayed by Android. Real-device behaviour should be verified on the target Vivo before a public rollout.
