# 63. The Majordom undoes the map's protections

- **Status:** Ready. Bug
- **Scope:** older game code, Vi6Clean
- **Effort:** very small. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

The Majordom opens and closes doors. `src/main/java/fr/nekotine/vi6clean/majordom/Majordom.java` ends with `evt.setCancelled(tryToggle(block))`. For a block that is not a door, `tryToggle` returns false, so the click is set to **not cancelled**.

`src/main/java/fr/nekotine/vi6clean/game/phase/Vi6PhaseInMap.java` (from line 611) cancels clicks on containers and respawn anchors. The Majordom is registered after it, so it runs after it and allows them again. In a round, right-clicking a chest opens it.

## What needs to change

Cancel the event only when a door was toggled. Never set it back to false.

Look for the same pattern elsewhere: `setCancelled` with a computed value.

## Why

The map's protections do not protect.

## How to check it

A test right-clicks a chest, a respawn anchor and a door during a round.
