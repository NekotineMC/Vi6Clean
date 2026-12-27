# 23. Delayed tasks must end with the round

- **Status:** Ready
- **Scope:** older game code, Vi6Clean, maybe with help from NekotineCore
- **Effort:** medium. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed that they are not cancelled. The effects are suspected

## Context

Tools start delayed tasks and keep no hold on them, so nothing stops them when the round ends:

- `src/main/java/fr/nekotine/vi6clean/tool/personal/deadringer/DeadRingerHandler.java` (94, 104): makes the player vulnerable again, and later lets them leave the map
- `src/main/java/fr/nekotine/vi6clean/tool/personal/delimiter/DelimiterHandler.java` (268): removes the cage
- `src/main/java/fr/nekotine/vi6clean/tool/personal/scanner/ScannerHandler.java` (123, 149): removes the scan
- `src/main/java/fr/nekotine/vi6clean/tool/personal/sculk_sensor/SculkSensorHandler.java` (138): resends a vibration

The Dead Ringer's second task calls `setCanLeaveMap` on the wrapper of a round that may be over. That method then asks for the in-map phase, which may not exist any more.

Phases already do it well: `Vi6PhaseInfiltration` keeps its tasks and cancels them.

## What needs to change

- `ToolHandler` offers a way to run something later. It remembers the tasks and cancels them in `stopHandling`.
- Tasks that must not be lost, such as making a player vulnerable again, run at once when they are cancelled.

## Why

A task from the last round acting on a player of the next one is rare, hard to reproduce and confusing.

## How to check it

An integration test uses each of these tools, ends the round before the delay, and checks that nothing runs late and no player stays invulnerable.
