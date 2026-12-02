---
title: 'Story 6.4: The unattended run includes chases'
type: 'feature'
created: '2026-12-02'
status: 'done'
baseline_commit: '5aae035860ddb7962b8f0a820dcf6cb4705bd77c'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-6-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** `/bot run` still builds `RoamingBrain` in-map brains (`Vi6BotCommands` passes `bots::roamingBrain` to `spawnBots`), so bot-only games show no PvP: guards never chase and thieves never flee (FR12, FR13, NFR10).

**Approach:** `/bot run` builds `ChaseBrain` in-map brains, as `/bot add` does since 6.3. The soak test checks the chase brains and still passes 3 times in a row; a dev-server note records a 4-bot and a 6-bot run with visible chases.

## Boundaries & Constraints

**Always:**
- Decision (human, 2026-12-02): the soak runs with a longer lost timer (about 30 s, `GAME_TIMEOUT_TICKS` raised to match) so thieves get in and meet guards; chases and catches may happen and must not break the run, none is required. A new `Vi6RunCatchIT` proves the catch clause: in a `bot run 4` game it places a guard bot next to an inside thief bot (test hooks; it may lower the thief's health so one hit kills), and asserts the thief leaves `DEAD` and the game still logs its `Game ended` line with a clean log.
- Every bot `/bot run` adds gets a new `ChaseBrain` per bot (`Vi6Bots.chaseBrain()`, same `roamRandom` and finder). Entrance picks stay seeded by `random`, so the seed replay check holds.
- Brains stay as shipped in 6.2, 6.5 and 6.3; a dev-server tuning change is a public `ChaseBrain` constant, recorded in the note with old and new value and reason, and tested green.
- A caught thief ends as Vi6's rules decide (death → `thiefLeaveMap(DEAD)`); the soak asserts a result line and a clean log, never a specific outcome.
- README's run section says run bots chase and flee; the "do not fight yet" sentence goes.
- Dev-server note `dev-server-check-6-4.md` follows `dev-server-check-5-6.md`'s shape; no raw log, no player IPs. Runs driven over RCON (`minecraft-rcon`), log read from a `log_size` bookmark.

**Never:**
- No NekotineCore change, no path-finding or sprint work, no Vi6 game-logic change, no bot branch in game code, no test hook called from a brain.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Run | `/bot run 4` or `6` | every bot's in-map brain is a `ChaseBrain` | N/A |
| Same seed | repeated `bot run 4 42` | same entrance picks | soak fails on a mismatch |
| Thief caught | guard bot kills a thief in a run | thief leaves `DEAD`, game still logs `Game ended` | N/A |
| Snap-back | any run | no `moved wrongly`/`moved too quickly` for a bot | recorded as a failure in the note |

</frozen-after-approval>

## Code Map

- `src/main/java/fr/nekotine/vi6clean/bot/Vi6BotCommands.java:104` -- `run` passes `bots::roamingBrain` to `spawnBots`; change to `bots::chaseBrain`. `add` (line 62) already passes it. The run start message is unchanged.
- `src/main/java/fr/nekotine/vi6clean/bot/Vi6Bots.java` -- `chaseBrain()`, `seedRandom`; the two-argument `setIntent` keeps `roamingBrain()` (used by `Vi6BotPreparationIT`).
- `src/main/java/fr/nekotine/vi6clean/bot/ChaseBrain.java` -- `roaming()` returns the wrapped `RoamingBrain` (its `goalsPicked()`), `target()`, `fleeing()`: what the soak reads.
- `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6SoakIT.java` -- class Javadoc (line 60), `guardRoamed` (line 261) and `readPicks` (line 319) assert `RoamingBrain`: switch to `ChaseBrain` and `roaming().goalsPicked()`.
- `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6TestHooks.java:260` -- `shortTimersWithoutKoths`, `GAME_TIMEOUT_TICKS` (600).
- `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6BotBrainIT.java:98` -- 6.3's `/bot add` → `ChaseBrain` check; model for any run-side check.
- `src/main/java/fr/nekotine/vi6clean/game/phase/Vi6PhaseInMap.java:550` -- thief death → `thiefLeaveMap(LeaveState.DEAD)`.
- `README.md` -- "Unattended bot runs" bullet "The bots a run adds do not fight yet"; `/bot add` row describes the fighting.
- `_bmad-output/implementation-artifacts/dev-server-check-5-6.md`, `dev-server-check-6-3.md` -- note templates.

## Tasks & Acceptance

**Execution:**
- [x] `Vi6BotCommands.java` -- `run` builds `ChaseBrain` in-map brains.
- [x] `Vi6TestHooks.java`, `Vi6SoakIT.java` -- longer soak lost timer and timeout (a soak-only setter or a parameter, other `shortTimersWithoutKoths` callers unchanged); assert `ChaseBrain` in-map, guard roamed via `roaming().goalsPicked()`, Javadoc.
- [x] `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6RunCatchIT.java` -- the catch test above.
- [x] `README.md` -- run section: run bots chase and flee like `/bot add` bots.
- [x] `gradlew.bat`, `gradlew.bat build`, `gradlew.bat integrationTest` -- green; the bare run deploys to the dev server.
- [x] dev server -- `bot run 4 42`, then after its first `Game ended` line `bot run 6 7`; watch for chases (`ChaseBrain` targets via positions, hits, deaths in the log), then `bot stop`.
- [x] `_bmad-output/implementation-artifacts/dev-server-check-6-4.md` -- result lines, chases seen, log summary, not covered.

**Acceptance Criteria:**
- Given `/bot run 4` or `6`, when infiltration runs, then guard bots roam and chase, thief bots roam, steal, flee and escape, all through `ChaseBrain`.
- Given the soak test with these brains, when it runs, then it passes 3 times in a row with a result and no exception.
- Given the dev server, when the operator runs a 4-bot then a 6-bot run, then both log a `Game ended` line, chases are seen, and the note records it.

## Implementation Notes

- Implemented directly, not through a subagent. `Vi6BotCommands.run` passes `bots::chaseBrain`; `PhaseBrain.standard` Javadoc names `ChaseBrain`. The two-argument `Vi6Bots.setIntent` still builds `roamingBrain()` (only `Vi6BotPreparationIT` uses it).
- `Vi6TestHooks.LONG_LOST_DURATION` (30 s), `LONG_GAME_TIMEOUT_TICKS` (`GAME_TIMEOUT_TICKS` + 4 lost-timer windows: up to 3 thieves each steal once, each steal restarts the timer) and `shortTimersWithoutKoths(Duration)`; the no-argument form keeps 3 s for its other callers.
- `Vi6RunCatchIT`: `bot run 4 42`; in infiltration it holds the first guard and thief (by name) idle (`setBrain(null)`), steps the thief in through `spawnWithEntranceAndExit()`'s entrance, places it within 3 blocks of the guard in sight (guard spawn area: the entrance area had no spot within 2.5 blocks in sight when run in the full suite), waits out the infiltration regeneration (30 ticks), sets the thief's health to 1, gives the guard its run brain back, and asserts the thief leaves dead, the guard drops its target, and game 1 logs its line with a clean log. The thief gets its run brain back after its death.
- On the test map the soak's games end on the 30 s lost timer with nothing stolen (`stolen=0`); chases there are possible, not required.
- `gradlew.bat`, `gradlew.bat build` green; `gradlew.bat integrationTest` green, 144 tests.
- After review: the catch test waits for the guard to target the thief, asserts the killer, holds every other bot idle until the catch (the other guard once got the kill), and stops the thief's natural regeneration. `gradlew.bat build` green; `Vi6RunCatchIT` 3 runs in a row green; `gradlew.bat integrationTest` green, 144 tests, `Vi6SoakIT` 3/3.
- Dev server (`dev-server-check-6-4.md`): `bot run 4 42` ended `all-thieves-left, stolen=1, escaped=0` after Bot_3 chased and killed both thieves; `bot run 6 7` ended on the lost timer after two catches. Clean log, no snap-back. No escape seen in these two games.
- Dev server, first 4-bot attempt (19:30): guard Bot_3 closed on thief Bot_4 from 10 to 1.4 blocks over 16 s and Bot_4 turned spectator (caught); the run was then cut by an accidental redeploy (bare `gradlew` restarts the dev server), and redone.

## Spec Change Log

## Review Triage Log

| # | Layer | Finding | Verdict | Route | Evidence |
|---|-------|---------|---------|-------|----------|
| 1 | blind, edge-case | `Vi6RunCatchIT` never proves the restored guard made the kill (other guard, fall, stray damage) | medium | patch | Real: only `hasLeft`/`isDead` were asserted. Now waits for the guard to target the thief and asserts the `PlayerDeathEvent` killer is the guard. The new assertion then failed once (the other guard, from the same spawn, killed the thief), so every other bot is now held idle until the catch. |
| 2 | blind, edge-case | `chase.target() == null` within 5 ticks: another thief in sight keeps a target; vacuous if never engaged | medium | patch | Real in `bot run 4` (2 thieves). Now asserts the target is no longer the dead thief, within `CATCH_TICKS`, after the engage check of row 1. |
| 3 | blind | `chase.target()` read off the main thread | false | reject | `PaperServer.awaitUntil` polls its condition on the main thread (its Javadoc). |
| 4 | edge-case | 1-HP thief may regenerate naturally before the hit | low | patch | Full food regenerates; one-line fix: food 17, saturation 0. |
| 5 | edge-case | `inMapWrapper` null → NPE in the await | low | reject | Only if the phase ends during a 200-tick wait in a 30 s round; it fails loudly anyway. |
| 6 | edge-case | `orElseThrow` without context | low | reject | Seed 42 gives 2 guards and 2 thieves; a failure is loud. |
| 7 | blind, edge-case | `LONG_GAME_TIMEOUT_TICKS` bound holds only for bot-only games (one steal per bot) | low | patch | Javadoc now names the `RoamingBrain` rule and bot-only games. |
| 8 | blind | Overload Javadoc does not pair the duration with its timeout | low | patch | Javadoc now says `LONG_LOST_DURATION` ends within `LONG_GAME_TIMEOUT_TICKS`. |
| 9 | blind | Soak records no chase or catch | low | reject | The spec makes chases in the soak possible, not required; the catch test and the dev-server runs cover them. A counter adds state. |
| 10 | blind | Catch test does not check the run's next game | low | reject | The soak covers looping games; the claim is that game 1 still ends. |
| 11 | blind | README seed section does not say fights are not replayed | low | patch | One sentence added. |
| 12 | blind | README run bullet restates the `/bot add` row without the range and limits | low | reject | It points to the `/bot add` row ("fight like bots added with `/bot add`"), which holds the details. |
| 13 | blind | `Pair` name, hard-coded regeneration length | low | reject | Cosmetic; the phase's 30 ticks are a literal, no constant to link. |
| 14 | blind | Soak Javadoc says every bot "fights" | low | patch | Now "chases or flees". |
| 15 | blind | Dev-server note and runs missing from the diff | false | reject | Review ran mid-step; the runs and note come after it, before the PR. |
| 16 | verification | No gaps | — | — | — |

## Verification

**Commands:**
- `gradlew.bat` then `gradlew.bat build` -- expected: green.
- `gradlew.bat integrationTest` -- expected: green, `Vi6SoakIT` 3/3.

**Manual checks:**
- Dev server log from the deploy to the end of both runs: two `Game ended` lines, no ERROR, exception, or `moved wrongly`/`moved too quickly` line for a bot.
