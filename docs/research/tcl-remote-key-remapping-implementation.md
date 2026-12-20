# TCL remote-key remapping: implementation contract

Status: research and design only. This document does not enable key remapping in a build.

## Scope

The first supported target is an international TCL Android TV / Google TV device. The rule must not run on TCL China firmware without Google Mobile Services, VIDAA, Roku TV, or another manufacturer's television. The current broad detector `TclGoogleTv.applies` is a Google TV warning predicate, not sufficient authorization for changing remote keys.

## Confirmed behavior in the pinned launcher

The Clean Your TV submodule is pinned to `Gathin23/cleanyourtv` commit `b06ab21105c49900cb1ed76b24414dba1e21d0db`. Inspection of that exact source confirms:

- `HomeKeyService` reads `settings_key_keycodes` and `app_keys`.
- Its `onKeyEvent` path handles the Settings key and then dispatches `app_keys` through `RemoteKeys.handle`.
- `HomeKeyService` calls `RemoteKeys.applyKeyFilter(this, config.keyFilter)`; therefore the config's key-filter setting determines whether key filtering is active.
- `InputKeyService` also reads `app_keys`, but is a separate service and is not required for these mappings when `HomeKeyService` is used.
- `HomeKeyService` is already declared in the pinned launcher's Android manifest.

This is source-level confirmation that no extra helper APK or new launcher service is inherently required. It does not confirm that Clean Your TV currently enables this service for TCL, nor does it validate any particular remote's key codes.

## Confirmed launcher configuration semantics

- `settings_key_keycodes` is read by `HomeKeyService`; a matching press opens Android Settings (or the configured quick panel).
- `app_keys` is read by both `HomeKeyService` and `InputKeyService`. An explicit mapping is checked before the built-in `KEYCODE_TV` / `KEYCODE_TV_INPUT` input-switcher behavior.
- A target `guide:<package>` opens the Android TV programs directory in that app. A plain package target launches the app. These are different actions and must not be conflated.
- A scancode mapping takes precedence over a keycode mapping.
- `HomeKeyService` handles Settings and `app_keys` itself. A second key-filtering service is not inherently required for those two mappings.

## Key identification policy

### TV / Guide

Vendor keycode 4001 is documented on several TCL G08/G09/G10 remotes, but it is not a universal TCL constant. It may be used only when the device profile or an explicitly verified remote variant identifies that key. The target must be selected from installed, enabled packages; `com.tcl.tv` is preferred when present. Whether to launch the app or open its program guide must be explicit in the mapping.

Keycode 4020 is a separate TCL Channel / quick-menu key on some remotes. It must not be treated as a synonym for the TV key.

### Settings

Keycode 83 is documented on several remotes, while at least one TCL variant uses 4077. Never add 83 globally based only on the TCL brand. Use an exact model/remote profile or a user-confirmed mapping. Scancodes are preferable when the profile has a verified scancode.

## Accessibility and rollback requirements

The mapping requires a key-filtering accessibility service. The existing `HomeHelper` is not a substitute: its config deliberately sets `key_filter=false`, and it is a separate Home-redirection feature. Although its low-level accessibility operations exist, its watchdog/rollback behavior is specifically tied to its Home-redirection check (including a Home press); it must not be reused unchanged for remote-key remapping.

Before binding a service:

1. Read `enabled_accessibility_services` and `accessibility_enabled`.
2. Append only the required launcher's service using compare-and-set; preserve every unrelated service and its order.
3. Do not switch accessibility on if doing so would also bind unrelated services that were previously listed while accessibility was off.
4. Record the exact prior values and provide a guarded rollback / explicit disable path.
5. Never overwrite user-defined `settings_key_keycodes` or `app_keys`; merge only when there is no conflicting key, otherwise refuse and explain the conflict.

## Volume repeat is a release blocker

Some TCL firmware (including reported G08/G09 Android 12 devices) loses volume-key auto-repeat while any accessibility key-filter service is bound. This has also been observed with only `HomeKeyService` bound. `key_filter=false` avoids filtering but also disables remote remapping.

