# Linked-worktree emulator verification — 2026-11-08

Current status: [STATUS](../STATUS.md). This evidence belongs to `/home/jowker/Projects/ember-worktrees/infra-review`, branch `infra/worktree-ownership`; main remains at `3085a47`. It does not reuse the earlier main-checkout visual proof.

## Preservation and failure boundaries

Started at `df7b8cf`, one commit ahead of origin, with five existing dirty files. Those edits were retained; their original contents are backed up under ignored `.tooling/worktree-fix/resume-before/`. Prior builder thread was idle; host inspection found no active helper/emulator and adb listed no devices. No reset, clean, branch switch, SDK install, AVD wipe, schema or product-source change occurred. Existing locks were retained.

| Boundary | Expected | Observed and correction |
| --- | --- | --- |
| AVD image validation | Correct SDK image path after emulator rewrites config.ini | Existing uncommitted parser fix already strips key/value whitespace; retained and regression-tested. |
| Guest nonce from `-prop qemu.ember.owner=<nonce>` | Launched nonce readable in the guest | `vendor.qemu.ember.owner` was empty. Reproduction reached `sys.boot_completed=1` in52.9s; init logged `SELinux permission check failed`, and qemu-props logged `could not set property`. Prefixing the getter alone was insufficient. |
| ADB transport lookup | Exact selected serial's transport ID | `/usr/bin/adb -s emulator-5580 get-transport-id` failed with `adb: unknown command get-transport-id`, exit1. Installed ADB37.0.0p1 supports `devices -l` with `transport_id:8`; only the configured online serial is selected. |
| Streamed APK install | Package manager consumes APK stdin | `adb -t 8 shell -T '<nonce guard>; cmd package install -r -S 11300167 -'` returned255 with `java.lang.IllegalArgumentException: Unknown option -`. Guest package-manager help and source were inspected; omitting the pathname with `-S` selects stdin. The old helper normalized failures to1; the repaired CLI propagates the command's exit code. |

The pre-install `Unable to find package: dev.toghrul.ember` only proved the package was absent; it was not the installation root cause. Each failing boundary above was captured before changing its command. No ownership check was bypassed and the300s boot deadline was not extended.

Local reproduction/error logs: `.tooling/worktree-fix/boot-reproduced.log`, `boot-diagnostic.log`, `property-red.log`, and the terminal results described above. Later successful install logs replace the initial install log; its exact failed command/error/return code are preserved in this table. Nonces are omitted from tracked documentation.

## Checks actually executed

- `python3 -B -m unittest discover -s scripts/tests -v`: **14 tests pass**, including foreign checkout, stale PID, nonce mismatch, transport replacement inside the mutation connection, whitespace, boot option/getter consistency, supported transport selection and ambiguous/offline rejection, stdin install command, stderr and CLI exit-code preservation. Focused new tests failed before their respective fixes.
- `bash -n scripts/ember-setup scripts/ember-studio scripts/ember-emulator`: pass.
- `./scripts/ember-setup --sdk /home/jowker/Projects/ember/.tooling/android-sdk`: idempotent existing setup succeeds. No package download or new AVD was needed.
- `./scripts/ember-emulator check`: exit0; **KVM version12 installed and usable**.
- `./gradlew assembleDebug --offline --no-daemon --max-workers=1`: **BUILD SUCCESSFUL in29s**,36 tasks up-to-date. This checkout's `app/build/outputs/apk/debug/app-debug.apk` is11300167 bytes. Build finished before emulator startup.
- `./scripts/ember-emulator start`: **Boot verified; checkout-owned emulator ready.** Android reported boot completed in70254ms with `sys.boot_completed=1`.
- `./scripts/ember-emulator install`: **Success**, exit0, using this worktree's APK through the guarded shell on transport8.
- `./scripts/ember-emulator launch`: **Starting: Intent { cmp=dev.toghrul.ember/.MainActivity }**, exit0. Guarded launch was checked again before stop.
- `./scripts/ember-emulator stop`: **Owned emulator process signalled.**, exit0. Supervisor exited0; lease/token were removed, shared lock files retained, adb listed no devices, and no emulator/supervisor process remained.

