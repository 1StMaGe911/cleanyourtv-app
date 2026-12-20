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

## Accessibility activation policy

Remote remapping requires the launcher's key-filtering accessibility service, but the app does not own Android TV's global accessibility state or service list. The shell's settings read/compare/write sequence is not an atomic transaction against Settings UI or other writers.

The current policy is deliberately read-only:

- Accept only when the exact bundled `HomeKeyService` component is already listed and `accessibility_enabled` is explicitly `1`.
- If the service is absent, refuse and direct the user to enable it manually in Android Accessibility settings.
- If the setting is unset, malformed, contradictory or unknown, refuse without mutation.
- Never append/remove the service list and never write `accessibility_enabled`.
- Do not claim automatic rollback of accessibility state. Any pure list-ownership arithmetic retained in tests is research-only.

The separate HomeHelper is not a substitute: its config deliberately sets `key_filter=false`, and its watchdog/rollback is tied to Home redirection, not remote-key validation.

The config merge must still preserve user-defined `settings_key_keycodes`, `app_keys` and unknown fields. Conflicting mappings are rejected rather than overwritten.

## Volume repeat is a release blocker

Some TCL firmware (including reported G08/G09 Android 12 devices) loses volume-key auto-repeat while any accessibility key-filter service is bound. This has also been observed with only `HomeKeyService` bound. `key_filter=false` avoids filtering but also disables remote remapping.

Therefore the first release must not silently enable filtering on every TCL. The planner needs an explicit compatibility allowlist backed by model/firmware tests, or a clear opt-in that warns that volume long-press may become one-step. A generic brand check is insufficient.

## Required automated tests before any production integration

- Verified international TCL profile: pure config merge adds only supplied keycodes and preserves unrelated config.
- TCL China / no-GMS, non-TCL Google TV and unknown models: no authorization.
- No installed/enabled TCL Live TV package: no TV mapping.
- Existing conflicting key mapping: merge refuses rather than replacing it.
- Navigation keys, malformed app-key syntax and unsupported keycode ranges are rejected.
- Already-enabled HomeKeyService with explicit global accessibility on: read-only policy accepts.
- Missing service, disabled accessibility, unset/unknown setting and malformed service list: policy refuses without mutation.
- Volume-repeat-affected model/firmware: feature remains unavailable unless the user explicitly accepts the limitation under a separately approved policy and physical evidence exists.
- Any future config transaction: exact prior bytes, stale-write refusal, ownership-checked restore, process-death recovery and concurrent-edit conflict tests must pass before production wiring.

No physical model/remote compatibility claim can be made from source inspection alone.

## Phase-one merge hardening

The pure config merge now also refuses to assign any of the launcher's navigation keycodes (Back, D-pad directions, centre/Enter, or Menu) to either Settings or Live TV. It also rejects existing numeric app-key/scancode entries outside the bundled launcher's one-to-six-digit parser range rather than treating an ignored mapping as a safe non-conflict. These checks are covered by unit tests and do not activate any service.

## Re-check of the volume-repeat workaround

The pinned launcher includes `consume_volume_keys` and a `VolumeKeys` repeat timer, but this does not repair the G08/G09 Android 12 issue. The upstream device report `docs/devices/tcl-55p71b-g09-key-repeat.md` documents that the TV window policy handles and consumes Volume Up/Down inside Android's accessibility keyboard interceptor before an accessibility service or InputDispatcher repeat state receives the event. It also records a TCL G08 test where `consume_volume_keys=true` did not restore held-volume repeat. Thus `consume_volume_keys` must not be presented as a solution or enabled automatically for this feature.

For those affected builds, the volume-repeat trade-off remains real unless a separately measured firmware-level workaround is found. The key-remapping implementation must keep this limitation visible and user-controlled.


## App-key merge audit: tap, hold and front are separate maps

A direct source audit of the pinned launcher's `RemoteKeys.java` found an important distinction in `app_keys`:

