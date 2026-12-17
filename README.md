# Captain's Log — Android Drive Tracker

**Captain's Log** (`com.marevastudios.captainslog`) is a native Android drive-tracking & telemetry app built with **Kotlin** and **Jetpack Compose (Material 3)**.

## Core & Extra Features

- **Kilometers Driven (`km`)**: Haversine great-circle distance tracking with horizontal accuracy gating and stationary GPS drift rejection (prevents red-light GPS jitter from adding phantom distance).
- **Actual Drive Time vs. Time in Traffic**:
  - **Actual Drive Time**: Time elapsed while actively moving above the configurable traffic threshold (default `3.5 km/h`).
  - **Time in Traffic (Stopped Time)**: Automatically measured whenever vehicle speed drops below the traffic threshold during an active drive, including distinct **traffic stop count** and **traffic share %**. Manual pauses (e.g., fuel or coffee stops) are tracked separately so they never distort traffic time or overall average speed.
- **Speed Telemetry**:
  - **Live Speedometer Gauge**: 240° sweep instrument dial with speed-limit notch and color-coded status (Cyan/Emerald cruising, Amber in traffic, Crimson overspeed).
  - **Moving Average Speed** & **Overall Average Speed** (including traffic stops).
  - **Maximum Speed** & **Minimum Moving Speed** (lowest non-stopped crawl speed).
- **Extra Features**:
  - **Background Foreground Location Service**: Keeps recording reliably when the screen is off or another navigation app is in focus, with Pause/Resume and Finish controls in the notification shade.
  - **Color-Coded Route Map & Speed Timeline Graph**: Vector GPS trajectory colored by cruising, traffic stops, and overspeed segments, paired with a speed-over-time area chart.
  - **Driving Smoothness & Fuel/Idle Estimator**: Detects hard braking and rapid acceleration events to compute a `0–100` smoothness score, plus estimated fuel consumed and fuel wasted idling in traffic.
  - **Built-in Live Drive Simulator**: Tap **Simulate** on the Cockpit screen to test live 1 Hz urban, red-light traffic, and highway telemetry indoors or on an emulator.
  - **Trip Logbook, Lifetime Insights & GPX / CSV Export**: Local SQLite persistence with category filters (`Commute`, `City`, `Highway`, `Road Trip`, `Work`), lifetime analytics, and one-tap **GPX 1.1** and **CSV** sharing.

## Build & Test

```bash
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
