# AGENTS.md

Guidance for coding agents and humans working in this repository.

## What this project is

TeddyGuard is a single-module Android app (Kotlin + Jetpack Compose) that
blocks ad and tracker domains by running a DNS-only `VpnService`. Read
[PRD.md](PRD.md), [DESIGN.md](DESIGN.md), and [README.md](README.md) before
making architectural changes.

## Build and test

```bash
export JAVA_HOME=/path/to/jdk-21
./gradlew testDebugUnitTest assembleDebug
```

Windows:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat testDebugUnitTest assembleDebug
```

- `local.properties` is required and gitignored.
- Compile SDK and target SDK are 36; min SDK is 26.
- `testDebugUnitTest` must pass before any commit that changes
  `DnsPacket.kt` or `DomainMatcher.kt`.
- There is no lint gate in CI yet. Run `./gradlew lintDebug` when touching
  manifest, resources, or permissions.

## Architecture rules

- Keep `vpn/DnsPacket.kt` and `filter/DomainMatcher.kt` free of Android
  imports so they stay unit-testable on the JVM.
- All DNS work belongs on the service executor, never the main thread.
- Do not add a packet path that forwards traffic. This app is a DNS filter,
  not a proxy.
- `VpnService.Builder` must add only the DNS addresses and resolver routes.
  Adding `0.0.0.0/0` turns this into a full tunnel and is out of scope.
- DoH sockets must be created after `VpnService.protect`.
- The app must exclude its own package with `addDisallowedApplication`.
- `RuntimeState` is process-global and shared by the activity, service, and
  tile. Keep it the single source of truth for running state.
- New user-facing strings go in **both** `res/values/strings.xml` and
  `res/values-in/strings.xml`.

## Product and honesty rules

- Never invent statistics. The home screen may show the real blocked count and
  the real rule count, nothing else.
- Do not claim to block YouTube ads, Spotify audio ads, or sponsored Google
  Search results.
- No analytics, telemetry, accounts, or remote logging. Do not add a crash
  reporter that uploads data without an explicit product decision.
- No decorative gradients, fake charts, or looping animations. One accent
  color (orange).
- Light and dark themes must both be checked.

## Persistence

- Settings, counters, and the allowlist use `SharedPreferences` through
  `Prefs` and the existing stores.
- The activity log stays in memory and must not be written to disk.
- Do not add a database without updating DESIGN.md.

## Testing on a device

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.karuhundeveloper.teddyguard/.MainActivity
```

On MIUI/HyperOS, streamed installs may fail with
`INSTALL_FAILED_USER_RESTRICTED`. Push and install instead:

```bash
adb push app/build/outputs/apk/debug/app-debug.apk /data/local/tmp/teddyguard.apk
adb shell pm install -r -t /data/local/tmp/teddyguard.apk
```

Activate the VPN without tapping through the UI for test builds:

```bash
adb shell am start -n com.karuhundeveloper.teddyguard/.MainActivity \
  --ez com.karuhundeveloper.teddyguard.extra.AUTO_START true
```

Functional check:

```bash
adb shell ping -c 1 doubleclick.net   # expect "unknown host"
adb shell ping -c 1 google.com        # expect an address
```

The activity log can be inspected with `uiautomator dump` when input injection
is unavailable.

## Release process

- Version defaults live in `app/build.gradle.kts`.
- CI overrides them from the tag: `v1.2.3` becomes versionName `1.2.3` and
  versionCode `10203`.
- Pushing a `v*` tag runs `.github/workflows/release.yml`, builds a signed APK
  when the four signing secrets exist, and attaches it to a GitHub release.
- Update `CHANGELOG.md` and the version defaults before tagging.
- Never commit `keystore/`, `keystore.properties`, or Base64 keystores.

## Style

- Kotlin official code style, 4-space indent, trailing commas in multi-line
  argument lists.
- Comments explain why, not what. Keep them in English.
- Prefer small functions and existing helpers over new abstractions.
- Follow the existing Compose structure: screens in `ui/`, shared state in
  `core/`, no business logic inside composables.
