# 12. `RoamingBrain` names its states

- **Status:** Done 2026-12-25, Story 9.10
- **Scope:** bot branch, Vi6Clean
- **Effort:** medium. **Risk:** medium
- **Depends on:** [13](13-split-chase-brain.md), which uses this class
- **Evidence:** confirmed

## Context

What a roaming bot is doing is not written anywhere. It has to be read from which fields are set in `src/main/java/fr/nekotine/vi6clean/bot/RoamingBrain.java` (lines 143 to 188): `goal`, `goalMode`, `stealing`, `skipped`, `leaveOrder`, `exitIndex`, `pushTicks` and `status`. For example, "walking out through an exit" is `leaveOrder != null && pushTicks > 0`.

Every place that changes activity must reset the right set of fields, and `idle` resets them all.

## What needs to change

- Give the activities names: roaming, stealing, leaving, pushing through the exit.
- Each keeps only its own data. The list of exits exists only while leaving.
- One tick method per activity, as the code style allows for distinct behaviours.

Follow the style rule: no dispatch layer. A private sealed type and one `switch` in `tick` are enough.

## Why

- Impossible mixes, such as stealing while leaving, can no longer be written.
- A new activity is added in one place.

## How to check it

`Vi6StealIT`, `Vi6PaceUpIT`, `Vi6FleeIT` and `Vi6SpawnEntranceIT` are green with no expectation changed.
