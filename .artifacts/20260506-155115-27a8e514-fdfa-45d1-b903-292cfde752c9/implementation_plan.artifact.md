# Implementation Plan - Visual Enhancement Suite

This plan outlines the implementation of four major visual features: Heatmap Paths, Friction Circle (G-G Diagram), Achievement Trophy Room, and Personal Track Records.

## Proposed Changes

### 1. Data Layer Enhancements

Support detailed G-force and performance bests.

#### [TripEntities.kt](file:///C:/Users/Ezeki/dev/trip_stats/phoneClients/android/app/src/main/java/com/websmithing/gpstracker/data/local/TripEntities.kt)
- Update `TripPointEntity` to include `gX` and `gY` for the Friction Circle.
- Add `best0To60`, `best14Mile`, and `bestLap` fields to a new `PersonalBests` data structure (or keep in `PerformanceRecord`).

#### [LocationRepository.kt](file:///C:/Users/Ezeki/dev/trip_stats/phoneClients/android/app/src/main/java/com/websmithing/gpstracker/data/repository/LocationRepository.kt) & [LocationRepositoryImpl.kt](file:///C:/Users/Ezeki/dev/trip_stats/phoneClients/android/app/src/main/java/com/websmithing/gpstracker/data/repository/LocationRepositoryImpl.kt)
- Update `saveLocationWithGForce` to store `gX` and `gY`.
- Expose `personalBests` Flow.

---

### 2. Heatmap Paths (Optional)

Color-coded GPS paths based on speed.

#### [fragment_trip_detail.xml](file:///C:/Users/Ezeki/dev/trip_stats/phoneClients/android/app/src/main/res/layout/fragment_trip_detail.xml)
- Add a `MaterialButtonToggleGroup` or `MaterialSwitch` near the existing Map/Path toggle for "Heatmap Mode".

#### [TripImageExporter.kt](file:///C:/Users/Ezeki/dev/trip_stats/phoneClients/android/app/src/main/java/com/websmithing/gpstracker/util/TripImageExporter.kt)
- Update `drawEnhancedPath` to optionally use a `LinearGradient` or segment-based coloring based on point speeds.

#### [TripDetailFragment.kt](file:///C:/Users/Ezeki/dev/trip_stats/phoneClients/android/app/src/main/java/com/websmithing/gpstracker/ui/TripDetailFragment.kt)
- Implement heatmap logic for `GoogleMap` (using multi-colored `Polyline` segments).
- Handle the new toggle to switch between solid and heatmap views.

---

### 3. Friction Circle (G-G Diagram)

Technical racing visualization of car grip.

#### [fragment_trip_detail.xml](file:///C:/Users/Ezeki/dev/trip_stats/phoneClients/android/app/src/main/res/layout/fragment_trip_detail.xml)
- Add a `ScatterChart` (from MPAndroidChart) in a new Card below the Speed Chart.

#### [TripDetailFragment.kt](file:///C:/Users/Ezeki/dev/trip_stats/phoneClients/android/app/src/main/java/com/websmithing/gpstracker/ui/TripDetailFragment.kt)
- Populate the `ScatterChart` with `gX` (Lateral) and `gY` (Longitudinal) data from `TripPointEntity`.

---

### 4. Achievement Trophy Room & Records

Gamified progress and personal bests.

#### [fragment_profile.xml](file:///C:/Users/Ezeki/dev/trip_stats/phoneClients/android/app/src/main/res/layout/fragment_profile.xml)
- Replace the achievement list with a `RecyclerView` using a `GridLayoutManager` (2 or 3 columns).
- Add progress bars to locked achievement cards.

#### [fragment_performance.xml](file:///C:/Users/Ezeki/dev/trip_stats/phoneClients/android/app/src/main/res/layout/fragment_performance.xml)
- Add a "PERSONAL BESTS" section at the top with three large, glowing "Gauge" cards for 0-60, 1/4 Mile, and Top Speed.

## Verification Plan

### Automated Tests
- Run existing tests to ensure no regressions in tracking/persistence.
- Add tests for `PersonalBests` calculation.

### Manual Verification
1. **Heatmap**: Toggle "Heatmap" in Trip Detail and verify the path changes from solid lime to a multi-colored gradient.
2. **G-G Diagram**: Verify the scatter plot appears and correctly shows dots distributed in a circle/cross pattern.
3. **Trophy Room**: Check Profile tab to see badge grid. Verify progress bars (e.g., 50% through "Centurion").
4. **Records**: Perform a 0-60 run and verify it updates the "Personal Bests" card in the Performance tab.
