# Architecture and Technical Guide

Technical notes for contributors and curious users covering how the ZTE MC7500 ODU Signal Monitor app is structured, styled, built, versioned, and secured.

For the OpenWrt ubus JSON-RPC protocol itself, see [API.md](API.md). For the vendor script to Kotlin symbol map, see [REFERENCE-SCRIPT.md](REFERENCE-SCRIPT.md).

## Project structure

```text
ZTE-MC7500/
├── .github/
│   ├── ISSUE_TEMPLATE/          # Bug report and feature request forms (.yml)
│   └── PULL_REQUEST_TEMPLATE.md # Pull request checklist
├── app/
│   ├── src/main/java/com/example/odumonitor/
│   │   ├── data/                # Models, OkHttp ubus API service, local stores, repository
│   │   ├── notification/        # Notification channel and background alert manager
│   │   ├── service/             # Foreground monitor service
│   │   ├── ui/                  # Compose UI: theme, dashboard, radio, odu, settings, common
│   │   ├── util/                # 3GPP channel-to-frequency converter
│   │   ├── widget/              # Jetpack Glance widgets (2x2 compact and 4x4 detailed)
│   │   └── worker/              # WorkManager background sync workers
│   └── build.gradle.kts         # Module build, build types, versioning, signing logic
├── docs/
│   ├── screenshots/             # Screenshots embedded in README.md
│   ├── API.md                   # ubus JSON-RPC API specification and write payload contract
│   ├── ARCHITECTURE.md          # This document
│   └── REFERENCE-SCRIPT.md      # Vendor script to Kotlin symbol map
├── CODE_OF_CONDUCT.md
├── CONTRIBUTING.md
├── SECURITY.md
├── LICENSE
├── version.properties
└── README.md
```

## Networking and telemetry engine

All router traffic goes over HTTPS to the OpenWrt `ubus` endpoint using OkHttp and Kotlinx Serialization JSON.

- **Tiered polling hub (`OduTelemetryHub`):** runs one shared `StateFlow` polling loop for the app and widgets. Fast radio, WAN, and traffic metrics poll on every tick (`1s`, `3s`, or `5s`). Slow gateway metadata (connected devices, CPU temperature, uptime) polls every `45s`. Static SIM info and `zwrt_common_info.common_config` load once per session or host, or on manual refresh.
- **Guest RF mode:** when no router login is configured, the app skips login-gated cards (`Throughput`, `Link integrity`, `Gateway`), keeps working RF and carrier aggregation telemetry visible, shows a `GUEST RF` badge in the top bar, and renders a sign-in prompt.
- **Keep-alive recovery:** retries once with `Connection: close` when an HTTP keep-alive connection throws `ProtocolException`.
- **Diagnostics readout:** **Settings > System** includes a sanitized diagnostics copy action using firmware, model, and hardware values from `zwrt_common_info.common_config`.
- **Notification service:** uses a custom monochrome status-bar icon (`ic_stat_signal`), compact active-band header text, and expandable `BigTextStyle` alerts for band changes, WAN IP changes, and offline states.

## Radio and band lock implementation

The Radio tab reads current modem state from the router instead of relying on hardcoded operator presets.

