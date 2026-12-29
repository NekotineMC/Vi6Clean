# 21. Small leftovers in the phases

- **Status:** Ready, small job
- **Scope:** older game code, Vi6Clean
- **Effort:** very small. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed

## Context and what needs to change

| Where | Leftover | Change |
|---|---|---|
| `src/main/java/fr/nekotine/vi6clean/game/phase/Vi6PhasePreparation.java`, lines 216 to 219 | Runes are sorted by price, then shuffled | Remove the sort |
| `src/main/java/fr/nekotine/vi6clean/game/phase/Vi6PhaseInMap.java`, lines 168 and 181 | `IMMEDIATE_RESPAWN` is set twice | Remove one |
| `src/main/java/fr/nekotine/vi6clean/game/phase/Vi6PhaseInMap.java`, line 288 | An `else` with nothing in it | Remove it |
| `src/main/java/fr/nekotine/vi6clean/game/phase/Vi6PhaseInfiltration.java`, line 172 | `setIngameScannerDelay()` is empty, and `InMapPhasePlayerWrapper` calls it | Remove both |

`setIngameScannerDelay` looks like the rest of a feature: scanning more often once a thief is inside. Ask before deleting it if that is still wanted.

## Why

Each one makes a reader stop and look for a meaning that is not there.

## How to check it

`gradlew build`.
