# Optional phone usage — S1 verification, 2026-11-14

Source: `feature/phone-usage`, code `0899c087b8efd416e0abb090334bda66fa137b62`; main remains separate. Companion accepted the S1 design and reviewed implementation. No Focus visual integration, schema/backup/signing change, worker or backend is included.

## Using the feature

In Ember, open **Settings → Phone activity**. Read the collection explanation, then choose **Enable collection**. Android's generic Usage Access settings opens; access must be granted there. Return to Ember, then Today. **Refresh usage** requests a fresh bounded reading. **Manage Usage Access** opens Android settings without changing Ember's enable choice. Returning or resuming rechecks actual access; opening settings alone never grants it.

**Stop collection** retains existing temporary readings with qualified coverage and blocks in-flight results. **Clear usage readings → Clear and stop** removes Ember's temporary readings and advances its read floor. It preserves habits, focus records, source identity, and Android's own history. Re-enabling does not silently read stopped/deleted/pre-enable history.

Readings are local and held only in memory. Collection/source preferences persist privately; usage is absent from core backups. Reopening after the process ends starts a new reading period. No background worker runs. Today shows actual read time and reading-period start; foreground resume uses a60s freshness threshold, and manual refresh is explicit. Android history can be unavailable, incomplete or delayed; an empty query with an unknown initial state remains partial, not proof of zero use. S1 can remain partial throughout a reading period.

The device total unions observed resumed intervals, including overlap across apps. It is not the sum of app rows and does not measure attention. The panel shows up to3 actual app rows; an unavailable label falls back to the package name. Multi-window and missing lifecycle boundaries remain qualified. Ordinary habits, Focus, Progress and Recall work without Usage Access. Music is deferred; users may start it externally.

## Local evidence

Java17, existing API35 SDK, one Gradle worker; command-only JVM limits `-Xmx640m -XX:MaxMetaspaceSize=768m -XX:+UseSerialGC -Dfile.encoding=UTF-8`. No tooling was installed/upgraded.

- Full pre-review `testDebugUnitTest lintDebug assembleDebug --offline --no-daemon --max-workers=1` passed in8m20s:134 tests/29 suites,0 failures/errors/skips, lint and debug APK built.
- Three review regressions each failed for the reviewed mechanism: cached core EMPTY became LOADING after resubscription; unsupported post-read access was reported GRANTED; failed ViewModel initialization did not recover on explicit retry.
- After the fixes,18 affected tests and debug assembly passed in2m51s. The filters preceded `assembleDebug` so Gradle applies `--tests` to `testDebugUnitTest`. An earlier wrong option placement stopped at command parsing; no test result was claimed for it.
- The real Robolectric core-flow scenario covers persisted work, Focus pause, Progress and Recall. A separate process-isolated scenario explicitly completes a habit with denied Usage Access and checks Focus/Progress/Recall navigation and Stop collection. Summary fixtures use a plain ComponentActivity to isolate their state from the live app.
- Companion inspected and closed the three source findings; final full gates run on exact-code CI under the agreed resource policy.

Full raw logs remain ignored in `.tooling/s1/`: `resume-full.log`, `review-red.log`, `review-green-build-checked.log` and the earlier diagnostic logs. Local APK SHA256: `66c46865868827241614af5ca327c6a9f4d47e6fac937f5499bf38105357dcc4`.

## CI and actual runtime boundary

[Exact-code CI43584561709](https://github.com/aliyev-toghrul/ember/actions/runs/43584561709) passed for `0899c087b8efd416e0abb090334bda66fa137b62`: helper tests, full Android unit suite, lint, debug assembly and artifact upload. Raw log/step metadata are preserved in `.tooling/s1/ci-43584561709.{log,json}`. The final full gates ran in CI; local affected tests and the local APK supplied the separate local checks.

One-time checkout registration reused `/home/jowker/Projects/ember/.tooling/android-sdk` with `./scripts/ember-setup --sdk /home/jowker/Projects/ember/.tooling/android-sdk`. Selected AVD: `Ember_Pixel_5_API_35_1c1f52b12c`, checkout-local `.tooling/avd`; no other AVD was adopted or wiped. `./scripts/ember-emulator check` reported KVM12 installed/usable.

At14:18 Asia/Baku, `./scripts/ember-emulator start > .tooling/s1/boot-attempt1.log 2>&1` exited1 before spawning a guest: “At least3GiB available RAM required. Finish Studio indexing/Gradle work first; no emulator was booted.” MemAvailable was3058436kB versus3145728kB required; no Gradle/Java/emulator remained. No unrelated application was closed and the resource/ownership guard was preserved. An unchanged attempt was not repeated.

After available RAM increased to 3148976kB (above the 3145728kB guard), a second guarded attempt booted the selected guest in about 79 seconds. Boot completion, API35 and SELinux enforcing were read separately from window appearance. The helper established process, lease, configured AVD, read-only boot nonce and transport ownership. Installation of this worktree's APK returned `Success`, and launch was accepted. Guest and focused host-window captures show Ember Today; tapping **Set up usage** opened Settings. No GPU/compositor setting change or boot timeout extension was used. Full host captures contain unrelated desktop content and remain ignored in `.tooling`; they are not committed evidence images.

Generic Android Usage Access initially showed Ember as **Not allowed**. Later, Ember Settings showed **Android access allowed**, independently confirmed by `GET_USAGE_STATS: allow`. This establishes an observed allowed state and return to Ember. Human grant/return/input attribution remains unresolved; it does not establish a wholly scripted sequence. Controlled manual refresh, revoke/return with retained qualified history, and ordinary core guest smoke remain incomplete. Displayed readings alone do not close those interaction checks.

The user confirmed stopping the emulator during the earlier pause. Supervisor39505 ended143 with graceful guest shutdown and lease cleanup; no owned process remained at the last check. The exact signal mechanism was not diagnosed. Home or a closed window does not establish an app crash or GPU failure. AVD/userdata and local evidence are preserved. The historical initial cold-boot System UI timeout remains a limitation; this session does not establish repeatable cold-boot smoothness.

The user subsequently requested resuming/finalizing the full next version. This evidence correction restarts no source work, build, CI watch, emulator or UI automation. S1 is not accepted or complete, and is only one slice of the broader next-version scope. The design-gap answer and next precise implementation assignment remain pending.