- Unprefixed entries populate the tap map.
- `hold:` entries populate a separate long-press map.
- `front:` entries populate a separate alternate-target map used when the mapped app is already in front.
- The launcher parses those maps independently. A hold or front target is allowed to differ from the tap target for the same keycode.
- Scancode entries use their own numeric namespace and must not be treated as keycodes.

The pure `TclRemoteKeyConfig` merge now mirrors that separation. A Settings key is rejected if any tap/hold/front keycode mapping already uses it. A TV key is rejected only when its existing tap target conflicts with the selected Live TV package; independent hold/front behavior is preserved. Conflicting duplicate targets inside one map and nested prefixes are rejected rather than silently interpreted.

This corrects the earlier prototype assumption that `hold:` and `front:` targets shared one conflict namespace with tap mappings. The merge remains pure and is not connected to production plans.

## Source audit: accessibility operations are not a ready-made TCL flow

The fork contains `Op.AccessibilityAdd` and `Op.AccessibilityRemove`, but these are shell-side read/compare/write sequences rather than atomic SettingsProvider transactions. The HomeHelper flow couples them to a Home-specific watchdog, a Home press and a foreground-home check. Those checks do not establish that Settings and TV keys were remapped correctly.

The TCL feature therefore does not reuse these operations. It accepts only a HomeKeyService that the user has already enabled manually. The existing list-ownership calculations are retained only as pure research/test code and are not executable rollback guarantees.

## TCL activation gate: read-only accessibility verification

Before a future TCL config operation is considered, the planner must:

1. Revalidate the exact verified model/remote profile, platform exclusions, launcher identity and selected Live TV package.
2. Read `enabled_accessibility_services` and `accessibility_enabled` without changing either value.
3. Accept only if the exact HomeKeyService component is already listed and the global flag is explicitly `1`.
4. Refuse on missing service, disabled/unknown global state, malformed service list, changed device facts or any ambiguous result. Tell the user that manual enablement in Android Accessibility settings is required.
5. Merge only the verified keycodes into the launcher config and reject any conflict. Config mutation remains blocked until the writer-closure and transaction boundary described below is implemented and approved.

There is no automatic accessibility enable, append, remove, disable or rollback step. A disable action must not silently edit the user's Android Accessibility settings.

## Audit: what the existing accessibility operations actually guarantee

The implementation audit confirms that the typed operations are usable building blocks, but not a complete transaction:

- `Op.AccessibilityAdd(expected, component)` renders a TV-side read/compare/write. It appends only when the raw list equals the expected value at the time of the read; another writer can still race before the write. Its verifier checks the exact resulting list.
- `Op.AccessibilityRemove(expected, component)` uses the same non-atomic read/compare/write pattern when `expected` is non-null. The phone computes the exact list with only our component removed; all other entries and their order remain unchanged.
- `Op.AccessibilityRemove(null, component)` and the inverse generated for `AccessibilityAdd` use a TV-side dynamic removal. This is suitable for the existing HomeHelper undo path, but it is not the strict expected-value CAS required for a new TCL transaction. This does not provide a safe TCL disable/rollback operation; the TCL feature does not execute it.
- The existing renderer's `SettingsPut` is a plain settings write followed by a read-back verifier. It has no expected-old-value compare-and-set. Therefore it must not be described as transaction-safe for changing `accessibility_enabled` under concurrent user or third-party changes.
- The planner's HomeHelper gate is currently hard-coded to the Haier MatrixTV EE profile. The low-level service-list operations are not TCL-authorized, and the HomeHelper watchdog/rollback includes Home-specific actions. Neither that gate nor that flow can be repurposed as implicit TCL support.

### Consequence for the TCL implementation

Do not copy `helper()` / `helperOut()` and do not call the existing accessibility list operations. The only permitted accessibility behavior is read-only recognition of an already-active HomeKeyService. No new conditional setting operation is proposed for this feature because the product policy is not to mutate the TV-wide accessibility flag.

The remaining production blocker is launcher config ownership: current `PushAsset` and its inverse cannot conditionally replace and restore an existing config file. The writer set also includes shell-side delete/copy paths outside ThemeProvider. A separate launcher-side design must establish one enforceable writer boundary before the app can safely write the mapping.

