# 91. Two modules fail on the current Minecraft version

- **Status:** Ready. Bugs waiting for a project that uses them
- **Scope:** older code, NekotineCore `core`
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading. The packet and block counts were checked by the reviewer against this version

## Context

- **`NekotineCore/core/src/main/java/fr/nekotine/core/visibility/EntityVisibilityModule.java`** hides an entity from a player with raw packets. The packet for hiding has no such field any more, and the one for showing was removed in Minecraft 1.19 (51, 54, 74). Both fail before the request is taken off the list, so one call to `hideFrom` logs an error on every tick, forever, and hides nothing.
- **`NekotineCore/core/src/main/java/fr/nekotine/core/tag/CustomMaterialTags.java`** demands exactly 13 buttons and 3 chests (17, 26). The game now has more. The class cannot be loaded at all.

NekotineCore's README marks the first one as done.

## What needs to change

- Keep the public methods of the visibility module and call Paper's `hideEntity` and `showEntity`.
- Remove the fixed sizes from the tags.
- In the README, say which modules were tested on the current version.

## Why

A project that relies on the README would find out in production.

## How to check it

One integration test in `bots-test-host` for each. The bots make good spectators for the first.
