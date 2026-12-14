# Design

## Overview

TeddyGuard is one Android application with three entry points that share a
single process-level state object:

1. **MainActivity** — Compose UI for the home screen, activity log, and sheets.
2. **TeddyGuardVpnService** — foreground service that owns the TUN interface
   and answers DNS questions.
3. **TeddyGuardTileService** — Quick Settings tile that starts or stops the
   service.

It is not a proxy and it has no backend. The only network traffic it creates
is DNS over HTTPS to a public resolver.

```
┌──────────────────────────────────────────────────────────────────┐
│ Android device                                                   │
│                                                                  │
│  App ──DNS──► 10.111.222.2 (TUN)                                 │
│                     │                                            │
│                     ▼                                            │
│            TeddyGuardVpnService                                  │
│              ├─ DnsPacket.parse                                   │
│              ├─ AllowlistStore.matches  ──► allow                │
│              ├─ BlocklistRepository.matches ──► NXDOMAIN          │
│              └─ DohResolver ──HTTPS──► 1.1.1.1 / 8.8.8.8         │
│                                                                  │
│  MainActivity ── RuntimeState / QueryLog / Stats / Prefs          │
│  TileService  ── RuntimeState / Prefs                             │
└──────────────────────────────────────────────────────────────────┘
```

## Why DNS-only

A full-tunnel VPN receives every packet, which means a userspace TCP/IP stack,
more CPU, more battery, and a remote exit node that sees all traffic.
TeddyGuard instead adds only the virtual DNS address and a few public resolver
addresses to the VPN routes. The rest of the traffic keeps using Wi-Fi or
mobile data directly.

The trade-off is that filtering only works at the DNS layer. That is enough
for most ad networks and analytics SDKs, and it is the same trade-off made by
DNS66 and similar tools.

## Modules

```
app/src/main/java/com/karuhundeveloper/teddyguard/
├── MainActivity.kt            VPN consent, toggle, edge-to-edge Compose host
├── TeddyGuardApp.kt           Application: loads filters, restores counters
├── core/
│   ├── RuntimeState.kt        process-wide StateFlow: running / starting
│   ├── Stats.kt               daily blocked/total counters, persisted
│   ├── QueryLog.kt            in-memory ring buffer of DNS questions
│   └── Prefs.kt               SharedPreferences wrapper
├── filter/
│   ├── DomainMatcher.kt       pure suffix matching and allow rules
│   ├── BlocklistRepository.kt bundled list, parsing, updating
│   └── AllowlistStore.kt      persisted allowlist and match helper
├── vpn/
│   ├── TeddyGuardVpnService.kt  TUN loop, routing, lifecycle, notification
│   ├── DnsPacket.kt             DNS/IP/UDP parsing and response building
│   └── DohResolver.kt           protected HTTPS resolver with cache
├── tile/TeddyGuardTileService.kt
├── ui/
│   ├── TeddyGuardRoot.kt      screen state and bottom sheets
│   ├── HomeScreen.kt          brand, toggle, status, stats card
│   ├── LogScreen.kt           filters and entries with Allow
│   ├── Sheets.kt              menu, help, excluded apps, allowed domains
│   ├── Components.kt          TeddyMark, TeddyToggle
│   └── theme/                 colors, typography, Material theme
└── util/
    ├── Notifications.kt       channel creation and copy
    ├── PrivateDns.kt          strict Private DNS detection
    └── Format.kt              number formatting
```

Pure Kotlin files (`DnsPacket`, `DomainMatcher`) have no Android dependencies
and are covered by JVM unit tests.

## DNS request flow

1. The TUN read loop receives an IP packet.
2. `DnsPacket.parse` extracts the IPv4 header, UDP header, source and
   destination, and the DNS query. Non-DNS and non-UDP packets are dropped.
3. The question name is normalized to lowercase without a trailing dot.
4. `AllowlistStore.matches` runs first. A match means the name is always
   allowed, even if the block list contains it.
5. `BlocklistRepository.matches` walks the domain's suffixes. A match produces
   a response with `NXDOMAIN`.
6. Otherwise `DohResolver` sends the query to
   `https://1.1.1.1/dns-query`, falling back to `https://8.8.8.8/dns-query`.
   Its sockets are protected with `VpnService.protect`, so they do not re-enter
   the tunnel.
7. The raw upstream DNS payload is placed in a new UDP/IP packet with the
   source and destination swapped, then written back to the TUN descriptor.
8. The decision is appended to the activity log and the counters.

If the upstream resolver fails, the client receives `SERVFAIL`. TeddyGuard
never invents an answer.

### Packet parsing

`DnsPacket` handles the common case only:

- IPv4, no options, UDP.
- One DNS question.
- Standard query responses up to the TUN MTU.

