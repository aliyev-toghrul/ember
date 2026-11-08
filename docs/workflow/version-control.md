# Source control and recovery

`main` is the reviewed integration branch. Use `feature/<brief>` or `infra/<task>` branches. Never force-push shared history. Commit source, schemas, tests and documentation; exclude SDK/tooling, signing keys, private exports, local DBs and build output. The pre-Git archive is local under `.tooling/workflow-2026-11-08/`.

For concurrent agents, give each a distinct branch/worktree outside the main checkout:

```bash
git worktree add ../ember-worktrees/feature-example -b feature/example main
```

Then run `./scripts/ember-setup --sdk /home/jowker/Projects/ember/.tooling/android-sdk` in that worktree. local.properties or an SDK symlink alone is insufficient: setup also prepares checkout-local AVD/config. Never copy user databases, AVD/token/profile state or signing keys. See [the full setup path](visual-development.md). Share caches carefully and serialize heavy builds on this host. Each agent owns its worktree; integration is a reviewed merge into main. Inspect `git status --short` and `git diff` before switching or merging. Do not remove a dirty worktree.

Recover with `git log`, `git reflog` and `git switch -c recovery/<name> <commit>`; use `git revert <commit>` to reverse a published change. Export app data separately: Git does not back up the phone. Tag only a verified release, after its APK version, migration/backup tests and same-signer update proof have been recorded. No historical feature tag is created by this infrastructure task.

CI runs tests, lint and debug assembly with read-only repository permissions. Actions are pinned to upstream release commits; evidence of selected action.yml/node versions is in local workflow logs. Debug APK artifacts expire after3days. CI creates its own disposable debug signing key; it never uploads or receives the installed app's private key. A CI APK can have a different certificate and fail to update the local app. Use the separately verified locally signed APK for in-place phone updates.
