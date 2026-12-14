# TeddyGuard

[![CI](https://github.com/bayurifkialghifari/teddyguard/actions/workflows/ci.yml/badge.svg)](https://github.com/bayurifkialghifari/teddyguard/actions/workflows/ci.yml)
[![Release](https://github.com/bayurifkialghifari/teddyguard/actions/workflows/release.yml/badge.svg)](https://github.com/bayurifkialghifari/teddyguard/actions/workflows/release.yml)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)

A small, honest DNS ad blocker for Android. TeddyGuard runs a local DNS filter
as a VPN service, so it can block ad and tracker domains in most apps without
root, without a server, and without routing your normal traffic through a
third party.

The interface is deliberately simple: one toggle, a daily blocked counter, and
an activity log where every blocked domain can be allowed with one tap.

- Package: `com.karuhundeveloper.teddyguard`
- Minimum Android version: 8.0 (API 26)
- Languages: English and Indonesian (follows the system language)
- Theme: light and dark, following the system setting

<img src="docs/screenshots/home.png" width="320" alt="TeddyGuard home screen showing Protected and 22 blocked today">

## Download

Grab the latest signed APK from
[Releases](https://github.com/bayurifkialghifari/teddyguard/releases/latest).
The release is signed; future versions install over it without uninstalling.

## Features

- One-tap protection with a WARP-style home screen.
- GitHub shortcut in the header.
- Bundled block list with 90,755 domains (StevenBlack hosts).
- DNS filtering through a local `VpnService`; only DNS traffic is routed.
- DNS over HTTPS upstream resolution (Cloudflare, then Google as fallback).
- Activity log with blocked / allowed / all filters and an **Allow** action.
- Allowlist with parent-domain matching (allowing `example.com` also allows
  its subdomains).
- Per-app bypass for apps that refuse to work with a VPN, such as some banking
  apps.
- Quick Settings tile to turn protection on or off.
- Daily blocked/total counters that survive restarts (reset at midnight).
- In-app filter updates from the StevenBlack list.
- Private DNS warning when strict Private DNS could bypass the filter.

## How it works

TeddyGuard does **not** forward your browsing through a remote server.

1. The VPN service claims a small virtual network and becomes the system DNS
   server while it is running.
2. Apps send DNS questions to that local address.
3. Each question is checked against the domain set using suffix matching.
   Known ad or tracker domains get an immediate `NXDOMAIN` answer, so the app
   never connects.
4. Everything else is forwarded to a public resolver over **DNS over HTTPS**
   (`https://1.1.1.1/dns-query`, with `https://8.8.8.8/dns-query` as a
   fallback). The HTTPS sockets are protected with `VpnService.protect`, so the
   resolver traffic never re-enters the tunnel.
5. Only the DNS server addresses are added to the VPN routes. All other traffic
   uses the normal network path, which keeps battery use and throughput close
   to a connection without a VPN.

The activity log is an in-memory ring buffer (2,000 entries). It is not written
to disk and disappears when the process stops. Daily counters are stored in
`SharedPreferences` and reset at midnight.

## Build

Requirements:

- JDK 21
- Android SDK with platform 36 and build tools
- An Android device or emulator with API 26+

Create `local.properties` with your SDK path if it is not already there:

```properties
sdk.dir=C\:\\Users\\you\\AppData\\Local\\Android\\Sdk
```

Then build:

```bash
./gradlew testDebugUnitTest assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

Install it with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On some MIUI/HyperOS builds a streamed install is rejected with
`INSTALL_FAILED_USER_RESTRICTED`. Push the APK and install it with `pm` instead:

```bash
adb push app/build/outputs/apk/debug/app-debug.apk /data/local/tmp/teddyguard.apk
adb shell pm install -r -t /data/local/tmp/teddyguard.apk
```

## Usage

1. Open TeddyGuard and tap the orange toggle.
2. Accept the Android VPN consent prompt. The prompt appears only once; the
   toggle, the Quick Settings tile, and the notification can turn protection on
   and off afterwards.
3. The home screen shows **Protected** and the number of blocked domains for
   the current day.
4. Open **View log** to see recent DNS questions. Blocked rows have an
   **Allow** action. Allowed domains are stored in **Menu → Allowed domains**.
5. Use **Menu → Excluded apps** to let an app bypass the filter. Changing the
   exclusions restarts the service so the VPN routes are rebuilt.
6. Use **Menu → Update filters** to download a fresh list. Without an update,
   the bundled list is used.

The Quick Settings tile can be added from the Android notification shade's edit
screen. It turns filtering on or off without opening the app.

Android does not restart ordinary VPN apps after a reboot. If you want
TeddyGuard to start at boot, enable **Always-on VPN** for TeddyGuard in the
system VPN settings.

## What it can and cannot block

DNS filtering works when an ad or tracker is served from a separate hostname,
which covers many banners, analytics SDKs, and in-app ad networks.

It cannot block:

- **YouTube ads.** They are served from the same domains as the video content.
- **Spotify audio ads.** They arrive through the music delivery path.
- **Sponsored Google Search results.** They come from `google.com` itself.
- Ads served from a first-party domain that also serves the page or app.
- Apps that ship their own hardcoded DNS-over-HTTPS/TLS resolver and ignore the
  system DNS setting (for example some browsers).
- DNS queries sent over TCP. TeddyGuard currently understands UDP DNS only, so
  a lookup that must fall back to TCP will fail rather than resolve.
- DNS sent to a hardcoded **IPv6** resolver (for example
  `2001:4860:4860::8888`). Only IPv4 DNS servers are intercepted.
- Strict **Private DNS** (a hostname in system settings), which resolves through
  Android's own DoT connection instead of the VPN DNS server. Set Private DNS
  to *Automatic* or *Off* if you want the filter to see every lookup.

It also does not hide your IP address, change your location, or encrypt normal
traffic. It is an ad filter, not a privacy VPN.

Allowing a domain is intentional: if a site or app stops working, open the
activity log, find the domain it is trying to reach, and tap **Allow**. The
decision is local and reversible.

## Project layout

```
app/src/main/java/com/karuhundeveloper/teddyguard/
  core/       Runtime state, daily stats, in-memory query log, preferences
  filter/     Domain matching, allowlist, blocklist loading and updating
  ui/         Compose screens, bottom sheets, theme and custom components
  util/       Notifications, Private DNS check, formatting helpers
  vpn/        DNS packet parsing, DoH resolver, VpnService
  MainActivity.kt, TeddyGuardApp.kt, tile/
app/src/main/assets/blocklist.txt   Bundled domains, one per line
app/src/main/res/values/            English strings
app/src/main/res/values-in/         Indonesian strings
```

The block list is parsed once and matched with a suffix walk, so a rule for
`doubleclick.net` also covers `ads.g.doubleclick.net`. The allowlist is checked
first, which makes it possible to unblock one domain without editing the list.

## Tests

Unit tests cover DNS packet parsing, response construction, address swapping,
and domain/allowlist matching:

```bash
./gradlew testDebugUnitTest
```

## Privacy

- No account, no telemetry, no analytics.
- Settings and the allowlist stay in app-private storage.
- The activity log is held in memory only.
- DNS questions are sent to Cloudflare or Google over HTTPS. Those providers
  see the names being resolved; everything else stays on the device.

## Documentation

- [PRD.md](PRD.md) — product requirements, scope, and success criteria
- [DESIGN.md](DESIGN.md) — architecture, DNS flow, persistence, UI design
- [docs/building.md](docs/building.md) — builds, signing, and release secrets
- [docs/filters.md](docs/filters.md) — block list format, matching, updates
- [docs/privacy.md](docs/privacy.md) — what stays on the device and what does not
- [docs/troubleshooting.md](docs/troubleshooting.md) — common problems
- [CHANGELOG.md](CHANGELOG.md) — release history
- [AGENTS.md](AGENTS.md) — guidance for coding agents and contributors

## Brand

- [Logo, SVG](docs/logo/teddyguard.svg) — 512 × 512, transparent
- [Logo, PNG](docs/logo/teddyguard-512.png) — 512 × 512, transparent

## License

TeddyGuard is licensed under the GNU General Public License v3.0. See
[LICENSE](LICENSE) and [NOTICE](NOTICE) for third-party attributions.
