# Story 6.4 dev-server check: unattended runs with chases

Date: 2026-12-02. Dev server on the Story 6.4 jar (`/bot run` builds `ChaseBrain`), deployed by `gradlew.bat`, booted 19:29 and again 19:32 (see below). Run over RCON with no human online. No raw log committed (AGENTS.md).

## Status: passed

| Run | Command | Result line | Duration |
|-----|---------|-------------|----------|
| 4 bots (guards Bot_1, Bot_3; thieves Bot_2, Bot_4) | `bot run 4 42` | `reason=all-thieves-left, stolen=1, escaped=0` | 117 s |
| 6 bots (guards Bot_1, Bot_3, Bot_5; thieves Bot_2, Bot_4, Bot_6) | `bot run 6 7`, from the looping lobby of the first run | `reason=lost-timer, stolen=0, escaped=0` | 255 s |

Then `bot stop` (`Run stopped: removed=6`).

- **Chases seen:** bot positions sampled once a second over RCON (`data get entity <bot> Pos`, plus game mode to spot a thief turned spectator), listing every guard-thief pair within 12 blocks (`ChaseBrain.ENGAGE_RANGE`).
  - 4-bot game: guard Bot_3 met thief Bot_4 at 10.4 blocks, closed to about 5 blocks, held there about 10 s, closed again and killed it (`Bot_4 was slain by Bot_3 using [Épée de garde]`, 19:35:02) after a 17 s chase. Bot_3 then met Bot_2 twice: the first time Bot_2 stayed at 10 to 12 blocks for 7 s and was not caught; the second time Bot_3 closed from 4.7 to 2.1 blocks and killed it (19:35:39). Bot_2 had stolen an artefact; both thieves dead ended the round (`all-thieves-left`, `escaped=0`).
  - 6-bot game: Bot_5 closed on Bot_2 from 9.5 to 2.3 blocks in 2 s and killed it (19:37:07); Bot_3 closed on Bot_4 from 11.5 to 3 blocks and killed it (19:37:22). Bot_6 met guards five times (Bot_3 at 7.7 to 10.5 blocks, Bot_1 at 9.9 to 11.2, Bot_5 at 11) and was never caught; the round ended on the lost timer. Its encounters are consistent with fleeing, but sampled positions cannot tell a flee from a roam.
- **Kills:** all four deaths in the log are thieves killed by a guard with the guard sword. The server does not log hits, so this run does not show that thieves never attacked; `Vi6FleeIT` asserts it.
- **Log:** from the 19:32 boot to `Run stopped`, no WARN, ERROR, exception, or `moved wrongly`/`moved too quickly` line.
- **Interrupted first attempt:** the first `bot run 4 42` (19:30) was cut at 19:32 by an accidental redeploy (a bare `gradlew.bat` run while testing restarts the dev server through `plugins/update/`). Before the restart it showed the same chase: Bot_3 closed on Bot_4 from 10.4 to 1.4 blocks, and Bot_4 turned spectator. The runs above are the rerun.

## Not covered

- No escape in either game: 1 steal, 0 escapes. Thieves that met a guard died, and in the 6-bot game no thief stole within the lost timer. Escapes are covered by `Vi6StealIT` and `dev-server-check-5-6.md`; the walk out is slow on this map (A* partial paths, see `deferred-work.md`).
- Flee was not observed directly (positions only). `Vi6FleeIT` and check 2 of `dev-server-check-6-3.md` cover it.
- No tuning change.

## What the integration tests show as well (test map)

- `Vi6SoakIT` (3 repetitions, 30 s lost timer): every bot of `bot run 4` and `bot run 6` has a `ChaseBrain` in its in-map slot, a guard roams in each game, and each game logs its result with a clean log. On the test map these games ended on the lost timer with nothing stolen.
- `Vi6RunCatchIT`: in a `bot run 4` game, the run's guard kills a 1-HP inside thief, the thief leaves the round dead, and the game still logs its result with a clean log.
