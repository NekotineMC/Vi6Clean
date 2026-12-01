---
title: 'Drop stale player state after a quit or a round end'
type: 'bugfix'
created: '2026-12-01'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Two deferred-work entries from `spec-epic-3-retro-1-4-harden-rounds-before-story-4-4.md` leave per-player state behind. (1) A player who quits while standing in an artefact's capture box stays in `Artefact.inside`, so `Artefact.tick` throws a `NullPointerException` every tick on his removed `InMapPhasePlayerWrapper` (and `PlayerWrapper`) until the round ends; `Vi6PhaseMachineBotIT.deadThiefWhoQuitsStillLosesHisArtefacts` filters that NPE out of its no-exception check. (2) `Vi6PhaseInfiltration.itemTearDown` calls `removeWrapper(null, InfiltrationPhasePlayerWrapper.class)`, which removes nothing, so every player keeps a stale infiltration wrapper after the round; a death in a later in-map phase then takes the DEAD branch of `InMapPhasePlayerWrapper.thiefLeaveMap` with old stolen artefacts, through a fallback that schedules an untracked task.

**Approach:** When the in-map phase tears a player down (quit or round end), drop him from every artefact and KoTH capture zone, then remove the IT's NPE filter so the test fails if it comes back. Pass `item` to `removeWrapper` in `Vi6PhaseInfiltration.itemTearDown`, drop the untracked-task fallback in `thiefLeaveMap` (an infiltration wrapper now only exists while the infiltration phase runs), and assert in an IT that no player keeps an `InfiltrationPhasePlayerWrapper` once the game is back in the lobby. Remove both entries from `deferred-work.md`.

</frozen-after-approval>

## Implementation Notes

- `Vi6PhaseInMap.itemTearDown` drops the player from every artefact and KoTH capture zone. It runs on a quit (the game's player list drops him) and for everyone at the round's end, before `globalTearDown` nulls `map`; guarded on `map != null` for a failed `globalSetup`. KoTH is cleaned too: `Koth.tick` already skipped wrapper-less players, but its set leaked them.
- `Vi6PhaseInfiltration.itemTearDown` passes `item` to `removeWrapper`.
- `InMapPhasePlayerWrapper.thiefLeaveMap` DEAD branch calls `getPhase(Vi6PhaseInfiltration.class).scheduleDeathDelay` directly: `PhaseMachine` removes a phase from `runningPhases` only after its teardown, and the infiltration wrapper is made in its `itemSetup` and removed in its `itemTearDown`, so the phase is there whenever the wrapper is. The `runTaskLater` fallback and the now-unused `Bukkit` import are gone.
- `Vi6PhaseMachineBotIT.deadThiefWhoQuitsStillLosesHisArtefacts`: no NPE filter; asserts A is in the box before his quit and out of it right after; asserts no player in the lobby keeps an `InfiltrationPhasePlayerWrapper`.
- Verified: `gradlew spotlessApply build` and `gradlew integrationTest` green (the worktree's `test-bundle/` was filled from the main checkout's local copy).

## Review Triage Log

- Blind 1 (zone cleanup before wrapper teardown throws if `map` is null): low, real only after a failed `globalSetup`; patched with a `map != null` guard.
- Blind 2 (make `Artefact.tick` defensive like `Koth`): low; the leak is fixed at its source and the IT now fails if it returns. Rejected.
- Blind 3 (phase edits `getInsideCaptureZone()` sets of other classes): low, style; the move handler already does the same. Rejected.
- Blind 4 (test does not show the quitter was in the box): medium; patched with `contains` before and `!contains` after the quit.
- Blind 5 (direct `getPhase(...)` dereference has no fallback): false; the phase is registered from before its setup until after its teardown, which bounds the wrapper's life. The other null checks guard code that runs later (the delayed task) or outside infiltration.
- Blind 6 (lobby assertion misses a plain round end): false; the guard and thief B go through the normal round-end teardown, which is what the assertion checks.
- Blind 7 (comment split by the formatter): low; patched.
- Blind 8 (spec unfinished): false; finalized in this step.
- Blind 9 (dead thief who stays connected stays in `inside`): false; he keeps his wrappers, so the tick does not NPE, and the move handler or round-end teardown removes him.
- Blind 10 (teardown order between the phases' suppression callbacks not pinned): false; a quit does not call `thiefLeaveMap`, and both teardowns run synchronously in the same call, so no tick sees a half-removed state.