Therefore the first release must not silently enable filtering on every TCL. The planner needs an explicit compatibility allowlist backed by model/firmware tests, or a clear opt-in that warns that volume long-press may become one-step. A generic brand check is insufficient.

## Required automated tests before implementation is enabled

- International TCL Google TV with verified profile: exact key mappings are added without changing unrelated config.
- TCL China / no-GMS: no mapping and no accessibility operation.
- Non-TCL Google TV: no mapping.
- TCL Android TV without Google TV launcher: no mapping until a separate, verified profile exists.
- No installed/enabled TCL Live TV package: no TV mapping.
- Existing conflicting key mapping: planner refuses rather than replacing it.
- Existing unrelated accessibility service(s): preserved byte-for-byte and in order.
- Accessibility disabled with unrelated service listed: planner refuses to turn it on.
- Undo/disable: removes only our service and restores only values owned by this feature.
- Volume-repeat-affected model/firmware: feature remains off unless the user explicitly accepts the limitation or a tested workaround exists.

## Implementation sequence

1. Add a dedicated TCL key-remap planner feature, separate from `HomeHelper`.
2. Add model/profile-specific key definitions; do not infer Settings keycodes from brand alone.
3. Merge launcher config with conflict detection and preserve unknown/user keys.
4. Add compare-and-set accessibility activation and rollback.
5. Add property tests for accessibility preservation and config merge.
6. Keep the feature unavailable in production until the compatibility matrix is populated and physical tests confirm Settings, TV/Guide, volume repeat, reboot persistence, and disable/undo behavior.

## Phase-one merge hardening

The pure config merge now also refuses to assign any of the launcher's navigation keycodes (Back, D-pad directions, centre/Enter, or Menu) to either Settings or Live TV. It also rejects existing numeric app-key/scancode entries outside the bundled launcher's one-to-six-digit parser range rather than treating an ignored mapping as a safe non-conflict. These checks are covered by unit tests and do not activate any service.

## Re-check of the volume-repeat workaround

The pinned launcher includes `consume_volume_keys` and a `VolumeKeys` repeat timer, but this does not repair the G08/G09 Android 12 issue. The upstream device report `docs/devices/tcl-55p71b-g09-key-repeat.md` documents that the TV window policy handles and consumes Volume Up/Down inside Android's accessibility keyboard interceptor before an accessibility service or InputDispatcher repeat state receives the event. It also records a TCL G08 test where `consume_volume_keys=true` did not restore held-volume repeat. Thus `consume_volume_keys` must not be presented as a solution or enabled automatically for this feature.

For those affected builds, the volume-repeat trade-off remains real unless a separately measured firmware-level workaround is found. The key-remapping implementation must keep this limitation visible and user-controlled.


## Source audit: accessibility operations are not a ready-made TCL flow

The fork already contains typed `Op.AccessibilityAdd` and `Op.AccessibilityRemove` operations, rendered as compare-and-set updates to `enabled_accessibility_services`. Their source comments and current planner usage place them under RFC-HELPER-1. The HomeHelper flow couples them to a Home-specific watchdog, a Home press, and a foreground-home check. Those checks do not establish that the Settings and TV keys were remapped correctly, so copying the HomeHelper flow would be unsafe and functionally wrong.

Implementation must add a separate TCL lifecycle around the typed list-preserving operations (after confirming their build availability): prepare and verify launcher config first; verify the installed launcher identity; append only HomeKeyService; never switch accessibility on when doing so would bind unrelated services; and add explicit disable/undo that removes only this service. If activation or verification fails, roll back only feature-owned state. Do not turn accessibility off while another service remains in the list. This is still blocked on exact model/remote profiles and physical volume-repeat validation.


## Dedicated TCL lifecycle: transaction contract

This section defines the planner contract before any production implementation. It deliberately does not reuse the HomeHelper guarded section or watchdog.

### State that must be captured

The planner must snapshot these values before creating a plan:

