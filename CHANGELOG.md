# Changelog

All notable changes to **ZTE MC7500 ODU Monitor** are documented in this file.

## [1.10.1] - 2027-01-02

### Changed
- **Smaller app size**: replaced the full icon library with only the icons used in the app.
- **Smoother charts and widgets**: cached older chart history so refreshes do less work, and cut down unnecessary home-screen widget redraws during live monitoring.
- **Consistent time & language handling**: unified clock formatting across charts, banners, and widgets, and kept the in-app language setting from affecting default formatting elsewhere.

### Fixed
- **Faster offline status**: stopped retrying or switching to Guest RF mode when the router times out or cannot be reached, so offline states appear faster.
- **Safer mobile data reconnect**: finishes turning cellular data back on even if you leave the screen during a reconnect.
- **Reliable background startup**: prevents crashes if Android blocks monitoring from starting in the background or after a reboot.
- **Clearer errors & clean cancellations**: keeps translated login and router error messages intact, and cleanly cancels pending update downloads and host checks when interrupted.
- **Widgets stay current**: ignores older readings after a newer refresh and updates widgets immediately after a manual refresh.

### Security
- **Safer in-app updates**: requires a valid SHA-256 checksum before offering or installing updates, limits update info size, and blocks unexpected redirects or links with embedded credentials.
- **Stronger router connection protection**: tightens certificate pinning on first connection, rejects unverified connections and unexpected redirects, caps router response sizes, and rejects invalid router addresses.
- **Login & watchdog safety**: stopped showing session details in the login success message, and checks watchdog ping hosts before sending them to the router.

## [1.10.0] - 2026-12-31

### Added
- **Monitoring presets & chart styles**: adds `Compact`, `Daily`, `Pointing`, `Diagnostic`, and `Custom` snapshot presets, plus per-card `Line`, `Bars` (stacked DL/UL, preserves `SINR 0 dB`), `Gauge` (needle-free 3-in-1 arc gauges for RSRP/SINR/RSRQ), and `Numbers` styles.
- **Appearance skins, accent palettes & Glance sync**: adds `OLED Black`, `Ocean / Emerald / Amber / Slate / Dynamic` (Android 12+) accent palettes synced to both Glance widgets, and `Compact / Normal / Large` density and text scaling.
- **RAM-only history mode**: adds a **Save history to storage** toggle in **Settings -> Storage** (`0 bytes` written to SQLite when off, keeping up to `900` samples / `15m` in RAM while preserving existing DB rows).
- **ODU control & Watchdog safety**: adds preset ping hosts (`1.1.1.1`, `8.8.8.8`, `9.9.9.9`, `google.com`), host validation, DNS/ICMP **Check host** probing, and boot-loop protection blocking **Apply** on unreachable or unverified custom hosts.
- **Throughput offline shortcut**: adds clickable `NO INTERNET` tag, banner, and collapsed readout on the Throughput card linking straight to **ODU -> Internet settings**.

### Changed
- **Compact Edit Mode reorder**: replaces drag-and-drop (`CardReorderState`) with a single-screen 6-card list using `↑` / `↓` buttons, visible-item counts (`X/Y`), inline `Gateway -> Items X/10`, and focused live preview.
- **Adaptive time-range bar**: hides automatically when all visible cards use `Gauge` or `Numbers`, and narrows to `1m | 5m | 15m` with auto-clamp when storage saving is off.
- **Anti-spam controls & UI polish**: reorganizes **Settings -> Display** into 3 groups, disables no-op **Apply** / **Unlock all** / **Lock Cell** actions, adds a silent 2s cooldown on radio actions, aligns active `Network Mode` button styling with `Lock Band`, and rewrites the auto-reboot schedule firmware note in plain language.
- **Resource & architecture cleanup**: introduces singleton `AppContainer`, `singleTop` launch mode, `ON_START`/`ON_STOP` UI polling release, WorkManager cancellation while `OduMonitorService` is active, placed-widget Glance checks, notification deduplication, `onTrimMemory` cleanup, SQLite `1m` query limit, and zero-allocation chart loops.

