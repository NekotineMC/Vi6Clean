---
title: 'Story 6.3: A guard bot chases a human thief, and a thief bot flees a human guard'
type: 'feature'
created: '2026-12-02'
status: 'done'
nekotinecore_baseline_commit: '7443d62c5d22b64bdec4a3c96e6c08c36a8c580d'
baseline_commit: '9e58d17688b505bd73cc73371e92039b51211646'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-6-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** FR12's acceptance gate is a human playing against the chase and flee brains on the dev server, but no command gives a bot `ChaseBrain` today: `/bot add` and `/bot run` both build a `RoamingBrain` (`Vi6Bots.setIntent`), so a human can only meet bots that ignore them.

**Approach:** Make `/bot add` build `ChaseBrain`, deploy the jar to the dev server, and run the two human checks with the operator in-game while the agent drives setup over RCON and watches the log. Record the outcome and any tuning in `dev-server-check-6-3.md`.

## Boundaries & Constraints

**Always:**
- Decisions (human, 2026-12-02): `/bot add` always builds a `ChaseBrain` in-map brain; `/bot run` keeps `RoamingBrain` until 6.4. No sprint: in check 1 the human walks or pauses while chased, the note records no-sprint as a known limitation, and the gate passes if hits land. The checks run in this session right after the deploy: the agent adds the bot and starts the game over RCON, the operator plays, the agent reads the log.
- Decision (human, 2026-12-02, after check 1): fix the stall seen in check 1 before closing the gate. `MeleeController` restarts a walker that stays `STUCK` for `RETRY_TICKS` (20) ticks in a row while the target is out of reach, on the same goal, with a `bots-test-host` test; then redeploy and rerun check 1. Path-finding limits (a bot stuck at an obstacle or an end rod) stay out of scope.
- The brains stay as shipped in 6.2 and 6.5; a tuning change found on the dev server (a public constant on `ChaseBrain`) is recorded in the note with its reason, and tested green before the PR.
- Checks: (1) human thief vs one guard bot: the bot picks the human, closes in, cuts the retreat toward the nearest exit, lands hits within cooldown and reach, and the log has no `moved wrongly` / `moved too quickly` line for the bot (CAP-8); (2) human guard vs one thief bot: it flees toward an exit, never attacks.
- The note follows `dev-server-check-5-6.md`'s shape: date, jar, setup, outcomes, log summary, not covered. No raw log committed, no player IPs.
- README's bot section says which bots chase and flee.

**Never:**
- No NekotineCore change other than the stall retry above, no path-finding change, no sprint work (its own deferred Epic 6 story), no `/bot run` or soak-test change (6.4 owns the run), no bot branch in game logic.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Chase bot added | `/bot add 1 guard` | the bot's in-map brain is a `ChaseBrain` | N/A |
| Human thief met | human thief inside, in sight within 12 blocks | the guard bot engages, hits land | N/A |
| Human guard met | human guard in sight within 12 blocks | the thief bot flees toward an exit, no hit on the guard | N/A |
| Snap-back | any check | no `moved wrongly`/`moved too quickly` for a bot | recorded as a failure in the note |

</frozen-after-approval>

## Code Map

- `src/main/java/fr/nekotine/vi6clean/bot/Vi6Bots.java` -- `setIntent` builds `PhaseBrain.standard(intent, random, roamingBrain())`; `chaseBrain()` exists, unused in production.
- `src/main/java/fr/nekotine/vi6clean/bot/Vi6BotCommands.java` -- `add` (count + `MultiLiteralArgument` intent), `spawnBots` calls `bots.setIntent`; `run` also uses `spawnBots`.
- `src/main/java/fr/nekotine/vi6clean/bot/ChaseBrain.java` -- `ENGAGE_RANGE`/`FLEE_RANGE` 12, `LOSE_TICKS`/`CLEAR_TICKS` 60, `WEAPON_SLOT` 0: the tuning knobs.
- `src/integrationTest/.../it/Vi6BotPreparationIT.java:100,107`, `Vi6SoakIT.java:261,319` -- assert `RoamingBrain` in-map; only `Vi6BotPreparationIT` changes if it covers `/bot add` bots; the soak test stays `RoamingBrain`.
- `README.md:40,54` -- `/bot add` row and "do not fight" line.
- `_bmad-output/implementation-artifacts/dev-server-check-5-6.md` -- note template. Dev server: `minecraft-rcon` MCP (`execute_command`, `log_size`, `read_logs`); bare `gradlew.bat` deploys to `plugins/update/` and restarts it.

## Tasks & Acceptance

**Execution:**
- [x] `NekotineCore/core/.../combat/MeleeController.java`, `NekotineCore/bots-test-host/.../it/MeleeControllerIT.java` -- stall retry and its test (decision after check 1).
- [x] `Vi6Bots.java` / `Vi6BotCommands.java` -- `/bot add` builds `ChaseBrain` in-map (e.g. a brain choice passed from `add` through `spawnBots` to `setIntent`); `run` unchanged.
- [x] integration tests -- assert `/bot add` builds `ChaseBrain` and `/bot run` still builds `RoamingBrain`.
- [x] `README.md` -- bot section: who chases, flees, and the no-sprint limitation.
- [x] `gradlew.bat`, `gradlew.bat build`, `gradlew.bat integrationTest` -- green; the bare run deploys.
- [x] dev server -- checks 1 and 2 with the operator, log read over RCON from a `log_size` bookmark.
- [x] `_bmad-output/implementation-artifacts/dev-server-check-6-3.md` -- outcome and tuning.

