# Screenshot slots

Use fictional records only. The sample month is accessible from Home on first launch and from Settings at any time. Exit the preview to return to the real ledger.

| File | Intended view |
| --- | --- |
| quick-entry.png | Camera, gallery, bank SMS controls and statement import |
| home-dark.png | Dashboard in dark appearance |
| home-light.png | Dashboard in light appearance |
| activity-light.png | Activity and filters |
| insights-dark.png | Cash flow and spending split |
| budgets-dark.png | Monthly and category limits |

Additional placeholders for device shots live under `device/`. Replace those files with captures from your own test phone before publishing a store listing. Exclude personal data and notifications.

To regenerate the sample previews on Linux or macOS, run from the project root.

```sh
NILA_SCREENSHOTS="$PWD/docs/screenshots" ./gradlew testDebugUnitTest --tests '*ScreenTest' --rerun-tasks
```

When this variable is absent the tests check the screens without writing any images.
