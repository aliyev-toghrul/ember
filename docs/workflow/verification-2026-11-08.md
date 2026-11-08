# Infrastructure verification — 2026-11-08

Current status is owned by [STATUS](../STATUS.md). Local evidence directory: `.tooling/workflow-2026-11-08/`.

## Preservation and local build

Source archived before edits as `source-before.tar.gz`. Baseline commit50d19c2 preserves native0.4/code5/Room4. `git diff 50d19c2 -- app/src/main app/schemas` is empty. Only debug fixture source and infrastructure/docs were added. No persistence changes; no new migration or backup format is needed. Existing release evidence: [v0.4](../verification-v04.md).

`./gradlew compileDebugKotlin --offline --no-daemon --max-workers=1`: BUILD SUCCESSFUL in1m26s, including the actual Preview declarations. This proves compilation only, not Studio rendering. No new tests were added for static fixtures/launcher helpers. `bash -n scripts/ember-studio scripts/ember-emulator` passes.

## Studio

Studio Rabbit2 build2026.2.2.8 installed from the user's concurrent AUR installation and verified official archive. Our duplicate download was stopped. A user-local copy used for the initial isolated session is at `~/Applications/android-studio-ember`; default launcher prefers installed `/opt/android-studio`.

Java25 bundled with Studio could not import Gradle8.12.1. Fixed only the ignored local Gradle JVM selection to Java17 using `.gradle/config.properties`/`#GRADLE_LOCAL_JAVA_HOME`; no project toolchain upgrade. Studio log explicitly records successful sync in4m4s. Isolated profile moved to `.tooling/studio`; IDE heap1200MB, active processors2. Actual source editor opened and project import completed. Initial dependency indexing completed after roughly8minutes in the final uninterrupted session. ComposePreviewRepresentation logs "Render completed"; Studio shows all three actual composable fixtures Up-to-date. [Rendered previews](evidence/studio-preview-rendered.png).

Interactive Preview was started from the Focus preview menu. Clicking Cancel session opened the actual Compose confirmation dialog, then Keep working dismissed it. [Interactive state transition](evidence/studio-interactive-dialog.png). Keyboard injection into the preview title did not change its text; keyboard input there is not verified. Callbacks in these static fixtures intentionally do not access timers/Room. Full navigation and real timer transitions were separately checked in the emulator. Interactive mode was stopped after verification.

## Selected emulator

Project SDK: CLI19.0; Emulator37.2.13; AOSP/default API35 x86_64 image revision2; Pixel5 profile; port5580. Official repository metadata checksums verified for CLI packages; SDKManager installed emulator/image after license acceptance. `/opt/android-sdk` legacy emulator was missing Qt/QEMU files and was not reused. Newer CLI bootstrap behavior was avoided by pinning19.0; it warns about newer repository XML but installation completed.

`./scripts/ember-emulator check`: exit0, KVM version12 installed and usable. Direct KVM_GET_API_VERSION ioctl returned12. Boot property sys.boot_completed=1; `adb -s emulator-5580 emu avd name` confirms Ember_Pixel_5_API_35.

Requested1536MB was overridden by the API35 image to2560MB (recorded in emulator-boot.log). Launcher now requests2560MB explicitly, two cores/software rendering, and checks3GiB available memory before boot. Studio/indexing, heavy Gradle and emulator boot were serialized. Never close unrelated apps or change host GPU/compositor configuration for this setup.

Exact emulator commands: `adb -s emulator-5580 install -r app/build/outputs/apk/debug/app-debug.apk` succeeds; `adb -s emulator-5580 shell am start -n dev.toghrul.ember/.MainActivity` launches the actual0.4 application. uiautomator/input commands created synthetic task Demo, accepted notifications on the emulator, started focus, asserted Pause session→Resume session→Pause session after resume, and opened Progress and Recall. Paused timer49:11 and both button/state transitions are recorded in emu-pause.log/emu-resume.log. Initial rapid synthetic text injection lost characters under load; slower input succeeded. No claim about typing performance on the phone.

Screenshots: [paused](evidence/emulator-paused.png), [running](evidence/emulator-running.png), [Progress](evidence/emulator-progress.png), [Recall](evidence/emulator-recall.png). Crash buffer empty. Emulator was explicitly stopped afterwards. Physical phone not targeted, installed to or modified. Screen-off/reboot/physical phone behavior remains unexecuted.

## Repository, worktree and real CI

Authenticated repository inventory found no existing suitable Ember repo. Created **private** [aliyev-toghrul/ember](https://github.com/aliyev-toghrul/ember). No forced push, tags or history overwrite. Baseline50d19c2; preview/docs c9c4579; CI ef63725; clean-runner SDK fix0829af5. Worktree `../ember-worktrees/infra-review`, branch infra/visual-review, is clean; ignored local.properties points to the shared SDK. Instructions: [version control](version-control.md).

First actual run42483789249 failed because sdkmanager was absent in the runner PATH. Corrected workflow downloads checksum-pinned CLI19.0, installs Android35/build-tools35.0.0, and uses Java17. Action releases and action.yml Node24 runtime were inspected via upstream GitHub API; actions are pinned to exact commits, with contents:read/persist-credentials:false and3-day APK retention.

[Actual successful run42483904843](https://github.com/aliyev-toghrul/ember/actions/runs/42483904843), commit0829af50ec815d23df00090a7fa1a134b2a4b35a: testDebugUnitTest BUILD SUCCESSFUL4m32s; lintDebug BUILD SUCCESSFUL1m6s; assembleDebug BUILD SUCCESSFUL1m5s; artifact upload success. Full commands use --no-daemon --max-workers=1. Logs retained as ci-green.log/json. Artifact expiration2026-11-11T13:20:20Z confirmed by API.

CI uses its own disposable runner debug key, never the installed app's key; its APK may not update the local installation. SDK, private exports, real databases, keys, local.properties, IDE caches and APKs are excluded from Git. Local app version/signing behavior was not changed by this infrastructure task.
