# 84. Players get the wrong base attributes

- **Status:** Ready. Bug that affects the game today
- **Scope:** older code, NekotineCore `core`, and Vi6Clean
- **Effort:** small. **Risk:** low in the code, **medium for the balance**
- **Depends on:** nothing
- **Evidence:** confirmed by reading. The values were read by the reviewer in Paper

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/util/EntityUtil.java`, `defaultAllAttributes` (174) resets each attribute to the default of the *attribute*, not of the *kind of entity*. `src/main/java/fr/nekotine/vi6clean/game/phase/Vi6PhaseGlobal.java` calls it for every player who joins.

A player's base attack damage becomes 2 instead of 1, and the waypoint ranges become 0. A mob is worse off: an iron golem would have 20 health.

Movement speed already has a special case, which shows that somebody met the problem once.

## What needs to change

- Read the values from the entity type (`EntityType.getDefaultAttributes()`) and drop the special case.
- Vi6Clean relies on the waypoint range being 0 (`src/main/java/fr/nekotine/vi6clean/game/phase/Vi6PhaseInMap.java`, 419). It must then set that itself.

## Watch out

Players lose one point of damage per hit. Tell the person who balances the game, or set the guards' weapons to match.

## Why

A method that promises default values gives others.

## How to check it

A test compares a reset player with a player who just joined an empty server.
