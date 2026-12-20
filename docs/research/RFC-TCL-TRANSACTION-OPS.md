# RFC: transaction-safe TCL accessibility and launcher config changes

- Status: proposed; not implemented
- Scope: Clean Your TV planner, operation model, executor journal and bundled launcher's ThemeProvider
- Related: RFC-TCL-REMOTE-KEYS.md and tcl-remote-key-remapping-implementation.md

## Problem

The TCL key-remapping prototype now has pure merge and ownership policies, but the current operation vocabulary cannot safely apply and undo the complete change.

Two existing operations are insufficient:

1. SettingsPut writes a value and verifies it afterwards. Its inverse is another unconditional SettingsPut; it can overwrite a later user or third-party change to accessibility_enabled.
2. PushAsset writes the launcher config and verifies the resulting digest. Its inverse removes the file only when it was absent before the push. It cannot restore an existing config and does not check the live digest before replacement.

The planner already captures the exact launcher config bytes in Snapshot.launcherOverlay, and the look step records those bytes in Prior.overlay. PlanStore and the write-ahead journal serialize Prior.overlay. This is a useful source for a durable backup, but it is not by itself a guarded write or restore operation.

## Proposed operation contracts

### Conditional global setting change

Introduce a narrowly scoped typed operation for the one approved use case: changing SettingsNs.SECURE/accessibility_enabled.

The operation must carry:
- the expected current value (including a distinct representation for unset);
- the replacement value;
- the value written by this transaction, for ownership-aware rollback.

Requirements:
- The TV-side primitive must perform a genuinely conditional update, not a phone-side read followed by an unconditional write.
- It must report whether exactly one row/value was changed; zero means conflict and more than one is a hard failure.
- The executor must read back and verify the replacement.
- Rollback must conditionally restore the prior value only while the live value still equals the transaction's written value.
- Unknown/unset states must be represented explicitly; no coercion of unknown to 0.
- If a supported atomic conditional primitive cannot be demonstrated across supported Android TV versions, do not automate the global accessibility toggle. Keep activation manual and read-only verification only.

A shell sequence of settings get followed by settings put is explicitly not an acceptable compare-and-set: it has a race window.

### Conditional launcher config replacement

Introduce a typed launcher-overlay transaction, not a generic PushAsset variant with hidden semantics.

It must carry:
- destination and route;
- expected prior digest, with absence distinct from an empty file;
- replacement blob and digest;
- durable reference to exact prior bytes when a file existed.

Forward write:
1. Re-read the live config digest at the TV-side write boundary.
2. Refuse if it differs from the planned prior digest.
3. Replace the config using a supported atomic provider/file operation.
4. Read it back and verify the replacement digest.

Rollback:
1. Re-read the live digest.
2. Restore the exact prior bytes only if the live digest still equals the digest written by this transaction.
3. If the file was absent before, remove it only under the same ownership check.
4. If the digest differs, stop with a conflict and preserve the user's newer file.

The backup bytes or content-addressed backup reference, expected digest, written digest and operation identity must survive process death. A digest alone is not a backup.

### ThemeProvider boundary

The current ThemeProvider write/read interface has no conditional replace contract. Before implementing the overlay operation, audit the pinned launcher provider and determine whether it can expose a provider-side compare-and-replace call. If it cannot, propose a small versioned provider API in a separate launcher RFC and update the bundled launcher only after the required sign-off. Do not emulate compare-and-set with separate phone-side probe and write calls.

## Executor and recovery requirements

- The operation is journaled before any TV-side mutation.
- A lost connection after mutation but before verification is an in-doubt state; resume must inspect the live state and determine whether the write happened, rather than blindly replaying.
- Undo must use the transaction's recorded ownership values and exact backup bytes.
- A concurrent edit is a conflict, never an invitation to restore a stale snapshot.
- All new operation variants require renderer, verifier, plan serialization, journal serialization, inverse/recovery, staleness and property/crash-matrix tests.
- Existing theme operations and ordinary SettingsPut behavior remain unchanged.

## Required tests

