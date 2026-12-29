# 85. Snapshots that do not give everything back

- **Status:** Ready. Bug that affects the game today
- **Scope:** older code, NekotineCore `core`
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

A snapshot saves a player's state before a game and restores it after.

- **Level.** `NekotineCore/core/src/main/java/fr/nekotine/core/snapshot/PlayerStatusSnaphot.java` (56, 72) saves `totalExperience`, which changes neither the level nor the bar. Vi6Clean uses the level as a clock, so a player who came with level 30 leaves with 0.
- **Food.** `NekotineCore/core/src/main/java/fr/nekotine/core/snapshot/HungerableSnapshot.java` (17): `snapshot` saves nothing, so restoring it sets the food to 0.
- **Inventory.** `NekotineCore/core/src/main/java/fr/nekotine/core/snapshot/InventorySnapshot.java` (35): `deepSnapshot` fails on the first empty slot.

In most of these classes, `snapshot` and `deepSnapshot` do the same thing, which is how the last two stayed hidden.

## What needs to change

- Save and restore the level and the progress of the bar.
- Repair the two others.
- Then one method that always copies. The other stays as a deprecated name for it, because other projects may call it.
- Rename `PlayerStatusSnaphot` ("Snapshot"), with the old name kept for a while.

## Why

A player loses something of his own by playing a game.

## How to check it

A test gives a player a level, food, an inventory with holes and effects, plays, and compares everything.
