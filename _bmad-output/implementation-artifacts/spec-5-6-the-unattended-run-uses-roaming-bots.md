---
title: 'Story 5.6: The unattended run uses roaming bots'
type: 'feature'
created: '2026-11-29'
status: 'done'
baseline_commit: 'c5c030096533f4ee24c34802dd8e028678731e84'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-5-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** `/bot run` still gives bots `PhaseBrain.standard`, whose in-map slot is `IDLE`, so bot-only games show no movement. `RoamingBrain` (5.5) roams but never steals or leaves (FR9, FR13, NFR10).

**Approach:** Every standard bot (`/bot run` and `/bot add`) gets `RoamingBrain` in the in-map slot. `RoamingBrain` gains the thief's steal-then-leave behaviour: it stops in an artefact zone until the capture completes, gives up if a guard is in the zone, and once it has stolen and may leave, walks to an exit under `thiefInside(map, true)`. The soak test checks the roaming brains, and a dev-server note records a 4-bot and a 6-bot run.

## Boundaries & Constraints

**Always:**
- Decisions (human, 2026-11-29): every bot with the standard brain roams, `/bot add` included: `Vi6Bots.setIntent` builds the roaming in-map slot. `Vi6BotPreparationIT` no longer checks that bots stay idle in infiltration. The spec is kept whole above the token target.
- Decisions (auto-validated, 2026-11-29):
  - Infiltration only, through the in-map slot, as in 5.5. Preparation keeps `PreparationBrain`.
  - Stealing is opportunistic: on any tick where an `INSIDE` thief with `canCaptureArtefact()` is in `getInsideCaptureZone()` of an uncaptured artefact with no guard in it, the brain stops its walker and stays until the artefact `isCaptured()`.
  - Give-up: a guard in the zone, the thief no longer in the zone, or the artefact captured by another thief → resume roaming with a new goal. The brain skips stealing that artefact until the thief has left its zone once.
  - After the thief's first steal (`InfiltrationPhasePlayerWrapper#getStolenArtefacts` non-empty) it steals no more. It roams under `thiefInside(map, false)` until `canLeaveMap()`, then walks to the standable spot (`RoamAreas.standableSpot`) of the nearest exit, by straight distance, under `thiefInside(map, true)`. On `STUCK` it tries the next exit in that order, cycling. An exit with no standable spot is skipped. With none, it keeps roaming.
  - State is read only through Vi6's public API, and the bot acts only through its walker (no Vi6 game-logic change, no test-hook call).
- Failure handling, halt, spectator and left idling stay as in 5.5.

**Never:**
- No change to NekotineCore, `PathWalker`, `Vi6PathRules`, `Artefact` or other Vi6 game logic. No bot branch in game code.
- No tools, combat, KoTH-seeking or deliberate artefact targeting.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Steal | inside thief, may capture, in a free artefact zone | walker stopped, stays until `isCaptured()` | N/A |
| Guard in zone | guard steps in during the capture | thief walks off to a new goal, artefact not captured | N/A |
| Cooldown | in a zone, `canCaptureArtefact()` false | keeps roaming | N/A |
| Stolen, may not leave yet | `canLeaveMap()` false | roams, no exit goal | N/A |
| Leave | stolen and `canLeaveMap()` | walks to the nearest exit, state `LEFT` | `STUCK` → next exit |
| No reachable exit spot | every exit unstandable | keeps roaming | N/A |
| Run or add | `/bot run 4`/`6`, `/bot add` | every bot's in-map slot is a `RoamingBrain` | N/A |

</frozen-after-approval>

## Code Map

