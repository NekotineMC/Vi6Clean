# 34. Remove what nobody uses

- **Status:** Ready, small job. Narrowed after the library decision
- **Scope:** older code
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed for Vi6Clean. Open for NekotineCore

## Context

**In Vi6Clean**, nothing uses these classes:

- `src/main/java/fr/nekotine/vi6clean/tool/teamwide/GuardScanner.java`
- `src/main/java/fr/nekotine/vi6clean/tool/PlayerSellToolEvent.java`
- `src/main/java/fr/nekotine/vi6clean/map/artefact/BlockArtefactVisual.java` and `src/main/java/fr/nekotine/vi6clean/map/artefact/EntityArtefactVisual.java`, and so their interface `ArtefactVisual`. They can be created by name from a map file. No map in the local test server does it. Check the production maps too.

More dead code, found by the second review:

- **Voice chat:** `src/main/java/fr/nekotine/vi6clean/voicechat/Vi6VoiceChatPlugin.java`, its callers, which are commented out in `Vi6Main` and `Vi6PhasePreparation`, and the listener in `Vi6Game` for a talkie-walkie that nobody receives. Ask first whether it will come back.
- **A menu nobody sees:** `src/main/java/fr/nekotine/vi6clean/wrapper/LobbyPhasePlayerWrapper.java` (45 to 86) builds one for each player. `displayMenu` opens a dialog instead, so the menu can go.
- **Never given:** `DarkenedStatusFlag`, `SilentInvisibilityStatusEffectType`, and the class `Room` in `src/main/java/fr/nekotine/vi6clean/constant/`.
- **Misleading names:** `HotPotato.owner` and `TrapWire.owner` hide `Tool.owner` and mean something else. Call them `previousOwner` and `placedBy`.

`docker/` holds 77 files, about 76 MB, of a server from an older Minecraft version. `AGENTS.md` already warns against using it.

**In NekotineCore**, Vi6Clean does not use `damage`, `charge`, `bowcharge`, `itemcharge`, `projectile`, `visibility`, `structure` and `tag`. **That is not a reason to remove them.** Core is a library, and other projects next to this one (`MobaKotlinWorkspace`, `Prelude`) import several of them.

## What needs to change

- Delete the unused Vi6Clean classes.
- Delete `docker/`, after someone confirms that nothing in it is worth keeping. Git keeps the history.
- Leave NekotineCore's packages. In its README, mark the ones with no tests and no known user, so that a newcomer knows what is proven.

## Why

Dead code is read, searched and refactored like the rest.

## How to check it

`gradlew build`, and one game on the dev server with a production map.