## Audit: launcher overlay writes are not conditional updates

The existing `FileOverlayTransport.writePlanSteps` emits `PushAsset(config, CONFIG, ...)` and verifies the resulting SHA-256, but it does not compare the live file digest at the TV-side write boundary. The generic inverse removes only a file that was absent before the push; it does not restore an existing file.

The planner does preserve exact `Snapshot.launcherOverlay` bytes in `Prior.overlay`, and PlanStore plus the write-ahead journal serialize those bytes. This is a useful exact backup source, but it does not make the current write or inverse ownership-safe.

The pinned launcher's current `ThemeProvider` truncates on write. In addition, `tools/theme.sh` and `tools/theme.ps1` delete the destination before attempting provider write and fall back to direct shell copy. Thus provider-local digest checking alone cannot close the writer set. The current external config path is not safe for a provider-only CAS.

A future config transaction requires a single enforceable writer boundary, exact prior bytes, expected and written digests, crash recovery, and a conflict result that preserves concurrent edits. The candidate internal-storage canonical file and migration approach are described in `RFC-TCL-TRANSACTION-OPS.md`. This remains design work only; ordinary theme behavior is unchanged.

## Pure accessibility policy prototype (not wired into plans)

The current `TclAccessibilityPolicy` is a refusal-first gate. It accepts only the already-active state (our HomeKeyService is listed and global accessibility is already on); otherwise it refuses. It does not create Ops, append the service, enable the global setting or change production behavior. The user must enable the service manually in TV settings before a future feature could use it.

The older service-list append/rollback calculations remain only as historical pure tests. They are not authorization to execute a SettingsProvider read/compare/write sequence: that sequence is not an atomic compare-and-set against Settings UI or third-party writers. The global accessibility switch is never changed by this TCL feature.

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

Therefore the existing `AccessibilityAdd` / `AccessibilityRemove` and `PushAsset` operations are not sufficient to satisfy a strict no-lost-update contract for TCL. The final accessibility policy is already decided: manual user enablement plus read-only verification; no automatic service-list or global-flag mutation. Config writing remains blocked until a genuinely enforceable writer boundary exists.


## Revised accessibility prototype boundary

The initial pure policy prototype modeled the list that a future automatic append would produce. After auditing the actual shell template, that activation path was tightened: `TclAccessibilityPolicy.enable` now accepts only an already-listed `HomeKeyService` with global accessibility already enabled. If the service is absent, it refuses with `MANUAL_ACCESSIBILITY_REQUIRED`; it never asks the planner to append the service or switch the global flag on. The user must enable the service in Android Accessibility settings.

The ownership-aware rollback arithmetic is retained only as a pure research model. It must not be executed against Settings until a platform-supported transaction boundary eliminates the check-then-write race. This supersedes the earlier description of the prototype as a candidate for an automatic service-list append.


## Typed overlay operation proposal and concurrency boundary (design only)

The operation vocabulary in `:core:model` and `:core:ops` is explicitly frozen. The source comments require a one-paragraph RFC and Fable sign-off before changing it. No new `Op` has been added by this branch.

The only operation still under consideration is a narrowly scoped conditional overlay replacement. It would carry the config path, expected current digest (including an explicit absent-file state), proposed blob/digest, and durable backup reference for the exact prior bytes. It must stage proposed bytes before touching the live file, use one enforceable TV-side writer boundary, verify the written digest, and restore only while the live digest still equals the digest written by this transaction.

The journal must record enough information before mutation to recover after process death: old state, intended new state, backup identity and operation phase. A backup must be durable and retained until a terminal journal record; a digest alone cannot restore bytes.

A mismatch before a write is a conflict and must stop activation. A mismatch during undo must preserve the newer TV state and report that rollback was blocked. A process restart must reconcile the same transaction, not construct a fresh inverse from incomplete state.

### Important limitation: shell-level compare is not a true atomic CAS

