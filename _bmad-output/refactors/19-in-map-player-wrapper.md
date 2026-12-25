# 19. `InMapPhasePlayerWrapper` mixes rules, timers and display

- **Status:** Ready
- **Scope:** older game code, Vi6Clean
- **Effort:** medium. **Risk:** medium
- **Depends on:** easier after [15](15-artefact-status.md) and [23](23-tasks-that-outlive-the-round.md)
- **Evidence:** confirmed

## Context

`src/main/java/fr/nekotine/vi6clean/wrapper/InMapPhasePlayerWrapper.java` has 402 lines and 23 public methods. For one player it holds the rules (may leave, may steal, inside or not), two timers, two action bars with six parts, barrier blocks shown at the exits, player attributes, and the chat messages for entering, leaving and dying. `thiefLeaveMap` repeats nearly the same message for each way to leave.

## What needs to change

- The wrapper keeps the player's state and its rules.
- The action bars become one object that is told what changed.
- `thiefLeaveMap` handles the artefacts and the end of the round once. Only the text differs.
- The 3-second death delay becomes a named constant or a setting.

## Why

Bots and tools use the rules in this class. They should not pull in its action bars.

## How to check it

`Vi6StealIT`, `Vi6FleeIT` and `Vi6PhaseMachineBotIT` are green with no expectation changed.
