# ZTE MC7500 ODU Signal Monitor & Widget

[![GitHub Release](https://img.shields.io/github/v/release/OurKode/ZTE-MC7500?style=flat-square&color=blue)](https://github.com/OurKode/ZTE-MC7500/releases)
[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026%2B)-green?style=flat-square)](https://developer.android.com)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg?style=flat-square)](LICENSE)

An Android app and homescreen widget set for monitoring and managing a ZTE MC7500 5G/4G Outdoor Unit (ODU) on your local network. Check live signal quality, speeds, data usage, and packet drops, or adjust network modes, bands, and cell locks from your phone.

| Monitor | Radio | Settings |
| :---: | :---: | :---: |
| ![Monitor](docs/screenshots/monitor.png) | ![Radio](docs/screenshots/radio.png) | ![Settings](docs/screenshots/settings.png) |

## What it does

- Displays live 5G NR and 4G LTE signal metrics (RSRP, RSRQ, SINR, PCI, band, channel, and carrier aggregation) with interactive history charts from 1 minute to 24 hours.
- Works in guest mode without signing in, showing public signal and carrier aggregation data while hiding login-only cards until credentials are added.
- Tracks download and upload speeds with peaks, daily and monthly data usage (`RX + TX`), packet drops and errors, WAN IP, SIM phone number, connected devices, CPU temperature, uptime, and firmware info.
- Switches network modes (Auto 5G/4G/3G, 5G NSA, 5G SA only, 4G LTE only), locks 4G or 5G bands supported by your router firmware, locks onto a specific cell, or resets all locks to automatic. Every write asks for confirmation first and warns that the router may restart.
- Provides a compact 2x2 homescreen widget for 5G/4G signal readouts and a 4x4 widget adding packet integrity, speed, daily quota, WAN IP, and CPU temperature.
- Sends optional background alerts for band changes, WAN IP changes, and offline status, and checks GitHub Releases for newer signed APKs before installing.
- Supports English and Bahasa Indonesia with System, Glacier Light, and Slate Dark themes synced between the app and both widgets.

## Install

Requires Android 8.0 (API 26) or newer and a ZTE MC7500 reachable on your local network (default `192.168.254.1`).

1. Download the latest APK from [GitHub Releases](https://github.com/OurKode/ZTE-MC7500/releases).
2. Install it on your phone, allowing installs from your browser or file manager if prompted.
3. Open the app to view live RF data right away, or go to **Settings > Router** to sign in for throughput, quota, gateway health, and radio controls.

If you prefer compiling it yourself, see the build instructions in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md#building-from-source).

## Privacy and security

This app collects no analytics, crash reports, or third-party telemetry. It connects only to your ZTE MC7500 router over HTTPS and, when checking for updates, to GitHub Releases.

Router credentials are encrypted with the Android keystore, backups are disabled, and the router's self-signed HTTPS certificate is pinned on first connection. If you reset or replace your router, use **Forget pinned certificate** under **Settings > Router**.

For implementation details, see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md#security-and-privacy-internals). To report a security issue privately, read [SECURITY.md](SECURITY.md).

## Documentation

Technical specifications, architecture notes, and contributor docs live in separate files so this page stays easy to scan:

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) covers project layout, polling engine, design system, building from source, automated versioning, and security internals.
- [docs/API.md](docs/API.md) documents the ZTE MC7500 OpenWrt `ubus` JSON-RPC protocol, write payload contract, and 3GPP frequency formulas.
- [docs/REFERENCE-SCRIPT.md](docs/REFERENCE-SCRIPT.md) maps the vendor web script to Kotlin symbols in this repository.
- [CHANGELOG.md](CHANGELOG.md) lists release history.
- [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) explain how to contribute.
- [SECURITY.md](SECURITY.md) covers supported versions and private vulnerability reporting.

## License

Licensed under the MIT License. See [LICENSE](LICENSE).

The interface uses the Barlow typeface under the SIL Open Font License 1.1 (`app/src/main/assets/licenses/OFL_barlow.txt`).
