# 59. Any player can change team or stop the game in the middle of a round

- **Status:** Ready. Bug, and the easiest one to abuse
- **Scope:** older game code, Vi6Clean
- **Effort:** very small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

`src/main/java/fr/nekotine/vi6clean/Vi6Commands.java`, lines 35 to 49: `/game team` and `/game lobby` ask for no permission and do not look at the phase. The bot commands do ask for one.

- A dead thief who types `/game team guard` is back in adventure mode, alive.
- A guard who becomes a thief counts as inside and not allowed to leave, so the round usually waits for the 240-second timer.
- Anyone can type `/game lobby` and end the round for everybody.

## What needs to change

- `/game team` works only in the lobby and says so otherwise.
- `/game lobby` is for operators.
- `/game ready`, `entrance` and `prepready` check their phase already. Leave them.

## Why

One curious player can ruin a round without knowing it.

## How to check it

Tests: each command from a normal player and from an operator, in each phase. Existing tests and bots that use `/game team` in the lobby still pass.
