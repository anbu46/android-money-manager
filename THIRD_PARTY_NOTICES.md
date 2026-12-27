# Components and credits

The original Nila Money application code and documentation use the MIT license in the repository root. The launcher artwork was generated for this project. The in-app line icons and night sky are drawn using Compose paths.

The app uses Google ML Kit Text Recognition 16.0.1 for on-device Latin script OCR. These components and bundled models remain subject to their own [ML Kit terms](https://developers.google.com/ml-kit/terms) and [product documentation](https://developers.google.com/ml-kit/vision/text-recognition/v2/android). Review applicable terms before distributing modified builds. They are separate from the project's MIT license.

The Gradle 8.11.1 launcher scripts and wrapper JAR come from the [Gradle distribution](https://github.com/gradle/gradle/tree/v8.11.1). Its [license](docs/licenses/LICENSE) and [notice](docs/licenses/NOTICE) are included. The wrapper downloads and verifies the Gradle binary distribution when required.

AndroidX, Jetpack Compose, Kotlin and Kotlin coroutines use Apache License 2.0. Build and test dependencies retain their individual licenses, including JUnit 4 under EPL 1.0 and Robolectric under the MIT license. See the corresponding Maven POM files for each resolved version. Android SDK tools are installed separately.

The bundled APK, when present in the handoff archive, includes runtime dependencies and applicable packaged license metadata. Keep third-party notices with redistributed copies.
