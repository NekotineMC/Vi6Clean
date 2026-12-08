---
title: 'Story 7.6: Chasing guards and fleeing thieves move as fast as they can'
type: 'feature'
created: '2026-12-08'
status: 'done'
baseline_commit: '5d9871ea40bc10286a14a74b35f3dff478ebec13'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** `ChaseBrain` drives every bot's walker at the default `Pace.WALK`, so a guard bot never outruns a thief who breaks its line of sight, and a fleeing thief bot walks away from a sprinting human guard. The fight IT helpers live in `Vi6ChaseIT` and are imported from a test class; `vi6Bots()` is copied in 4 ITs and the round set-up in 3.

**Approach:** `ChaseBrain` sets its walker to `Pace.FASTEST` while a guard fights or searches a target and while a thief flees, and back to `Pace.WALK` when it roams again; the walker's own searches then use that pace (Story 7.4), and its hunger fallback (Story 7.3) covers Vi6's asthma. The fight helpers move into one shared IT support class, with one `vi6Bots()` and one round set-up.

## Boundaries & Constraints

**Always:** Pace is set only on `ChaseBrain`'s (the roaming brain's) walker through `PathWalker.setPace`; FASTEST from engage (before the controller gives its first goal) until disengage, and from flee start until flee end; WALK on disengage, flee end and `halt`. A bot that only roams (no fight, no flee, leaving thief included) walks as today. Real inputs only (NFR1). Tests measure ticks, never wall clock (NFR10).

**Never:** No change to NekotineCore (walker, pathfinder, `MeleeController`). No special handling of asthma or food in Vi6 brains. No roaming, leaving or soak-run pace change. No fix of the other `ChaseBrain` deferred entries (lost-target snapping, target switching, unreachable target).

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Guard engages | Thief in range and sight | Walker FASTEST from the engaging tick |
| Guard searches | Target out of sight | Walker stays FASTEST |
| Guard disengages | Target dies, lost for `LOSE_TICKS`, phase ends | Walker WALK, roams |
| Thief flees | Guard in range and sight | Walker FASTEST |
| Thief clear | No guard for `CLEAR_TICKS` | Walker WALK, roams |
| Thief out of stamina | Food at 6 (asthma drained it), fleeing | Pace FASTEST, body never sprints, still flees toward its exit, no exception |
| Chase behind a wall | Guard and thief both chase brains, guard in sight, thief flees along the far side of a wall (seed 1) | Guard loses sight at least once and still lands a hit within `FIGHT_TICKS` (600), thief never hits back, 3 runs in a row |

</frozen-after-approval>

## Code Map

- `src/main/java/fr/nekotine/vi6clean/bot/ChaseBrain.java` -- `engage` (halts roaming, builds `MeleeController` on `roaming.walker(bot)`), `startFlee`/`walkFlee`, `disengage()` (no `Bot` param today: add one, every caller has the bot), `endFlee`, `halt`. Class Javadoc describes guard and thief behaviour: add the pace.
- `NekotineCore/core/.../navigation/PathWalker.java` -- `setPace` (kept across walks; a change with a goal re-searches next tick), `walkTo` searches at `body.canSprint() ? pace : WALK`. Read only. `MeleeController` never sets pace (its Javadoc says the caller sets it on the walker).
- `NekotineCore/core/.../navigation/Pace.java` -- `WALK`, `SPRINT`, `FASTEST`.
- `src/main/java/fr/nekotine/vi6clean/status/flag/AsthmaStatusFlag.java` -- drains food while sprinting, cancels `FoodLevelChangeEvent`; `player.setFoodLevel` still works (as `capture` does). Vanilla sprint needs food > 6.
- `src/integrationTest/.../it/Vi6ChaseIT.java` -- helpers to move: `NEAR`, `vi6Bots`, `Round`, `round`, `spots`, `blocked`, `placeThief`, `guardAnchor`, `install`, `Hits`, `exitSpot`, `nearestExit`, `spotOf`, `placeBeyondRange`, `watch`, `cancel`. Tests `aGuardEngagesAnInsideThiefInSightAndHitsIt` / `aSprintingGuardCatchesAWalkingThief` share `fight(Supplier<BotBrain>, Pace guardPace)`, which sets the guard's pace by hand.
- `src/integrationTest/.../it/Vi6FleeIT.java` -- static-imports those helpers; private `round` sets `delayBeforeEscape(300 s)` then delegates; `aGuardChasesAFleeingThiefThatNeverHitsBack` places the guard ahead on the thief's path (`pointAhead`, `AHEAD_*`) as a workaround. Its pre-#122 version (`git show 2d0bfed^:…/Vi6FleeIT.java`) installed both brains with the guard in sight: the setup the AC wants back.
- `src/integrationTest/.../it/Vi6RunCatchIT.java` -- imports `placeThief`, `spots`, `vi6Bots` from `Vi6ChaseIT`.
- `src/integrationTest/.../it/Vi6StealIT.java` -- own `vi6Bots()` and `round(Duration)` (same spawn and config as the chase round, plus capture delay, escape delay, artefact pick, `enterMap`); own `Round` record.
- `Vi6RoamingIT.java`, `Vi6BotPreparationIT.java` -- own private `vi6Bots()`.
- `src/integrationTest/.../it/Vi6TestHooks.java` -- public static game helpers; home for the single `vi6Bots()`.
- `README.md` line 40 -- says bots walk and never sprint.
- Deferred work naming Story 7.6: "Guard bots walk as fast as thieves" (epic-6 retro bot sight spec) and the F10 helpers entry -- both closed here. No open action item names 7.6.