Android shell settings commands and the launcher's current ThemeProvider interface do not expose a transactional compare-and-swap primitive. A single typed shell invocation can reduce the race window by performing read, compare, write and read-back in one process, but another privileged writer can still race between compare and write. The same limitation applies to a file digest check followed by a provider write.

The current external config path has additional supported writers outside ThemeProvider: the shipped theme scripts delete the destination and fall back to direct shell copy. A provider-local lock cannot serialize those writers. The candidate internal-storage canonical file and migration approach are documented in `RFC-TCL-TRANSACTION-OPS.md`. Until one enforceable writer boundary is demonstrated, no production config write is authorized.

### Existing journal and recovery implications

The write-ahead journal forces each record to disk before append returns, and each `Begin` stores the operation plus `Prior`. The theme planner does populate `Prior.overlay` with `snapshot.launcherOverlay` bytes for the config push when the existing overlay is available; `OpJson.encodePrior` serializes those bytes as Base64, and the plan codec/journal preserve them. This is a usable exact-byte backup source for that path, but it does not yet provide ownership-aware restore: the generic inverse for `PushAsset` still does not restore an existing file. The future typed operation must bind the retained bytes to the expected prior digest and the digest written by this transaction, and recovery must reconcile a TV write that succeeded before the phone crashed prior to `Done`.

No planner wiring, operation vocabulary change, or TV-side write has been made as part of this design note.


## Global accessibility switch: no automatic mutation

A separate pure policy briefly modelled restoring the global accessibility flag. It has been removed because the product decision is stricter: this feature must never write that TV-wide setting. The flag is not feature-owned, and SettingsProvider does not expose a true atomic compare-and-set through the current shell command path.

### Combined rollback order

The eventual TCL disable/rollback sequence must be ownership-aware and ordered:

1. Re-read the current config digest and restore/remove `config.json` only if it still matches the transaction's written digest; use the durable exact-byte backup, not a reconstructed JSON document.
2. Re-read the accessibility service list and remove only our service with an expected-value guard; preserve all other entries and their order.
3. Verify the service-list result and config digest; never change the global accessibility flag.
4. Record conflicts without overwriting user changes.

A crash between any two steps must be recoverable from a durable transaction record. If the current state cannot prove ownership, leave it unchanged and report a conflict. The config digest policy and service-list ownership model are prototypes only; neither is wired into the production planner or engine.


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


## Snapshot backup availability: exact bytes exist, guarded restore does not

The planner audit found that the current snapshot path already pulls the launcher config as raw bytes into Snapshot.launcherOverlay. The look planner records those bytes in Prior.overlay when the launcher overlay is present, and both PlanStore and JournalJson serialize that field (Base64). This means a future transaction can reuse the existing captured bytes as its durable rollback source rather than inventing a second read path.

There is an important boundary: the ordinary theme operation still does not consume Prior.overlay during inverse generation. PushAsset's inverse only removes a file that was absent before the push; for a pre-existing file it returns no inverse. Capturing the backup therefore does not make the current write safe. The proposed transaction RFC defines the missing guarded write/restore contract and the required operation-model approval.


## Settings scancode precedence in the pinned HomeKeyService

A final source-order audit of the pinned launcher found that `HomeKeyService.onKeyEvent()` sends an event through `appScancodes` / `frontAppScancodes` / `holdAppScancodes` before it calls `isSettingsKey()`. The source comment describes scancode entries as more specific, and the actual order confirms that a matching `app_keys` scancode can consume the physical Settings button before Settings-key handling. This is a real collision surface even when the Settings keycode itself is correctly configured.

The phase-one pure merge now accepts the exact Settings scancodes compiled into the launcher build and rejects any matching direct, `hold:`, or `front:` scancode entry in `app_keys`. Unrelated scancodes remain preserved. The set must come from the exact launcher build/profile: `settings_key_scancodes` is a launcher resource, not a theme-overlay field, so this helper neither writes nor changes it. If the Settings scancode is unknown, the profile cannot claim this collision check is complete; do not activate that mapping.