### Fixed
- **Dynamic accent active text in Light mode**: replaces hardcoded `PaleBlueInk`, `PaleBlue`, and `PaleBlueNight` usages with theme `primary` and `primaryContainer` across tabs, the time-range bar, RF metric labels, throughput labels, and status banners.
- **Screen-off chart continuity**: raises the `maxGapMs` floor from `15s` to `45s` in `SignalLineChart` and `ThroughputTrendChart` and renders isolated single points so `~15s` screen-off samples remain visible.

## [1.9.0] - 2026-12-28

### Added
- **Guest RF mode (unauthenticated)**: hides empty login-gated cards (`Throughput`, `Link integrity`, `Gateway`) on **Monitor** when connected without signing in, prioritizes working RF cards (`5G NR`, `4G LTE`, `CA`) with a compact sign-in prompt strip linking to **Settings → Router**, softens **Radio** to a neutral prompt with read-only current state, and displays a `GUEST RF` indicator in the Top Bar.
- **Firmware readout & sanitized diagnostics**: reads `wa_inner_version`, `integrate_version`, `hardware_version`, `model_name`, and `device_market_name` from `uci get zwrt_common_info.common_config` (works without login; `imei_sv` is excluded) and adds a **Diagnostics** card in **Settings → System** with a privacy-safe **Copy diagnostics** action (`DiagnosticsFormatter`).
- **One-tap reset all band & cell locks**: adds a confirmation-guarded **Reset all band & cell locks** action in **Radio → Mode** executing the four verified unlock calls sequentially (`unlock4gCell`, `unlock5gCell`, `set4gBandLock`, `set5gBandLock`).
- **Multi-select 4G/5G band toggles**: tapping band buttons (`B1`/`B3`/`B5`/..., `n40`/`n41`/...) toggles them directly into the comma-separated band input with active highlight and `KeyboardType.Phone`, keeps a single confirmation-guarded **Apply** button, disables no-op writes matching the active lock, and shows removable chips only for custom extra bands.

### Changed
- **Unified polling hub & tiered ubus cadence**: replaced competing dashboard and service loops with a single `StateFlow` hub (`OduTelemetryHub`), polling fast metrics (`nwinfo_get_netinfo`, `router_get_status`, `get_wwandst`) every tick, slow metadata (`router_get_user_list_num`, `get_cpu_temp`, `get_device_info`) every `45s`, and static SIM / `common_config` metadata once per session or host.
- **Monitor card redesign & calibrated packet alerts**: moved `InstrumentDragHandle` to the trailing edge beside the collapse toggle for flush left-aligned headers, made full header rows toggle expand/collapse, upgraded collapsed summaries (TX+RX today, CPU temp, device count, `↓`/`↑` accents, units, semantic RF colors, neighbor count), flattened unselected RF metric tiles, and calibrated `PacketIntegrity` alerts by loss ratio (`< 0.1%` calm, `0.1%–1%` amber, `>= 1%` red; fixed `"packets sorted"` wording).
- **Telemetry storage trimmed to match charts**: reduced `HistoryRetention` to `1h / 6h / 24h` (legacy values fall back safely to `24h`), added WAL checkpoint + `VACUUM` on `clearAllHistory()`, and displayed live DB size and sample count in **Settings → System**.
- **Glacier Light WCAG contrast, charts, & neighbor cells**: darkened light-mode inks/borders/disabled states for AA contrast, aligned `3×2` and `3×1` Settings grids, replaced 95th-percentile throughput clamping with clean headroom ticks, padded `SignalLineChart` bounds (including live readings), formatted raw `lte_neighbor_cell` entries as `PCI · EARFCN`, aligned `Gateway` daily/monthly totals (`RX + TX`) with widgets, and tightened foreground notification formatting to one line per band with consistent `·` separators.

### Fixed
- **Glance widgets showing `GUEST` while logged in & stale refresh**: switched `WidgetSignal` to read the full in-memory `OduTelemetryHub.latestSignal` state instead of partial SQLite rows, published `OduSyncWorker` fetches to the hub, observed `latestSignal.collectAsState` inside `provideContent` to prevent Glance 1.0.0 `SessionWorker` stale closures, triggered redraw on **Manual** toggle changes, enlarged the `↻` refresh button touch target, and compacted the 4×2 `OduDetailedWidget` layout to prevent bottom clipping.
- **Repeated offline/online notification spam**: added a single `Connection: close` retry after evicting the pool on `ProtocolException` during read-only telemetry polls (handling ZTE HTTP keep-alive `Unexpected status line: 0`) and required 3 consecutive failed polls in `OduMonitorService` before alerting offline/back online.
- **Guest UI artifacts & widget label glitches**: prevented fabricated `DEVICES: 0`, `PEAK 0 Mbps`, and duplicate `Drop --` states when unauthenticated, and passed `supportedBands` into Monitor `format4g/5gBandLockCompact` to match **Radio**.

