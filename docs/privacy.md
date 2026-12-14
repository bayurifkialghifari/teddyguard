# Privacy

TeddyGuard is designed to need as little data as possible.

## What stays on the device

- The allowlist.
- The per-app exclusion list.
- Daily blocked and query counters.
- The downloaded filter file.
- The activity log, in memory only.

All of it is stored in app-private storage. The activity log is never written
to disk and is gone when the process stops. There is no account, no sync, and
no backup (`android:allowBackup="false"`).

## What leaves the device

Only DNS questions that are not blocked, sent over HTTPS to a public resolver:

- `https://1.1.1.1/dns-query` (Cloudflare)
- `https://8.8.8.8/dns-query` (Google, fallback)

The resolver sees the domain name and the device's IP address, exactly as it
would with any public DNS service. It does not see the contents of the
connection, because TeddyGuard does not route normal traffic.

Filter updates download a public hosts file from GitHub or jsDelivr. Those
requests contain no user data beyond a `TeddyGuard/1.0` user agent.

## What TeddyGuard does not do

- No analytics, telemetry, or crash reporting.
- No advertising ID access.
- No contacts, location, SMS, or storage permissions.
- No remote logging of the activity log.
- No traffic forwarding, so there is no TeddyGuard server that could see
  browsing history.

## Permissions

| Permission | Why |
| --- | --- |
| `INTERNET` | DNS over HTTPS and filter updates |
| `ACCESS_NETWORK_STATE` | Detect whether a network is available |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Keep the DNS filter alive |
| `POST_NOTIFICATIONS` | Show the ongoing protection notification |
| VPN consent (system) | Create the TUN interface that receives DNS |

The app does not request `QUERY_ALL_PACKAGES`; it uses the launcher `queries`
entry to list apps for the exclusion picker.

## Private DNS

If Android's Private DNS is set to a hostname, Android uses its own
DNS-over-TLS connection and bypasses the VPN DNS server. TeddyGuard detects
this and shows a warning with a shortcut to the system setting. Set Private
DNS to **Automatic** or **Off** if you want every lookup to pass through the
filter.

## Limits of the guarantee

- The public resolver still sees DNS names. Use a resolver you trust, or turn
  protection off when that matters.
- An app can bypass system DNS with its own encrypted resolver. TeddyGuard
  cannot inspect that traffic and does not try to.
- The activity log shows domains, which can reveal which apps you use. It is
  local and temporary, but it is visible to anyone with access to the unlocked
  device.