## Tasks & Acceptance

**Execution:**
- [x] `src/main/java/fr/nekotine/vi6clean/bot/ChaseBrain.java` -- set FASTEST in `engage` and `startFlee`, WALK in `disengage(Bot)` and `endFlee` (only when they end a fight or flee); update Javadoc.
- [x] `src/integrationTest/.../it/Vi6TestHooks.java` -- add public `vi6Bots()`; delete the copies in `Vi6ChaseIT`, `Vi6RoamingIT`, `Vi6StealIT`, `Vi6BotPreparationIT`.
- [x] `src/integrationTest/.../it/Vi6Fights.java` (new, package-private final) -- the moved helpers, `Round`, and one `round(int thieves, Consumer<InfiltrationPhaseConfig> configure)` (+ `round(int)`) applying lost duration 300 s, end spectator time 500 ms, then `configure`.
- [x] `Vi6ChaseIT.java`, `Vi6FleeIT.java`, `Vi6RunCatchIT.java` -- use `Vi6Fights`; `Vi6FleeIT` drops its private `round`; `Vi6StealIT` builds on `Vi6Fights.round(1, …)` (its record renamed so it does not clash).
- [x] `Vi6ChaseIT.java` -- `fight` loses its pace parameter (rename `aSprintingGuardCatchesAWalkingThief` → `aGuardCatchesAWalkingThief`); assert guard pace FASTEST once engaged and while searching, WALK after disengage.
- [x] `Vi6FleeIT.java` -- replace the `pointAhead` fight with `aGuardCatchesAThiefFleeingBehindAWall` (both brains, guard in sight, seed 1; asserts both paces FASTEST, at least one lost-sight tick, a hit within 600 ticks, none back); assert flee pace FASTEST and WALK once clear; add `aThiefOutOfStaminaStillFlees` (food 6).
- [x] `README.md` -- bots sprint (fastest pace) when chasing or fleeing, walk when roaming.
- [x] `_bmad-output/implementation-artifacts/deferred-work.md` -- remove the two closed entries.

**Acceptance Criteria:**
- Given the matrix rows, when the Vi6 ITs run, then each behaves as stated, with a clean log.
- Given `gradlew integrationTest` run 3 times in a row, then the chase and flee ITs and `Vi6SoakIT` are green each time (NFR10).
- Given the refactor, when grepping the ITs, then `vi6Bots()` is defined once and no IT imports from another `*IT` class.

## Implementation Notes