- the exact raw value of `enabled_accessibility_services` (including whether the setting was absent, empty, or the literal string `null`);
- the exact raw value of `accessibility_enabled`;
- whether the exact `HomeKeyService` component is already present in the service list;
- whether the launcher package is installed, enabled, and matches the expected signer/version;
- the current launcher overlay and the exact pre-merge `settings_key_keycodes` / `app_keys` values;
- the verified model + remote profile identifier and its evidence revision.

A missing or malformed accessibility-list value is not equivalent to an empty list. If the list cannot be parsed without loss, refuse.

### Enable transaction

The planner should emit a single ordered, rollback-capable feature group:

1. Revalidate the model/remote profile, platform exclusion rules, package state, signer, and selected Live TV package against the plan snapshot. Unknown or changed facts refuse.
2. Produce the merged launcher config using the pure phase-one merge. Reject any key collision. Persist the config using the existing config transport and verify the resulting overlay is the exact expected merged document before changing accessibility state.
3. If the service is not already listed, append only the exact component using a compare-and-set operation whose expected value is the captured raw list. Never replace, sort, normalize, or deduplicate other entries.
4. If accessibility was already enabled, leave it enabled. If it was off or absent, enable it only when the captured list had no unrelated entries. If unrelated entries exist, refuse before making any change: enabling accessibility would activate those services too.
5. Re-read the service list and accessibility flag. Success requires our exact component to be listed and accessibility to be enabled. Do not infer success from the shell command's exit code alone.
6. Persist feature ownership in the existing journal: whether this feature added the component, whether it changed the global accessibility flag, and the exact prior values. A pre-existing component is never considered feature-owned.

If step 3 or later fails, rollback only writes whose current value still equals the value written by this transaction. Remove our component only if this transaction added it. Restore the accessibility flag only if this transaction changed it, the service list is now empty, and no unrelated service has appeared. Restore the previous config only if the current config still equals the transaction's merged config; if another writer changed it, stop and report a conflict rather than overwrite newer user data.

### Disable / undo transaction

1. Read the current service list and remove only the exact HomeKeyService component with compare-and-set. Preserve all other entries byte-for-byte and in order.
2. Do not remove the service if it was present before this feature was enabled (it is not feature-owned).
3. Turn accessibility off only if the journal proves this feature changed it from off to on, the current flag is still on, and the post-removal service list is empty. If any other service remains, leave accessibility on.
4. Restore the prior key mappings only when the current mappings still equal the values written by this feature. If the user or another app has edited the mappings since activation, preserve the current document and report that manual reconciliation is needed.
5. Clear the feature-owned journal only after the disable transaction has been verified. Repeated disable must be idempotent.

### Required failure-injection tests

The planner and executor tests must cover failure after every write boundary, not just the happy path:

- config write fails before service-list change;
- service-list compare-and-set loses a race;
- accessibility enable fails after our component was appended;
- verification finds the component missing or the flag still off;
- a third-party service is added between activation and rollback;
- the user edits launcher config between activation and disable;
- the component was already listed before activation;
- accessibility was already enabled before activation;
- accessibility was off but another service was already listed;
- repeated enable/disable and process restart between any two steps.

The executor must use the same compare-and-set semantics for rollback as for forward writes. A rollback is not permission to restore a stale whole-list snapshot over a concurrent user change.

### Explicit non-goals

- No automatic enabling for all TCL devices.
- No inference of keycodes from brand, marketing family, or Android version alone.
- No enabling of the separate `InputKeyService` unless a future verified profile proves it is needed.
- No automatic `consume_volume_keys` workaround.
- No silent change to the user's global accessibility state when unrelated services are listed.

## Audit: what the existing accessibility operations actually guarantee

The implementation audit confirms that the typed operations are usable building blocks, but not a complete transaction:

