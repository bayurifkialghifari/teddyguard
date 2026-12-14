# Filters and matching

## Sources

The bundled list is derived from the
[StevenBlack hosts](https://github.com/StevenBlack/hosts) project, which
combines several ad and tracker lists under the MIT license. Only the blocked
hostnames are kept; the `0.0.0.0` prefix, comments, and blank lines are
removed. The result is a plain text file with one domain per line:

```
app/src/main/assets/blocklist.txt
```

The list is about 1.9 MB and contains 90,755 domains. It is packaged in the
APK, so the first launch needs no network.

## Runtime representation

At startup `BlocklistRepository` does the following:

1. Loads the allowlist from `SharedPreferences`.
2. Uses `filesDir/filters.txt` if it exists and contains at least 1,000 valid
   rules.
3. Otherwise loads `assets/blocklist.txt`.
4. Parses domains into a `HashSet<String>`.
5. Builds a `DomainMatcher` from the block set and the allowlist snapshot.
6. Publishes the rule count through `RuntimeState.filterRules`.

Parsing accepts three forms:

| Input | Result |
| --- | --- |
| `doubleclick.net` | `doubleclick.net` |
| `0.0.0.0 doubleclick.net` | `doubleclick.net` |
| `# comment` or `! comment` | skipped |

Invalid domains are dropped. This makes the same parser work for the bundled
plain list and for the upstream hosts file.

## Matching

Matching is suffix based. For a query `ads.g.doubleclick.net`, the matcher
checks:

```
ads.g.doubleclick.net
g.doubleclick.net
doubleclick.net
net
```

Any match blocks the query. The single-label public suffix (`net`) is never
present in the list, so normal domains are unaffected.

Precedence:

1. The allowlist is checked first.
2. A domain on the allowlist is allowed even if the block list matches it.
3. Allowing `example.com` also allows `api.example.com`, because the allowlist
   uses the same suffix walk.

Both lists are normalized: lowercase, no trailing dot, no wildcard syntax.

## Updates

**Menu → Update filters** downloads the current StevenBlack hosts file:

1. `https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts`
2. `https://cdn.jsdelivr.net/gh/StevenBlack/hosts@master/hosts` (fallback)

Requirements for a successful update:

- the HTTP response is successful;
- parsing yields at least 1,000 rules.

The new list is written to a temporary file and then renamed over
`filesDir/filters.txt`, so a failed or partial download cannot corrupt the
active list. The in-memory matcher is replaced only after the file is in
place. The update timestamp is stored in `teddyguard_filters` and shown in the
menu.

If both URLs fail, the previous list remains active and the app shows an
error. If the stored file is ever missing or too small, the bundled list is
used again.

## Refreshing the bundled list

To rebuild the asset:

```bash
curl -L https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts \
  | grep -E '^0\.0\.0\.0 ' \
  | awk '{ print $2 }' \
  | grep -v '^0\.0\.0\.0$' \
  | sort -u > app/src/main/assets/blocklist.txt
wc -l app/src/main/assets/blocklist.txt
```

Update the rule count in `README.md` and `CHANGELOG.md` if it changed
significantly. The app reads the real count at runtime, so the UI itself needs
no edit.

## Why some ads survive

A DNS filter can only block names that the app asks the system to resolve.
It cannot see:

- ads served from the same hostname as the content (YouTube, Spotify, Google
  Search);
- apps that ship their own DoH/DoT resolver and never call the system
  resolver;
- names cached before protection was enabled.

The activity log is the source of truth: if a domain never appears there,
TeddyGuard never saw the lookup.
