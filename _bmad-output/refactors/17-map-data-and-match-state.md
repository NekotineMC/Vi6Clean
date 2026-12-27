# 17. Separate a map's settings from the state of a match

- **Status:** Ready after 15
- **Scope:** older game code, Vi6Clean
- **Effort:** large. **Risk:** medium
- **Depends on:** [15](15-artefact-status.md)
- **Evidence:** confirmed

## Context

`src/main/java/fr/nekotine/vi6clean/map/artefact/Artefact.java` and `src/main/java/fr/nekotine/vi6clean/map/koth/Koth.java` are two things at once:

- **what is saved in the map's file:** name, box, position;
- **what happens during a match:** players inside, capture progress, owner, spawned displays and armour stands.

`Koth` has 3 saved fields and 11 that belong to the match. The match works because the map is loaded again from its file for each game.

## What needs to change

- The saved classes hold only what is in the file.
- When a match starts, each one gives birth to a match object that holds the players, the progress and the entities, and that knows how to clean up.
- The match objects belong to the phase, not to the map.

## Why

- Nothing left over from one match can reach the next, even if maps are cached later.
- The map commands and the match no longer edit the same object.

## How to check it

Two games in a row on the same map behave the same (`Vi6PhaseMachineBotIT`). A map saved after a game has the same file as before.