- `Op.AccessibilityAdd(expected, component)` renders a TV-side read/compare/write. It appends only when the raw list still equals the expected value; otherwise it exits with the list-changed error. Its verifier checks the exact resulting list.
- `Op.AccessibilityRemove(expected, component)` uses the same compare-and-set pattern when `expected` is non-null. The phone computes the exact list with only our component removed; all other entries and their order remain unchanged.
- `Op.AccessibilityRemove(null, component)` and the inverse generated for `AccessibilityAdd` use a TV-side dynamic removal. This is suitable for the existing HomeHelper undo path, but it is not the strict expected-value CAS required for a new TCL transaction. A TCL disable/rollback must use a fresh list read and an explicit expected-value removal, or introduce a stronger typed operation if the read/write race cannot be closed.
- The existing renderer's `SettingsPut` is a plain settings write followed by a read-back verifier. It has no expected-old-value compare-and-set. Therefore it must not be described as transaction-safe for changing `accessibility_enabled` under concurrent user or third-party changes.
- The planner's HomeHelper gate is currently hard-coded to the Haier MatrixTV EE profile. The low-level service-list operations are not TCL-authorized, and the HomeHelper watchdog/rollback includes Home-specific actions. Neither that gate nor that flow can be repurposed as implicit TCL support.

### Consequence for the TCL implementation

Do not start a TCL planner by simply copying `helper()` / `helperOut()`. The existing add operation can be reused only after a TCL-specific profile and transaction are authorized. The strict rollback contract still needs a way to conditionally restore the global accessibility flag, and the config transport needs an ownership-aware compare-before-restore rule. If those guarantees cannot be expressed with current typed operations, add narrowly scoped typed operations with renderer, verifier, inverse, executor and property-test coverage; do not smuggle the behavior through `RawShell` or generic settings writes.

The current codebase therefore supports a safe config merge and has reusable service-list primitives, but it does not yet provide the complete TCL activation/disable transaction. No production behavior is enabled by this audit.

## Audit: launcher overlay writes are not conditional updates

The existing `FileOverlayTransport.writePlanSteps` emits `PushAsset(config, CONFIG, ...)`, then restarts the launcher. The renderer verifies the resulting SHA-256, but the operation does not compare the file's current digest with the digest observed when the plan was created. It also does not retain the previous config bytes as a rollback asset when the file already existed: the generic inverse for a push removes only a file that was absent before the push.

Consequently, the existing theme transport cannot implement the transaction above by itself. A TCL feature must not claim that it can restore a prior user config merely because it has the prior parsed document in the phone snapshot. Before activation is implemented, the design needs one of these explicit mechanisms:

- a typed overlay compare-and-set operation that checks the expected current digest on the TV before replacing the config, plus a verified backup blob for rollback; or
- a transaction-specific backup-and-write protocol that first reads and stores the exact current bytes, verifies the expected digest again at write time, and restores only while the current digest still equals the feature's written digest.

The operation, backup identity and expected/written digests must survive process death in the journal. If the launcher config changes concurrently, activation or disable must stop with a conflict; it must never push a stale whole-document snapshot over the newer file. The ordinary theme path remains unchanged.

## Pure accessibility policy prototype (not wired into plans)

A planner-local, side-effect-free `TclAccessibilityPolicy` now models the preconditions for a future HomeKeyService activation. It preserves a readable existing service list, refuses malformed/full lists, refuses to turn global accessibility on when any unrelated service is listed, refuses an already-listed-but-globally-off state rather than silently changing it, and treats unknown global-setting values as unsafe. The policy returns the exact expected and resulting service-list strings for a future CAS operation.

Nine unit tests cover empty/off, empty/on, preserving another reader, unsafe global enablement, already-listed states, malformed/full lists, unknown setting values and full component names. This is deliberately not connected to `DefaultPlanner`, creates no `Op`, writes no settings and changes no production behavior. It also intentionally has no global accessibility-off rollback: the current `SettingsPut` operation cannot conditionally restore that global flag.

The policy prototype now also models ownership-aware service-list rollback. It produces a compare-and-set removal only when the transaction demonstrably appended the service to the exact prior list and the TV still has the exact list written by that transaction. If the user or another app has changed the list, it returns a conflict instead of overwriting the newer value; if the service was already present before activation, it returns `NotOwned` and will not remove it. Four more unit tests cover these cases. This still does not switch the global accessibility flag off and is not wired into execution.


