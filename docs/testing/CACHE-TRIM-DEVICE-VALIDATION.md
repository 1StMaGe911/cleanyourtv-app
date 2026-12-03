# Cache trim prototype: device validation

Status: experimental only. This procedure does not enable the prototype in the app.

## Safety boundary

- Do not use `pm clear`, `rm`, or direct deletion under `/data`.
- The only mutation under evaluation is `pm trim-caches 512M`.
- The value is a desired free-space threshold, not an amount to delete.
- Cache trim may remove regenerable app cache. It is not byte-for-byte reversible.
- Stop if any command is unsupported, output is ambiguous, or the device behaves unexpectedly.

## Before testing

1. Record TV manufacturer, exact model, Android version, build fingerprint, and whether it is Android TV or Google TV.
2. Ensure the TV is idle and no app installation/update is running.
3. Capture `adb shell df -k /data` output.
4. Capture `adb shell pm help` and confirm that the package manager exposes `trim-caches`.
5. Do not proceed if `/data` free-space output cannot be parsed unambiguously.

## One controlled test

Run only after explicitly deciding that temporary application caches may be cleared on this test TV:

```sh
adb shell df -k /data
adb shell pm trim-caches 512M
adb shell df -k /data
```

Record the exact command output and both `df` outputs. Do not rerun automatically after a timeout: the first command may still have completed.

## Acceptance checks

- The TV remains responsive and boots normally.
- Installed apps remain installed.
- App data, accounts, logins, settings, and user files remain intact.
- Only cache is eligible for eviction by Android Package Manager.
- Before/after free-space values parse correctly.
- Report the measured delta; do not promise a specific amount of reclaimed space.
- Test separately on Android TV 11 and Google TV / Android TV 14. A result on one firmware does not certify another OEM build.

## Release gate

This prototype must remain disconnected from the planner, UI, and release APK until the frozen operation interface review is resolved, CI passes, and device validation is recorded for supported firmware.

<!-- CI trigger: documentation-only update; no runtime behavior changed. -->
