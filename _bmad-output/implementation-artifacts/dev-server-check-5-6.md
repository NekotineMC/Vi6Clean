# Story 5.6 dev-server check: unattended runs with roaming bots

Date: 2026-11-29. Dev server on the Story 5.6 jar (`Vi6Bots`/`RoamingBrain` classes identical to the branch build), booted 23:15. Run over RCON. No raw log committed (AGENTS.md).

## Status: passed

| Run | Command | Result line | Duration |
|-----|---------|-------------|----------|
| 4 bots (2 guards, 2 thieves) | `bot run 4 42` | `reason=all-thieves-left, stolen=2, escaped=2` (Coeur, Donnees escaped) | 277 s |
| 6 bots | `bot run 6 7`, from the looping lobby of the first run | `reason=lost-timer, stolen=1, escaped=1` (Registre escaped) | 326 s |

Then `bot remove all`.

- **Roaming seen:** `data get entity @s Pos` sampled a few seconds apart in infiltration. In the 4-bot game, each bot moved about 10 to 15 blocks between samples (for example Bot_3 x 153 → 140 → 123). In the 6-bot game, all 6 moved about 8 to 13 blocks between two samples, on different floors (y 9 to 20).
- **Stealing and leaving:** both thieves of the 4-bot game stole an artefact and left the map, which ended the round early. In the 6-bot game, one theft ended with an escape before the lost timer.
- **Log:** no WARN (other than Paper's update notice), ERROR or exception line from boot to the end of the second run.

## What the integration tests show as well (test map)

- `Vi6SoakIT` (3 repetitions): every bot of `bot run 4` and `bot run 6` has a `RoamingBrain` in its in-map slot, a guard picks a goal in each game, and each game logs its result with a clean log.
- `Vi6StealIT`: a roaming thief stays in the artefact zone until the capture, waits out the escape delay, then walks out through an exit. On the test map it reaches one about 1300 to 1500 ticks after the capture. Every failed exit was `STUCK` at the end of a partial path (`canReachFinalPoint()` false), with `canLeaveMap()` true: the A* path finder does not route over trapdoor floors, through a gap only a sneaking player fits (Livraison), or from a start on a ladder (Hangar, first try). Some exits also need parkour, which bots cannot do. Logged in `deferred-work.md`.
