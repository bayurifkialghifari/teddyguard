# Troubleshooting

## Protection turns off immediately

- Android may have revoked the VPN consent. Open the app and tap the toggle
  again; the system prompt should reappear.
- Another VPN app may be active. Android only allows one VPN at a time unless
  the other app supports always-on lockdown.
- MIUI/HyperOS may kill background services. Open the app's battery settings
  and set **No restrictions**.

## Ads still appear

DNS filtering blocks domains, not individual pixels. Check the activity log:

- If the ad domain appears in the log and is blocked, the app should fail to
  load it. Some apps keep a cached copy.
- If the ad domain never appears, the app is probably using its own
  DNS-over-HTTPS resolver, or the ad comes from the same domain as the
  content.

Known cases that cannot be blocked at the DNS layer:

- YouTube ads.
- Spotify audio ads.
- Sponsored Google Search results.
- In-feed ads served by the same host as the feed.

## An app stopped working

1. Open the activity log and filter by **Blocked**.
2. Find the domain the app is trying to reach and tap **Allow**.
3. Retry the app.

If the domain does not appear, use **Menu → Excluded apps** to let that app
bypass TeddyGuard entirely.

## Strict Private DNS warning

When Android's Private DNS is set to a hostname, Android resolves through its
own DNS-over-TLS connection instead of the VPN DNS server. Set Private DNS to
**Automatic** or **Off** to let TeddyGuard see every lookup. The warning in
the app opens the system setting directly.

## No internet while protection is on

- Turn protection off. If the connection returns, the DoH resolver could not
  be reached. Check that the device has a working network and that the system
  clock is correct (TLS requires a valid time).
- TeddyGuard protects its own resolver sockets. If the resolver is unreachable,
  DNS falls back to `SERVFAIL`; it should not break non-DNS traffic.
- Reboot the device if the TUN interface was left in a bad state by a crash.

## Build fails with a missing SDK

Create `local.properties`:

```properties
sdk.dir=C\:\\Users\\you\\AppData\\Local\\Android\\Sdk
```

Or set `ANDROID_HOME`. The build needs platform 36 and build-tools 36.

## `INSTALL_FAILED_USER_RESTRICTED` on MIUI

Streamed installs are blocked on some MIUI builds. Push and use `pm`:

```bash
adb push app/build/outputs/apk/debug/app-debug.apk /data/local/tmp/teddyguard.apk
adb shell pm install -r -t /data/local/tmp/teddyguard.apk
```

If that also fails, enable **Install via USB** in Developer options.

## `Injecting to another application requires INJECT_EVENTS permission`

Some MIUI builds block `adb shell input` and `monkey`. Use `uiautomator dump`
to inspect the UI, or enable **USB debugging (Security settings)** in Developer
options to allow input injection.

## Wireless ADB disconnects

Reconnect with the current port shown in **Developer options → Wireless
debugging**:

```bash
adb connect 192.168.1.2:42863
adb devices
```

## The Quick Settings tile does nothing

Some OEM panels do not honor `cmd statusbar click-tile`. Tap the tile in the
shade. If the tile is missing, add it from the edit screen. If VPN consent has
not been granted, the tile opens the app instead of starting the service.
