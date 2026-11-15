# Durable phone archive and separate usage export — 2026-11-15

Phone activity now uses Room5 sources, UTC-hour windows and intervals through the actual repository/ViewModel. Preferences initialize legacy choices once; Room owns subsequent controls. The independent collector serializes bounded OS queries and commits data/cursor/frontier atomically with generation/revision checks. Core habits/focus are not gated by usage.

Retention is30 rolling UTC days plus the current hour, applied on archive access/collection. Stop retains history; delete leaves collection off and advances the durable floor. Permission regrant starts a new epoch, preserving first-enable consent semantics. Reboot/clock changes suppress old provisional guesses across rereads/restarts; incomplete rereads retain closed evidence and invalidate continuation. Hourly replacement and exact-boundary closes preserve original episode identity. Archive-wide scans use lightweight projections instead of loading every private replay payload together.

Settings exports1/7/30day phone observations through Android CreateDocument. The portable format includes metric/source/revision, clipped intervals, coverage, provisional state and NOT_ATTESTED OS completeness. It excludes class names, replay/frontier context, permissions, enabled state and local ownership. Streaming encoding enforces16MiB UTF-8 and100,000intervals before destination IO; no truncation is reported as success. Strict core Snapshot4 remains unchanged and usage is not imported by core restore.

## Verification

Focused68tests/13suites passed with0failures/errors/skips, followed by lintDebug and assembleDebug, offline/no-daemon/max-workers1. Gradle reported9m7s. Lint:0errors,13warnings,1informational finding. Includes real Room repository races, populated4→5/reopen and1/2/3 migration paths, core backup compatibility, deletion tombstones, replay boundaries, repeated reboot/clock interruption, export clipping/privacy and byte/count limits. [Exact results, source hashes and signer comparison](personal-production-archive-export-2026-11-15.json).

Several regressions were observed RED before fixing: backward cursor/frontier divergence, hourly closure and reboot tails, incomplete rereads, repeated same-hour reboot resurrection, clock change during OS read and export chronological ordering across epochs. Narrow read-only reviews covered archive/CAS, collector continuation and export/privacy. All source/build ownership remained with the primary; no child ran Gradle or the emulator.

The APK certificate matches delivered0.4.0. This remains a development APK atversionCode5/versionName0.4.0; no install, populated in-place update or production release is claimed. Full exact-commit CI, background collection, calendar, laptop transfer and native/accessibility/runtime acceptance remain pending. Main/signing/AVDs and the pre-existing untracked cache are preserved.
