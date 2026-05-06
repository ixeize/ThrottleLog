# Trip Stats Development Roadmap

Follow these prompts in order to transform this MVP into a production-ready application. Use an AI agent with Android expertise for best results.

---

## Phase 1: Hardening & Reliability (CRITICAL)
**Goal:** Ensure the app doesn't stop tracking when the screen is off or when the OS clears memory.
*(Completed)*

---

## Phase 2: Profile & All-Time Stats
**Goal:** Give users a sense of progress and clean up the navigation.
*(Completed)*

---

## Phase 3: Performance Timers
**Goal:** Add specialized racing tools.
*(Completed)*

---

## Phase 4: HUD Mode (The Polish)
**Goal:** Add the "cool factor" windshield display.
*(Completed)*

---

## Phase 5: The Intelligent Daily Driver (Motion & Utility)
**Goal:** Add fluid animations, real-world intelligence, car maintenance tracking, and environmental context.

**Prompt:**
> 1. **Speed Limit & Weather**: 
>    - Add a Cyan (#00E5FF) 'LIMIT: [Speed]' display in the bottom-right of the dashboard using OpenStreetMap Overpass API.
>    - At the start of each trip, fetch local weather (Temp/Condition) via a lightweight API (like Open-Meteo) and store it in `TripEntity`. Display weather icons (☀️, 🌧️) in the History list.
> 2. **Smart Maintenance**: 
>    - In the Profile tab, add a 'Car Health' section. Allow users to set an 'Oil Change Interval' and 'Tire Rotation Interval'.
>    - Display progress bars showing mileage remaining until next service, calculated from the `totalDistanceAllTime` flow.
> 3. **Fluid Motion Audit**: 
>    - Implement **Low-Pass Filtering** for the G-Force puck to make movement buttery smooth.
>    - Use **ValueAnimators** for the speedometer text (`tvSpeed`) so numbers roll between values.
>    - Add **Shared Element Transitions** between the History list and Trip Detail view.
> 4. **Consistency & Performance**:
>    - Refactor `TripAdapter` to use `ListAdapter` with `DiffUtil`.
>    - Standardize all Card elevations, corner radii, and typography using project themes.
>    - Add haptic pulses for Trip Start/Stop and Speed Limit violations.
