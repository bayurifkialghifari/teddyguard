# Changelog

All notable changes to TeddyGuard are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/).

## [1.0.1] - 2026-12-14

### Added

- **GitHub shortcut in the home header.** Tapping the logo opens
  https://github.com/bayurifkialghifari/teddyguard.

### Fixed

- **Turning protection off from the app toggle.** Some OEM builds ignore
  `stopService()` while a VPN is active, so the toggle appeared to do nothing.
  The toggle now sends the same explicit stop action as the notification, which
  stops the service reliably.

[1.0.1]: https://github.com/bayurifkialghifari/teddyguard/releases/tag/v1.0.1

## [1.0.0] - 2026-12-14

### Added

- **DNS filtering through a local `VpnService`.** Only DNS traffic is routed;
  normal traffic stays on the device's own network path. No root and no remote
  server.
- **Bundled block list** with 90,755 ad and tracker domains from the
  StevenBlack hosts list, matched by suffix.
- **DNS over HTTPS upstream resolution** through Cloudflare
  (`https://1.1.1.1/dns-query`) with Google (`https://8.8.8.8/dns-query`) as a
  fallback. Resolver sockets are protected from the tunnel.
- **WARP-style home screen** with one-tap toggle, status, daily blocked
  counter, and loaded rule count.
- **Activity log** with blocked, allowed, and all filters, timestamps, record
  type, and a one-tap **Allow** action for blocked domains.
- **Allowlist** with parent-domain matching, manual add, and remove.
- **Per-app bypass** for apps that refuse to work with a VPN, with a
  searchable picker. Changing the selection restarts the service.
- **Quick Settings tile** that starts and stops protection and reflects the
  current state.
- **Foreground notification** with a turn-off action.
- **In-app filter update** from the StevenBlack list, with jsDelivr fallback.
- **English and Indonesian** translations, following the system language.
- **Light and dark themes**, following the system setting.
- **Private DNS warning** when strict Private DNS could bypass the filter.
- Build and release automation: CI runs unit tests and builds a debug APK;
  pushing a `v*` tag builds a signed release APK and publishes a GitHub
  release.

### Notes

- YouTube ads, Spotify audio ads, and sponsored Google Search results cannot
  be blocked at the DNS layer and are documented as such in the app.
- UDP DNS over IPv4 is intercepted. DNS over TCP and hardcoded IPv6 resolvers
  are not supported in this release.

[1.0.0]: https://github.com/bayurifkialghifari/teddyguard/releases/tag/v1.0.0
