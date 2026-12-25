# 16. A stolen artefact may be counted twice

- **Status:** Ready, best fixed by 15
- **Scope:** older game code, Vi6Clean
- **Effort:** small. **Risk:** low
- **Depends on:** [15](15-artefact-status.md), or fix it alone first
- **Evidence:** suspected from reading. Not reproduced

## Context

The suspected order of events:

1. A thief steals an artefact that carries a Warner. The Warner waits 2 seconds before it warns (`src/main/java/fr/nekotine/vi6clean/tool/personal/warner/WarnerHandler.java`, line 136).
2. The thief dies within those 2 seconds. `thiefLeaveMap` marks the artefact found, then escaped (`src/main/java/fr/nekotine/vi6clean/wrapper/InMapPhasePlayerWrapper.java`, line 267).
3. The Warner fires and calls `setFoundAfterCapture(true)` (line 145). `guardObjectiveStolen` sees the artefact is not in the "stolen" team any more, puts it back there and lowers `unfoundStolenArtefacts` a second time (`src/main/java/fr/nekotine/vi6clean/game/phase/Vi6PhaseInMap.java`, line 650).

The guards' list would then show a lost artefact as stolen, and the counter would be wrong for the rest of the round.

## What needs to change

- First reproduce it in an integration test.
- Then make it impossible: with 15, an escaped artefact cannot become stolen again. Without 15, `setFoundAfterCapture` returns early when it is already found.

## Why

Guards decide where to go from this list.

## How to check it

The new test fails before the fix and passes after it.
