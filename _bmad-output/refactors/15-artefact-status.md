# 15. Give an artefact a real status

- **Status:** Ready
- **Scope:** older game code, Vi6Clean
- **Effort:** medium. **Risk:** medium
- **Depends on:** nothing. Fixes [16](16-artefact-counted-twice.md)
- **Evidence:** confirmed

## Context

Whether an artefact is safe, stolen, escaped or lost is not stored in the artefact. It is stored in the display:

- **What guards know** is which scoreboard team holds the artefact's name: `guardSafeTeam`, `guardUnknownTeam`, `guardStolenTeam`, `guardEscapedTeam` (`src/main/java/fr/nekotine/vi6clean/game/phase/Vi6PhaseInMap.java`, lines 100 to 103, read with `hasEntry` from line 636).
- **What thieves know** is a sidebar score from 3 to 0. At the end of a round, `src/main/java/fr/nekotine/vi6clean/game/phase/Vi6PhaseInfiltration.java` (lines 243 to 256) reads the scores back and turns 3, 2, 1 and 0 into words.
- **The artefact itself** only has `isCaptured` and `foundAfterCapture`.

## What needs to change

- `Artefact` gets a status: safe, stolen, escaped or lost. Whether the guards know about it is a second fact, because they may not have noticed.
- One method changes the status and refuses changes that make no sense, such as from escaped back to stolen.
- The scoreboard and the waypoints are drawn from the status. Nothing reads them back.
- `Vi6RoundEndEvent` carries the status instead of a number.

## Why

- Changing the look of the scoreboard cannot break the rules of the game.
- The rules can be tested without a scoreboard.
- Bots and tools can ask the artefact.

## How to check it

`Vi6StealIT` and `Vi6PhaseMachineBotIT` read the scoreboard and must stay green. Add plain unit tests for the allowed changes of status.