## [1.8.2] - 2026-12-26

### Fixed
- **5G band lock on ZTE MC7500 (`n40` / `n41` / `Auto`)**: prioritized the primary `nr5g_sa_band_lock` write in `OduRepository.set5gBandLock` and limited `nr5g_type: "1"` to best-effort sync only when the firmware reports a separate non-empty `nr5g_nsa_band_lock`, fixing failed 5G band locks on MC7500 (`MC8830`) builds where `nr5g_nsa_band_lock` is unused.
- **4G Auto band list and radio write stability**: updated the fallback 4G band list to include Band 5 and exclude unsupported Bands 42/43, increased the radio write read timeout from `10s` to `30s`, and raised post-restart verification tolerance from `2` to `5` online polls.

### Added
- **Dynamic MC7500 supported-band discovery**: reads `FREQUENCY_TYPE_4G`, `FREQUENCY_TYPE_SA`, and `FREQUENCY_TYPE_NSA` from the router's `/js/config/config.js` → `/js/config/<DEVICE>/config.js` over pinned HTTPS (256 KB read cap, atomic host cache, and 5-minute retry cooldown), automatically adapting Radio quick-lock buttons, `Auto` unlock targets, `AUTO` badges, and unsupported-band warnings to each MC7500 firmware SKU.

## [1.8.1] - 2026-12-26

### Fixed
- **5G NSA band lock on ZTE MC7500**: added `nr5g_nsa_band_lock` reading from `nwinfo_get_netinfo` and sequential 5G NSA + SA locking via `nwinfo_set_sa_bandlock` using the live-verified `developer_options.js` NSA payload (`{"nr5g_band":"...","nr5g_type":"1"}`) followed by the SA payload (`{"nr5g_sa_band_lock":"..."}`), fixing cases where 5G NSA kept reverting to `n41`.
- **Smart auto-login lockout protection**: stopped automatic retries immediately on wrong credentials (`result != 0`), honored router `login_fail_lock_lefttime` timers (+5s buffer), and added exponential backoff (`5s → 15s → 30s → 60s`) for transient offline/timeout login failures while falling back cleanly to Guest RF telemetry.
- **Formatted OTA release notes in dialog**: added `ReleaseNotesFormatter` to parse GitHub Release Markdown into clean headings, `• ` bullets, bold emphasis, and monospace inline code spans inside a scrollable `AlertDialog` triggered when manually checking for updates (never popping up automatically on launch), keeping the **App updates** card compact.

### Changed
- **Background, widget, and HTTP resource efficiency**: shared one process-wide `OkHttpClient` across `OduApiService` instances, switched Glance widgets to cache-first reads (10s freshness window; manual refresh still forces network), added `NetworkType.CONNECTED` constraints to `OduSyncWorker` without aggressive retry loops, and added adaptive screen-off (`15s`) and offline backoff (`3s → 10s → 20s → 30s`) polling in `OduMonitorService`.
- **Simplified `5G NSA` label**: replaced redundant `5G NSA + 4G` / `5G NSA + 4G LTE` labels with `5G NSA` in `FrequencyConverter` and both English and Indonesian radio strings.

## [1.8.0] - 2026-12-25

### Added
- **In-app OTA APK updater**: checks GitHub Releases (`OurKode/ZTE-MC7500`) for signed updates with HTTPS host allowlist, redirect validation, 50 MB download cap, `SHA-256` digest verification, package-name validation, download progress bar, and unknown-sources permission resume. Silent startup checks are throttled to once every 6 hours.
- **Bahasa Indonesia localization & in-app language switcher**: added full `values-in/` translations using everyday Indonesian terminology (keeping standard telecom terms like Router, Band, Cell Lock, RSRP/SINR/RSRQ, Login, Password, and Widget) with a `System` / `Indonesia` / `English` selector in **Settings → Display**.
- **Custom signal status-bar icon**: added monochrome 3-bar vector drawable (`ic_stat_signal.xml`) matching the app's mark for foreground and alert notifications.

