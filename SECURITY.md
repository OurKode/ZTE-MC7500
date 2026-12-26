# Security Policy

## Supported Versions

Only the latest release receives fixes. The app has no server component, so a fix ships
as a new APK.

| Version | Supported |
| --- | --- |
| 1.8.x (latest) | yes |
| older | no |

## Reporting a Vulnerability

Please use GitHub's private vulnerability reporting:

1. Open the repository's **Security** tab.
2. Choose **Report a vulnerability**.

Do not open a public issue for a security problem, and do not attach a real router
password, serial number or SIM identifier to a report. A sanitised request/response pair
is enough.

Expect an initial reply within a few days. This is a single-maintainer project, so there
is no formal SLA.

## What the App Stores

| Data | Where | Protection |
| --- | --- | --- |
| Router host, username, password | `secure_router_credentials` | AES-256-GCM per value (12-byte random IV, 128-bit tag), key kept in the Android keystore |
| Login on/off switch | `secure_router_credentials` | Plain boolean; a setting, not a secret |
| Pinned router certificates | `router_certificate_pins` | SHA-256 leaf certificate fingerprints keyed by peer host address; clearable in **Settings > Router** |
| Skin, language, chart toggles, card layout, polling, widget, notification and OTA check timestamp | `widget_preferences` | App-private storage, no secrets |
| Telemetry history (throughput, packet stats, RF metrics) | Local SQLite (`odu_monitor.db`) | App-private storage, retention is user-configurable |
| Downloaded OTA APK | App cache (`updates/`) | Temporary file shared only through `FileProvider`; deleted before the next download |
| Cached widget state | Glance state | App-private storage |

Plaintext credentials from older builds are migrated into `secure_router_credentials`
once and removed from `widget_preferences`. If the Android keystore is unavailable,
credentials stay in memory for the session and are not written as plaintext.

## Network Peers and Logging

The app sends no analytics, crash reports or telemetry to third parties. It talks to two
endpoints only:

- **Configured ZTE MC7500** (`192.168.254.1` by default): HTTPS only.
  `network_security_config.xml` sets `cleartextTrafficPermitted="false"` with system trust
  anchors and no HTTP fallback. Because the router presents a self-signed certificate,
  `RouterTrustManager` and `CertificatePinStore` pin the first leaf certificate seen per
  peer host (trust on first use) and reject later changes. Band capability discovery reads
  `/js/config/config.js` and `/js/config/<DEVICE>/config.js` over the same pinned HTTPS
  client, with path-traversal validation on `<DEVICE>` and a 256 KB read cap.
- **GitHub Releases** (`api.github.com/repos/OurKode/ZTE-MC7500/releases/latest`): checks
  for APK updates (startup checks are throttled to once every 6 hours) using OkHttp's
  default system CA trust anchors, never the router's TOFU trust manager. Downloads
  require HTTPS, validate both the initial URL and the final redirect target against an
  allowlist (`github.com`, `api.github.com`, `objects.githubusercontent.com`,
  `release-assets.githubusercontent.com` and `*.githubusercontent.com`), cap downloads at
  50 MB, check `SHA-256` when the release asset supplies a `digest`, and verify that the
  downloaded APK package name matches this app before opening the system installer.

Warning logs are limited to keystore/decryption availability in `SecureCredentialStore`,
non-secret write/elevation status codes and exception class names in `OduApiService`, and
fetch/persistence failures (including the configured host) in `OduRepository`. No
password, password hash, session token or request body is logged.

## Known Limitations

- **Trust on first use (TOFU) and disabled hostname verification for the router.**
  Because the router's self-signed certificate CN does not match its local IP or
  hostname, the router `OkHttpClient` disables hostname verification and relies on the
  pinned leaf certificate fingerprint. Changes after pinning are rejected until you tap
  **Forget pinned certificate** in **Settings > Router**, but the first connection to a new host can
  be intercepted by an active attacker on the LAN. The updater client does not disable
  hostname verification.
- **Empty-host TLS overload edge case.** If `CertificatePinVerifier.verify` is ever
  called with no peer host (the 2-argument `checkServerTrusted` overload) before any pin
  exists, it returns without pinning or rejecting the certificate. Once at least one pin
  is stored, unpinned certificates on that path are rejected.
- **Router-side session token and cookie.** Both `ubus_rpc_session` and the `HttpOnly`
  `webtoken` cookie (`RouterCookieJar`) are held in memory only and cleared on session
  reset. Neither is persisted to disk.
- **Optional OTA asset digest.** `AppUpdateService` runs the `SHA-256` digest check only
  when the GitHub release asset includes a `digest` field. If that field is absent,
  integrity depends on HTTPS to the allowlisted hosts, package-name matching and
  Android's APK signature check on upgrade.
- **Radio write calls** require authenticated router credentials and developer-option
  elevation (`web_developer_option_login`). A compromised router or credentials means
  compromised radio and band settings; rotate the ODU admin password if it may have been
  exposed.
- **Backups are disabled** (`android:allowBackup="false"`), so moving to a new device
  requires re-entering credentials.

## Out of Scope

- Vulnerabilities in the ZTE MC7500 firmware itself. Report those to the vendor.
- Physical access to an unlocked device.
- Band or cell lock payloads being able to disconnect the ODU. That is the documented
  behaviour of the hardware, and the UI asks for confirmation before every write.