## Pure overlay ownership policy prototype (not wired into plans)

A second planner-local policy, `TclOverlayPolicy`, now models the digest ownership rules for a future TCL config transaction:

- Activation is allowed only when the live digest still equals the digest observed by the plan. The decision records both the expected current digest and the digest the transaction intends to write.
- An absent file is represented explicitly by a null prior digest; it is not confused with an empty file.
- Rollback is allowed only when the live digest still equals the digest written by this transaction. It then requests restoration of the recorded prior digest, or removal when the prior file was absent.
- A missing written digest means the transaction cannot prove ownership; a concurrent edit or malformed digest is a conflict, not permission to overwrite.

Nine JVM tests cover matching and stale activation snapshots, initially absent config, idempotency, malformed digests, restoring an existing file, removing a transaction-created file, concurrent edits and missing ownership data.

This is a pure policy prototype only. A digest is not a backup: before production use, the engine must persist the exact prior bytes (or a durable content-addressed backup reference) and the operation journal must bind that backup to the expected prior and written digests. The TV-side write must compare the live digest immediately before replacement and verify the resulting digest. The current `PushAsset` renderer does not implement that compare-and-set protocol, and the current generic inverse does not restore an existing file.

### Additional executor audit: generic settings undo is not a conditional restore

The engine records a prior settings value and performs a staleness check before remaining plan steps, but the generic inverse for `SettingsPut` is another ordinary `SettingsPut`. Its renderer writes the prior value and verifies the read-back; it does not compare the live value with the value this transaction wrote. Therefore the existing inverse cannot safely restore `accessibility_enabled` after a concurrent user or service change. The TCL transaction needs a narrowly typed conditional setting operation with durable expected/written/prior values, conflict reporting and crash-recovery semantics. It must not use a plain `SettingsPut(..., "0")` as a cleanup shortcut.

The overlay and global-setting policies in this document remain disconnected from production plans. They do not activate accessibility, alter `config.json`, or enable TCL remapping.

## Concurrency correction: existing shell guards are not atomic CAS

The previous audit used the phrase compare-and-set for the existing accessibility list templates. The precise guarantee is weaker: the TV-side shell line reads the setting, compares it with the expected string, then performs a separate Settings write. That prevents overwriting a change already visible at the time of the read, but it cannot prevent another writer from changing the value between the comparison and the write. Read-back verification may detect a mismatch after the fact; it cannot guarantee that an overwritten concurrent update is recoverable.

Likewise, a config digest check followed by a normal file replacement is not an atomic compare-and-swap against writers that do not honor a shared lock. Atomic rename only guarantees that readers do not observe a partially written file.

Therefore the existing `AccessibilityAdd` / `AccessibilityRemove` and `PushAsset` operations are not sufficient to satisfy a strict no-lost-update contract for TCL. Do not connect the prototype policies to a production plan yet. A future implementation must obtain a genuinely supported transaction boundary, or move service enablement to an explicit user action in Android Accessibility settings and avoid claiming automatic race-free mutation. It must not silently switch the global accessibility flag.


## Revised accessibility prototype boundary

The initial pure policy prototype modeled the list that a future automatic append would produce. After auditing the actual shell template, that activation path was tightened: `TclAccessibilityPolicy.enable` now accepts only an already-listed `HomeKeyService` with global accessibility already enabled. If the service is absent, it refuses with `MANUAL_ACCESSIBILITY_REQUIRED`; it never asks the planner to append the service or switch the global flag on. The user must enable the service in Android Accessibility settings.

The ownership-aware rollback arithmetic is retained only as a pure research model. It must not be executed against Settings until a platform-supported transaction boundary eliminates the check-then-write race. This supersedes the earlier description of the prototype as a candidate for an automatic service-list append.


## Typed operation proposal and concurrency boundary (design only)

The operation vocabulary in `:core:model` and `:core:ops` is explicitly frozen. The source comments require a one-paragraph RFC and Fable sign-off before changing it. No new `Op` has been added by this branch. The following is the proposed narrow extension, not an implementation commitment:

