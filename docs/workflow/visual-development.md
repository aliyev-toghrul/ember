# Visual Android development

From the Ember checkout run `./scripts/ember-studio` to open this project with the project-local Android SDK. Build with Java17, AGP8.9.2, Kotlin2.1.20, Compose BOM2025.04.01, Gradle8.12.1 and Android35. Do not accept automatic toolchain upgrades without a concrete reason.

Open `app/src/debug/java/dev/toghrul/ember/ui/EmberPreviews.kt`, choose Split or Design, select debug variant and Build & Refresh. Fixtures render actual TodayScreen and FocusScreen with deterministic synthetic values, no ViewModel/database. Only the existing dark appearance is offered. Interactive Preview can exercise component callbacks that are locally meaningful; complete database navigation belongs in the emulator.

On this8GB laptop use one Gradle worker. Finish indexing/building before booting the emulator when memory is low. Keep the physical phone out of tooling commands; always specify the selected emulator serial. Current verification and exact limitations live in [STATUS](../STATUS.md).

Official references: https://developer.android.com/studio/preview/compose-preview ; https://developer.android.com/studio/run/emulator-acceleration .

Local setup verified on2026-11-08: CLI19.0 lives in the project SDK (newer CLI's bootstrap behavior was not used for installation); emulator37.2.13, AOSP/default Android35 x86_64 image revision2. Pixel5 profile, two cores, software rendering, explicit port5580. API35 enforces2560MB guest RAM, overriding a smaller request. Launcher uses2560MB explicitly and requires3GiB MemAvailable before boot. Do not run Studio indexing or heavy Gradle tasks at the same time.

`./scripts/ember-emulator check` verifies KVM; `start` boots only the named AVD; after boot use `install` and `launch`. `stop` shuts down only that selected emulator. Install/launch/stop verify the AVD name at emulator-5580 before acting. All data in this AVD is synthetic. No physical phone is a target.

Studio launcher prefers the installed `/opt/android-studio` package, then the verified user-local copy. It exports Java17 and uses an isolated, ignored `.tooling/studio` profile with a1200MB IDE heap and two active processors. The local `.gradle/config.properties` selects Java17 for Gradle; no Gradle/AGP/Kotlin/Compose version upgrade was made. On a clean checkout point `local.properties` to the existing project SDK before importing. Initial SDK/dependency indexing can be slow on the i7-4510U.