It reads the query ID, flags, question count, and question name with
compression-pointer protection. Responses copy the upstream payload, so record
types such as `A`, `AAAA`, and `CNAME` need no special handling.

### DNS over HTTPS

`DohResolver` uses OkHttp with a small in-memory cache keyed by the raw query
payload. A cached answer is reused until its TTL expires. The resolver tries
Cloudflare first and Google second, with a short timeout so a dead network
does not stall every app.

## Service lifecycle

- **Start:** `MainActivity` gets VPN consent if needed, then calls
  `TeddyGuardVpnService.start`. The service calls `startForeground`, builds the
  TUN interface, and starts the read loop.
- **Stop:** the notification action, the tile, or the toggle sends a stop
  intent. The service tears down the descriptor, clears `RuntimeState`, and
  removes the notification.
- **Restart:** changing excluded apps restarts the service so
  `addDisallowedApplication` is applied again.
- **Boot:** TeddyGuard does not register a boot receiver and does not restart
  itself after a reboot. The user can enable **Always-on VPN** for TeddyGuard
  in system settings, which lets Android start it at boot. Otherwise the
  toggle stays off until the app is opened.
- **Process death:** `RuntimeState` and the in-memory log are lost. Daily
  counters and settings are read from `SharedPreferences` on the next start.

Threading:

- TUN reads, packet handling, and DoH calls run on a small executor, not the
  main thread.
- `QueryLog` is synchronized; it publishes a snapshot at most a few times per
  second and only while the log screen is subscribed.
- Notification updates are posted on the main handler every few seconds, not
  per packet.

## Persistence

| Data | Location | Lifetime |
| --- | --- | --- |
| Daily counters | `SharedPreferences` `teddyguard_stats` | Until midnight or data clear |
| Allowlist | `SharedPreferences` `teddyguard_allowlist` | Until data clear |
| Excluded apps | `SharedPreferences` `teddyguard_excluded` | Until data clear |
| Downloaded filter | `filesDir` | Until replaced or data clear |
| Activity log | Memory | Until process stops |

There is no database and no file containing browsing history.

## UI design

The home screen follows the WARP reference: brand at the top left, help and
menu at the top right, a large centered mark, a pill toggle, a colored status
word, a one-line description, and a rounded statistics card.

Design rules:

- One accent color: orange (`#ED6A1E` light, `#F26A1B` dark).
- Status color is semantic: green for protected, neutral gray for off.
- No gradients used as decoration, no fake charts, no invented numbers.
- The logo is static; there is no looping animation.
- Cards use a soft surface color and a single elevation level.
- Text sizes follow Material 3 roles; the status word is the only display-size
  text.

Screens and sheets:

| Surface | Purpose |
| --- | --- |
| Home | Toggle, status, description, daily blocked count, filter count |
| Activity log | Blocked/allowed/all filters, timestamps, Allow action |
| Menu | Entry points to log, excluded apps, allowed domains, updates, help |
| Excluded apps | Searchable list with per-app switches |
| Allowed domains | Manual add, list, remove |
| How it works | Plain-language explanation and limitations |

The activity log is a full screen rather than a sheet so long domain names and
the Allow button have room. Bottom sheets are used for short tasks.

## Privacy and security

- No analytics SDK, no account system, no remote logging.
- Settings and allowlist live in app-private storage.
- The activity log never touches disk.
- DoH requests contain only the DNS question. The resolver sees the domain,
  as it would with any public DNS service.
- The app excludes its own package from the VPN to avoid a resolver loop.
- No certificate pinning: public resolvers rotate certificates, and pinning
  would make the app fail closed on a normal certificate change.

## Limitations

- UDP DNS only. A query that must fall back to TCP fails.
- IPv4 resolver addresses only. A hardcoded IPv6 resolver bypasses the filter.
- Apps with their own DoH/DoT resolver bypass system DNS entirely.
- Strict Private DNS bypasses the VPN DNS server.
- First-party ads (YouTube, Spotify, Google Search) are not affected.
- Blocking a shared domain can break an app; the log and allowlist are the
  escape hatch.

## Testing

- JVM unit tests for packet parsing, `NXDOMAIN` construction, address
  swapping, suffix matching, and allowlist precedence.
- Manual device checks: `ping` a known ad domain (expect `unknown host`) and a
  normal domain (expect an address), then confirm the counter and log.
- UI checks on light and dark themes, English and Indonesian.
- Release checks: signed APK installs over the previous version and keeps
  settings.

## Future work

- DNS over TCP and IPv6 interception.
- Scheduled filter updates with a user-visible last-updated date.
- Optional multiple lists with per-list toggles.
- Export and import of the allowlist.
