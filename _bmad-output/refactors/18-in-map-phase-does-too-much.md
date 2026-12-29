# 18. `Vi6PhaseInMap` does too much

- **Status:** Ready after 15
- **Scope:** older game code, Vi6Clean
- **Effort:** large. **Risk:** medium
- **Depends on:** [15](15-artefact-status.md)
- **Evidence:** confirmed

## Context

`src/main/java/fr/nekotine/vi6clean/game/phase/Vi6PhaseInMap.java` has 731 lines and handles: about 35 game rules, the KoTH draw, the weather, debug boxes, tools starting and stopping, two scoreboards, capture zones, map exits, and protections for item frames, vehicles and containers. `_bmad-output/refactoring-tasks.md`, task 3, saw the same thing.

## What needs to change

Move out the parts that are ideas of their own, and leave the phase as the list of what happens when a map starts and ends:

- the objectives display, once 15 has made it a pure display;
- the world's rules and protections, which never change during a match;
- the KoTH draw, with [27](27-koth-effects-listed-twice.md).

Follow the code style: extract a concept, not a method that is called once.

## Why

It is the class that most game changes touch, and unrelated changes conflict in it.

## How to check it

The integration suite is green with no expectation changed. No part that moved out needs the phase to be passed to it whole.
