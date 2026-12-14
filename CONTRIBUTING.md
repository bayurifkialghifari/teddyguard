# Contributing

Thanks for taking a look at TeddyGuard. The project is small and deliberately
stays that way.

## Before you start

- Read [AGENTS.md](AGENTS.md), [DESIGN.md](DESIGN.md), and
  [PRD.md](PRD.md).
- For anything larger than a bug fix, open an issue first. Features that turn
  TeddyGuard into a full VPN or a general content filter are out of scope.
- Be honest about what DNS filtering can do. Do not add claims that YouTube,
  Spotify, or sponsored Google results are blocked.

## Development

Requirements: JDK 21 and Android SDK 36. See [docs/building.md](docs/building.md).

```bash
./gradlew testDebugUnitTest assembleDebug
```

Keep `vpn/DnsPacket.kt` and `filter/DomainMatcher.kt` free of Android imports
so the unit tests stay fast.

## Pull requests

- Keep the change focused. Separate refactors from behavior changes.
- Add or update unit tests when touching packet parsing or domain matching.
- Add strings to both `values/strings.xml` and `values-in/strings.xml`.
- Check the UI in light and dark mode.
- Describe the device and Android version used for manual testing.
- Update [CHANGELOG.md](CHANGELOG.md) under an `Unreleased` heading if the
  change is user-visible.

## Commit messages

Short imperative subject, then a body explaining why when needed:

```
Add TCP DNS fallback

Some resolvers truncate large replies and clients retry over TCP. Parse the
length prefix and forward the query through the same DoH path.
```

## Reporting bugs

Include:

- app version (from **Menu → How it works** or the release tag);
- Android version and device model;
- whether the VPN is active;
- the domain that misbehaved, if it appears in the activity log.

Do not paste a full log that contains personal domains you do not want to
share. Redact what you need to.

## License

By contributing you agree that your changes are licensed under GPL-3.0, the
same license as the project.
