# RFC-CACHE-TRIM-1: guarded Android cache trimming with before/after storage probes

## Status

Proposed; not implemented. This RFC does not authorize a new operation in the frozen `:core:model` interface. It needs the repository's required Fable sign-off before implementation.

## Problem

The cleanup flow should be able to reclaim temporary application cache space without deleting app data, settings, accounts, credentials, saved files or other user content. The current storage probe reports free space, but there is no cache-trimming operation.

## Smallest safe change

Add one explicit, separately reported cache-trim step using Android Package Manager's `pm trim-caches` command, with a fixed, bounded target and no shell-built package paths. Do not use `rm`, wildcard deletion, direct traversal of `/data/data`, or per-package `clear` commands. Do not call `pm clear` or uninstall packages as part of this step.

The step must:

1. Read free space on `/data` with the existing `ProbeKind.DF_DATA` / `ProbeScripts.FREE_DATA` path and parser.
2. Check that the TV's Android build exposes the required Package Manager command. A failed or ambiguous capability check means skip the step; it must not fall back to manual deletion.
3. Invoke only the fixed `pm trim-caches <target>` command, with the target represented in a validated, bounded unit and value. The target must not come from arbitrary user text.
4. Read free space again using the same probe and report the measured difference. If either measurement fails, report that the result is unknown rather than inventing a freed-space value.
5. Keep the operation opt-in until compatibility and device coverage are demonstrated; it must not be silently included in a one-button destructive plan.
6. Record the command result and both probe outcomes in the plan journal using fixed, non-sensitive fields. Never record package data, file paths or account information.

## AOSP command semantics checked

The AOSP Android 11 and Android 14 `PackageManagerShellCommand.runTrimCaches()` implementations both accept a desired free-space threshold, parse an optional K/M/G suffix, and call `freeStorageAndNotify`. The command argument is therefore **the desired free space to reach**, not the number of bytes to delete. Use a fixed target such as `512M` only after device testing confirms that the TV's `/data` accounting corresponds to the internal storage volume used by Package Manager.

- Android 11 source: https://android.googlesource.com/platform/frameworks/base/+/android11-release/services/core/java/com/android/server/pm/PackageManagerShellCommand.java
- Android 14 source: https://github.com/aosp-mirror/platform_frameworks_base/blob/android-14.0.0_r1/services/core/java/com/android/server/pm/PackageManagerShellCommand.java

This confirms the command parser and Package Manager call path in AOSP, not that every OEM TV exposes or implements it identically. Device-level checks on the LERAN Android 11 TV and a representative Android 14 TV remain mandatory. The command waits for the storage observer to finish, so the ADB execution timeout must be chosen and tested deliberately; timeout means the result is unknown and must not trigger a fallback deletion.

## Safety boundaries

- This is cache trimming only. It must not clear application data, app preferences, accounts, login sessions, databases, downloads, photos, documents, or user-created files.
- Android/Package Manager decides which eligible caches to trim. The app must not claim that every cache is removed or that a specific amount will be freed.
- Cache contents can be regenerated, but the exact deleted cache bytes cannot be restored by Undo. Undo therefore reports the trim as non-reversible; it must not pretend to restore cache contents.
- A zero or negative measured difference is a valid result. It can mean no eligible cache was trimmed or that storage accounting changed during the measurement.
- A command error, unsupported Android version, malformed output, timeout, or failed post-probe must stop this step safely. No alternate deletion path is permitted.
- The step must not change package enabled states, HOME assignment, permissions, settings, or reboot state.

## Compatibility and evidence required before release

Do not infer support from Android version alone. Verify the command's availability and accepted target syntax on representative Android TV builds, including Android 11 (API 30) and Android 14 (API 34), and record the exact build fingerprint and observed result in the test evidence. Include a TV where the command is absent or rejects the syntax and confirm that the planner skips it safely.

The implementation must use fixed command templates with golden tests, strict parsing tests for free-space output (including busybox/wrapped rows and malformed values), fake-adbd tests for success, unsupported command, non-zero exit, timeout, and before/after probe failures, plus planner tests proving that no app-data or package-clear operation is emitted.

## Acceptance criteria

- No new operation is added to frozen `:core:model` until this RFC is approved.
- No manual filesystem deletion or `pm clear` command exists in the generated plan.
- Unsupported or uncertain devices skip the trim step without affecting the rest of the cleanup or rollback.
- The UI labels the action as cache trimming, shows before/after free space only when both readings are valid, and states that Undo cannot restore trimmed cache bytes.
- Automated tests cover the safety boundaries and all failure paths above.
- A release note explicitly says that cache files may be regenerated and that Undo does not restore the exact cache contents.


## Existing ADB probe and timeout constraints checked

The existing free-space probe is exactly `df -k /data` (`:core:probe/.../ProbeScripts.FREE_DATA`). Its parser accepts only a `/data` row whose header declares 1K blocks and whose available-block count is numeric; unsupported formats fail closed. The reported value is available `/data` space in MiB, not a generic device-wide storage estimate. The before/after comparison must use this same probe and parser.

The frozen `ExecSpec` defaults are a 30-second total timeout and a 10-second idle timeout. AOSP's trim command waits for Package Manager's storage observer and may be quiet while it works, so using defaults could terminate a legitimate trim early. Implementation must choose and test explicit total and idle limits (a 120-second / 120-second pair is a candidate for device testing, not yet an approved production value). If the ADB call times out, the trim may already have run: report the outcome as unknown, do not retry the trim automatically, and do not issue any fallback deletion. A separate post-probe may be attempted only after the session is healthy and must not imply that the command completed successfully.
