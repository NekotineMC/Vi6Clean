# 83. `/map add` and `/map remove` do nothing

- **Status:** Ready. Bug that affects the project today
- **Scope:** older code, NekotineCore `core`
- **Effort:** small to medium. **Risk:** low
- **Depends on:** easier with [89](89-map-serializer-loses-data.md)
- **Evidence:** confirmed by reading

## Context

`NekotineCore/core/src/main/java/fr/nekotine/core/map/command/MapCommandGenerator.java`:

- **`add`** (136) prepares the work with `AsyncUtil.thenSync` and never runs it. The user reads "Ajout de la carte..." and nothing is saved.
- **`remove`** (154) treats the typed text as a `MapMetadata` and always fails. Its deletion (159) is not run either.

Repairing these two is not enough:

- `/map edit` on a new map fails, because it has no content yet (`NekotineCore/core/src/main/java/fr/nekotine/core/map/command/generator/DefaultMapElementCommandGenerator.java`, 78).
- A map with an empty list of elements cannot be saved.
- `NekotineCore/core/src/main/java/fr/nekotine/core/map/command/generator/DictionaryCommandGenerator.java` (56) looks for the *name of the argument* instead of the value typed, so suggestions inside nested lists fail.

## What needs to change

- Run the work.
- `remove` takes the same map argument as `edit`.
- `add` creates default content.
- Look up the typed value.

## Why

Adding a second map to the game means writing its files by hand today.

## How to check it

One integration test: add a map, edit it, load it, remove it.
