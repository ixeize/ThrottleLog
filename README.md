# ThrottleLog

**Privacy-first, local-only Android trip tracking and telemetry.**

ThrottleLog is a high-performance Android application designed for car enthusiasts and daily drivers. It provides real-time telemetry, trip history, and performance benchmarking—all while keeping your data strictly on your device.

## Core Features

- **Real-time Telemetry**: Monitor speed, G-force, and altitude with a fluid, high-signal dashboard.
- **Privacy First**: No accounts, no cloud sync, and no data uploads. Your trip history stays in a local Room database.
- **Performance Tools**: Built-in timers for 0-60 MPH, 1/4 Mile, and Lap tracking.
- **HUD Mode**: Mirror the display for windshield reflection during night drives.
- **Smart Maintenance**: Track oil life and tire rotation intervals based on actual driven mileage.
- **Intelligent Context**: Integrated speed limits (via OpenStreetMap Overpass API) and start-of-trip weather reports (via Open-Meteo).

## Architecture

- **Language**: Kotlin & Coroutines for reactive asynchronous operations.
- **MVVM + StateFlow**: Clean separation of concerns with reactive UI updates.
- **Persistence**: Room Database for secure local storage of trips, points, and achievements.
- **Dependency Injection**: Hilt for a modular and testable codebase.
- **Reliability**: Foreground Service with process-death resilience ensures tracking never stops unexpectedly.

## Getting Started

1. Open the project in Android Studio.
2. The Android source code is located in `phoneClients/android`.
3. Build and run on a physical device for the best GPS/Accelerometer experience.

## License

This project is licensed under the MIT License.