### Changed
- **Reorganized Settings & Radio into 4 pinned sub-tabs**: split Settings (`Router`, `Display`, `Widget`, `System`) and Radio (`Mode`, `4G Band`, `5G Band`, `Cell Lock`) behind `InstrumentTabStrip` with contextual routing from Monitor banners and Radio login prompts.
- **Compact dynamic Top Bar**: replaced the tall header and duplicate page titles in Radio & Settings with a single slim Top Bar showing operator/network/interval on Monitor, active mode on Radio, and `UPDATE` / `ADMIN` status on Settings.
- **Flat technical status readouts**: replaced rounded pill bubbles (`InstrumentTag`, `StateTag`, `PacketStatusBadge`) with crisp monospace labels and optional LED dots.
- **Monitor focused on live data**: hid the online connection banner card (merged into the Top Bar), turned the `1m–24h` time-range selector into a thin hairline tab strip, and updated default card order to `Throughput → 5G NR → 4G LTE → Packets → CA → Gateway`.
- **Redesigned notifications**: removed redundant prefixes such as `"ODU online:"`, placed the compact active band in notification sub-text, added expandable `BigTextStyle` telemetry (DL/UL, 5G/4G RSRP & SINR, WAN IP), and applied `.setOnlyAlertOnce(true)` with semantic colors.

### Fixed
- **Router login & host security hardening**: escaped JSON login fields via `JsonPrimitive` and normalized router host/URL inputs (`sanitizeHost`) to strip accidental `http(s)://`, path, or query suffixes.
- **SQLite, widget, and cold-start performance**: switched `OduDatabaseHelper` to a process-wide singleton, throttled Glance widget redraws in `OduMonitorService` to meaningful changes or every 30s, kept existing WorkManager periodic schedules on cold start, and moved history retention pruning to `Dispatchers.IO`.
- **Locale-independent radio status & localized messages**: replaced the hardcoded `"successfully"` string check in `RadioControlScreen` with an explicit boolean state and routed ViewModel, Repository, API, and notification strings through `LocaleHelper.wrap(...)`.
- **CI release verification**: updated `.github/workflows/android-ci.yml` to run `lintDebug` and `assembleRelease` alongside unit tests.

## [1.7.6] - 2026-12-21

### Fixed
- **Foreground service status copy**: replaced hardcoded `"Menghubungkan"` / `"ODU ZTE MC7500"` in `OduMonitorService` with `R.string.service_connecting` (`"Connecting…"`) and `"ZTE MC7500"`.
- **Password toggle touch target**: increased the show/hide password icon button in `SettingsScreen` from `44dp` to `48dp`.

### Changed
- **Pre-release cleanup & docs**: removed 4 unused Settings sub-tab strings from `strings_settings.xml` and aligned the `README.md` security section with HTTPS-only TOFU certificate pinning and in-memory `RouterCookieJar` handling.

## [1.7.5] - 2026-12-21

### Fixed
- **Post-apply radio success dialog copy**: updated `vm_applied` so it no longer claims the router is about to restart after it has already restarted and reconnected.

## [1.7.4] - 2026-12-21

### Fixed
- **False timeout error dialog after successful radio changes**: when the MC7500 restarts immediately after accepting a band lock, cell lock, or network-mode write (dropping the HTTP connection before replying), `OduApiService` now polls `nwinfo_get_netinfo` once the router reconnects to verify whether the requested change actually took effect and reports `"Applied successfully"` instead of `"The router took too long to respond"`.

## [1.7.3] - 2026-12-21

### Fixed
- **Persistent `-32002 (Access denied)` on MC7500 developer login & radio writes**: added a process-wide `RouterCookieJar` in `OduApiService` so the router's `HttpOnly` `webtoken` cookie is preserved across requests and cleared on session reset.
- **False timeout error after applying radio changes**: increased the HTTP read timeout for authenticated radio write commands to 25 seconds (keeping 5 seconds for telemetry polling) so slow modem writes return their actual success response.

