# 69. The Warner may watch the wrong artefact, and its eyes never turn

- **Status:** Ready. Bug
- **Scope:** older game code, Vi6Clean
- **Effort:** very small. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

`src/main/java/fr/nekotine/vi6clean/tool/personal/warner/WarnerHandler.java`:

- `nearestAvailableArtefact` (98 to 103) takes the *first* artefact within 8 blocks, not the nearest one.
- The eyes should turn around the artefact (149 to 159), but that code runs only while the tool has an owner. Placing the tool removes its owner (127), so they never move.

## What needs to change

- Take the artefact at the smallest distance.
- Move the rotation out of the check for an owner.

## Why

Where two artefacts are close, the guard protects one and believes he protects the other.

## How to check it

A test with two artefacts in range. The rotation, by eye.
