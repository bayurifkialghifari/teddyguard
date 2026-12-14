# Product Requirements Document

## TeddyGuard

TeddyGuard is a small, honest DNS ad blocker for Android. It runs a local DNS
filter inside a `VpnService`, so it can block ad and tracker domains in most
apps without root, without a remote server, and without routing normal traffic
through a third party.

- **Package:** `com.karuhundeveloper.teddyguard`
- **Minimum Android:** 8.0 (API 26)
- **License:** GPL-3.0
- **Status:** v1.0.0

## Problem

Mobile ads and trackers are pervasive, but the common solutions have
drawbacks:

- **Browser extensions** only cover one browser. Most in-app ads remain.
- **Root-based hosts files** require an unlocked bootloader and break device
  integrity.
- **Full-tunnel VPN blockers** route every packet through a remote server,
  which adds latency, consumes battery, and asks the user to trust an
  operator.
- **Paid DNS services** work, but they see every domain the device resolves
  and require an account.

Many users want a filter they can turn on for a minute, inspect, and turn off
again, with no account and no traffic forwarding. TeddyGuard fills that gap.

## Goals

1. Block known ad and tracker domains for all apps on the device, including
   apps that ignore browser-level blockers.
2. Keep normal traffic on the device's own network path. Route only DNS.
3. Be transparent: show what was blocked, let the user allow any domain, and
   state clearly what DNS filtering cannot block.
4. Work without root, without a server, and without an account.
5. Stay small and quiet: one toggle, a daily counter, an activity log, and a
   few settings.

## Non-goals

- Defeating every ad. YouTube, Spotify, and sponsored Google Search results
  are served from first-party domains and are out of scope.
- Hiding the user's IP address or changing their location. TeddyGuard is not a
  privacy VPN.
- Content filtering, parental controls, or malware protection beyond the
  domains present in the block list.
- Per-app filtering with different rule sets. Apps can only be excluded
  entirely.
- Blocking DNS over TCP or IPv6 resolvers in v1.0.

## Target users

1. **Everyday Android user** — wants fewer ads and trackers without rooting or
   paying a subscription.
2. **Privacy-minded user** — wants a local filter with a visible log and no
   account, but does not need a full anonymity network.
3. **Developer or tinkerer** — wants a readable, buildable example of a
   DNS-only `VpnService` in Kotlin.

## User stories

- As a user, I can turn protection on with one tap and see that it is working.
- As a user, I can see how many domains were blocked today.
- As a user, I can open the activity log and see recent DNS questions, with
  blocked and allowed entries distinguished.
- As a user, I can tap **Allow** on a blocked domain when an app misbehaves,
  and the decision applies to its subdomains too.
- As a user, I can add or remove allowed domains manually.
- As a user, I can exclude a banking app from the VPN so it keeps working.
- As a user, I can turn protection on or off from the Quick Settings tile.
- As a user, I can switch the system language between English and Indonesian
  and the app follows.
- As a user, I can read a plain explanation of what is and is not blocked.

## Functional requirements

### Protection

- The app exposes a single on/off control on the home screen.
- Enabling starts a foreground `VpnService` after Android's VPN consent.
- The service intercepts UDP DNS sent to the virtual DNS address and to a
  list of common public resolver addresses.
- Names matching the block list receive `NXDOMAIN`; other names are resolved
  upstream over DNS over HTTPS.
- Upstream failures return `SERVFAIL` rather than a false positive.
- The toggle state is shared between the activity, the service, the
  notification, and the Quick Settings tile.

### Block list

- A list of about 90,000 domains ships in the APK.
- Matching is suffix based: a rule for `doubleclick.net` also matches
  `ads.g.doubleclick.net`.
- The user can refresh the list from the upstream StevenBlack hosts file.
- If an update fails, the bundled list remains active.

### Allowlist

- The allowlist is checked before the block list.
- Allowing a domain also allows its subdomains.
- Entries can be added from the activity log or manually.
- Entries can be removed again.

### Activity log

- The log holds the most recent 2,000 DNS questions in memory.
- Each entry records the domain, timestamp, block/allow decision, and record
  type.
- The user can filter by blocked, allowed, or all.
- Blocked entries expose an **Allow** action.
- The log is not persisted and is cleared when the process stops.

### Per-app bypass

- The user can select installed apps whose traffic bypasses the VPN.
- Changing the selection restarts the service so routes are rebuilt.
- TeddyGuard always excludes itself.

### Statistics

- The home screen shows the number of blocked domains for the current day.
- Counters reset at local midnight and survive process restarts.
- The app does not display invented savings, percentages, or time estimates.

### Quick Settings tile

- The tile reflects whether protection is active.
- Tapping it starts or stops the service.
- If VPN consent has not been granted, tapping opens the app.

### Localization and theme

- All user-facing strings exist in English and Indonesian.
- The language follows the system locale.
- Light and dark themes follow the system setting.

## Non-functional requirements

- **Battery:** idle impact should be close to a device without a VPN. Only DNS
  packets enter the tunnel, and the read loop blocks on the TUN descriptor.
- **Memory:** the block list is stored as a set of strings; the log is capped
  at 2,000 entries.
- **Startup:** the home screen renders before filters finish loading and shows
  the bundled count once ready.
- **Privacy:** no analytics, no accounts, no remote logging. DNS names are
  sent only to the configured DoH resolvers.
- **Reliability:** the service can be started by Android at boot when the user
  enables **Always-on VPN** in system settings; TeddyGuard does not register
  its own boot receiver.
- **APK size:** under 25 MB with the bundled list.

## Success criteria

- Unit tests cover DNS parsing, response construction, and domain matching.
- A release build installs and blocks a sample of known ad domains on a real
  device.
- Allowed domains and excluded apps keep their target apps working.
- The UI shows no placeholder or fabricated statistics.
- The README and in-app help state the limitations accurately.

## Risks and mitigations

| Risk | Mitigation |
| --- | --- |
| Apps bypass system DNS with their own DoH/DoT | Documented; the log makes it visible when a name never appears. |
| Strict Private DNS bypasses the VPN resolver | Detect and warn with a shortcut to system settings. |
| Aggressive lists break apps | One-tap **Allow** and a visible activity log. |
| Large DNS replies are truncated | TUN MTU raised to 4096; UDP-only limitation documented. |
| Users expect YouTube/Spotify ads to disappear | Explicit "What it cannot block" section in app and README. |

## Release plan

- `1.0.0` — first public release: DNS filtering, activity log, allowlist,
  per-app bypass, tile, English and Indonesian.
- Later — DNS over TCP, IPv6 resolver interception, scheduled list updates,
  and optional per-app rule sets, if demand exists.
