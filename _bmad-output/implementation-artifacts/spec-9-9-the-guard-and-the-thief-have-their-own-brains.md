---
title: 'The guard and the thief have their own brains'
type: 'refactor'
created: '2026-12-25'
status: 'in-progress'
context: []
---

## Intent

**Problem:** `ChaseBrain` holds a guard that chases and a thief that flees. They never run together, share few fields, and are explained in one Javadoc.

**Approach:** Item [13](../refactors/13-split-chase-brain.md). `GuardBrain` chases, `ThiefBrain` flees, each with its own fields, constants and Javadoc. `ChaseBrain` stays as the brain of the in-map phase: it owns the roaming brain, chooses by team on each tick and halts the side that stops.

**Non-goals:** any change of behaviour, `RoamingBrain` (Story 9.10), the yaw formula and the half width (Story 9.14).

## Settled

- No behaviour changes, down to the order of the calls on the walker, the controls and the random source. In a tick the side that stops is ended before the other acts, as today. Neither side changes when it stops for another reason than today.
- The guard's clock counts every tick of the brain, also those where the bot is no guard: a dropped thief is ignored for the same length of time as today.
- `halt` forgets the ignored thief; changing side does not.
- The exit spots both sides use (`inBoxSpots`, read once per map and only when first needed) have one source.
- `ChaseBrain` offers its two sides and its roaming brain; it does not repeat their accessors. Tests reach them through it. A test changes in how it reaches a value, never in what it expects.
- Comments that name a story in the files touched lose the name and keep the reason (item 53's rest).

## Tasks

- The split.
- A test of a bot that changes team between two rounds, both ways: the old side is halted (not fleeing; no target), and the new one works.
- A test that the guard gives up only after `LOSE_TICKS` in a row (`deferred-work.md`, 6.2): deleting the counter's reset must make it fail. Close the entry.

## Open work that names `ChaseBrain`

Non-goals, each a behaviour of its own: see the list in the implementation notes.
