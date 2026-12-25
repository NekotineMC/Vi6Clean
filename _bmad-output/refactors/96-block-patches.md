# 96. Two ways to patch a block, two different results

- **Status:** Ready
- **Scope:** older code, NekotineCore `core`
- **Effort:** small to medium. **Risk:** medium: map barriers and artefacts use it
- **Depends on:** nothing
- **Evidence:** confirmed by reading, except the grouped packet, which is suspected

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/block/tempblock/TempBlockModule.java` changes real blocks and puts them back. `NekotineCore/core/src/main/java/fr/nekotine/core/block/fakeblock/FakeBlockModule.java` only shows a change to one player.

- **Two patches on one real block.** Removing the top one applies the lower one on top of what is there (38 to 55), not on the original block. If the lower one only changes a detail, the block keeps the type of the removed patch.
- **The fake one starts from the real block** and ignores the lower patches, so the same `BlockPatch` gives two results.
- **When the real block changes,** the fake module only rewrites its material (33 to 55). A fake open door goes back to closed.
- **Several blocks changed at once** come in another packet, which the module does not handle. A comment says so. The real blocks would then show, for example through the barriers at the exits.

## What needs to change

- Both modules: start from the original block and apply the remaining patches in order.
- Write the full state of the block, not only its material.
- After a grouped change, send the fake blocks again on the next tick.

## Why

A patch should mean the same thing wherever it is used.

## How to check it

Tests with two patches removed in both orders, a fake open door whose real block changes, and two neighbouring blocks changed in one tick.
