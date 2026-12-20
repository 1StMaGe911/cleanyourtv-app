# TCL remote-key remapping: implementation research

Status: research only; no TV key remapping is enabled by this note.

## Findings

The bundled launcher already has the primitives needed to remap remote buttons:

- `HomeKeyService` reads `settings_key_keycodes` and `app_keys`.
- `HomeKeyService` handles both Settings-key codes and `app_keys`; a second filtering service is not inherently needed for these mappings.
- `InputKeyService` reads `app_keys` before its built-in handling of `KEYCODE_TV` and `KEYCODE_TV_INPUT`. Therefore an explicit `app_keys` entry wins over its default input-switcher action.
- `RemoteKeys` accepts package targets and `guide:<package>` targets.
- `LiveTvKeys.pick(profile, packages, off)` chooses the profile's Live TV package first, then a known installed and enabled Live TV package.

No extra helper APK is required. The remaining production work is a manually gated user flow, a transaction-safe config update, verified model/remote profiles, and tests. The app must not enable or remove the accessibility service automatically under the current platform constraints.

## TCL key-code examples in upstream launcher research

The following values are recorded in upstream example profiles and device notes. They are model/remote-specific evidence, not measurements from this project's own TV testing and not universal Android key codes:

| TCL family / example | Settings | TV / Guide button | Notes |
|---|---:|---:|---|
| G09 (55P7L / 50P7K examples) | 83 | 4001 | TV button routes to Live TV; some remotes also emit Guide |
| G10 (55P7K / 55C655) | 83 | 4001 | TCL Channel is a separate key, 4020 |
| G08 (55A300W) | 83 (65A300W variant: 4077) | 4001 | 4001 can open Live TV or its guide |
| G08/G10/G09 examples | usually 83 | 4001 | App-button codes vary by remote |

Sources:
- https://github.com/Gathin23/cleanyourtv/tree/2dddc26058c59f5b308a4064d20b17be1346b105/examples/tcl-g09-google-tv
- https://github.com/Gathin23/cleanyourtv/tree/2dddc26058c59f5b308a4064d20b17be1346b105/examples/tcl-55p7k
- https://github.com/Gathin23/cleanyourtv/tree/2dddc26058c59f5b308a4064d20b17be1346b105/examples/tcl-55a300w

Important distinction: 4020 is documented as the TCL Channel / quick-menu key on some remotes, not as a universal TV/CN key. It must not be used as the TV button mapping by default.

### Newer 55C6K G08 Android 14 field report (external, single-session evidence)

A separate 2026 field report for a TCL 55C6K G08 / Google TV 14 unit in India records a different physical-button interpretation from the older generic examples:

- CH rocker/button produced Android keycode `4001` and was remapped to Moonlight.
- TCL Channel produced `4020` and was remapped to Stremio.
- Input produced `KEYCODE_TV_INPUT`, which TCL firmware routed to `com.tcl.suspension` before accessibility services could intercept it.
- A second 55C6K G08 unit in Vietnam on the same reported firmware had the real Input, Settings, app and microphone buttons working with the stock launcher disabled and no key helper enabled; volume repeat also remained normal.

This is valuable evidence for the 55C6K family, but it is not a universal remote profile: the report covers two units, different regions, and a single owner's test sessions. In particular, it demonstrates that `4001` may represent the CH control rather than a dedicated TV/Guide-labelled key. The Settings keycode is not specified in that report. Do not silently map `4001` to a user-facing TV/Guide button without confirming the actual remote layout and exact remote variant.

Source report: `karlohrvacic/cleanyourtv`, commit `311a34b164034514fb1fe0bd526a32b1b46f9070`, `examples/tcl-65c6k-google-tv/README.md`. This is external, newer evidence and is not part of this fork's pinned launcher source.

### Live TV app versus program guide

The launcher treats these targets differently:

- `4001:com.tcl.tv` launches the Live TV application.
- `4001:guide:com.tcl.tv` opens the Android TV programs directory (the app's program guide).

The requested behavior is TV key → Live TV application, so the plain package target is the correct intended action when `com.tcl.tv` is installed and enabled. The guide target must not be substituted silently.

## Known platform trade-off

On multiple TCL Android 12 devices, binding any accessibility service with
`FLAG_REQUEST_FILTER_KEY_EVENTS` caused held Volume Up/Down to advance one step per press rather
than repeat. This was observed with `HomeKeyService` alone and with `InputKeyService` alone.
The launcher config's `key_filter=false` avoids filtering but also disables remote-key remapping.

The feature must therefore expose or clearly disclose this trade-off, and must not silently enable
key filtering for every TCL TV. A newer upstream note documents a partial `volume_pauses_filter`
workaround on some firmware, but it is not part of this fork's pinned launcher revision.

Source:
https://github.com/Gathin23/cleanyourtv/blob/2dddc26058c59f5b308a4064d20b17be1346b105/docs/devices/tcl-55p71b-g09-key-repeat.md

## Required implementation before enabling

1. Add a dedicated TCL key-remapping RFC; do not reuse the Haier Home-helper flow. The current
   `HomeHelper` has different semantics, is profile-gated, and intentionally sets `key_filter=false`.
2. Keep the rule limited to Android/Google TV TCL. Explicitly exclude TCL China firmware
   (`TclChina`) and all non-TCL manufacturers.
3. Resolve the Live TV package with `LiveTvKeys.pick`; only add the TV-key mapping when a usable
   Live TV package exists.
4. Preserve existing `app_keys` entries and unknown config keys. Do not overwrite Netflix,
   YouTube, or owner-defined mappings.
5. Add the key service to the secure accessibility list with compare-and-set semantics; preserve
   every existing service. Only switch accessibility on when doing so cannot bind unrelated
   services. Provide a reversible Manage/Undo path.
6. Treat key codes as model/remote data. Use 4001 and 83 only as a documented starting map for
   supported TCL families, not as a claim that every TCL remote sends those codes.
7. Add planner, config-codec, transaction, recovery and flow tests before enabling the behavior in a release. The current pure config merge and ownership policies are not connected to production plans.

## Current limitation

The Clean Your TV fork pins launcher submodule commit
`71ce7ec8b0750266e5e7059091f7c691aa139928`, whose upstream launcher source is older than the
research examples above. The fork's current `TclGoogleTv` logic only warns about remote buttons;
it does not enable a key service or write remapping entries. The production release workflow also
does not opt into the test-only Home-helper build.

No TV was modified and no remapping behavior was committed as enabled by this research.


## Settings scancode collision audit

The pinned launcher dispatches configured app scancodes before calling `isSettingsKey()`. Therefore a matching `scan:`, `hold:scan:`, or `front:scan:` entry in `app_keys` can consume a physical Settings-button event before the Settings mapping is considered. The phase-one merge now takes the exact Settings scancode set from the bundled launcher profile and rejects collisions in all three namespaces. This set is build-time launcher resource data; the theme overlay cannot set it. Unknown Settings scancodes remain a reason not to activate a profile.