1. **Conditional secure-setting write.** A typed operation restricted to `SettingKey.ACCESSIBILITY_ENABLED` carries an expected old value and a replacement value. Its renderer must read the secure setting, refuse on mismatch, write the replacement, and read it back. The journal must retain expected, written and prior values. Undo must use the same operation in reverse (expected = the value written by this run; replacement = the prior value), never a plain `SettingsPut`.
2. **Conditional overlay replacement.** A typed operation carries the config path, expected current digest (including an explicit absent-file state), the proposed blob/digest, and a durable backup reference for the exact prior bytes. It stages the proposed bytes before touching the live file, checks the live digest immediately before replacement, writes via the selected route, and verifies the written digest. Undo checks that the live digest still equals this run's written digest before restoring the backup or removing a newly-created file.
3. **Write-ahead ownership.** The journal must record enough information before the TV-side mutation to recover after process death: old state, intended new state, backup identity and operation phase. A backup must be content-addressed, durable and retained until a terminal journal record; a digest alone cannot restore bytes.
4. **Conflict semantics.** A mismatch before a write is a conflict and must stop activation. A mismatch during undo must preserve the newer TV state and report that rollback was blocked; it must not retry with a stale snapshot. A process restart must resume or reconcile the same transaction, not construct a fresh inverse from incomplete state.

### Important limitation: shell-level compare is not a true atomic CAS

Android's shell settings commands and the launcher's current ThemeProvider interface do not expose a transactional compare-and-swap primitive. A single typed shell invocation can reduce the race window by performing read, compare, write and read-back in one process, but another privileged writer can still race between compare and write. The same limitation applies to a file digest check followed by a provider write. Therefore the proposed operations can provide guarded, conflict-aware best-effort semantics, not a mathematical guarantee against every concurrent writer.

Production activation must not be described as fully atomic unless a TV-side provider/agent API with real serialization or CAS is introduced and verified. If that cannot be provided, the feature must either remain opt-in with a clearly stated concurrency limitation and conservative recovery, or remain unimplemented. This is especially important for global accessibility state, which affects every accessibility service, not just this launcher.

### Existing journal and recovery implications

The write-ahead journal forces each record to disk before append returns, and each `Begin` stores the operation plus `Prior`. The theme planner does populate `Prior.overlay` with `snapshot.launcherOverlay` bytes for the config push when the existing overlay is available; `OpJson.encodePrior` serializes those bytes as Base64, and the plan codec/journal preserve them. This is a usable exact-byte backup source for that path, but it does not yet provide ownership-aware restore: the generic inverse for `PushAsset` still does not restore an existing file. The future typed operation must bind the retained bytes to the expected prior digest and the digest written by this transaction, and recovery must reconcile a TV write that succeeded before the phone crashed prior to `Done`.

No planner wiring, operation vocabulary change, or TV-side write has been made as part of this design note.


## Pure global accessibility ownership policy prototype (not wired into plans)

A third planner-local policy, `TclAccessibilitySettingPolicy`, now describes when a future transaction may restore the global `accessibility_enabled` value:

- It restores only when the transaction recorded that it wrote `1`, the prior value was explicitly `0` or unset, and the current value is still `1`.
- It never turns off accessibility that was already on before activation.
- It leaves accessibility enabled if any valid accessibility service remains in the service list after our service is removed.
- Unknown values, malformed service lists and a changed global value are conflicts.

Seven JVM tests cover explicit-off restoration, restoring an unset prior value, pre-existing enabled state, unrelated remaining services, user changes, malformed state and lack of transaction ownership.

This is a policy model, not an executor guarantee. Android's ordinary `settings get` followed by `settings put/delete` is not a provider-level atomic compare-and-set. A future typed operation can narrow the race by reading and validating immediately before writing, but must document the residual race unless the platform exposes a genuine atomic primitive. It must not be marketed as fully atomic merely because the operation is represented by one planner step.

### Combined rollback order

The eventual TCL disable/rollback sequence must be ownership-aware and ordered:

1. Re-read the current config digest and restore/remove `config.json` only if it still matches the transaction's written digest; use the durable exact-byte backup, not a reconstructed JSON document.
2. Re-read the accessibility service list and remove only our service with an expected-value guard; preserve all other entries and their order.
3. Re-read the global accessibility flag and service list. Restore the prior global flag only if this transaction changed it, the current flag still equals the written value, and no other enabled service remains.
4. Verify each resulting value and record conflicts without overwriting user changes.

A crash between any two steps must be recoverable from a durable transaction record. If the current state cannot prove ownership, leave it unchanged and report a conflict. All three policy objects are prototypes only; none is wired into the production planner or engine.


## Safety decision: TCL must not toggle the TV-wide accessibility switch

The initial policy prototypes considered automatic service-list and global-flag writes. Both are now deliberately rejected because the shell read/compare/write sequence is not atomic against Settings UI or other writers. The TCL policy accepts only an already-enabled HomeKeyService with the global accessibility flag already on. It never appends the service or writes `accessibility_enabled`.

Reason: the setting is TV-wide, not owned by this feature. Enabling it can activate services already present in the list, and disabling it during rollback can switch off a service the user enabled while the TCL feature was active. The current SettingsProvider command path has no atomic compare-and-set primitive, so a read/check/write/read sequence must not be presented as a concurrency-safe CAS. Leaving accessibility enabled after feature removal is also not a valid automatic rollback policy.

Consequences:

- If HomeKeyService is not already enabled in Android Accessibility settings, the TCL feature refuses activation and leaves all settings unchanged. The user must enable the launcher's service manually.
- If the service is already listed and global accessibility is on, the policy recognizes that active state without writing anything.
- The pure rollback ownership model is research/test code only; no automatic removal is performed until a platform-supported transaction boundary exists.
- The app never toggles the global accessibility switch, avoiding collateral activation or deactivation of unrelated services.

## Existing overlay backup data and required typed operation boundary

The planner already places the exact `snapshot.launcherOverlay` bytes in `Prior.overlay` for the config push when the overlay existed. `OpJson.encodePrior` serializes those bytes as Base64, and both plan persistence and the write-ahead journal retain the prior. This is a usable backup source; it does not by itself provide safe restoration.

A future overlay operation still needs to:
1. Carry the expected current digest (or expected absence) and the proposed digest.
2. On the TV, refuse if the live digest differs from the plan's expected digest.
3. Write the proposed bytes and verify the resulting digest.
4. On rollback, restore the exact `Prior.overlay` bytes only if the live digest still equals the digest written by this transaction; if the prior file was absent, remove it only under that same ownership check.
5. Persist enough operation data in the journal to recover safely after process death. A torn/incomplete transaction must stop on conflict rather than guess.

The existing `Prior.overlay` byte array is already journaled with the step's Begin record, so a separate backup file is not necessarily required for the initial implementation. The operation must nevertheless retain the expected and written digests so the bytes cannot be restored over a later user edit.

## Frozen-interface gate for production operations

`core/model/.../model/Ops.kt` and `core/model/.../model/Model.kt` explicitly declare their vocabulary and value types frozen. New overlay or conditional-setting verbs cannot be added as casual implementation details: they require a short RFC and Fable sign-off, then coordinated updates to the model vocabulary, renderer, JSON codec, plan codec, executor, recovery/undo logic, and golden/property tests.

For the global accessibility switch, the safer TCL design above avoids needing a new conditional-setting verb at all. The overlay still needs a narrowly typed ownership-aware write/restore operation; this must not be smuggled through `RawShell` or change the ordinary theme transport.


The final policy is stricter than merely requiring the global switch to be on: the app does not append the service component either. Android's service-list read/compare/write is not atomic against Settings UI or other writers, so the app currently accepts only the already-active state. Otherwise it refuses and asks for manual enablement of the launcher's HomeKeyService in the TV's Accessibility settings. The service-list rollback function remains a pure ownership model for tests/research; it is not an executable operation.
