# ZTE MC7500 ODU Signal Monitor & Widget

[![GitHub Release](https://img.shields.io/github/v/release/OurKode/ZTE-MC7500?style=flat-square&color=blue)](https://github.com/OurKode/ZTE-MC7500/releases)
[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026%2B)-green?style=flat-square)](https://developer.android.com)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg?style=flat-square)](LICENSE)

An Android application and homescreen widget suite (Jetpack Glance) built for monitoring, diagnosing, and controlling ZTE MC7500 5G/4G Outdoor Units (ODUs) in real time.

---

## Screenshots

| Monitor | Radio | Settings |
| :---: | :---: | :---: |
| ![Monitor](docs/screenshots/monitor.png) | ![Radio](docs/screenshots/radio.png) | ![Settings](docs/screenshots/settings.png) |

---

## Key Features

- **Authenticated Gateway Telemetry**:
  - Live download and upload throughput rates in Kbps/Mbps/Gbps with peak tracking.
  - Dual-line throughput and RF history charts (`1m` to `24h` windows) backed by local SQLite.
  - Daily and monthly data quota consumption tracking (`RX + TX` total with `↓ RX · ↑ TX` breakdown matching widgets).
  - Public WAN IP address and SIM card phone number (MSISDN) display.
  - Gateway hardware health metrics, including CPU temperature, connected devices, device uptime, and firmware/model/hardware readout (`zwrt_common_info.common_config`) with a sanitized **Copy diagnostics** button in **Settings → System**.
- **Guest RF Mode**:
  - When connected without signing in, hides login-gated cards (`Throughput`, `Link integrity`, `Gateway`), surfaces working RF/CA telemetry with a compact sign-in prompt, and shows a `GUEST RF` indicator in the Top Bar.
- **Packet Integrity & Customizable Monitor**:
  - Tracks daily `RX`/`TX` packet drops, errors, loss percentage, and ratio-based link severity badges (`CLEAN`, `MINOR` `< 0.1%`, `ERRORS` `0.1%–1%`, `DROPS` `>= 1%`).
  - Flush left-aligned collapsible cards with trailing drag grips, full-header tap-to-expand, live colored collapsed summaries, and neighbor cell formatting (`PCI · EARFCN`).
- **High-Efficiency JSON-RPC Engine**:
  - HTTPS-only communication with the OpenWrt ubus subsystem on ZTE MC7500 using Trust-On-First-Use (TOFU) certificate pinning and a certificate pin reset option in Settings.
  - Single process-wide `StateFlow` polling hub (`OduTelemetryHub`) with tiered ubus cadence (fast metrics every tick, slow metadata every `45s`, static SIM & `common_config` once per session/host) and single `Connection: close` retry on HTTP keep-alive `ProtocolException`.
- **Radio & Band Control Tools**:
  - Bearer network selection: Auto (`5G/4G/3G`), `5G NSA`, `5G SA only`, or `4G LTE only`.
  - Multi-select 4G LTE (`nwinfo_set_lte_ext_band`) and 5G NR (`nwinfo_set_sa_bandlock`, primary `nr5g_sa_band_lock` with best-effort NSA sync when reported by firmware) band toggles that fill the comma-separated input (`KeyboardType.Phone`), pre-filled from live active router state, with auto-discovered supported bands per MC7500 firmware SKU (`/js/config/config.js` → `/js/config/<DEVICE>/config.js`) and live lock status (`B3, B5` / `n41, n40` / `AUTO`) shown on both Monitor and Radio tabs.
  - Momentary cell locking (PCI and EARFCN/ARFCN) and a one-tap **Reset all band & cell locks** recovery button (runs the four verified unlock calls sequentially) with confirmation dialogs and restart notices on every modem write.
- **In-App OTA Updater**:
  - Checks GitHub Releases (`OurKode/ZTE-MC7500`) for signed APKs with HTTPS host allowlist, redirect validation, `SHA-256` checksum verification, package validation, formatted release notes, and unknown-sources permission resume.
- **Real-Time System Notifications**:
  - Custom monochrome signal status-bar icon (`ic_stat_signal`) with compact active-band header text and expandable `BigTextStyle` telemetry for band changes, WAN IP changes, and offline alerts.
- **Homescreen Widgets (Jetpack Glance)**:
  - `OduCompactWidget` (2x2): Stacked 5G NR and 4G LTE network detail cards with RSRP, signal quality dot, band pill, and compact `SNR · RSRQ · PCI` metadata.
  - `OduDetailedWidget` (4x4): 2x2 bento grid with 5G NR, 4G LTE, Packet Integrity (loss %, drops, errors, RX/TX split), and Traffic & Gateway (DL/UL speed, daily quota, WAN IP, CPU temp), synchronized with the app's `System` / `Glacier Light` / `Slate Dark` theme.

---

## Radio & Band Lock Controls

The Radio tab reads current modem state directly from the router and lets you write band and cell locks without rigid presets:

- **Free-form band lists** (`RadioInput.kt`): enter comma-separated band numbers for 4G LTE (`nwinfo_set_lte_ext_band`) and 5G NR (`nwinfo_set_sa_bandlock`, prioritizing `nr5g_sa_band_lock` with optional best-effort NSA sync when the router reports a separate `nr5g_nsa_band_lock`), pre-filled from the router's live active lock or serving band rather than hardcoded templates or operator presets. Quick-lock buttons, `Auto` unlock targets, `AUTO` badges, and unsupported-band warnings adapt automatically to the bands advertised by each MC7500 firmware via `/js/config/config.js` → `/js/config/<DEVICE>/config.js`.
- **Momentary cell locking**: lock onto a specific 4G (`PCI` + `EARFCN`) or 5G (`PCI` + `ARFCN` + `Band`) cell, or unlock back to automatic selection.
- **Confirmation & restart notices on every write**: every mode, band, or cell change opens a confirmation dialog with the exact values and a device-restart warning before sending the ubus command, followed by a success dialog once applied.

---

## Interface: Alpine Bulletin

The UI uses a clean, daylight-legible technical bulletin design system built on Material 3:

- **Glacier Light & Slate Dark**: `Glacier Light` (`#F1F5F9` canvas, `#FFFFFF` cards, `#0F172A` ink, `#0284C7` Ocean Blue accent) and `Slate Dark` (`#0B1120` canvas, `#131C31` cards, `#F8FAFC` ink, `#38BDF8` Sky Blue accent), `1dp` hairline borders (`14dp` cards, `8dp` controls), zero drop shadows, and semantic RF threshold colors.
- **Interactive 132dp telemetry charts**: Y-axis tick gutters, wall-clock X-axis timestamps (`HH:mm:ss` on `1m`, `HH:mm` on `5m–24h`), subtle Good/Fair/Poor RF threshold bands, tap/drag crosshair scrubbing with exact tooltips, and a shared `ChartTimeRangeBar` (`1m–24h`) on Monitor.
- **System-synchronized theming**: three selectable modes in Settings — `System` (default, follows Android light/dark mode), `Glacier Light`, and `Slate Dark` — synchronized across all app screens and both Glance widgets.
- **Tabbed Settings & Radio**: Settings (`Router`, `Display`, `Widget`, `System`) and Radio (`Mode`, `4G Band`, `5G Band`, `Cell Lock`) use pinned `InstrumentTabStrip` navigation directly under a compact dynamic Top Bar, with flat monospace status readouts and a confirmation dialog before clearing local chart history.
- **Bahasa Indonesia & English**: full `values/` and `values-in/` localization with an in-app language switcher (`System` / `Indonesia` / `English`) under **Settings → Display**.
- **Adaptive launcher icon**: warm bone canvas, white paper tile with hairline border, charcoal/green signal bars, and Android 13+ monochrome themed icon support.
- **Motion discipline**: state changes only (`RetroMotion.layout` / `RetroMotion.value`), honoring Android's "Remove animations" setting and battery saver.

All user-facing copy lives in `res/values/strings*.xml` (English) and `res/values-in/strings*.xml` (Bahasa Indonesia). No text is hardcoded in composables.

---

## Automated Git Versioning System

The repository uses a semantic versioning scheme (`MAJOR.MINOR.PATCH`) integrated directly with Git commit history:

- **Version Declaration**: Configured in [version.properties](version.properties).
- **Automated Build Number (`versionCode`)**: Derived dynamically on each build from the total Git commit count (`git rev-list --count HEAD`). Every commit increments the build number automatically.
- **Version Name (`versionName`)**: Formatted as `$VERSION_MAJOR.$VERSION_MINOR.$VERSION_PATCH`.
- **In-App Display**: The settings panel footer dynamically shows the active version, for example `ZTE ODU Monitor v1.9.0 (build 101)`.

### Gradle Tasks for Version Management

```bash
# Print current version, code, and commit hash
./gradlew printVersion

# Increment patch version (e.g., 1.2.0 -> 1.2.1)
./gradlew bumpPatch

# Increment minor version and reset patch (e.g., 1.2.1 -> 1.3.0)
./gradlew bumpMinor

# Increment major version and reset minor and patch (e.g., 1.3.0 -> 2.0.0)
./gradlew bumpMajor
```

---

## Building and Installation

### Prerequisites
- JDK 17
- Android SDK with API 34 platform (Build Tools 34.0.0+)
- Android device running Android 8.0 (API level 26) or newer

### Compiling the Release APK

```bash
# Linux / macOS
./gradlew assembleRelease

# Windows PowerShell
.\gradlew assembleRelease
```

The compiled release package is written to:
```
app/build/outputs/apk/release/app-release.apk
```

The Gradle script includes default release signing fallback, allowing the output APK to be installed immediately without certificate errors.

### Installing via ADB

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

---

## Privacy and Security

This app sends no analytics, no crash reports, and no telemetry to third parties. It
talks to two endpoints only: the ZTE MC7500 on your own network, and GitHub Releases
(`api.github.com/repos/OurKode/ZTE-MC7500/releases/latest`) for optional in-app APK
update checks.

- **Credentials**: the router host, username and password are stored in a separate
  preferences file, each encrypted with AES-256-GCM under a key that stays inside the
  Android keystore (`AesGcmCipher`, 12-byte random IV per value, 128-bit tag). The
  "log in to the router" switch is a plain boolean in the same file; it is a setting,
  not a secret. Plaintext values from older builds are migrated on first read and
  deleted. If the keystore is unavailable, credentials are kept in memory for the
  session only and never written as plaintext.
- **No credential logging**: warning logs are limited to keystore/decryption
  availability in `SecureCredentialStore`, non-secret write/elevation status codes and
  exception class names in `OduApiService`, and fetch/persistence failures (including
  the configured host) in `OduRepository`. No password, password hash, session token or
  request body is logged.
- **Backups are off** (`android:allowBackup="false"`), so preferences are not extractable
  through `adb backup`.
- **HTTPS-only transport with TOFU pinning**: `network_security_config.xml` sets
  `cleartextTrafficPermitted="false"` with no HTTP downgrade fallback. Because the router
  presents a self-signed certificate, `RouterTrustManager` / `CertificatePinStore` pin
  the first certificate seen per peer and reject any later change; use **"Forget pinned
  certificate"** in **Settings → Router** after a router reset or replacement. Session
  `HttpOnly` `webtoken` cookies are kept in memory only (`RouterCookieJar`) and cleared
  on session reset.
- **In-app updater verification**: update checks use OkHttp's default system CA trust
  anchors (never the router's TOFU trust manager). Downloads require HTTPS, validate the
  initial URL and final redirect against a GitHub host allowlist, enforce a 50 MB cap,
  verify `SHA-256` when the release asset includes a `digest`, and verify the APK
  package name before launching the installer.
- **Radio writes always confirm**: band and cell locks pass through a confirmation
  dialog, and every write payload is covered by unit tests.

If you find a security problem, please open a private report rather than a public issue
(see [SECURITY.md](SECURITY.md)).

---

## Technical API Documentation

Comprehensive technical specifications of the ZTE MC7500 internal OpenWrt ubus JSON-RPC protocol are documented in [docs/API.md](docs/API.md):
- Mandatory HTTP headers and gateway endpoints
- Double-SHA256 salted password hashing algorithm
- Batch telemetry JSON request and response payloads
- 4G LTE and 5G NR band locking payloads (`nwinfo_set_lte_ext_band`, `nwinfo_set_sa_bandlock`)
- 3GPP channel-to-frequency conversion formulas (TS 36.101 and TS 38.104)

[docs/REFERENCE-SCRIPT.md](docs/REFERENCE-SCRIPT.md) maps the vendor script
(`zte-script-ng.js`) to the Kotlin symbols that implement it, and records which device
fields are verified and which are still unused. When the two documents disagree, the
script is authoritative.

### Write payload contract

Radio write calls are verified directly against the MC7500 (`MC8830` firmware)
web UI (`service_rpc.js` / `developer_options.js`), which supersedes
`zte-script-ng.js` where they differ. The payload builders live in
`data/remote/UbusPayloads.kt` and are covered by unit tests:

| Action | ubus method | Keys |
| --- | --- | --- |
| Bearer mode | `nwinfo_set_netselect` | `net_select` |
| 4G band lock | `nwinfo_set_lte_ext_band` | `lte_band` |
| 5G SA band lock | `nwinfo_set_sa_bandlock` | `nr5g_sa_band_lock` |
| 5G NSA band lock | `nwinfo_set_sa_bandlock` | `nr5g_band`, `nr5g_type` (`"1"`) |
| 4G cell lock | `nwinfo_lock_lte_cell` | `lock_lte_pci`, `lock_lte_earfcn`, `source_module` |
| 5G cell lock | `nwinfo_lock_nr_cell` | `lock_nr_pci`, `lock_nr_earfcn`, `lock_nr_cell_band`, `source_module` |

All values are sent as strings (`source_module` is `"web"`). Unlocking a cell
is the same call with zeroes. These payloads were verified statically against
the router's JS and unit tests; no write was executed against a live ODU during
development.

---

## Project Structure

```
ZTE-MC7500/
├── .github/
│   ├── ISSUE_TEMPLATE/   # Bug report and feature request Issue Forms (.yml)
│   └── PULL_REQUEST_TEMPLATE.md # Pull request checklist
├── app/
│   ├── src/main/java/com/example/odumonitor/
│   │   ├── data/         # Data models, OkHttp API service, and repository
│   │   ├── notification/ # Notification channel and background alert manager
│   │   ├── service/      # Foreground monitor service
│   │   ├── ui/           # Compose UI: theme, dashboard, radio, settings, common
│   │   ├── util/         # 3GPP frequency converter
│   │   ├── widget/       # Glance homescreen widgets (2x2 & 4x4)
│   │   └── worker/       # WorkManager background sync workers
│   └── build.gradle.kts  # Application module build and release logic
├── docs/
│   ├── screenshots/      # App screenshots embedded in README
│   ├── API.md            # Complete ubus JSON-RPC API specification
│   └── REFERENCE-SCRIPT.md  # Vendor script to Kotlin symbol map
├── CODE_OF_CONDUCT.md    # Community conduct guidelines
├── CONTRIBUTING.md       # Contribution guidelines
├── SECURITY.md           # Supported versions and vulnerability reporting
├── LICENSE               # MIT License
├── version.properties    # Semantic version configuration
└── README.md             # Project documentation
```

---

## License

This project is licensed under the MIT License. See the [LICENSE](LICENSE) file for details.

The interface uses **Barlow**, provided by the Barlow Project Authors under the SIL
Open Font License 1.1. The full text ships with the app at
`app/src/main/assets/licenses/OFL_barlow.txt`.
