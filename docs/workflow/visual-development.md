# Visual Android development

Build/toolchain and the already verified main-checkout visuals are recorded in [infrastructure evidence](verification-2026-11-08.md). Current status is [STATUS](../STATUS.md). This setup does not install or upgrade tools and does not copy an SDK.

## One setup path, including linked worktrees

The worktree repair is integrated into main. Use unused branch/directory names and base new worktrees on main:

```bash
cd /home/jowker/Projects/ember
git fetch origin
git worktree add ../ember-worktrees/next-session -b infra/next-session origin/main
cd ../ember-worktrees/next-session
./scripts/ember-setup --sdk /home/jowker/Projects/ember/.tooling/android-sdk
./scripts/ember-emulator check
```

`ember-setup` resolves the SDK to its real directory and validates emulator, CLI19.0, Android35/build-tools35.0.0, the existing default API35 x86_64 image, adb and Java17. It writes ignored `local.properties` and `.tooling/developer.json`, and creates a Pixel5 AVD with a checkout-derived unique name under this worktree's `.tooling/avd`. The SDK is reused by path; a symlink is optional, not sufficient setup. Mutable AVD/userdata files are checkout-local. An existing AVD's ini/image paths must match the checkout/SDK; foreign AVDs are not adopted. Repeating setup is supported when no emulator session is active.

Missing prerequisites produce a path-specific error. Supply the complete existing SDK; this command does not download tooling. Do not copy another checkout's `.tooling/developer.json`, AVD, tokens or IDE profile. If a checkout moves, rerun setup. A name/path conflict is reported for inspection, never force-overwritten or wiped.

The default discovery order without `--sdk` is prior setup, literal sdk.dir in local.properties, then the primary checkout's SDK via Git's common directory. Explicit `--sdk` is recommended for reproducible instructions.

## First use from the main checkout

The pre-integration main checkout has a legacy AVD but no `developer.json` for these helpers. Register main once using the already installed SDK, then open Studio:

```bash
cd /home/jowker/Projects/ember
./scripts/ember-setup --sdk /home/jowker/Projects/ember/.tooling/android-sdk
./scripts/ember-studio
```

Registration creates a separate checkout-derived AVD without overwriting the legacy AVD or copying the linked worktree's data. It downloads nothing. It was not rerun as part of integration. For emulator use, finish Studio indexing/building before the foreground start and the install/launch commands below.

## Studio and isolated build state

After setup run `./scripts/ember-studio`. The launcher uses the resolved SDK and checkout-local AVD/emulator paths. IDE config/system/log/plugins stay in this checkout's ignored `.tooling/studio`; Gradle JVM selection stays in its ignored `.gradle/config.properties`. Java17 is selected, with a1200MB IDE heap and two active processors. The system Studio installation is preferred. Build outputs stay under this worktree's app/build; Gradle dependency caches may be shared. Never copy signing keys or user databases into a worktree.

Open `app/src/debug/java/dev/toghrul/ember/ui/EmberPreviews.kt`, select debug variant, then Design/Split and Build & Refresh. Fixtures use real Today/Focus composables, fixed synthetic values and the existing dark appearance. Interactive Preview supports the verified click/dialog transition; keyboard editing there remains unverified. Full persistence/navigation belongs in the emulator. No real data is used in fixtures.

## Emulator ownership and serialization

Only one Android emulator is allowed by these helpers for this repository/host session. Every linked worktree shares lifetime/control locks under Git's common directory. A start is rejected when a managed session holds the lock, another Android emulator is already running, port5580/5581 is occupied, or available RAM is below3GiB. An existing Studio/legacy emulator is never adopted or closed. Finish its session through its owner; agents must not close unrelated applications to free memory.

Build before boot; do not overlap heavy Gradle/indexing with emulator startup:

```bash
./gradlew assembleDebug --offline --no-daemon --max-workers=1
./scripts/ember-emulator start
```

Keep `start` running in the foreground: it is the lifetime supervisor. Wait for **Boot verified; checkout-owned emulator ready.** It requires boot completion and the unique nonce passed as `-append-userspace-opt androidboot.ember.owner=<nonce>`, read back as `ro.boot.ember.owner` with SELinux enforcing. Arbitrary `-prop qemu.*` names are not accepted by this API35 image's property policy. In a second terminal in the SAME checkout:

```bash
./scripts/ember-emulator install
./scripts/ember-emulator launch
./scripts/ember-emulator stop
```

Install requires this worktree's own APK; it does not fall back to another checkout's build. No physical device is a target. Helpers verify checkout, local token, host PID/birth identity, selected AVD and guest boot nonce, not just name/port. The configured serial's unique online transport ID is resolved from `adb devices -l`; absent, offline or ambiguous entries are rejected. Install/launch pin that ADB transport and check the nonce inside the same guest shell that performs the mutation, so a replacement transport/server restart cannot install/launch onto a different guest. Stop signals only the verified emulator process through a Linux pidfd; it does not send an unguarded `adb emu kill`. A control lock serializes lifecycle operations. APK bytes stream to `cmd package install -r -S <bytes>` with no pathname; this guest rejects a trailing bare `-` as an option. Package-manager errors stay on stderr and their exit code propagates through the helper.

CLI19.0/emulator37.2.13/default Android35 x86_64 revision2 are already installed. Pixel5 uses two cores and software rendering; API35 requires2560MB guest RAM. `check` proves KVM availability only, not boot or app execution. Foreground Ctrl+C/SIGTERM cleans up the process this supervisor created. After SIGKILL/host failure a stale running AVD is not taken over; its owner must inspect/close its exact emulator window/process before retrying. Do not delete locks, copy tokens or kill a process merely because the port/name matches. This prevents accidental cross-agent operations; it is not a security boundary against a hostile same-user process editing scripts/files.

Actual checks and current limits: [linked-worktree verification](worktree-verification-2026-11-08.md). Main-checkout screenshots do not establish a linked-worktree boot.

Official references: [Compose Preview](https://developer.android.com/studio/preview/compose-preview), [emulator acceleration](https://developer.android.com/studio/run/emulator-acceleration).

On the verified linked-worktree run, Android boot/ownership completed before an initial guest System UI timeout dialog was dismissed with **Wait**. Ember then displayed and responded to Today/Progress/Recall taps. A gray window alone does not identify a graphics failure: inspect guest boot state, ownership/error logs and the guest screenshot separately. Keep the foreground supervisor log when reporting a failure; do not rerun an unchanged failed attempt or adopt another device.