## [1.7.2] - 2026-12-21

### Fixed
- **MC7500 band lock `-32002 (Access denied)`**: switched 4G LTE band locking to `nwinfo_set_lte_ext_band` (`{"lte_band":"1,3,8,..."}`) and 5G NR SA band locking to `nwinfo_set_sa_bandlock` (`{"nr5g_sa_band_lock":"1,3,28,40,78"}`), matching the MC7500 (`MC8830` firmware) web UI (`service_rpc.js` / `developer_options.js`) instead of the unexposed `nwinfo_set_gwl_bandlock` / `nwinfo_set_nrbandlock` methods.
- **Cell lock payload contract**: added `"source_module":"web"` to `nwinfo_lock_lte_cell` and `nwinfo_lock_nr_cell`.
- **CSV `lte_band_lock` parsing**: added comma-separated band list fallback to `FrequencyConverter.parse4gActiveBands()` alongside existing decimal and hex bitmask parsing.

### Changed
- **Live active Radio inputs**: pre-filled 4G/5G band inputs, chips, and cell-lock fields from live router telemetry (`signalState`) instead of hardcoded app templates; removed unused persisted `custom4gBands` / `custom5gBands` state.
- **Removed carrier presets & assumptions**: dropped hardcoded 4G operator preset buttons and carrier-specific 5G hint copy in favor of neutral, factual descriptions.
- **Polished empty band input state**: cleared red error styling when a band field is empty and kept the disabled `Apply` button label clean (`Apply`).

## [1.7.1] - 2026-12-20

### Fixed
- **Persistent `-32002` (`Access denied`) during band/cell locking**: fixed a session-token race condition where background telemetry polls (`OduMonitorService` / `DashboardViewModel`) receiving `-32002` on a stale token reset and revoked the newly refreshed token used by active radio write commands; added `loginMutex`-guarded session resets, per-call token snapshotting, active-write guards, working re-auth cooldowns, and developer-elevation retry with unit test coverage.
- **Monitor drag-and-drop bounce-back past expanded charts**: re-anchored `CardReorderState` `dragDelta` from `LazyColumn`'s actual laid-out item offset deltas with directional index guards so dragged cards pass expanded telemetry charts smoothly.
- **Radio audit & status visibility**: pinned `CommandBanner` above the scroll container with semantic error styling and added an error `AlertDialog` on write failure so loading/error/success feedback is always visible without scrolling; fixed 5G `FULL_5G_BANDS` reporting as `AUTO`, strict `isCellLockActive()` detection, light-mode `StateTag` contrast, and hidden invalid band chips.

### Changed
- **Detailed Gateway data quota**: formatted `Today` and `Month` counters in `GatewayDetailsCard` with `formatBytesDetailed()` (e.g. `1.12 TB (1,147 GB)`, `14.52 GB`) and 2-line wrapping so high usage stays readable on narrow screens.
- **5G quick band presets & grid alignment**: added `n28` and `n41` quick buttons (3×2 grid) and aligned the 4G single-band 3-column grid.

## [1.7.0] - 2026-12-19

### Added
- **Interactive 132dp telemetry charts**: upgraded `ThroughputTrendChart` and `SignalLineChart` with Y-axis tick gutters, wall-clock X-axis timestamps (`HH:mm:ss` on `1m`, `HH:mm` on `5m–24h`), subtle Good/Fair/Poor RF threshold bands (`RSRP`, `SINR`, `RSRQ`), DL/UL legend, and tap/drag crosshair scrubbing with exact timestamped tooltips.
- **Shared `ChartTimeRangeBar`**: unified `1m · 5m · 15m · 1h · 6h · 24h` selector directly below the connection strip on Monitor so all charts stay synchronized even when the Throughput card is collapsed or hidden.
- **Unified layout motion token**: added `RetroMotion.layout(scale)` (`240ms`, non-bouncy ease) and `140ms` animated state feedback on range chips and RF metric tiles, automatically disabled when Reduce Motion or Battery Saver is active.

