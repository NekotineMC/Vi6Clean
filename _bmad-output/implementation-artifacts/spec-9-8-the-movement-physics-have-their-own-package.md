---
title: 'The movement physics have their own package'
type: 'refactor'
created: '2026-12-27'
status: 'in-progress'
context: []
---

## Intent

**Problem:** `navigation` and `navigation.astar` import each other. `BlockModel`, `ParkourReach` and `SwimReach` say what a block is to a body and what a body can do: nothing in them is about A*.

**Approach:** item [07](../refactors/07-physics-package.md). They move to `fr.nekotine.core.navigation.physics`.

## Settled

- Nothing in `navigation` imports `navigation.astar`, tests aside. `AStarSearch` no longer imports `PathWalker` for a number: what both need (`SPRINT_JUMP_REACH`) lives with the physics.
- A member becomes public only if another package calls it, and then has a Javadoc that says what it answers. The list is here, for the adopter guide.
- The move is one commit in which files only move and imports change. What becomes public, and comments that name a story (the rest of item 53), come in commits of their own.
- `BlockModelTest` moves with its class.
- Vi6Clean's imports, the adopter guide, `NekotineCore/README.md` and `AGENTS.md` follow where they name the old package.
- No behaviour changes: no number changes.

## For Story 8.2

API change: the package of the three classes, and what became public.
