# Ember V1.1 Database Migration & Backup Plan (Sprint S2)

> **Status:** Sprint S2 (Milestone M1.C) authoritative migration & compatibility specification  
> **Companion Specs:** [`historical-archaeology.md`](../architecture/historical-archaeology.md) §8 · [`v1.1-architecture.md`](../architecture/v1.1-architecture.md) · [`v1.1-requirements.md`](../specs/v1.1-requirements.md) §4.1 · [`research-questions.md`](../research/research-questions.md) §2 · [`experiment-protocol.md`](../research/experiment-protocol.md) §1 · [`statistical-analysis-plan.md`](../research/statistical-analysis-plan.md) §1.2  
> **Schema Artifacts:** `app/schemas/dev.toghrul.ember.data.EmberDatabase/{1,2,3,4,5,6}.json`

---

## 1. Migration Scope & Historical Preservation Guarantee

Ember V1.1 upgrades `EmberDatabase` from Room `v5` (`14` entities) to Room `v6` (`20` entities) inside the isolated `/home/jowker/Projects/ember-v1.1` workspace (`v1.1/main`) and upgrades `BackupCodec` / `Snapshot` from `v4` to `v5`.

- **Supported Migration Paths:**
  - `v1 → v2 → v3 → v4 → v5 → v6`
  - `v4 → v5 → v6` (verified against sanitized structural copy of `before-0.5.0`)
  - `v5 → v6` (verified against sanitized structural copy of `after-0.5.0-first-launch`)
- **Originals Immutability Invariant:** `/home/jowker/Projects/ember`, `/home/jowker/Projects/ember-worktrees/*`, and `.tooling/personal-production/*` are never modified. Any read-only inspection of original SQLite files MUST use `?immutable=1` URI mode (`sqlite3.connect("file:...?immutable=1", uri=True)`).
- **Zero Destructive Fallback:** `fallbackToDestructiveMigration()` is strictly forbidden in `EmberStore.get(context)` (`MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6`).

---

## 2. Exact `MIGRATION_5_6` DDL & Entity Alignment (`EmberDatabase` v5 → v6)

### 2.1 Extended Table: `tasks` (+10 columns, +1 unique index)
| Column | SQLite Type & Default | Entity Annotation / Kotlin Default | Notes |
|---|---|---|---|
| `priority` | `INTEGER NOT NULL DEFAULT 2` | `@ColumnInfo(defaultValue = "2") val priority: Int = 2` | `1=LOW, 2=MEDIUM, 3=HIGH, 4=URGENT` |
| `dueDate` | `TEXT` (`NULL`) | `val dueDate: String? = null` | ISO-8601 `YYYY-MM-DD` |
| `sourceProvider` | `TEXT NOT NULL DEFAULT 'LOCAL'` | `@ColumnInfo(defaultValue = "LOCAL") val sourceProvider: TaskSourceProvider = TaskSourceProvider.LOCAL` | `'LOCAL' \| 'GOOGLE_TASKS'` |
| `externalTaskId` | `TEXT` (`NULL`) | `val externalTaskId: String? = null` | Remote Google Tasks ID |
| `externalListId` | `TEXT` (`NULL`) | `val externalListId: String? = null` | Remote Google TaskList ID |
| `externalEtag` | `TEXT` (`NULL`) | `val externalEtag: String? = null` | Conditional GET ETag |
| `externalUpdatedAtMs` | `INTEGER` (`NULL`) | `val externalUpdatedAtMs: Long? = null` | Remote updated timestamp |
| `externalDeleted` | `INTEGER NOT NULL DEFAULT 0` | `@ColumnInfo(defaultValue = "0") val externalDeleted: Boolean = false` | Remote tombstone flag |
| `externalHidden` | `INTEGER NOT NULL DEFAULT 0` | `@ColumnInfo(defaultValue = "0") val externalHidden: Boolean = false` | Remote hidden flag |
| `lastSyncedAtMs` | `INTEGER` (`NULL`) | `val lastSyncedAtMs: Long? = null` | Local sync timestamp |

**Unique Index:**
```sql
CREATE UNIQUE INDEX IF NOT EXISTS index_tasks_sourceProvider_externalTaskId
ON tasks(sourceProvider, externalTaskId);
```
SQLite treats `NULL`s as distinct in unique indices, so unlimited `('LOCAL', NULL)` local tasks coexist while `('GOOGLE_TASKS', externalTaskId)` enforces global deduplication even when a task moves between lists (`tasks.move`).