### Changed
- **Alpine Bulletin visual redesign**: replaced warm monochrome/serif styling across Monitor, Radio, Settings, and both Glance widgets (`OduCompactWidget`, `OduDetailedWidget`) with Glacier Light (`#F1F5F9` / `#FFFFFF` / `#0284C7`) and Slate Dark (`#0B1120` / `#131C31` / `#38BDF8`) palettes, tabular Barlow sans-serif numerals, `1dp` hairline cards (`14dp` radius), combined `5G NR · n41` / `4G LTE · B3` headers with inline `LOCK:` pills, and 3-column inset RF tiles.
- **Palette labels**: renamed theme selector labels in Settings from `Bone`/`Charcoal` to `Glacier Light`/`Slate Dark`.
- **Material 3 navigation, controls & edge-to-edge**: migrated bottom bar, tablet rail, and toggles to Material 3 `NavigationBar`, `NavigationRail`, and `Switch`; enabled `enableEdgeToEdge()` and `adjustResize` + `imePadding()` on Settings and Radio forms; raised all touch targets to `>= 48dp` with TalkBack roles and chart descriptions; improved small-text contrast in light mode (`#0369A1`).
- **Card consistency**: unified `16dp` padding and `6dp` header spacing across all Monitor cards and added a collapsed summary line to `CarrierAggregationCard`.

### Fixed
- **System theme following OS dark mode**: added `values-night/themes.xml`, disabled `forceDarkAllowed`, and synced `SystemBarStyle` via `DisposableEffect(darkTheme)` so `System` mode tracks Android light/dark transitions cleanly.
- **Chart time-range synchronization**: anchored `ThroughputTrendChart` and `SignalLineChart` to the same `windowEndMs`, filtered out-of-window samples before plotting/stats so points never pile up at `x = 0`, cancelled superseded range queries, and prevented stale polling from overwriting a newly selected range.
- **Interrupted drags & concurrent actions**: added `DisposableEffect` cleanup for `CardReorderState`, anti-double-submit guards on radio commands and login tests, stale-range protection on manual refresh, and ellipsis/non-finite formatting guards on narrow viewports.

### Performance
- **SQLite bucket aggregation**: pushed `5m–24h` chart bucketing into `OduDatabaseHelper` (`GROUP BY bucket_id`) and cached cursor column indices via `CursorIndices` instead of loading thousands of rows into Kotlin.
- **Zero-allocation chart scrubbing**: cached chart grid, threshold bands, area fills, and stroke `Path`s with `Modifier.drawWithCache`, moving crosshair rendering to a lightweight overlay `Canvas`.
- **Recomposition hygiene**: replaced inline `MainActivity` lambdas with method references, added `contentType` to Monitor `LazyColumn` items, and memoized date formatters and chart statistics.

## [1.6.1] - 2026-12-10

### Fixed
- **Login button & router lockout guard**: disabled `Save and test login` (showing `Signed in`) while credentials are unchanged and the router session is active, added a 3-second UI cooldown after failed attempts, and checked `login_fail_lock_lefttime` before sending `web_login` to avoid extending router lockouts.
- **User-friendly error messages**: added `ErrorMessageMapper` so offline banners, notifications, Settings login failures, and Radio command errors show clear actionable copy (including certificate pin reset hints) instead of raw Java/OkHttp/JSON exceptions.

## [1.6.0] - 2026-12-09

### Added
- **Live active band lock status**: displays active 4G/5G band locks (`B3, B5`, `n41, n40`, or `AUTO`) on Monitor 4G/5G cards and Radio 4G/5G band lock headers, backed by `BigInteger` decimal and hex bitmask parsing up to 62 bits.
- **Radio restart notices**: shows a device-restart warning inside radio confirmation dialogs before applying any change, plus a success confirmation dialog after applying any radio action.
- **Boot resume receiver**: `BootReceiver` automatically resumes background ODU monitoring after device reboot when enabled.

### Changed
- **Decluttered Monitor UI**: removed the redundant `Monitor` display header, intro copy, reorder hint, `ODU MONITOR` wordmark subtitle, and per-card filler subtitles; moved the last-updated timestamp inline with the router host in `ConnectionStatusBanner`.

### Fixed
- **Persistent `-32002` (`Access denied`) on radio writes**: added `web_developer_option_login` session elevation on the active session token, mutex-guarded login, and retry budgets before and after re-authentication.
- **First-time login unlock race**: shared the `SecureCredentialStore` in-memory cache process-wide and awaited a fresh telemetry fetch inside `Save & Test Login` so traffic charts and the Radio tab unlock immediately.
- **Throughput chart gaps**: treated unauthenticated or empty `get_wwandst` samples as gaps instead of `0 B/s` in `ThroughputTrendChart`.