This is still a pure merge policy, not production activation. No live TV config is written by this change.



## Pinned launcher overlay storage audit: migration is not a one-line directory change

Audited the exact launcher submodule revision pinned by this fork, `b06ab21105c49900cb1ed76b24414dba1e21d0db` (not the upstream default branch).

### What the pinned code actually does

- `Config.dir(Context)` returns `Context.getExternalFilesDir(null)`. This is the live theme directory for `config.json`, `wallpaper.jpg`, and `wallpapers/`.
- `Config.readOverlay()` reads the external `config.json` as authoritative when external storage is mounted. It serializes a normalized JSON copy into `Context.getFilesDir()/config.json`. If external storage is not mounted, it reads that private copy instead. If external storage is mounted and the external overlay is missing or invalid, it deletes the private copy and treats the overlay as absent.
- That private file is therefore a boot-time fallback/cache, not an independent canonical config store. A migration must not silently promote a stale fallback copy over an absent or newer external overlay.
- The private cache contains only the JSON overlay. Wallpaper assets and the wallpaper collection remain in the external theme directory.
- `LauncherSettingsActivity.showWallpaperPicker()` reads the external wallpaper collection and `wallpaper.jpg` through `Config.dir()`. A storage migration must preserve those paths or deliberately redesign the asset store too.
- `AndroidManifest.xml` sets `android:allowBackup="false"`; Android backup/restore is not a mechanism on which a migration can rely.
- The launcher has an exported, permission-protected `ThemeProvider` that writes/deletes allowed theme files in the same external directory. Its current `openFile(..., "w")` uses create + truncate, not staged replacement or compare-and-swap.
- The pinned `tools/theme.sh` and `tools/theme.ps1` remain additional writers: they delete the destination before `content write`, and fall back to direct shell `cp` if provider writing is unavailable. Reset and wallpaper collection cleanup also issue direct shell deletes.
- Repository documentation and device examples instruct users to place `config.json` and wallpaper files under `/sdcard/Android/data/com.gathin.tvhome/files/`. Changing the canonical location requires a compatibility and documentation plan, not just changing `Config.dir()`.

### Scope of the remaining writer/read-path audit

Within the pinned launcher source, the only production writer of the private `filesDir/config.json` cache is `Config.readOverlay()` itself. The theme provider is the only launcher-side mutation interface for the external theme directory, while the two shipped host scripts deliberately bypass it in fallback and cleanup paths. The wallpaper picker is another reader of that external directory. The search also found multiple public device instructions and test fixtures that encode the external path.

### Consequence for the proposed internal canonical config

The existing private cache is useful migration material, but it is not safe to treat it as canonical without an explicit precedence rule. A safe migration must define, test, and journal at least these cases:

1. Fresh install: no external overlay and no private cache.
2. Upgrade with a valid external overlay and an older private cache: external bytes win.
3. Upgrade with no external overlay and a private cache: do not promote the cache unless the migration can prove it represents the last authoritative mounted state.
4. Invalid or oversized external overlay: preserve current fail-closed behavior; do not silently resurrect an old cache.
5. External storage unavailable at boot: keep the current fallback behavior without making a stale copy authoritative later.
6. Existing wallpaper and wallpaper-collection assets: retain their external paths and user-selected wallpaper choice, or migrate them as a separately designed asset transaction.
7. Reset: remove the canonical overlay and update the migration marker atomically, without a shell-side pre-delete.
8. Upgrade/reinstall and launcher package replacement: account for `allowBackup=false` and for the fact that app-specific storage is removed on uninstall.

The old Android 8/9 transport constraint also remains unresolved: the pinned scripts document that the platform `content write` command is unavailable there, which is why they fall back to direct shell copying. Removing that fallback is necessary for a single writer boundary, but a replacement transport must be demonstrated on those supported API levels before the fallback can be deleted.

**Decision:** do not implement a storage migration yet. The audit has identified the current read/write contract and compatibility surface, but has not established a safe migration/transport design across supported Android versions. Keep the existing external overlay behavior unchanged until that design and its tests exist.
