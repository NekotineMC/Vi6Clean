---
title: 'The path carries the geometry of its moves'
type: 'refactor'
created: '2026-12-25'
status: 'in-progress'
context: []
---

## Intent

**Problem:** the search finds the pillar a hop swings round, its ceiling, its take-off plate and the room beside its landing's posts. The path carries almost none of it, so `PathWalker.readTrack` works the rest out again from the blocks, in another way, and the two can disagree.

**Approach:** items [01](../refactors/01-path-carries-move-geometry.md), [76](../refactors/76-pin-the-hop-records.md) and [49](../refactors/49-walker-tests-with-real-moves.md). In two parts:

1. **Pin, carry, compare.** The walker does not change. It ends with the list of differences.
2. **Switch and delete.** Only once every difference is settled with evidence, and the human has agreed to the new sentence of AD-6.

**Non-goals:** new moves or fixes to moves, the shape of `Track` (Story 9.5), the shape of `AStarSearch` (Story 8.5), removing a jump type, plain paths (Story 9.6).

## Waits for the human

- **AD-6.** Proposed sentence, after the one on hints: "A hint may carry the geometry of its move (for a hop: its reach, its apex, its take-off, the band it lands in, the pillar it swings round). A walker that has it does not work it out again. A path that names a parkour hop gives its geometry."
- **A `PARKOUR` point without a description is refused.** Suggested: with `IllegalStateException`, since `PathWalker.tick` catches `IllegalArgumentException` when it adopts a searched path and ends STUCK without a word.

Neither is written into the architecture or built in part 1.

## Settled

- `Hop`, a public immutable record in `fr.nekotine.core.navigation`: `charged`, `apex`, `takeOff` (the plate's code), and, or null, `band` (its axis and two ends, in world coordinates) and `pillar` (its column and the open column beside it).
- `HintedPathResult.getHop(index)` gives it, or null where the point is no parkour hop or nothing is known. The three `parkour*` methods stay until part 2.
- The search keeps small numbers per node beside `hopPlate` and builds each `Hop` with the result, for the nodes of the path only. `relax` and `recordHop` create no object. No answer of the search changes.
- What is no fact about the hop stays in the walker: the band handed on to the point after the landing, the ceilings `runUp` reads along the real stride, the seam worked out from the plate.

## Tasks of part 1

1. **Pin** (item 76): exact charge round a pillar, exact charge beside a post, exact apex under a ceiling; a helper that gives a searched path as a `HintedPathResult`, walked in `PathWalkerHopTest` without a server.
2. **Carry:** the type, the search fills it in, unit tests of each part in `AStarSearchHopTest`.
3. **Compare:** a throwaway harness, not committed, over every path of the full route sweep (all 45,320 pairs, not only the walked ones) and over the hop courses of `bots-test-host` or an equal set of made worlds, since one map lacks many hops. For each hop: the search's pillar, band and apex against the walker's `neos`, bands, `unflyable` and `capped`, and the take-off against the walker's plate. Count what agrees, list every kind of difference with one place to look at.
4. **Same answers:** the search's answers for the 45,320 pairs, before and after, byte for byte.

## Differences expected, from reading

| | The search | The walker |
|---|---|---|
| Pillar | only on the take-off's row (`(bit & 3) == 0`), full at the feet and the head, never `BLOCKED`, both levels allowed | in the row or the file, on the line to the landing's aim, `BLOCKED` or full at the feet only, with the column beside it open |
| Ceiling | the lowest cap, in blocks; high enough counts as none | any block over the head of any column; read only without a charge |
| Band | `postGap`, on the snapshot | `besidePosts`, on live blocks |

## Open work

List the entries of `deferred-work.md` that name `PathWalker`, `AStarSearch` or `HintedPathResult`, each a task or a non-goal.
