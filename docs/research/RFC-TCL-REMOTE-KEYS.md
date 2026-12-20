# RFC: safe TCL remote-key remapping

- Status: proposed; not implemented
- Scope: Clean Your TV planner and bundled launcher configuration
- Related research:
  - [TCL remote-key research](tcl-remote-key-remapping.md)
  - [Implementation contract](tcl-remote-key-remapping-implementation.md)

## Summary

Add an opt-in, profile-gated planner capability that maps a verified TCL remote's Settings key to Android TV Settings and its TV key to the installed Live TV application. Use the existing launcher's `HomeKeyService` and existing `settings_key_keycodes` / `app_keys` configuration fields. Do not add a helper APK and do not reuse the Home-button helper.

## Motivation

Some TCL firmware sends remote keys to the stock Google TV launcher, so the buttons stop responding after a home-screen replacement. The launcher already supports these mappings, but the Clean Your TV planner currently only displays a warning and does not activate the service or write mappings.

## Pinned launcher compatibility (verified)

The app's `third_party/cleanyourtv` submodule is pinned to `b06ab21105c49900cb1ed76b24414dba1e21d0db`. At that exact revision:

- `HomeKeyService` loads `settings_key_keycodes` and `app_keys`, applies the launcher's key-filter setting, handles Settings, and dispatches app-key mappings.
- `InputKeyService` also handles `app_keys`, but its manifest/build opt-in is separate; it is not required merely to process Settings and app keys through `HomeKeyService`.
- `RemoteKeys.handle` is used by `HomeKeyService` for app-key dispatch.
- The service is already declared in the bundled launcher's manifest. No helper APK or new launcher service is indicated by this source inspection.

This confirms source-level capability only. It does not prove that the service is currently enabled by Clean Your TV or that any particular TCL remote emits the assumed codes.

## Proposed behavior

1. Only a verified international TCL Android TV / Google TV model-and-remote profile may opt in.
2. Exclude TCL China / no-GMS firmware, VIDAA, Roku TV, non-TCL devices, and unknown TCL remotes.
3. Map the verified Settings key to Android TV Settings.
4. Map the verified TV key to the installed and enabled Live TV application using a plain package target (not `guide:<package>`).
5. Resolve the Live TV package using `LiveTvKeys.pick`; refuse the TV mapping if no package is available.
6. Merge with existing launcher config without replacing user-owned key entries. On conflict, refuse and report the conflict.
7. Require the user to enable the launcher's `HomeKeyService` manually in Android Accessibility settings; verify that it is listed and global accessibility is already on.
8. Do not automatically write `enabled_accessibility_services` or change `accessibility_enabled` until a platform-supported transaction can guarantee that concurrent Settings changes are not lost.
9. Provide an explicit disable/undo path only when the implementation can prove ownership of every value it restores; otherwise leave user-owned state untouched and explain the manual removal step.

## Compatibility gate

Key filtering through Android Accessibility can break held Volume Up/Down repeat on some TCL firmware. This has been observed on multiple G08/G09 Android 12 devices, including when only `HomeKeyService` is bound. `key_filter=false` avoids filtering but also disables remote remapping. The existing Home-helper deliberately sets `key_filter=false`; its activation and rollback plan is not reusable for key remapping.

Consequently:
- No brand-wide enablement.
- No silent activation on an untested model or firmware.
- A model/firmware combination is eligible only after physical testing confirms Settings, TV → Live TV, volume repeat, reboot persistence, and disable/undo.
- If a verified workaround becomes available, it must be tested on that exact firmware before being used as an allowlist entry.

## Key-code policy

- TV keycode 4001 is documented on several TCL G08/G09/G10 remotes, but is not universal.
- Settings keycode 83 is common in examples; 4077 exists on a variant.
- 4020 is a separate TCL Channel / quick-menu key on some remotes and must not be treated as the TV key.
- Prefer verified model/remote profiles and scancodes. Never infer a keycode from the TCL brand alone.

## Interface and architecture

The launcher configuration data class is marked FROZEN INTERFACE. This RFC proposes using existing fields only:
- `settings_key_keycodes`
- `app_keys`

The planner capability is separate from `HomeHelper`. The latter is a Home redirection feature, is profile-gated for a different use case, and deliberately configures `key_filter=false`.

Any change to the frozen launcher interface requires the repository's stated RFC process and Fable sign-off. The implementation must not change that interface unless the sign-off explicitly authorizes it.

## Tests required

- Eligible exact TCL profile produces only the intended mappings.
- Unknown TCL remote does not activate.
- TCL China / no-GMS is excluded.
- Non-TCL Google TV is excluded.
- Missing or disabled Live TV package refuses the TV mapping.
- Existing conflicting key mapping refuses without overwriting it.
- Unrelated app keys and unknown config values survive merge.
- Accessibility list append/remove preserves unrelated entries byte-for-byte and in order.
- Accessibility disabled with unrelated services listed refuses activation.
- Malformed or full accessibility list refuses activation.
- Compare-and-set detects a list changed after probe.
- Undo removes only the launcher's service and restores only feature-owned values.
- Compatibility gate keeps untested volume-repeat-affected firmware disabled.