- **Free-form band inputs (`RadioInput.kt`):** multi-select toggles fill comma-separated band fields (`KeyboardType.Phone`), pre-filled from the active lock or serving band reported by the router.
- **SKU band discovery:** reads `/js/config/config.js` and then `/js/config/<DEVICE>/config.js` (unauthenticated) to adapt quick-lock buttons, `Auto` unlock targets, `AUTO` badges, and unsupported-band warnings to the bands advertised by that MC7500 firmware.
- **Band lock methods:** 4G uses `nwinfo_set_lte_ext_band`; 5G uses `nwinfo_set_sa_bandlock` (primary `nr5g_sa_band_lock`, with best-effort NSA sync when the firmware reports a separate `nr5g_nsa_band_lock`).
- **Cell locks and recovery:** supports 4G (`PCI` + `EARFCN`) and 5G (`PCI` + `ARFCN` + `Band`) cell locks plus a reset action that runs the four verified unlock calls sequentially. Every radio write passes through a confirmation dialog showing exact values and a restart notice before calling `ubus`.
- **Write payload tests:** payload builders live in `data/remote/UbusPayloads.kt` and are verified statically and through unit tests (`UbusPayloadsTest`), never exercised against a live ODU during development. See the contract table in [API.md](API.md#write-payload-contract).

## Widget implementation (Jetpack Glance)

Both widgets sync with the app's theme setting (`System`, `Glacier Light`, or `Slate Dark`) and pull live updates through `WidgetUpdateManager`.

- **`OduCompactWidget` (2x2):** stacked 5G NR and 4G LTE cards showing RSRP, signal quality dot, band pill, and `SNR / RSRQ / PCI` metadata.
- **`OduDetailedWidget` (4x4):** 2x2 grid covering 5G NR, 4G LTE, packet integrity (loss percentage, drops, errors, RX/TX split), and traffic/gateway status (DL/UL speed, daily quota, WAN IP, CPU temperature).

## UI design system: Alpine Bulletin

The interface uses Material 3 with a daylight-legible technical bulletin layout, flat `1dp` hairline borders (`14dp` cards, `8dp` controls), and zero drop shadows.

- **Glacier Light:** `#F1F5F9` canvas, `#FFFFFF` cards, `#0F172A` ink, `#0284C7` ocean blue accent.
- **Slate Dark:** `#0B1120` canvas, `#131C31` cards, `#F8FAFC` ink, `#38BDF8` sky blue accent.
- **Theme modes:** `System` (default), `Glacier Light`, and `Slate Dark`, shared across all app screens and both Glance widgets.
- **Charts:** `132dp` interactive dual-line throughput and RF history charts backed by SQLite, with Y-axis tick gutters, wall-clock X-axis timestamps (`HH:mm:ss` on `1m`, `HH:mm` on `5m` to `24h`), Good/Fair/Poor RF threshold bands, tap/drag crosshair scrubbing, and a shared `ChartTimeRangeBar` (`1m` to `24h`).
- **Packet integrity thresholds:** severity badges use `CLEAN`, `MINOR` (`< 0.1%`), `ERRORS` (`0.1%` to `1%`), and `DROPS` (`>= 1%`).
- **Navigation and layout:** Settings (`Router`, `Display`, `Widget`, `System`) and Radio (`Mode`, `4G Band`, `5G Band`, `Cell Lock`) use pinned `InstrumentTabStrip` tabs under a compact dynamic top bar. Monitor cards are collapsible, flush left-aligned with trailing drag grips, live collapsed summaries, and `PCI / EARFCN` neighbor cell formatting.
- **Localization:** all user-facing strings live in `res/values/strings*.xml` (English) and `res/values-in/strings*.xml` (Bahasa Indonesia). Users can pick `System`, `Indonesia`, or `English` under **Settings > Display**.
- **Typography:** uses **Barlow** under the SIL Open Font License 1.1 (`app/src/main/assets/licenses/OFL_barlow.txt`).
- **Adaptive icon:** warm bone canvas, white paper tile with hairline border, charcoal and green signal bars, and Android 13+ monochrome themed icon support.
- **Motion:** state-change transitions only (`RetroMotion.layout` and `RetroMotion.value`), honoring Android's "Remove animations" setting and battery saver.

## Building from source

### Prerequisites

- JDK 17
- Android SDK platform 34 (Build Tools 34.0.0+)
- Android device running Android 8.0 (API 26) or newer

### Build commands

```bash
# Release APK (Linux / macOS)
./gradlew assembleRelease

# Release APK (Windows PowerShell)
.\gradlew assembleRelease

# Debug APK (installs side-by-side as com.ourkode.odumonitor.debug)
./gradlew assembleDebug
```

The debug build type sets `applicationIdSuffix = ".debug"`, `versionNameSuffix = "-debug"`, and app label `ODU Monitor (Debug)`, so debug and release builds can live on the same device without signature conflicts.

The release APK is written to:

```text
app/build/outputs/apk/release/app-release.apk
```

If `release.keystore` is not present at the repo root, Gradle falls back to the debug signing config so local release builds remain installable.

Install over ADB:

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

## Automated Git versioning

The project uses semantic versioning (`MAJOR.MINOR.PATCH`) paired with an automatic build number derived from Git history:

- **Version file:** [version.properties](../version.properties) stores `VERSION_MAJOR`, `VERSION_MINOR`, and `VERSION_PATCH`.
- **`versionName`:** formatted as `$VERSION_MAJOR.$VERSION_MINOR.$VERSION_PATCH`.
- **`versionCode`:** computed on each build from `git rev-list --count HEAD`, so every commit increments it automatically.
- **In-app footer:** Settings displays the active version and build count, for example `ZTE ODU Monitor v1.9.0 (build 101)`.

Gradle helper tasks:

```bash
# Print current version name, version code, and commit hash
./gradlew printVersion

# Increment patch version (e.g., 1.2.0 -> 1.2.1)
./gradlew bumpPatch

# Increment minor version and reset patch (e.g., 1.2.1 -> 1.3.0)
./gradlew bumpMinor

# Increment major version and reset minor and patch (e.g., 1.3.0 -> 2.0.0)
./gradlew bumpMajor
```

## Security and privacy internals

This app sends no analytics, crash reports, or third-party telemetry. It contacts only two endpoints: the ZTE MC7500 on your local network and GitHub Releases (`api.github.com/repos/OurKode/ZTE-MC7500/releases/latest`) for optional update checks.

- **Credential storage:** router host, username, and password are stored in a dedicated preferences file, each encrypted with AES-256-GCM under an Android keystore key (`AesGcmCipher`, 12-byte random IV per value, 128-bit tag). The "log in to the router" toggle is stored as a plain boolean. Older plaintext entries migrate on first read and are deleted. If the keystore is unavailable, credentials stay in memory for the session only.
- **Logging:** warning logs record only keystore/decryption availability (`SecureCredentialStore`), non-secret status codes and exception class names (`OduApiService`), and fetch or persistence errors including the configured host (`OduRepository`). Passwords, password hashes, session tokens, and request bodies are never logged.
- **Backups disabled:** `android:allowBackup="false"` prevents extraction of app preferences via `adb backup`.
- **HTTPS and certificate pinning:** `network_security_config.xml` sets `cleartextTrafficPermitted="false"` with no HTTP fallback. Because the router uses a self-signed certificate, `RouterTrustManager` and `CertificatePinStore` apply Trust-On-First-Use (TOFU) pinning per peer and reject later changes. Use **Forget pinned certificate** in **Settings > Router** after a router reset or replacement. Session `HttpOnly` `webtoken` cookies stay in memory (`RouterCookieJar`) and clear on session reset.
- **In-app updater checks:** release checks use OkHttp's default system CA trust anchors (never the router TOFU trust manager). Downloads require HTTPS, enforce a GitHub host allowlist on both the initial URL and final redirect, cap downloads at 50 MB, check `SHA-256` when the release asset provides a `digest`, and verify the APK package name before starting the installer. It also handles resuming after the unknown-sources permission prompt.

To report a vulnerability privately, see [SECURITY.md](../SECURITY.md).
