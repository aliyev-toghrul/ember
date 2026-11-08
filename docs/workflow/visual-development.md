# Visual Android development

From the Ember checkout run `./scripts/ember-studio` to open this project with the project-local Android SDK. Build with Java17, AGP8.9.2, Kotlin2.1.20, Compose BOM2025.04.01, Gradle8.12.1 and Android35. Do not accept automatic toolchain upgrades without a concrete reason.

Open `app/src/debug/java/dev/toghrul/ember/ui/EmberPreviews.kt`, choose Split or Design, select debug variant and Build & Refresh. Fixtures render actual TodayScreen and FocusScreen with deterministic synthetic values, no ViewModel/database. Only the existing dark appearance is offered. Interactive Preview can exercise component callbacks that are locally meaningful; complete database navigation belongs in the emulator.

On this8GB laptop use one Gradle worker. Finish indexing/building before booting the emulator when memory is low. Keep the physical phone out of tooling commands; always specify the selected emulator serial. Current verification and exact limitations live in [STATUS](../STATUS.md).

Official references: https://developer.android.com/studio/preview/compose-preview ; https://developer.android.com/studio/run/emulator-acceleration .
