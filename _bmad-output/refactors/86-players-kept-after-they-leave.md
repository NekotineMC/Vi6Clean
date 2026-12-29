# 86. Players are kept in memory after they leave

- **Status:** Ready. Same family as [40](40-glow-module-forgets-nobody.md)
- **Scope:** older code, NekotineCore `core`
- **Effort:** very small. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

- `NekotineCore/core/src/main/java/fr/nekotine/core/state/PlayerSnapshotState.java` (14 to 21) reads a player's snapshot when he leaves and does not remove it. Vi6Clean creates this object once, for as long as the game runs. Everyone who ever left stays in memory with a copy of his inventory.
- `NekotineCore/core/src/main/java/fr/nekotine/core/bowcharge/BowCharge.java` (54) and `NekotineCore/core/src/main/java/fr/nekotine/core/itemcharge/ItemCharge.java` (62): a charge that was created and never started never ends, so it keeps its player.

## What needs to change

- Remove the entry while restoring it.
- Drop a player's charges when he quits.
- Look for the same thing in every `Map<Player, ...>` of Core. Keying by the player's id is safer than by the object.

## Why

Memory grows with every visitor, on servers meant to stay up.

## How to check it

A test joins and leaves, then checks that the maps are empty.
