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
- Change log: commit-ordered owner-local publication number per accepted change (allocated under the publication lock below), owner, entity ID, resulting revision and tombstone indicator. Display timestamps are not concurrency tokens. Index owner+sequence for incremental reads.
- Device cursors: owner+device identity and last fully applied sequence, separate from record revisions. A device is not a user authentication mechanism.

A schema namespace is organization, not user isolation. Enforce owner-qualified access in every endpoint/query. Optional RLS is a later defense-in-depth exercise; a pooled connection's session state must not leak between users. Use a limited runtime DB role and a distinct migration role, not a runtime superuser.

## Transaction and conflict exercise

For one mutation, authenticate first; open a DB transaction; verify ownership, operation receipt and expected record revision; conditionally apply the change; increment revision; append change-log entry; store receipt; commit; then acknowledge. Any failure before commit leaves all four unchanged. Concurrent writers with the same expected revision produce one success and one409-style conflict. Keep the rejected local draft for explicit reconciliation; no silent last-writer-wins based on phone clocks.

For pulls, fetch a stable bounded change batch with a cursor. The synthetic client applies records/tombstones and advances its cursor in one local transaction. Retry the same batch safely after interruption. Cursor advancement without applying the complete batch loses data. Authentication failure pauses sync; it does not erase pending work or block offline practice.

Deletion is a new revision containing a tombstone, not absence of a row. An offline device holding an older live revision must receive the tombstone and must not recreate the record with a stale upload. For this small PoC retain tombstones indefinitely. Production garbage collection would need an explicit device retirement/acknowledgement policy; it is not solved by a fixed number of days.

## Commit-safe change-feed publication

A PostgreSQL sequence/identity column guarantees unique allocations, not commit order. A can reserve41 and pause while B reserves42 and commits; a client advancing to42 could skip A when41 commits later. A bounded SELECT by itself does not fix this. [PostgreSQL sequence semantics](https://www.postgresql.org/docs/18/functions-sequence.html).

For this PoC choose **serialized publication per owner**, using a pre-created owner publication-counter row. Its integer is updated transactionally as an ordinary row; do not use nextval/identity allocation as the sync cursor. Provision the counter row atomically when creating the synthetic principal, initially0.

Lock order and write boundary, for every writer including deletions:

1. Authenticate outside the transaction. Begin the mutation transaction on one database connection.
2. Acquire an exclusive row lock on that owner's publication-counter row before acquiring record locks, checking/inserting receipt uniqueness, changing any entity or allocating a feed number. Hold it through COMMIT/ROLLBACK. Requests operate on exactly one owner; no cross-owner transactions in the PoC. Future same-owner multi-record batches must lock records in stable UUID order after the owner lock.
3. Check the owner-scoped receipt. An identical retry returns the stored result without incrementing the counter or publishing another event. Otherwise verify expected revision/ownership and make the entity change.
4. Increment the ordinary counter row; append the corresponding event and receipt in the same transaction as the entity/tombstone. Commit all together, releasing the owner lock only at transaction end. No network calls or waiting for client acknowledgements while holding it.
5. On any error roll back the entity, counter, event and receipt together. A timed-out/deadlock/serialization-aborted operation retries the entire transaction under its same operation ID. Every publication path must obey this protocol; direct SQL writes that bypass it are outside the guarantee.

Thus for one owner, B cannot allocate a higher publication number until A commits or aborts. If A commits, a snapshot that can see B's event also sees A's earlier committed event. If A aborts, its counter change disappears and there is no delayed A event to skip. Locks serialize only that owner's small write transactions; other owners progress independently. This is a deliberately simple PoC design, not a claim of unlimited throughput. [PostgreSQL row locks and deadlock ordering](https://www.postgresql.org/docs/18/explicit-locking.html).

Pulls use a short read-only REPEATABLE READ transaction: read the committed owner counter as a fixed upper bound, then read owner events above the client's cursor up to that bound in publication order with a limit, in that same snapshot/transaction. Reads need not acquire the writer lock. Return the last event actually delivered as next cursor; with no rows keep the old cursor. Do not jump to the counter's upper bound when a page is truncated, or filter out events and advance past them. Counter/events remain visible atomically. Client cursor advancement still happens only with the complete page's local apply transaction. Cursor identity includes owner; it cannot be reused across accounts. [Snapshot semantics](https://www.postgresql.org/docs/18/transaction-iso.html).

Required adversarial schedule (same owner, two connections): pause A after it allocates41, start B's write, pull while A is uncommitted, then release A. **B must block at the publication lock and cannot allocate/commit42 early.** The intervening pull sees only the old committed prefix and cannot advance beyond it. Once A commits B may allocate42 and commit; subsequent paged pulls eventually deliver41 and42, including when page size is1. Repeat with A rolled back: no late41 is committed by A, and B may use the next transactional counter value. As a negative-control explanation, the original "B commits42 before A commits41" schedule demonstrates the naive-sequence bug; this protocol deliberately prevents that schedule rather than relying on SELECT bounds to repair it.

## Migration exercise

Create a baseline schema migration and one additive field migration with an explicit version ledger. Verify forward migration preserves synthetic IDs/revisions/receipts and that a failed migration is atomic where PostgreSQL supports transactional DDL. Revert only disposable synthetic databases after preserving evidence. Do not change Room schemas/backups or run these migrations against Ember data.

## Acceptance experiments the user implements

| Scenario | Required observation |
| --- | --- |
| Duplicate upload / lost acknowledgement | Retry identical operation after dropping the response: one record update, one change event, same receipt/revision. Different payload with reused operation ID is rejected. |
| Commit-order inversion | Pause A after earlier allocation; B must block on the same-owner publication row until A ends. Pull during the pause cannot advance past uncommitted A; page size1 eventually delivers both committed changes. Repeat A rollback. No database test has been executed yet. |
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