- `src/main/java/fr/nekotine/vi6clean/bot/RoamingBrain.java` -- 5.5 brain: `Mode` GUARD/ENTERING/INSIDE, `goal`, `status`, `pickArea`, `rule`, `idle`. Add steal and leave states, and test getters `stealing()` (artefact name or `null`) and `leaving()`.
- `.../bot/RoamAreas.java` -- `standableSpot(World, BoundingBox)` for exit spots.
- `.../bot/Vi6Bots.java` -- `roamingBrain()`, `setIntent`, shared `random` and finder.
- `.../bot/Vi6BotCommands.java:64-116` -- run subcommand; `spawnBots` calls `bots.setIntent`. Its start message and README mention what the seed replays: unchanged.
- `.../bot/PhaseBrain.java` -- `standard(intent, random)`; `preparation()`, `inMap()` getters.
- `.../map/artefact/Artefact.java` -- `getInsideCaptureZone()`, `isCaptured()`, `getBoundingBox()`. 200 progress at 1/tick per thief; a guard in the zone pauses it.
- `.../wrapper/InMapPhasePlayerWrapper.java` -- `canCaptureArtefact()`, `canLeaveMap()` (false for `delay-before-escape` after entry and after a capture). `InfiltrationPhasePlayerWrapper#getStolenArtefacts()`.
- `Vi6Map#getExits()` -- `Map<String, BoundingBox>`, may be `null`. Moving into an exit with `canLeaveMap()` calls `thiefLeaveMap(ALIVE)` (`Vi6PhaseInMap.onPlayerMove`).
- `src/integrationTest/.../it/Vi6SoakIT.java` -- `readPicks` asserts `PreparationBrain`; add the in-map check there.
- `.../it/Vi6RoamingIT.java` -- `Track.sample` still check (100 ticks): a stealing thief stands 200 ticks.
- `.../it/Vi6MapSpots.java` -- `enterMap`, `stepInto(bot, box, excluded)`, `spawnWithEntranceAndExit()`. `Vi6TestHooks` config setters via `ConfigManager` (`delayBetweenCapture`, `delayBeforeEscape`, `lostDuration`); `reset()` reloads `config.yml`.
- `_bmad-output/implementation-artifacts/dev-server-check-4-6.md` -- format of the dev-server note.

## Tasks & Acceptance

