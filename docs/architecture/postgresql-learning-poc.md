# Isolated PostgreSQL learning PoC — proposal for Companion review

Status: plan only. Studio rendering/Interactive Preview, emulator navigation/focus, and private-repository CI are now verified; see ../workflow/verification-2026-11-08.md. No database, API or synchronization implementation has been created. The present Android app continues to use Room offline.

## Actual host comparison (2026-11-08)

| Option | Observed host | Tradeoff |
| --- | --- | --- |
| Native PostgreSQL | postgres/psql/initdb and PostgreSQL package absent | A local user-owned cluster can run only on demand without a container daemon. Requires installing PostgreSQL; its package version may follow Arch upgrades. Separate data directory, loopback port and explicit lifecycle are essential. |
| Container PostgreSQL | Docker29.9.3 installed; docker.service inactive; docker info fails because /var/run/docker.sock is absent | Reproducible engine version and isolated volume; requires an operational daemon and its privilege/access decision. No claim that containers run on this host. Do not enable a persistent daemon or add docker-group access implicitly. Rootless Docker also has prerequisites that remain unchecked. |

Neither option was benchmarked. Recommendation: prefer a pinned container for reproducible exercises only after Docker availability/access is deliberately resolved; otherwise an on-demand native user cluster is a sensible lighter route. No paid/cloud service is necessary. Run this separately from Studio/emulator. Bind only127.0.0.1 on a distinct port, use a synthetic dedicated database and an ignored credential file. No real Ember export is a seed.

## Architecture being evaluated

Room → authenticated API → PostgreSQL is a future optional sync architecture, not direct Android→database access. Room stays the immediate local read/write store. Pending local mutations would live in a durable outbox; successful sync must never be required to check in a task or save work. The experiment uses a synthetic client/driver, not Android production code.

FastAPI is a plausible option because Python is part of the user's learning path, with validation and HTTP tooling already available in that ecosystem. It is not required: compare a small Python HTTP service against FastAPI after the user understands the request/transaction boundary. A framework does not solve ownership or sync semantics. No framework/backend implementation is supplied here.

## Synthetic schema exercise

Use two fake users, two fake devices each, and at most ten fake work records. Start with work records only, not the entire app domain. The learner writes DDL and migrations.

- Principals: server-owned user identity; do not trust owner_id submitted in a request body.
- Work records: stable client-generated UUID, owner ID, task reference/UUID, short text, integer revision, server update timestamp, nullable deletion timestamp. Use owner-qualified identity/foreign keys so children cannot refer across owners. Never infer mastery from a text record.
- Mutation receipts: unique owner+operation UUID, canonical payload hash, original result/revision. Same operation+payload returns the original acknowledgement; operation reuse with a different payload is a conflict.
- Change log: monotonically increasing server sequence per accepted change, owner, entity ID, resulting revision and tombstone indicator. Display timestamps are not concurrency tokens. Index owner+sequence for incremental reads.
- Device cursors: owner+device identity and last fully applied sequence, separate from record revisions. A device is not a user authentication mechanism.

A schema namespace is organization, not user isolation. Enforce owner-qualified access in every endpoint/query. Optional RLS is a later defense-in-depth exercise; a pooled connection's session state must not leak between users. Use a limited runtime DB role and a distinct migration role, not a runtime superuser.

## Transaction and conflict exercise

For one mutation, authenticate first; open a DB transaction; verify ownership, operation receipt and expected record revision; conditionally apply the change; increment revision; append change-log entry; store receipt; commit; then acknowledge. Any failure before commit leaves all four unchanged. Concurrent writers with the same expected revision produce one success and one409-style conflict. Keep the rejected local draft for explicit reconciliation; no silent last-writer-wins based on phone clocks.

For pulls, fetch a stable bounded change batch with a cursor. The synthetic client applies records/tombstones and advances its cursor in one local transaction. Retry the same batch safely after interruption. Cursor advancement without applying the complete batch loses data. Authentication failure pauses sync; it does not erase pending work or block offline practice.

Deletion is a new revision containing a tombstone, not absence of a row. An offline device holding an older live revision must receive the tombstone and must not recreate the record with a stale upload. For this small PoC retain tombstones indefinitely. Production garbage collection would need an explicit device retirement/acknowledgement policy; it is not solved by a fixed number of days.

## Migration exercise

Create a baseline schema migration and one additive field migration with an explicit version ledger. Verify forward migration preserves synthetic IDs/revisions/receipts and that a failed migration is atomic where PostgreSQL supports transactional DDL. Revert only disposable synthetic databases after preserving evidence. Do not change Room schemas/backups or run these migrations against Ember data.

## Acceptance experiments the user implements

| Scenario | Required observation |
| --- | --- |
| Duplicate upload / lost acknowledgement | Retry identical operation after dropping the response: one record update, one change event, same receipt/revision. Different payload with reused operation ID is rejected. |
| Conflicting edits | Two devices send different edits from revision3: one revision4, one explicit conflict; rejected text remains available to its device. |
| Missing/interrupted sync | Make offline edits, restart the synthetic client, interrupt a pull halfway, reconnect: pending operations persist and the complete batch can be retried without skips/duplicates. |
| Delete without resurrection | Device A deletes at revision5 while B is offline at revision3; B's stale edit cannot revive it; B receives the tombstone on pull. |
| User ownership isolation | User B cannot list/read/edit/delete user A's known UUID, reuse its operation receipt or attach a child to its task. Test absence of existence leakage and cross-owner change-feed results. |
| Transaction failure | Inject failure between record update, event and receipt: rollback leaves none committed; a subsequent retry succeeds once. |
| Migration and lifecycle | Apply additive migration to synthetic rows; verify preservation; stop/restart environment; verify volume/cluster persistence. |

## Learning boundary and next decision

The user writes SQL, Python handlers and the synthetic client. Builder supplies environment configuration only after the runtime choice is resolved; Companion explains mechanisms, gives hints and reviews attempts. Do not generate complete exercise solutions. No real Android connection, cloud deployment, user-data migration or production authentication is in scope.

Companion review: select native/on-demand vs container after resolving host runtime availability; validate expected-revision conflicts and never-purged PoC tombstones before implementation. None of these decisions blocks current offline Ember.

Primary references: [PostgreSQL schemas](https://www.postgresql.org/docs/current/ddl-schemas.html), [transaction isolation](https://www.postgresql.org/docs/current/transaction-iso.html), [Docker rootless requirements](https://docs.docker.com/engine/security/rootless/).