### 2.2 Extended Table: `sessions` (+11 columns + safe backfill)
| Column | SQLite Type & Default | Entity Annotation / Kotlin Default | Migration Value for `v4`/`v5` Rows |
|---|---|---|---|
| `timingMode` | `TEXT NOT NULL DEFAULT 'COUNTDOWN'` | `@ColumnInfo(defaultValue = "COUNTDOWN") val timingMode: TimingMode = TimingMode.COUNTDOWN` | `'COUNTDOWN'` (`EmberTypeConverters` also maps `'FLEXIBLE' -> COUNTDOWN`) |
| `activeDurationMs` | `INTEGER` (`NULL`) | `val activeDurationMs: Long? = null` | `MAX(0, durationMs - remainingMs)` when `status IN ('FINISHED','CANCELLED','INTERRUPTED')`; `NULL` otherwise |
| `breakDurationMs` | `INTEGER` (`NULL`) | `val breakDurationMs: Long? = null` | `NULL` (never coerced to `0`) |
| `interruptionCount` | `INTEGER` (`NULL`) | `val interruptionCount: Int? = null` | `NULL` |
| `expectedDurationMs` | `INTEGER` (`NULL`) | `val expectedDurationMs: Long? = null` | `NULL` |
| `difficultyRating` | `INTEGER` (`NULL`) | `val difficultyRating: Int? = null` | `NULL` (`1..5`) |
| `focusRating` | `INTEGER` (`NULL`) | `val focusRating: Int? = null` | `NULL` (`1..5`) |
| `startingEnergy` | `INTEGER` (`NULL`) | `val startingEnergy: Int? = null` | `NULL` (`1..5`) |
| `endingEnergy` | `INTEGER` (`NULL`) | `val endingEnergy: Int? = null` | `NULL` (`1..5`) |
| `outcome` | `TEXT` (`NULL`) | `val outcome: SessionOutcome? = null` | `NULL` |
| `hybridGoalTag` | `TEXT` (`NULL`) | `val hybridGoalTag: HybridGoalTag? = null` | `NULL` |

**Why `activeDurationMs` uses `MAX(0, durationMs - remainingMs)` instead of `endedAtMs - startedAtMs`:**  
Inspection of `before-0.5.0` proves `endedAtMs - startedAtMs` exceeds `durationMs` on `FINISHED` sessions (`3,025,134 ms` and `3,008,245 ms` vs. `3,000,000 ms`) due to end-alert reconciliation lag and conflates paused wall time, whereas `MAX(0, durationMs - remainingMs)` yields exact timer-elapsed work (`5,203 ms`, `3,000,000 ms`, `3,000,000 ms`, `3,099 ms`).

### 2.3 Six New V1.1 Tables & Indices
1. **`session_intervals`:** `(id TEXT NOT NULL PK, sessionId TEXT NOT NULL, kind TEXT NOT NULL, startedAtMs INTEGER NOT NULL, endedAtMs INTEGER, note TEXT, FOREIGN KEY(sessionId) REFERENCES sessions(id) ON DELETE CASCADE)` + `CREATE INDEX IF NOT EXISTS index_session_intervals_sessionId_startedAtMs ON session_intervals(sessionId, startedAtMs)`.
2. **`available_time_entries`:** `(id TEXT NOT NULL PK, date TEXT NOT NULL, windowStartMs INTEGER, windowEndMs INTEGER, availableMinutes INTEGER NOT NULL, note TEXT, createdAtMs INTEGER NOT NULL)` + `CREATE INDEX IF NOT EXISTS index_available_time_entries_date ON available_time_entries(date)`.
3. **`google_task_lists`:** `(externalListId TEXT NOT NULL PK, title TEXT NOT NULL, etag TEXT, updatedAtMs INTEGER, lastSyncedAtMs INTEGER NOT NULL)`.
4. **`sync_state`:** `(provider TEXT NOT NULL PK, cursorUpdatedMin TEXT, lastSyncAtMs INTEGER, lastStatus TEXT NOT NULL, lastError TEXT)`.
5. **`experiment_config`:** `(id TEXT NOT NULL PK, startDate TEXT NOT NULL, primaryDays INTEGER NOT NULL DEFAULT 30, plannedEndDate TEXT NOT NULL, extensionCount INTEGER NOT NULL DEFAULT 0, extensionReason TEXT, status TEXT NOT NULL DEFAULT 'ACTIVE', stopReason TEXT, hardwareMode TEXT NOT NULL DEFAULT 'STANDARD', createdAtMs INTEGER NOT NULL, updatedAtMs INTEGER NOT NULL)`.
6. **`daily_checkins`:** `(date TEXT NOT NULL PK, status TEXT NOT NULL, note TEXT, recordedAtMs INTEGER NOT NULL, updatedAtMs INTEGER NOT NULL)`.

### 2.4 Room 2.7.1 `@ColumnInfo(defaultValue)` Contract
Every `NOT NULL` column added via `ALTER TABLE ... ADD COLUMN ... DEFAULT ...` declares an identical `@ColumnInfo(defaultValue = ...)` on its Kotlin entity (`priority = "2"`, `sourceProvider = "LOCAL"`, `externalDeleted = "0"`, `externalHidden = "0"`, `timingMode = "COUNTDOWN"`, `primaryDays = "30"`, `extensionCount = "0"`, `status = "ACTIVE"`, `hardwareMode = "STANDARD"`), ensuring Room's `TableInfo` verification matches identically between fresh `onCreate` installs and migrated databases.

---

## 3. Zero-Data-Loss & Scientific Invariants

