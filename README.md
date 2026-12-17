# Captain's Log v2.0 — Hypermiling, Commute & Track Telemetry

**Captain's Log** (`com.marevastudios.captainslog`) is a native Android driver telemetry application built with **Kotlin** and **Jetpack Compose (Material 3)** for daily commuting, **hypermiling**, and **performance / track-day driving**.

## Key Features

- **Pure-White Light Mode, Dark Mode & Follow System**:
  - **Light Mode** uses crisp `#FFFFFF` pure white across backgrounds, telemetry cards, charts, gauges, bottom sheets, and navigation bar with dark edge-to-edge system bar icons.
  - **Dark Mode** provides an obsidian night-cockpit display; **Follow System** tracks Android's theme automatically.
- **Multi-Language Support (Instant Switch & Android Locale Config)**:
  - **English**, **Turkish (Türkçe)**, **German (Deutsch)**, **Chinese (中文)**, plus **Follow System**.
- **Subtle Harmonic Speed-Limit & Lap Chimes**:
  - Synthesizes a soft two-tone harmonic bell chime (`AudioTrack` 44.1 kHz PCM) with smart cooldown hysteresis when crossing your configured speed limit, plus telemetry chimes on lap crossings and Personal Best laps.
- **Track Mode & Precision Start/Finish Lap Timer**:
  - Lock any GPS position and heading as your **Start/Finish Gate** (`Set Start/Finish Here`).
  - **2D Line-Segment Intersection Interpolation** computes millisecond-accurate lap crossings (`MM:SS.mmm`), **S1 / S2 / S3 sector splits**, **Purple Personal Best Laps**, and **Live Time Delta (`+/- 0.00s`)**.
  - Includes a closed-circuit **Simulate Circuit** mode for live indoor testing.
- **Hardware Friction-Circle G-Meter**:
  - Real-time lateral (cornering) and longitudinal (braking/acceleration) G-force bullseye with a 36-point fading comet trail, quadrant peak G trackers, and one-tap **Zero Mount** tilt calibration.
- **Petrolhead Drag, Braking & Wheel Power Box**:
  - Automatic `0–60 km/h`, `0–100 km/h`, `80–120 km/h` roll-on, `100–0 km/h` braking time & stopping distance, `1/4 Mile (402m)` time & trap speed, and physics-estimated **Wheel Power (`HP` & `kW`)** from configurable vehicle mass.
- **Hypermiling & Eco Coach**:
  - Tracks **DFCO Zero-Fuel Coasting Glide (`km` & `%`)**, instant & effective `L/100km`, aerodynamic sweet-spot (`50–85 km/h`) efficiency, braking kinetic heat loss (`Wh`), live Eco Coach tips, and a `0–100` **Eco Score**.
- **12 Driver Badges**:
  - Unlock *Smooth Operator* (>80 smoothness), *Velvet Foot*, *Hypermiler*, *Feather Sipper*, *Momentum Glider*, *Green Wave*, *Traffic Zen*, *Grand Tourer*, *Apex Predator* (0.55G+), *Launch Control* (0–100), *Track Day Regular*, and *Purple Sector*.
- **Core Drive & Traffic Logbook + GPX/CSV Export**:
  - Distance (`km`), actual drive time vs. stopped traffic time (`%` & stop count), moving & overall average speeds, max & min moving speeds, foreground background-tracking notification, SQLite persistence, and one-tap **GPX 1.1** & **CSV** export.

## Build & Test

```bash
./gradlew testDebugUnitTest assembleDebug bundleRelease
```
