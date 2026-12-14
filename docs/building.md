# Building

## Requirements

- JDK 21 (the Android Studio JBR works)
- Android SDK with platform 36 and build-tools 36
- Gradle 8.14.3 (the wrapper is included)
- An Android 8.0+ device or emulator for testing

`local.properties` must point at the SDK:

```properties
sdk.dir=C\:\\Users\\you\\AppData\\Local\\Android\\Sdk
```

## Debug build

PowerShell:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Bash:

```bash
export JAVA_HOME=/path/to/jdk-21
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The debug APK is about 20 MB, most of which is the bundled block list and the
Compose runtime.

Some MIUI/HyperOS builds reject streamed installs with
`INSTALL_FAILED_USER_RESTRICTED`. Push the APK and install it with `pm`:

```bash
adb push app/build/outputs/apk/debug/app-debug.apk /data/local/tmp/teddyguard.apk
adb shell pm install -r -t /data/local/tmp/teddyguard.apk
```

## Tests

```bash
./gradlew testDebugUnitTest
```

The HTML report is written to
`app/build/reports/tests/testDebugUnitTest/index.html`.

## Release build

Create `keystore.properties` in the project root (gitignored):

```properties
storeFile=keystore/release.jks
storePassword=...
keyAlias=teddyguard
keyPassword=...
```

Then:

```bash
./gradlew assembleRelease
```

`app/build.gradle.kts` reads `keystore.properties` from the project root. If
any of the four values is missing, the release build is unsigned. CI passes the
same values as `TEDDYGUARD_*` environment variables, so local and CI APKs use
the same certificate. See `.github/workflows/release.yml`.

### Version overrides

The defaults live in `app/build.gradle.kts` (currently `1.0.1` / `10001`). A release run can
override them:

```bash
./gradlew assembleRelease -PappVersionName=1.2.3 -PappVersionCode=10203
```

The release workflow derives both values from the pushed tag.

### Generate a keystore

PKCS#12 uses the same password for the store and the key:

```bash
keytool -genkeypair -v \
  -keystore keystore/release.jks \
  -alias teddyguard \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -storetype PKCS12 -storepass "$STORE_PASSWORD" -keypass "$STORE_PASSWORD" \
  -dname "CN=TeddyGuard, OU=Mobile, O=Karuhun Developer, L=Jakarta, C=ID"
```

Verify a signed APK:

```bash
# Linux or macOS
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --print-certs \
  app/build/outputs/apk/release/app-release.apk

# Windows
& "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat" verify --print-certs `
  app\build\outputs\apk\release\app-release.apk
```

Changing the signing key forces every installed user to uninstall the old app
first.

## CI

`.github/workflows/ci.yml` runs on every push and pull request to `main`:

1. runs `testDebugUnitTest`;
2. builds a debug APK;
3. uploads the APK and test report as artifacts.

`.github/workflows/release.yml` runs on tags matching `v*` (or manually with a
tag input):

1. resolves `versionName` and `versionCode` from the tag;
2. runs unit tests;
3. builds a signed release APK when signing secrets exist, otherwise a debug
   fallback;
4. verifies the signature;
5. creates a GitHub release and attaches the APK.

### Signing secrets

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | Base64 of the keystore file |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias (`teddyguard`) |
| `KEY_PASSWORD` | Key password |

Base64 encode and upload:

```bash
base64 -w0 keystore/release.jks > keystore.b64
gh secret set KEYSTORE_BASE64 < keystore.b64
gh secret set KEYSTORE_PASSWORD
gh secret set KEY_ALIAS
gh secret set KEY_PASSWORD
```

Keep the keystore and passwords somewhere safe. Losing them means future
releases cannot update an installed app.

## Block list asset

`app/src/main/assets/blocklist.txt` contains one plain domain per line. It is
loaded at startup and parsed once. To refresh it manually, run:

```bash
curl -L https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts \
  | grep -E '^0\.0\.0\.0 ' \
  | awk '{ print $2 }' \
  | grep -v '^0\.0\.0\.0$' \
  | sort -u > app/src/main/assets/blocklist.txt
```

Commit the new asset with an updated rule count in the changelog.
