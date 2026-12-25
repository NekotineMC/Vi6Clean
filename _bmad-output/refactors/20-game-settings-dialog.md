# 20. Move the settings dialog out of `Vi6Game`

- **Status:** Ready, small job
- **Scope:** older game code, Vi6Clean
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed

## Context

`src/main/java/fr/nekotine/vi6clean/game/Vi6Game.java` is the central class of the game: players, teams, map, phases. It also builds the dialog where a player chooses the map and the debug mode (`displayGameSettingsDialog`, line 391) and listens for its button (376). `_bmad-output/refactoring-tasks.md`, task 6, saw the same thing.

## What needs to change

- The dialog and its listener move to their own class, which calls `setMapName` and `setDebug`.
- While there, check what happens if a player confirms the dialog during a match: `setMapName` teleports everyone. That is a question to answer, not a known bug.

## Why

`Vi6Game` is resolved from more places than any other Vi6 class. It should hold the game, not its menus.

## How to check it

By hand on the dev server: open the dialog, change the map, change the debug mode, cancel.