### Security
- **HTTPS-only router RPC & TOFU pinning**: enforced HTTPS-only transport with Trust-On-First-Use certificate pinning (`CertificatePinStore` / `RouterTrustManager`) and a "Forget pinned certificate" recovery option in Settings.

## [1.5.0] - 2026-12-06

### Added
- **Packet integrity monitoring**: tracks daily `RX`/`TX` packet drops, errors, loss percentage, and status severity on the Monitor tab.
- **Customizable Monitor cards**: drag cards by the grip handle to reorder them and collapse/expand individual cards to live one-line summaries (persisted across restarts).
- **Free-form Radio controls**: rebuilt Radio tab with comma-separated 4G/5G band list inputs and momentary PCI/EARFCN/ARFCN cell locking.
- **System-based theming**: added `System` theme mode (default on new installs, following Android light/dark mode) alongside `Bone` and `Charcoal`, synchronized across the app and both Glance widgets.
- **4x4 Detailed Widget bento cards**: added Packet Integrity and Traffic & Gateway cards to `OduDetailedWidget`, with individual visibility toggles in Settings.
- **Clear history confirmation**: added a confirmation dialog before deleting local SQLite signal samples.

### Changed
- **Application ID (`com.ourkode.odumonitor`)**: migrated package application ID from `com.example.odumonitor` for public distribution (users upgrading from `1.4.0` require a fresh install).
- **Utilitarian minimalist editorial UI**: redesigned Dashboard, Radio, single-page Settings, adaptive launcher icon, and both 2x2 (`OduCompactWidget`) and 4x4 (`OduDetailedWidget`) Glance widgets with warm monochrome surfaces, `1dp` hairline borders, and pastel status badges.
- **Notification toggle dependency**: alert sub-toggles in Settings now disable cleanly when the foreground monitoring service is turned off.

## [1.4.0] - 2026-11-16

### Added
- **Retro field-instrument interface**: cream and charcoal skins, bevelled plates
  instead of elevation, burnt-orange accent, and seven-segment numerals drawn as canvas
  geometry (no font asset, so no missing glyphs).
- **Uniform motion system**: one easing curve and one duration set, applied to state
  changes only, disabled automatically by "Remove animations" and battery saver.
- **Instrument components**: `InstrumentToggle`, `InstrumentTabStrip`,
  `InstrumentChip` and `InstrumentSectionHeader` replace the stock Material pills and
  switches on Dashboard, Radio and Settings.
- **English copy**: every user-facing string moved to `res/values/strings*.xml`, with
  English as the default locale.
- **Payload unit tests** for every radio write call, plus an explicit 5G cell lock
  contract check against the vendor script.

### Changed
- **5G cell lock payload fixed**: `nwinfo_lock_nr_cell` now sends `lock_nr_pci`,
  `lock_nr_earfcn` and `lock_nr_cell_band` as strings, matching `zte-script-ng.js`.
  The previous `nr5g_*` keys were not accepted by the firmware.
- **Widgets restyled** to the same palette with flat 3dp plates; no animation, since
  Glance cannot run one usefully.
- **Launcher icon** replaced with the three-bar signal mark on a stamped plate.
- **Appearance settings simplified** to the two skins. The six Material 3 palettes,
  Material You dynamic colour, the AMOLED switch and the CRT overlay switch were
  removed. A legacy `DARK` theme choice migrates to Charcoal; everything else lands on
  Cream.
- **Carrier band presets kept** and documented in the README.

### Removed
- **CRT overlay**: the full-screen scanline pass is gone. It drew a horizontal hairline
  every 3dp across the whole viewport, which read as a grid over the interface rather
  than a period detail. The chart keeps its own grid, drawn only inside the chart
  canvas.
- **Chart grid switch**: the grid is now always on inside the charts, so the toggle and
  its stored preference were deleted.

