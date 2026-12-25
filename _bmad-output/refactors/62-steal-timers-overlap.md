# 62. Steal timers overlap, so a thief may steal too early

- **Status:** Ready. Bug
- **Scope:** older game code, Vi6Clean
- **Effort:** very small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

Each theft starts the "wait before stealing" timer again for **every** thief (`src/main/java/fr/nekotine/vi6clean/wrapper/InfiltrationPhasePlayerWrapper.java`, 35 to 41). The new timer replaces the old one without cancelling it (`src/main/java/fr/nekotine/vi6clean/wrapper/InMapPhasePlayerWrapper.java`, 203 to 216). The old one still fires.

Example with the 30-second delay: a theft at 0:00 starts a timer for everybody. A second theft at 0:20 should make them wait until 0:50. The first timer fires at 0:30 and allows stealing 20 seconds early.

The timer before escaping (188) is written the same way. Thieves who already left get the messages too. At the end of a round, `tearDown` (144) plays the "you can escape" sound to every guard.

## What needs to change

- Cancel the previous timer before starting a new one, for both.
- Skip thieves who are not inside.
- Teardown puts the barriers away without the sound.

## Why

The delay is a rule of the game, and it can be beaten by accident.

## How to check it

A test with two thefts 20 seconds apart checks when stealing is allowed again.