**Acceptance Criteria:**
- Given the deployed jar, when the operator runs checks 1 and 2, then the note records each outcome, and the gate passes only if both pass and no snap-back line names a bot.
- Given any tuning change, when it is made, then the note names the constant, the old and new value, and the reason, and the build and integration tests are green again.

## Implementation Notes

- Implemented directly, not through a subagent. `Vi6Bots.setIntent(bot, intent, inMap)` overload; the two-argument form keeps building `roamingBrain()`. `Vi6BotCommands.spawnBots` takes a `Supplier<BotBrain>`: `add` passes `bots::chaseBrain`, `run` passes `bots::roamingBrain`. `Vi6BotBrainIT.addedBotsChaseInTheMap` asserts `/bot add` builds `ChaseBrain` for a guard and a thief; `Vi6SoakIT` still asserts `RoamingBrain` for run bots.
- `gradlew.bat`, `gradlew.bat build` green; `gradlew.bat integrationTest` green (143 tests).
- Stall fix (human decision after check 1): NekotineCore `MeleeController.RETRY_TICKS` = 20; `position` counts ticks with the walker `STUCK` and the target out of reach, and calls `walkTo` on the same goal once it reaches 20 (`ARRIVED` never retries, so `aStoppedWalkerRestartsOnlyOnceTheGoalMovedOneBlock` holds). New `MeleeControllerIT.aStuckWalkerRestartsOnTheSameGoalWhileTheTargetIsOutOfReach` (mid-air goal); it fails with the retry disabled. NekotineCore `build` and `integrationTest` green (106 tests). Check 1 rerun: no permanent freeze; still stuck by the crate while chasing (path finding, accepted); gate passed by the operator.
- Dev server (`dev-server-check-6-3.md`), first run: check 2 passed. Check 1 passed except "stays as close as possible": the guard stalled after its walker went stuck behind a crate (the deferred 6.1 MeleeController stall), and "cut retreat" was not clearly seen. No snap-back, no error. A thief bot also got stuck in an end rod's block (A* passability). Both logged in `deferred-work.md`. No tuning change.

## Spec Change Log

## Review Triage Log

| # | Layer | Finding | Verdict | Route | Evidence |
|---|-------|---------|---------|-------|----------|
| 1 | blind | Retry keys off distance only: stuck within reach but out of sight never retries | medium | intent_gap → reject | Real (`inReach` is distance only). Human decision 2026-12-02: keep "out of reach" only; Javadoc now states it; logged in `deferred-work.md`. |
| 2 | blind, edge-case | No backoff: an unreachable goal is searched every 20 ticks for the whole fight | low | reject | One async search per second per fighting bot; a cap adds state. Javadoc now states it. |
| 3 | blind, edge-case | Retry test: lower bound only, fixed wait flaky at 1000 TPS | low | patch | `awaitUntil` two restarts, then at most one restart per `RETRY_TICKS` of elapsed ticks. |
| 4 | verification, blind | No test that a stuck walker with the target in reach does not retry | medium | patch | Pre-verified. New `aStuckWalkerDoesNotRestartWhileTheTargetIsInReach` (wall behind the target against knockback, asserts hits and no new search). |
| 5 | blind | Counter reset not documented | low | patch | Javadoc: restarts, `engage`, `disengage` reset it. |
| 6 | blind, edge-case | `addedBotsChaseInTheMap` loop can pass vacuously; shared instance unchecked | low | patch | Asserts 2 bots and distinct in-map brains. |
| 7 | edge-case | `getBrain` null gives a type-mismatch message | low | reject | `assertInstanceOf` on null already fails, naming the bot. |
| 8 | blind | `/bot run` → `RoamingBrain` not asserted in `Vi6BotBrainIT` | false | reject | `Vi6SoakIT:319` asserts it for run bots. |
| 9 | blind | README hard-codes 12 blocks | low | patch | README names `ChaseBrain.ENGAGE_RANGE`/`FLEE_RANGE`. |
| 10 | blind | README omits the stuck-behind-obstacles limit | low | patch | Added. |
| 11 | blind | README run bullet confusing with `/bot add` during a run | low | patch | Reworded. |
| 12 | blind | `/bot list` does not show the brain | low | reject | New feature, not a defect. |
| 13 | blind | NekotineCore gitlink not in the diff | false | reject | The review diff is the working tree; the gitlink is committed with the PRs. |
| 14 | edge-case | ARRIVED near a slowly drifting target never retries | low | reject | The goal is compared to the last given goal, so 1 block of cumulative drift restarts it. |

## Verification

**Commands:**
- `gradlew.bat` then `gradlew.bat build` -- expected: green.
- `gradlew.bat integrationTest` -- expected: green.

**Manual checks (if no CLI):**
- Dev server log from the deploy to the end of the checks: no ERROR, exception, or `moved wrongly`/`moved too quickly` line for a bot.
