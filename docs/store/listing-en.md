# HeliOBD — Store Listing (English)

## Basics

| Field | Value |
|---|---|
| App name | HeliOBD — OBD-II Scanner |
| Package | `com.heli.obd` |
| Version | see `app/build.gradle.kts` (versionName / versionCode) |
| Category | Vehicles & Transportation / Tools |
| Price | Free (no ads; license gating currently open for all features) |
| Minimum Android | 8.0 (API 26) |
| Permissions | see `docs/privacy-policy.md` |

## Short description (≤80 chars)

Bluetooth ELM327 OBD-II diagnostics: live data, DTCs, AI explanations, trips, charts, fuel logs.

## Full description

HeliOBD is an OBD-II diagnostic app for car and motorcycle owners. It talks to your vehicle's ECU
through a Bluetooth ELM327 adapter and covers everything from live data and fault codes to trip
analysis and fuel economy — and with **Demo Mode** you can explore every screen without hardware.

### Highlights

- **Live data**: RPM, speed, coolant, battery voltage (12V & 24V systems), engine load, MAF, timing
  advance, throttle, fuel trims… with customizable tiles and gauges
- **Fault codes (DTC)**: read/clear DTCs, freeze frame, readiness monitors, O2/EVAP tests, Mode 06
  on-board monitoring results, 28,000+ code database with descriptions and repair hints
- **AI diagnosis**: send DTCs and symptoms to your own LLM endpoint (NVIDIA NIM by default; Ollama /
  LM Studio / Groq presets included) and get plain-language causes and next steps
- **Charts**: live multi-signal curves, history chart, trip replay curves, A/B trip comparison —
  each signal auto-scaled in its own lane, dark & light themes
- **Trips & fuel**: automatic trip recording with GPS track, driving score, fuel economy, fuel log,
  trip comparison
- **Vehicle checks**: ECU scan, vehicle info (VIN / CALID / CVN), health check, emissions check,
  shareable HTML vehicle report
- **Tools**: OBD terminal, UDS custom DID read/write, custom PID formulas, VWTP sensors, performance
  tests (0-100, dyno, skid pad), HUD, engine sound
- **Extras**: home-screen widget, Quick Settings tile, app shortcuts, encrypted backup / export,
  WebDAV auto backup, in-app update check
- **Privacy first**: fully offline by default; data stays on the device; logs are redacted
  (VIN / coordinates / tokens) before any upload

### Permissions

Bluetooth (connect ELM327), Location (BLE scan on Android 11 and below), Internet (updates / AI /
backup), Notifications, Foreground service (connectedDevice).

### Disclaimer

For diagnostic reference only; not a substitute for professional repair. Clearing fault codes and
any write operations are at your own risk.

## Keywords

OBD2, OBD-II, ELM327, fault codes, DTC, diagnostics, car, motorcycle, fuel economy, trips, Bluetooth,
ECU, AI diagnosis
