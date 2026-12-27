# 13. Split `ChaseBrain` into a guard and a thief brain

- **Status:** Done 2026-12-25, Story 9.9
- **Scope:** bot branch, Vi6Clean
- **Effort:** medium. **Risk:** medium
- **Depends on:** nothing
- **Evidence:** confirmed

## Context

`src/main/java/fr/nekotine/vi6clean/bot/ChaseBrain.java` holds two behaviours that never run together. Its `tick` (line 240) first asks which team the bot is in:

- **a guard** chases, fights and searches: `melee`, `target`, `retreat`, `lastSeen`, `lostTicks`, `searching`, `walkedToSeen`, `unreachableTicks`, `ignored`, `ignoredUntil`;
- **a thief** flees: `fleeOrder`, `fleeIndex`, `fleeCanLeave`, `fleeStatus`, `clearTicks`.

They share the roaming brain and the list of exits. The name only says half of it. The Epic 6 and Epic 7 retrospectives noted the size and accepted it at the time.

## What needs to change

- One brain for the guard and one for the thief, each with its own fields and its own Javadoc.
- Something still has to choose by team on each tick, because teams swap between rounds. Keep it small, and make sure the brain that stops is halted, as `disengage` and `endFlee` do today.
- `Vi6Bots.chaseBrain()` and the bot commands keep working.

## Why

- A change to how guards fight cannot break how thieves flee.
- Each class can be read alone, and its long Javadoc splits in two.

## How to check it

`ChaseBrainTest`, `Vi6ChaseIT` and `Vi6FleeIT` are green with no expectation changed. Add one test of a bot that changes team between two rounds, if none exists.