## Rollout

Phase 1: pure planner/config merge and tests; no production activation.

Phase 2: reversible accessibility operations and tests; still disabled by default.

Phase 3: enable only exact model/firmware profiles with physical test evidence and approved UX for the volume-repeat trade-off.

## Decision requested

Approve or reject this RFC through the project's Fable sign-off process before changing planner behavior or the frozen launcher interface.

## Volume-repeat workaround check (pinned launcher evidence)

The pinned launcher has `consume_volume_keys` / `VolumeKeys`, but it is not a workaround for the G08/G09 Android 12 repeat loss. The device report `tcl-55p71b-g09-key-repeat.md` traces volume handling through Android's accessibility keyboard interceptor and TV window policy: the policy applies the first volume step and consumes the key before it reaches the accessibility service or the input dispatcher repeat state. The same report records that `consume_volume_keys=true` did not restore repeat on a TCL G08. Therefore the planner must not automatically enable that option or describe it as a fix.

For affected firmware the known choices remain a product trade-off: keep the stock Google TV launcher and its remote routing, keep the replacement launcher and accept one-step-per-press volume, or leave key-filter helpers disabled and retain native volume repeat. A future OS/vendor-specific workaround needs independent measured evidence; app-side repeat synthesis cannot recover an event the framework never delivers.


## Existing accessibility operations: exact reuse boundary

A source audit of the fork's current planner confirms that `Op.AccessibilityAdd` and `Op.AccessibilityRemove` are implemented by `ShellRenderer` as compare-and-set list operations. They were introduced under RFC-HELPER-1 for the Home-button helper, not as a complete generic accessibility-service lifecycle. The existing `HomeHelper` planner surrounds them with a Home-specific watchdog, presses Home, and judges success by the foreground home activity. That guard cannot validate remote-key remapping.

A TCL implementation therefore needs its own planner lifecycle and tests. It may reuse the typed list-preserving primitives only after verifying their exact runtime/build availability, but must not reuse the Home-specific watchdog or its success condition. The new flow must stage the launcher config, verify the expected launcher package/signature, append only `HomeKeyService`, and provide an explicit disable/undo path. It may switch `accessibility_enabled` on only when the feature can prove that no unrelated listed service would be activated; it must never disable accessibility while another service remains listed. Failure at any step must leave unrelated accessibility entries and user-owned config unchanged.

## Concurrency limitation: shell compare-then-write is not atomic

A renderer audit narrows the safety claim above. The existing `HelperLines.add` and `casRemove` templates read `enabled_accessibility_services`, compare the observed string, and then issue a separate `settings put` / `settings delete`. This is a useful stale-snapshot guard, but Android Settings does not expose an atomic compare-and-swap operation through these shell commands. A user or another process can still change the setting between the comparison and the write. A post-write read-back can detect some interference, but cannot undo a value that was already overwritten.

Accordingly, these existing operations must not be described as fully race-free CAS. They preserve unrelated entries when the observed value remains stable, but do not prove that a concurrent update cannot be lost. A process-local lock would serialize only this app's own operations; it would not serialize Android Settings UI or other applications.

The same limitation applies to a shell-side digest check followed by replacement of `config.json`: a second writer that does not honor the same lock can race between the check and the write. Atomic rename protects file visibility, not compare-and-swap ownership against arbitrary writers.

### Revised production gate

Do not wire automatic TCL service-list mutation or config replacement into production on the strength of the current shell primitives alone. A production design must either use a platform-supported operation that provides the required atomic ownership semantics, or change the UX and scope so the user explicitly enables the launcher service in Android Accessibility settings while the app avoids changing global accessibility state and does not claim race-free automatic list management.

The config path likewise needs a supported transaction boundary or a user-mediated, conflict-detecting flow with an honest limitation. A backup and post-write verification are necessary for recovery, but by themselves do not make a check-then-write sequence atomic.

This limitation does not invalidate the pure merge and ownership-policy tests; it blocks their promotion into an automatic device-mutating plan until the execution contract is resolved.


## Revised accessibility activation decision

The earlier proposed automatic service-list append is blocked by the concurrency limitation above. The planner-local policy has been tightened: it accepts only a service that the user has already enabled and refuses all automatic service-list/global-setting mutations. The pure rollback arithmetic remains research-only and is not an executable rollback guarantee.

This is a deliberate safety boundary, not a claim that the feature is complete. A later platform-supported transaction could reopen automatic activation; until then the proposed UX must include a manual Accessibility-settings step and a verification read.