- All pre-V1.1 rows (`categories`, `tasks`, `completions`, `sessions`, `task_preferences`, `next_steps`, `outcomes`, `milestones`, `work_records`, `recall_prompts`, `recall_attempts`, `usage_sources`, `usage_windows`, `usage_intervals`) retain exact IDs, timestamps, foreign keys, `NULL` vs. `""` vs. `0` values, and reminder delivery state.
- All 9 optional V1.1 session covariates remain `NULL` on migrated `v4`/`v5` sessions (`NULL != 0`; zero imputation) and are excluded from V1.1 covariate study denominators (`experiment-protocol.md` §1, `statistical-analysis-plan.md` §1.2).
- `TaskRecord` and `SessionRecord` append all new properties after existing constructor parameters with default values so every existing positional and `.copy(...)` caller compiles unchanged.

---

## 4. Backup `v4 → v5` Compatibility (`Backup.kt`, `EmberDao`, `EmberStore`)

- **Export Envelope (`CURRENT_BACKUP_VERSION = 5`):** `Snapshot` exports `version = 5` with all 11 existing core/growth lists plus the 6 new V1.1 lists (`sessionIntervals`, `availableTimeEntries`, `googleTaskLists`, `syncStates`, `experimentConfigs`, `dailyCheckins`).
- **OAuth & Usage Separation:** `Backup.kt` never stores OAuth tokens or secrets (`accessToken`, `refreshToken`, `clientSecret`, `idToken`, `Bearer `, `ya29.` rejected by `BackupCodec.validate`); `usage_*` tables remain excluded from `Snapshot` (`EmberDao.restore()` preserves `usage_*` and calls `invalidateUsageCollectors()`, while full JSON/CSV export + all-table deletion live in S7 `DataLifecycleManager`).
- **Backward-Compatible Import (`version in 1..5`):**
  - `BackupCodec.decode(text)` accepts `v1..v5`, fixes `version < 4` collection enforcement (`outcomes..recallAttempts` required for `v4` and `v5`), requires the 6 V1.1 keys on `v5`, and decodes `"FLEXIBLE"` -> `TimingMode.COUNTDOWN` via `TimingModeSerializer`.
  - `BackupCodec.validate(s)` preserves legacy `1..180` min (`60_000..10_800_000 ms`) bounds on `version in 1..4` and lifts the duration cap on `version == 5` for `COUNTDOWN`, `OPEN_STOPWATCH`, and `MANUAL_LOG` (`status == FINISHED && activeSlot == null && remainingMs == 0L`).
  - `EmberStore.restore(snapshot)` normalizes imported `v1..v4` sessions to `version = 5`, derives `activeDurationMs` via `(durationMs - remainingMs).coerceAtLeast(0L)` on terminal/interrupted sessions inside `restore()` (keeping `BackupCodec.decode()` non-mutating so `SessionBackupTest` stays green), and leaves all 9 historical covariates `null`.
- **S2 Coupled Test Updates:** `MigrationTest.kt` (`+MIGRATION_5_6`), `UsageMigrationTest.kt` (`+MIGRATION_5_6`, backfilled `activeDurationMs`, `version == 5`), `BackupTest.kt:15` (`version = 6`), `GrowthBackupTest.kt:11` (`"version": 5`), `NextStepBackupTest.kt:13` (`5`).

---

## 5. Atomic Execution & Rollback Strategy

- Room executes each `Migration` inside a SQLite transaction; any SQL exception rolls back `PRAGMA user_version`, DDL changes, and DML updates atomically (`SanitizedFixtureMigrationTest.failedMigration5To6RollsBackAtomically`).
- `EmberDao.restore(snapshot)` executes inside `@Transaction`, validates `BackupCodec.validate(snapshot)` before any `DELETE`, and clears child `session_intervals` before `sessions` in reverse FK order.
- User upgrade guidance: export a pre-upgrade JSON backup before installing V1.1 over `v0.5.0`; APK downgrades after `user_version = 6` are unsupported by older Room schema versions.

---

## 6. Automated Verification Matrix

1. **Sanitized `?immutable=1` Fixtures (`app/src/test/resources/fixtures/`):**
   - `before_0_5_0_v4_sanitized.db` (`user_version = 4`, hash `a5abab42101fef52b007d942b5b3b721`)
   - `after_0_5_0_v5_sanitized.db` (`user_version = 5`, hash `f1e88ff8e977a18117106e86b0c5032f`)
   - `synthetic_core_backup_v4.json`
   - Verified via `VACUUM` + `PRAGMA integrity_check == ok` + `PRAGMA foreign_key_check == []` + raw-byte token scan confirming zero personal strings.
2. **Automated Test Suites (`MigrationTest`, `UsageMigrationTest`, `SanitizedFixtureMigrationTest`, `BackupV5Test`, `BackupTest`, `GrowthBackupTest`, `NextStepBackupTest`, `SessionBackupTest`):**
   - Verify `1→6`, `2→6`, `3→6`, `4→5→6`, `5→6`, reopen stability, `6.json` `identityHash` match, `activeDurationMs` `[5203, 3000000, 3000000, 3099]`, `NULL` covariates, `'FLEXIBLE' -> COUNTDOWN`, unique `(sourceProvider, externalTaskId)`, atomic `5→6` rollback, `v1..v5` backup roundtrip/import, and OAuth secret rejection.