**Execution:**
- [x] `.../bot/RoamingBrain.java` -- steal, give-up and leave behaviour, with getters -- story AC 2.
- [x] `.../bot/Vi6Bots.java`, `PhaseBrain.java` -- `setIntent` builds `PhaseBrain(LobbyBrain, PreparationBrain, roamingBrain())`; `standard` takes the in-map brain or goes. README bot section says bots roam, steal and leave -- AC 1.
- [x] `.../it/Vi6BotPreparationIT.java` -- drop the idle-in-infiltration check; keep the entrance-pick and seed checks (spawn position read on infiltration's first tick, before bots walk far).
- [x] `src/integrationTest/.../it/Vi6StealIT.java` -- on short `delay-between-capture` and `delay-before-escape` (1 s) and a long lost timer: (a) a roaming thief stepped into an artefact box stays in the zone until it is captured, then reaches `LEFT` through an exit; (b) an idle guard stepped into the zone mid-capture makes the thief leave the zone within 60 ticks, and the artefact stays uncaptured. Clean log.
- [x] `.../it/Vi6RoamingIT.java` -- the still check skips ticks where `stealing() != null`.
- [x] `.../it/Vi6SoakIT.java` -- every bot's in-map slot is a `RoamingBrain`; at least one guard picked a goal per game.
- [x] `_bmad-output/implementation-artifacts/dev-server-check-5-6.md` -- 4-bot then 6-bot `/bot run` over RCON: result lines, roaming seen (goal logs or positions), no exception. No log committed.

**Acceptance Criteria:**
- Given `/bot run 4` or `6`, or bots from `/bot add`, when infiltration runs, then bots roam with `RoamingBrain`.
- Given the soak test with roaming brains on short timers, when it runs, then it passes 3 times in a row with a result and no exception.
- Given this story, when `gradlew.bat build integrationTest` runs, then it is green.

## Implementation Notes

- `PhaseBrain.standard(intent, random, inMap)` takes the in-map brain; `Vi6Bots.setIntent` passes a new `roamingBrain()`.
- On a give-up or a finished capture, the brain sets its goal to the artefact's area, so the next pick avoids it (a brain built while standing in the zone had no goal yet, so the pick could have sent it back into the same zone).
- An arrival at an exit spot that does not leave the map counts as a failed exit, like `STUCK`.
- On the test map the thief tries about 5 exits and leaves about 1300 to 1500 ticks after the capture. Each failed exit is `STUCK` at the end of a partial path (the finder found no full path), with `canLeaveMap()` true, never an arrival that did not leave: the path finder does not route over trapdoor floors, through a sneak-height gap, or from a ladder. `Vi6StealIT` allows 3600 ticks and reports the exits it tried on failure.
- Dev-server check passed on 2026-11-29 once the server was back: `bot run 4 42` ended all-thieves-left (stolen=2, escaped=2), `bot run 6 7` ended lost-timer (stolen=1, escaped=1), bots seen moving, clean log. See `dev-server-check-5-6.md`.

## Spec Change Log

## Review Triage Log

| # | Layer | Finding | Verdict | Route | Evidence |
|---|-------|---------|---------|-------|----------|
| 1 | blind, edge-case | Roaming picks share `random` with `PreparationBrain`, so game 2+ entrance picks depend on walk timing | medium | patch | README says the seed replays entrance picks. Roaming now gets its own Random, reseeded by `seedRandom`. |
| 2 | blind | Thief cycles exits before one it can reach | medium | defer | Probe: A* returns partial paths near trapdoors, sneak-height gaps and ladder starts; some exits also need parkour (human). Escapes are slow, not blocked. NekotineCore A* work. |
| 3 | edge-case | One exit spot, `ARRIVED` without leaving: re-targets the spot every tick | low | reject | Arriving inside an exit box with `canLeaveMap()` leaves the map; needs a one-exit map whose spot is off-box. Fix adds a fallback branch. |
| 4 | blind | Exit order is fixed at the start of the walk out, not re-sorted after a failure | low | reject | Slower escapes only; fix needs a tried-set and re-sort. |
| 5 | blind, verification | `Vi6BotPreparationIT` dropped its 5-tick teleport wait | maybe-false | reject | Server-side location is set by `teleport` in preparation, before infiltration; passed 3/3. If wrong, only low (test flake). |
| 6 | verification, blind | Skip-until-out-of-zone never observed (guard stays in the zone) | medium | patch | Pre-verified gap. Case (b) now moves the guard out and checks no re-steal while in the zone. |
| 7 | verification, blind | "No more steals after the first" not asserted | medium | patch | Pre-verified gap. Case (a) now fails on any later `stealing()` and checks one stolen artefact at leave. |
| 8 | verification | `Vi6RoamingIT` stealing exemption has no bound | medium | patch | Pre-verified gap. Consecutive stealing ticks now bounded at 300. |
| 9 | verification, blind | `canLeaveMap()` gating and the no-exit-spot fallback untested | low | defer | Pre-verified, filed as defer: the game itself refuses an early exit; the empty case needs a dedicated map. |
| 10 | blind | Soak checks guards only | low | reject | 3 s infiltration: thieves cannot get in; thief behaviour is covered by `Vi6RoamingIT` and `Vi6StealIT`. |
| 11 | blind, verification | Dev-server check not run, statuses not aligned | low | reject | Not a code defect: the server was down at review time; the check was run and passed before the commit. |
| 12 | blind | `guardIn` counts inactive guards | false | reject | Same condition as `Artefact.tick` (`game.getGuards().contains` over the zone), so the brain matches the game. |
| 13 | blind | README omits slow escapes and one steal max | low | reject | README already says it steals the first artefact it walks into; escape speed is map-dependent. |
| 14 | edge-case | `Vi6RoamingIT` still-check reset by exit retries | low | reject | Only in the tight loop of row 3. |
| 15 | blind | Code Map uses a line range | low | reject | Fix would edit this build's spec. |

## Verification

**Commands:**
- `gradlew.bat` then `gradlew.bat build integrationTest` -- expected: green, `Vi6StealIT`, `Vi6RoamingIT`, `Vi6SoakIT` pass.

**Manual checks:**
- Dev server: `bot run 4`, then after its first `Game ended` line `bot run 6`; both log a `Game ended` line, bots move in infiltration.