### Fixed
- **Widgets rendered the launcher error layout**: both Glance widgets called
  `stringResource()` inside their composables. That helper reads Compose UI's
  `LocalContext`, which the Glance 1.0.0 runtime never provides, so every composition
  threw and the launcher showed its error box instead of the widget. All widget copy is
  now resolved in `WidgetText.kt` from the real `Context` before composition, and the
  composables only place strings they are handed.
- **A widget can no longer fail as a whole**: the telemetry read is wrapped in
  `loadWidgetSignal()`, which falls back to a resolved offline state, and widget
  preferences fall back to defaults, so a database or keystore fault degrades the
  content instead of replacing the widget with an error box.
- **Encrypted credentials no longer crash the app on start**: the cipher handed the
  keystore a caller-supplied IV, which Android rejects for a key generated with the
  default `setRandomizedEncryptionRequired(true)`. Encryption now lets the provider
  generate the IV and stores it with the ciphertext, so saving a credential works.
- **The 4G plate showed "4G LTLETE BAND 3"**: the router reports the band as
  `LTE BAND 3`, which repeated the plate label. Bands are reduced to their short
  identifier, so the plates read `5G NR n41` and `4G LTE B3`, and the band badge is
  right-aligned instead of colliding with the label.

### Security
- **Router credentials are now encrypted at rest**: the host, username and password
  moved out of `widget_preferences` into their own file, each value sealed with
  AES-256-GCM under an Android keystore key (random IV per value, authenticated
  ciphertext). The login switch travels with them as a plain boolean, since it is a
  setting rather than a secret. Existing plaintext values are migrated once on first
  read and then deleted from the old file.
- **Credential storage fails closed**: if the keystore is unavailable the credentials
  stay in memory for that session, the plaintext copy is left untouched rather than
  deleted, and nothing new is written in the clear.
- **No deprecated crypto dependency**: the storage is a small `AesGcmCipher` over
  `javax.crypto`, so there is no `androidx.security:security-crypto` (deprecated in
  1.1.0) in the dependency list.
- **No credential logging**: no log statement prints a password, token or request body.

## [1.3.0] - 2026-10-23

### Added
- **Selectable Chart Time Ranges**: Switch live telemetry and RF charts between `1m`, `5m`, `15m`, `1h`, `6h`, and `24h` windows.
- **Persistent SQLite History & Time-Bucket Aggregation**: Upgraded local SQLite schema (`v2`) to persist real-time download/upload throughput alongside 4G/5G RF metrics, aggregated over fixed wall-clock buckets so historical points remain stable across range switches and app restarts.
- **Automatic UI Preference Persistence**: Automatically saves and restores polling interval, active chart time range, selected 5G/4G chart metric (`RSRP`/`SINR`/`RSRQ`), active navigation tab, and custom band selections.
- **Explicit ODU Disconnect Banner**: Immediate visual banner and state handling when the ZTE MC7500 Outdoor Unit becomes unreachable.
- **Material 3 / Dynamic Color & Adaptive Launcher Icon**: Full Material You dynamic theming with Android 13+ monochrome themed icon support.

### Changed
- **Utilitarian Minimalist Monitoring UI**: Redesigned the Monitoring tab with flat `1dp` bordered bento cards, tabular monospace telemetry readouts, proportional timestamp X-axes, precision linear chart segments, and ratcheted Y-axis scaling.
- **R8 Full Mode Optimization**: Enabled code minification, obfuscation, and resource shrinking with custom ProGuard rules for Kotlinx Serialization, OkHttp, and Jetpack Glance, reducing release APK size by ~84% (`11.83 MB` → `1.93 MB`).

### Security
- **Removed Hardcoded Default Router Password**: Replaced hardcoded fallback credentials with empty defaults and added pre-flight blank-password guards to prevent accidental router admin lockouts.

## [1.2.0] - 2026-10-23

### Added
- Automated Git semantic versioning (`MAJOR.MINOR.PATCH`) and commit-based `versionCode`.
- Safe radio controls: network bearer selection, Indonesian operator band presets, 4G decimal bitmask band locking, 5G NR band locking, and active PCI/EARFCN cell locking.
- Foreground monitoring service with real-time alerts for band changes, public WAN IP changes, and gateway offline events.
- ZTE MC7500 ubus JSON-RPC double-SHA256 challenge-response authentication and single-request batch telemetry polling.