Configuration: AVD `Ember_Pixel_5_API_35_8367551703`, serial `emulator-5580`, SDK `/home/jowker/Projects/ember/.tooling/android-sdk`, checkout-local `.tooling/avd`. The helper supplied `androidboot.ember.owner`; `ro.boot.ember.owner` exactly matched the32-character lease nonce (SHA256 prefix6793b90c1708). `getenforce` returned **Enforcing**. Checkout, local token, supervisor/emulator PID birth ticks, AVD and ready lease checks all passed before transport-pinned mutation. Stop used the checked process's pidfd.

## Display and response

First screenshot showed a guest **System UI isn't responding** dialog; selecting **Wait** exposed the actual Today screen. This startup issue was not fixed or hidden. Subsequent taps changed Today→Progress→Recall and UI XML confirmed the corresponding selected tab. `dumpsys activity activities` recorded `topResumedActivity=dev.toghrul.ember/.MainActivity`, visible=true. Crash-buffer capture was empty; the visible timeout dialog remains evidence even though `dumpsys activity lastanr` later reported no retained ANR.

[Guest Today](evidence/worktree-today.png), [Progress](evidence/worktree-progress.png), [Recall](evidence/worktree-recall.png), [actual host emulator window](evidence/worktree-host-recall.png). The host capture used the selected emulator's XWayland window directly, without switching the user's workspace or changing compositor/GPU settings. It shows the rendered phone viewport and unused host-window background, rather than inferring appearance from adb boot state.

UI XML, raw guest/host captures, ownership checks and logs remain in ignored `.tooling/worktree-fix/`. No task, real user data or physical phone was modified. Navigation responsiveness is verified; cold-boot smoothness, repeated-boot reliability and physical-phone performance are not claimed. Prior focus start/pause/resume checks were not repeated.

Resource checks: about3.9GiB available before boot,1.5GiB during final UI inspection,4.3GiB after stopping. Heavy build and emulator startup were serialized. Resource guard reported no lingering build/test orphans; unrelated apps and services were left alone.

## CI

Repair code commit `e028486f0f82a76258015e8afece22895683ca8a`: [run42504282493](https://github.com/aliyev-toghrul/ember/actions/runs/42504282493) **passed**, including helper checks/shell syntax, Android unit tests, lint, debug assembly and artifact upload. Saved JSON/log: `.tooling/worktree-fix/ci-repair.json` / `ci-repair.log`. Unit tests: 2026-11-08T17:18:45Z–2026-11-08T17:23:58Z UTC; Android lint: 2026-11-08T17:23:58Z–2026-11-08T17:25:19Z UTC; Assemble CI debug APK: 2026-11-08T17:25:19Z–2026-11-08T17:26:44Z UTC. The earlier branch run42492445345 also passed at e8454ad. Evidence-only follow-up documentation is excluded from CI by the existing workflow; no later code change is represented by this result.

## Platform references used

- [Emulator boot-option source](https://android.googlesource.com/platform/external/qemu/+/emu-master-dev/android/android-emu/android/userspace-boot-properties.cpp): appended userspace options join boot properties. The installed `emulator -help-all` lists `-append-userspace-opt key=value`.
- [Android emulator command-line reference](https://developer.android.com/studio/run/emulator-commandline): `-prop` requires a property allowed by the image's property policy; installed guest policy and init logs establish the specific rejection here.
- [Package-manager stdin behavior](https://android.googlesource.com/platform/frameworks/base/+/0fd43f11e8718c43346e5af5b2b08a949347e352/services/core/java/com/android/server/pm/PackageManagerShellCommand.java): an empty path list selects stdin when size is supplied. Actual guest install verifies compatibility.
