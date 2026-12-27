# Build, install and update Nila Money

## Try the enclosed Android build

The handoff ZIP includes `local-install/NilaMoney-2.1.0.apk` for testing. Extract the ZIP, then open the APK on your phone. If Android asks, allow installation from that file manager for this install. Keep Play Protect enabled. You can revoke the temporary install permission afterwards.

The included ARM64 preview has debugging disabled and is signed with a temporary development key. The build variant uses dev.nila.money.preview2 and installs alongside version 1. Use sample records while testing. For personal use over time, generate a release APK using a private signing key you control. Debug keys vary by computer and CI run. A differently signed update cannot replace an existing install with the same package name. **Export the ledger first** if you need to uninstall, then restore the JSON after installation.

## Android Studio

1. Install an Android Studio version that supports Android Gradle Plugin 8.9.2. Use Gradle JDK 17 or 21.
2. In SDK Manager install Android SDK Platform 35, Build Tools 35.0.0 and Platform Tools. Accept the licenses in the SDK Manager.
3. Open the extracted folder containing `settings.gradle.kts`. Select the Gradle wrapper if asked. Gradle downloads public build dependencies on first sync. Do not upgrade the pinned versions during the first build.
4. Select the **app** run configuration. Select your connected phone or an Android 8.0+ emulator, then **Run**. To build without a device, select the debug variant and use **Build APK(s)** or the terminal commands below.
5. For a signed release, choose **Build → Generate Signed Bundle / APK → APK**. Select the app module, create or select your private keystore, select **release** and complete the wizard. Save the keystore and credentials offline, outside the project. Use the same key and increment `versionCode` for future releases.

## Command line

Point `JAVA_HOME` at the JDK and `ANDROID_HOME` at the local SDK. Alternatively, let Android Studio create the ignored `local.properties` file with the SDK path. The first test run downloads the Robolectric Android 15 runtime. No emulator is necessary for these tests.

macOS or Linux

```sh
chmod +x gradlew
./gradlew testDebugUnitTest lintDebug assembleDebug assemblePreview
./gradlew assembleRelease
```

Windows PowerShell

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assemblePreview
.\gradlew.bat assembleRelease
```

| Output | Path |
| --- | --- |
| ARM64 preview | `app/build/outputs/apk/preview/app-preview.apk` |
| Installable debug build | `app/build/outputs/apk/debug/app-debug.apk` |
| Optimized unsigned release | `app/build/outputs/apk/release/app-release-unsigned.apk` |
| Test report | `app/build/reports/tests/testDebugUnitTest/index.html` |
| Android lint | `app/build/reports/lint-results-debug.html` |

The command-line release output requires signing before installation. The Android Studio signing wizard handles that step. This repository stores no release key.

## Vivo T2 5G

The app supports Android 8.0 or newer and uses the Android permission prompt for reminders on Android 13+. Manual entry, photo recognition and statement import work without SMS access. Bank SMS collection is opt-in and restricted by Android. The bundled Latin recognition model requires no download during scanning. The launcher shows **Nila Money**.

For USB deployment, enable developer options and USB debugging on your own phone, connect a data cable and approve the computer. You can also install through the file manager without USB debugging.

```sh
adb devices
adb install -r app/build/outputs/apk/preview/app-preview.apk
```

If notifications arrive late, check Nila’s notification permission and battery settings. Delivery uses an inexact alarm. Android and Funtouch OS can defer it while the phone is idle. Force-stopping the app can suspend reminders until Nila is reopened. The reminder never shows an amount.

## GitHub Actions

The included workflow builds on pushes, pull requests and manual runs. Open **Actions → Android APK**, select a successful run and download **Nila-Money-ARM64** from Artifacts. Extract the artifact to access the APK. This workflow does not distribute signed production releases or publish to Google Play.

## Troubleshooting

- **SDK location not found** — open the root folder in Android Studio and select your SDK, or set `ANDROID_HOME`.
- **JDK mismatch** — use the same supported JDK in Android Studio and your terminal. Check with `./gradlew --version`.
- **Wrapper missing** — restore both files under `gradle/wrapper/` along with the root launchers.
- **Dependencies unavailable** — disable Gradle offline mode for the initial build and check connectivity to Google Maven, Maven Central and Gradle.
- **App not installed** — verify the APK signature and check for an existing build signed with another key. Back up before removing it.

[Android build documentation](https://developer.android.com/build/building-cmdline) · [AGP 8.9 compatibility](https://developer.android.com/build/releases/agp-8-9-0-release-notes) · [Signing guide](https://developer.android.com/studio/publish/app-signing)


## Variants

The debug package uses the .dev suffix and supports Android Studio debugging. The preview uses the .preview2 suffix and contains ARM64 native code for the target phone. Release keeps dev.nila.money, supports other ABIs, uses shrinking and is unsigned until you sign it. CI builds are test-signed with a temporary runner key. Keep a private release key for durable updates.

Before any public distribution, review SMS access eligibility, Google Play disclosures, ML Kit terms and current target SDK requirements. No service account, OAuth keys, provider tokens or bank logins are required to build these local features.