- `ChaseBrain`: FASTEST in `engage` (before `controller.engage`) and `startFlee` (before `walkFlee`); `disengage(Bot)` and `endFlee` set WALK only when they end a fight or flee.
- `Vi6Fights` holds the moved helpers and `round(int, Consumer<InfiltrationPhaseConfig>)`; `Vi6TestHooks.vi6Bots()` is the only `vi6Bots()`; no IT imports from another `*IT`. `Vi6StealIT` builds on the shared round (record renamed `Steal`; it now also waits `SETTLE_TICKS`).
- Wall chase: after Story 7.5, seed 1 from the first in-sight spot (166.5 9 142.5) hit 3 times in 4 and the next two spots 0-1 in 4; from 167.5 9 152.5 (`WALL_FLEE_SPOT`) 14 in 14, lost sight each time (43-126 ticks before the hit). The test asserts at least one lost-sight tick, so the wall is proven.
- Out-of-stamina test sets food 6 and the asthma walk/idle regeneration delays to 1 h (config resets between tests), else walking regenerates food after 40 ticks.
- Verification: `gradlew`, `gradlew build` green; `integrationTest --rerun-tasks` once green (150 tests), 2 more `--rerun-tasks` runs died before any test on the known paperweight lock error; `cleanIntegrationTest integrationTest` 3 times green: 4 full green runs in a row, `Vi6SoakIT` included.

## Review Triage Log

| # | Source | Finding | Verdict | Route / evidence |
|---|---|---|---|---|
| 1 | VG, BH, ECH | Out-of-stamina progress check passes for a thief that never moves (STUCK moves the goal on); goal precomputed, not read from the brain | medium | patch: progress toward the current `fleeGoal()`, at least 2 blocks, no goal-changed escape |
| 2 | BH | Pace asserts read the walker setting, never the body's sprint | medium | patch: guard sprinted on at least one engaged tick |
| 3 | BH | One lost-sight tick does not prove a wall | medium | patch: named minimum of lost ticks (probe saw 43-126) |
| 4 | BH, ECH | `WALL_FLEE_SPOT` tied to solar_industries and the guard spawn; a changed bundle fails vaguely | low | patch: assert map name and guard within `FLEE_RANGE` first |
| 5 | BH | `Vi6StealIT` uses "round" for three things | low | patch: rename to `steal` |
| 6 | ECH | Exception after `setPace(FASTEST)` in `engage` leaves the walker fastest | false | `MeleeController`'s constructor and `engage` throw only on null arguments, none null here; exceptions propagate by contract |
| 7 | BH | Tracer misses the first flee ticks | low | rejected: at food 6 the body cannot sprint on any tick |
| 8 | BH | Real asthma drain path untested | low | rejected: the drain ends in the same food-6 state the test sets; the walker reads only `canSprint` |
| 9 | BH | `Vi6FleeIT` keeps `exitSpots`/`nearestExitSpots` | low | rejected: they build on `Vi6Fights.exitSpot` and return a sorted list, not one exit name |
| 10 | BH | NekotineCore gitlink bump unexplained | low | rejected as code: the pin moves to the 7.5 merge commit (empty tree diff); named in the PR |
| 11 | BH | Spec untracked; status differs from sprint-status | false | the spec ships in the story commit; sprint-status moves at presentation |
| 12 | BH | README omits that asthma drains a sprinting thief bot | low | rejected: asthma is a game rule for every thief, not bot behaviour |
| 13 | BH | Javadoc does not say pace is untouched outside a fight or flee | low | rejected: cosmetic |

## Design Notes

Pace is set at state changes, not each tick: `setPace` with a goal re-searches, so setting FASTEST before `controller.engage(thief)` (and before `walkFlee`) makes the first search already fastest. If seed 1 no longer gives a wall-side flee after Story 7.5's straight lines, pick the seed or spot that does and record it; the lost-sight assert proves the wall.

## Verification

**Commands:**
- `gradlew.bat` then `gradlew.bat build` -- expected: green
- `gradlew.bat integrationTest --rerun-tasks` 3 times -- expected: green each time

## Verification Result

- After the review patches: `gradlew`, `gradlew build` green; `gradlew cleanIntegrationTest integrationTest` 3 times in a row, green each time (0 failures, 0 skipped, `Vi6SoakIT` included). `--rerun-tasks` was swapped for `cleanIntegrationTest` because it often hits the known paperweight lock error before any test.
