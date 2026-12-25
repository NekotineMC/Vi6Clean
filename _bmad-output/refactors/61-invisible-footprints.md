# 61. The footprints of an invisible thief almost never appear

- **Status:** Ready. Bug
- **Scope:** older game code, Vi6Clean
- **Effort:** very small. **Risk:** low in the code, **high for the balance**
- **Depends on:** nothing
- **Evidence:** confirmed by reading. The distance is the reviewer's estimate

## Context

`src/main/java/fr/nekotine/vi6clean/status/flag/InvisibilityStatusFlag.java`, lines 134 to 137, decides when an invisible player leaves a footprint. Two mistakes:

- The step distance is read from `particleCount()`, which is 3. The setting made for it, `stepDistance` (0.5, in `src/main/java/fr/nekotine/vi6clean/configuration/mechanic/InvisibilityConfig.java`), is read nowhere.
- It adds up *squared* distances. Small steps squared are tiny, so the sum depends on speed and grows far too slowly.

A walking thief leaves about one footprint every 42 blocks. The Dephaser, which lasts 2 seconds, almost never shows one.

## What needs to change

- Add real distances and compare them with `stepDistance()`.
- Rename the counter in `PlayerWrapper`: it is no longer squared.

## Watch out

This makes Dephaser and Bush clearly weaker than players know them. Tell the person who balances the game, and choose the distance again with them.

## Why

A rule of the game that was written, configured and described does not work.

## How to check it

A test walks an invisible thief over 10 blocks, slowly then fast, and counts the same number of footprints.