- Expected setting matches and conditional update succeeds.
- Setting changed by the user before the operation: no write.
- Setting changed after activation: rollback refuses to overwrite it.
- Config absent before activation: create, then ownership-checked removal.
- Existing config: exact bytes restored after a successful activation/disable.
- Config changed between planning and write: activation refuses.
- Config changed after activation: rollback refuses.
- Connection loss before write, after write/before verify, and during rollback.
- Process death after every journal boundary and resume without stale overwrite.
- Backup bytes survive plan persistence and journal recovery.
- ThemeProvider and shell/SYNC routes fail closed when conditional semantics are unavailable.

## Non-goals

- No automatic TCL activation in this RFC.
- No brand-wide keycode inference or broad TCL allowlist.
- No changes to the ordinary theme path.
- No helper APK.
- No RawShell escape hatch.
- No automatic global accessibility toggle if an atomic conditional primitive is unavailable.

## Approval gate

This proposal changes the frozen core:model operation vocabulary and may require a bundled launcher provider API change. Fable sign-off is required before changing those interfaces or wiring any operation into production plans. Until then, the current TCL work remains pure policy, config merge and tests only.


## Pinned ThemeProvider source audit

The pinned launcher revision b06ab21105c49900cb1ed76b24414dba1e21d0db was inspected at launcher/app/src/main/java/com/gathin/tvhome/ThemeProvider.java.

The current provider:
- resolves only paths allowed by ThemeFiles;
- requires WRITE_SECURE_SETTINGS;
- opens a write descriptor directly on the destination with CREATE and TRUNCATE;
- exposes no conditional compare-and-replace method (call is not overridden; update returns zero);
- deletes the destination directly.

This confirms that the current provider API cannot safely implement the proposed transaction. A provider-side API change is required for the THEME_PROVIDER route. A viable design to evaluate is a staged write: accept an expected prior digest, write into a sibling temporary file, verify the staged digest, re-check the live destination digest immediately before commit, and atomically rename the staged file into place. Rollback would use the same guarded staged-commit path with the recorded prior bytes. The exact Android API and atomic-rename behavior must be verified on supported filesystems and tested on Android TV firmware; this paragraph is a design candidate, not an implementation claim.


## Pinned ThemeProvider source audit

The bundled launcher pin `b06ab21105c49900cb1ed76b24414dba1e21d0db` was inspected directly at `launcher/app/src/main/java/com/gathin/tvhome/ThemeProvider.java`.

The current provider does **not** expose a conditional replace operation:

- `openFile(uri, mode)` opens the target with `MODE_CREATE | MODE_TRUNCATE` whenever the mode contains `w`; it truncates the existing file before the caller writes replacement bytes.
- `delete(...)` deletes the target (or a whole wallpaper collection); it does not compare a digest or transaction identity.
- `insert(...)` returns null and `update(...)` returns 0.
- There is no provider-side digest check, temporary-file staging, atomic rename, compare-and-replace method, or transaction token.

Therefore the existing `content write` path cannot be upgraded into a safe replace merely by adding a phone-side preflight hash. It would still be a separate read followed by a truncating write.

### Candidate provider API for a separately approved launcher change

If the product later chooses automatic config replacement, a launcher-side API could expose one narrow `call` method for `config.json` only, for example `replaceConfigIfDigest`, with:
- expected digest or an explicit `ABSENT` sentinel;
- replacement bytes supplied through a bounded file descriptor / staged content URI;
- a transaction token for idempotent retry and recovery;
- a result distinguishing `APPLIED`, `ALREADY_APPLIED`, `CONFLICT`, and hard I/O failure.

The provider would need to validate the caller permission and allowed path, hash the current file, write replacement bytes to a same-directory temporary file, fsync, atomically rename, and verify the resulting digest before returning. Rollback would use the same primitive with the transaction's recorded written digest as the expected current digest and the durable prior bytes as the replacement (or an explicit delete-if-digest-matches for an originally absent file).

This is only a candidate contract, not an implementation recommendation yet. Before relying on it, the launcher audit must prove that every relevant writer to the config path is forced through the provider or otherwise excluded by file ownership/permissions; a provider-local lock cannot serialize an unrelated process that can directly modify the file. The API also needs crash tests around temporary-file creation, fsync, rename and result delivery. Until those guarantees are demonstrated and the launcher interface receives its own sign-off, the TCL config path must remain non-mutating.

Source inspected: the exact pinned file above, not current upstream main.
