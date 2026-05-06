# Project Overview: Trip Stats

## Goal
A privacy-first, local-only Android application for tracking driving statistics and trip history. The app is designed for car enthusiasts and daily commuters who want to monitor their speed, G-force, and travel history without uploading data to a third-party server.

## Core Mandates
- **Privacy First**: No network uploads, no accounts, no cloud sync. All data stays on the device.
- **Reliability**: Tracking must survive background state and process death (using a Foreground Service and persistent state restoration).
- **High Signal UI**: A focused dashboard for real-time telemetry.

## Technical Architecture
- **Language**: Kotlin
- **Persistence**: Room Database (Trips, Points, Achievements)
- **Dependency Injection**: Hilt
- **UI Architecture**: MVVM with StateFlows for reactive telemetry updates.
- **Tracking**: `FusedLocationProviderClient` for GPS + Accelerometer for G-force.
- **Service**: `TrackingService` (Foreground Service) manages the lifecycle of a tracking session.

## Project State
- [x] **Phase 1: Hardening** - Process death resilience and background tracking implemented.
- [x] **Phase 2: Profile & Stats** - Profile tab with all-time statistics integrated.
- [x] **Phase 3: Performance Timers** - 0-60mph and 1/4 mile racing tools.
- [x] **Phase 4: HUD Mode** - Windshield reflection display.
- [ ] **Phase 5: Intelligent Daily Driver** - (Next) Animations, Speed Limits, Weather, and Maintenance Tracking.

## Strategic Roadmap
Detailed task lists and future prompts for AI agents are located in:
👉 [ROADMAP.md](./ROADMAP.md)

---
*Note to AI Agents: Phase 5 is a major overhaul. Ensure the Weather and Speed Limit network calls are efficient and handled on background threads.*
