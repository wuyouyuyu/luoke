# Roco World Tools

Android reference app for Roco World information lookup.

## Included features

- Merchant lookup with a cached Rocom API adapter and optional custom JSON feed.
- Spirit, type-chart, egg group, and size-based egg lookup tools.
- Local shiny session tracking, map notes, PVP notes, favorites, and recent items.
- In-app diagnostic report and an optional ADB log watcher.

## Data and privacy

The app only queries public reference endpoints. It does not implement account login,
WeGame credentials, QR login, account binding, or player-data requests.

The merchant adapter defaults to `https://wegame.shallow.ink`. API failures retain the
last valid local cache. The project contains an independent Android implementation and
does not include source code or visual assets from `koishi-plugin-rocom`.

## Build

Run `build-apk.ps1` in PowerShell. The script uses a local Android SDK/JDK cache when
available and writes the signed installable APK to `outputs`.
