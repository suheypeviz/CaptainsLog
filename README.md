# Captain's Log v2.1 — Hypermiling, Commute & Petrolhead Track Telemetry

**Captain's Log** (`com.marevastudios.captainslog`) is a native Android driver telemetry application built with **Kotlin** and **Jetpack Compose (Material 3)** for daily commuting, **hypermiling**, and **track-only Petrolhead performance driving**.

## Key Features

- **Pure-White Light Mode, Dark Mode & Follow System**:
  - **Light Mode** uses `#FFFFFF` pure white across backgrounds, cards, charts, gauges, bottom sheets, and navigation bar with dark edge-to-edge system bar icons.
  - **Dark Mode** provides an obsidian night-cockpit display; **Follow System** tracks Android's theme automatically.
- **Multi-Language Support (Instant Switch & Android Locale Config)**:
  - **English**, **Turkish (Türkçe)**, **German (Deutsch)**, **Chinese (中文)**, plus **Follow System**.
- **Subtle Harmonic Speed-Limit & Lap Chimes**:
  - Synthesizes a soft two-tone harmonic bell chime (`AudioTrack` 44.1 kHz PCM) with smart cooldown hysteresis when crossing your configured speed limit, plus telemetry chimes on lap completions and Personal Best laps.
- **Petrolhead Track-Only Mode (Auto-Saved GPS Start Point & Lap Timing)**:
  - Selecting **Petrolhead** automatically saves your initial GPS location as the **Start Point** and logs a new lap time (`MM:SS.mmm`) with sub-second interpolation **every time you pass that Start Point again** (plus **S1 / S2 / S3 sector splits**, **Purple Personal Best Laps**, and **Live Time Delta**).
  - Strictly track-focused—excludes road traffic time and road drive time.
- **Live Circular G-Meter Graph**:
  - Dedicated circular G-force bullseye (`0.25G`–`1.25G` concentric rings, 45° & orthogonal axes, live force vector, 36-point fading comet trail, directional Brake / Accel / Left / Right peak G readouts, and **Zero Mount** tilt calibration).
- **Track Acceleration & Braking Sprints**:
  - Automatic `0–60 km/h`, `0–100 km/h`, `80–120 km/h` roll-on, `100–0 km/h` braking time & stopping distance (`m`), and `1/4 Mile (402m)` time & trap speed.
- **Hypermiling & Eco Coach**:
  - Tracks **DFCO Zero-Fuel Coasting Glide (`km` & `%`)**, instant & effective `L/100km`, aerodynamic sweet-spot (`50–85 km/h`) efficiency, braking kinetic heat loss (`Wh`), live Eco Coach tips, and a `0–100` **Eco Score**.
- **12 Driver Badges**:
  - Unlock *Smooth Operator* (>80 smoothness), *Velvet Foot*, *Hypermiler*, *Feather Sipper*, *Momentum Glider*, *Green Wave*, *Traffic Zen*, *Grand Tourer*, *Apex Predator* (0.55G+), *Launch Control* (0–100), *Track Day Regular*, and *Purple Sector*.
- **Road Drive & Traffic Logbook + GPX/CSV Export**:
  - Distance (`km`), actual drive time vs. stopped traffic time (`%` & stop count), moving & overall average speeds, max & min moving speeds, foreground background-tracking notification, SQLite persistence, and one-tap **GPX 1.1** & **CSV** export.

## Build & Test

```bash
./gradlew testDebugUnitTest assembleDebug bundleRelease
```
