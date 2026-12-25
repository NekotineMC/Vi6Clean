# 88. Map files: edits can be lost, and broken files load as empty

- **Status:** Ready. Bug
- **Scope:** older code, NekotineCore `core`
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

- **Lost edits.** An edit reads the file at once and saves it later on another thread (`NekotineCore/core/src/main/java/fr/nekotine/core/map/command/MapCommandGenerator.java`, 112). Two edits in the same tick, from a script or command blocks, both start from the old file, and the last one wins.
- **Silent errors.** A mistake in the YAML is only logged, and the map loads as empty (`NekotineCore/core/src/main/java/fr/nekotine/core/map/MapModule.java`, 85). Vi6Clean then says "Le monde null... n'existe pas". The next edit may save the empty map over the file.
- **New server.** The `Maps` folder is not created if its parent does not exist yet (23), and listing the maps fails.

## What needs to change

- Read, change and save in one go on the main thread. The files are small.
- Load the file in the way that reports errors, and let the error reach the user.
- `mkdirs` instead of `mkdir`.
- While there: `NekotineCore/core/src/main/java/fr/nekotine/core/structure/StructureBuilder.java` (31) leaves an empty file on disk when its copy fails, and never tries again.

## Why

A map is hours of work, kept in one file.

## How to check it

Tests: two edits in one tick, a file with a mistake, and a first start with no folder.
