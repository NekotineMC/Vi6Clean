---
title: 'Story 7.19: Bots take deeper drops where fall damage is off'
type: 'feature'
created: '2026-12-23'
status: 'in-progress'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: 'bdbcfb90b17df0c9a3904b3ec95027804fdf46f9'
baseline_commit_nekotinecore: 'f8829329c4065ae283780e1edcb86770889896ab'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** The search never drops a body more than 3 blocks, the height that costs no health. Vi6 turns fall damage off in the map phase, so players jump down from anywhere while a bot walks round, or never gets in: the Prototype spawn's only ways in are roof hatches 5 to 6 blocks deep.

**Approach:** Where the world's `FALL_DAMAGE` rule is off, let a walked drop go deeper, priced by its measured ticks, and make the walker carry on from it. Where the rule is on, nothing changes.

## Boundaries & Constraints

**Always:**
- The bound is read from the world when the search takes its snapshot; with fall damage on it stays 3.
- Only walked drops get deeper, straight and diagonal. A jump still lands at most 3 lower.
- A drop's ticks are measured on a server, not computed.
- Real inputs only. Long searches stay within `DEFAULT_NODE_BUDGET`.

**Never:**
- Falls onto a ladder's rungs (deferred work, Story 7.14); routes round a landing the bot cannot leave.
- A change to health, or to what a bot does where falls hurt.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Deep drop, damage off | A 6-block edge on the way | Taken when faster; lands, carries on, no STUCK, no refusal |
| Deep drop, damage on | Same course | Not offered; walks round, or a partial path |
| Drop of 1 to 3 | Either rule | Same path and cost as today |
| Gap jump, landing 4 lower | Damage off | Not offered |
| Deep drop into water | Surface cell below | Taken like a dry one, swims on |
| Search from a body in mid-fall | Floor further than 3 below, damage off | Starts on the floor it falls to |
| Prototype spawn | Hatch, 5 to 6 blocks | In by FabLab's or its own hatch, unhurt, walks on to its goal |

</frozen-after-approval>

## Code Map

- `NekotineCore/core/.../navigation/astar/AStarSearch.java`: `MAX_DROP` 3 and `DROP_TICKS` {13, 15, 17}, indexed by the drop; the straight drop in `expand`, `diagonalDrop`, `settle` (start and goal), and `landing` for jumps, which must keep 3.
- `AStarPathFinder.find`: takes the snapshot on the main thread, 16 blocks under the lower of start and goal (`DEFAULT_MARGIN`); passes everything to `AStarSearch.search`.
- `PathWalker`: `offPath` reads only a grounded body, and `OFF_PATH_DISTANCE` (4) is "one past the deepest drop a path plans".
- `Vi6PhaseInMap`: sets `FALL_DAMAGE` false.
- Measured in Story 7.22 with a cap of 6: Prototype 91 areas at `WALK`, 94 at `FASTEST`; worst search 18 891 nodes; 204 of 206 Camion paths change; no area lost.

## Tasks & Acceptance

**Backlog hits** (`deferred-work.md` and open `action_items`, for "7.19"): the Prototype and Camion entries, both closed by Story 7.22 after this one. No open `action_items` hit.

**Execution:**
- [ ] `ParkourReachIT` -- measure walked drops of 1 to 16 blocks with the real walker, straight and diagonal, onto floors and water -- ticks for the search, and what the walker does
- [ ] `AStarSearch`, `AStarPathFinder`, `AStarSearchTest` -- the bound from the world, the price, the matrix rows
- [ ] `PathWalker`, `PathWalkerTest` -- only if the measurement shows it fails a deep drop
- [ ] `PathFinderIT`, `PathWalkerIT` -- courses with fall damage on and off
- [ ] `Vi6SpawnEntranceIT` -- Prototype walks on to its goal; accepts FabLab

**Acceptance Criteria:**
- Given the Prototype spawn, when infiltration starts, then the thief drops through a hatch, is inside, lands unhurt and reaches its goal with no STUCK and no `PlayerFailMoveEvent`, 3 runs in a row.
- Given long searches on Solar Industries, when deeper drops are allowed, then `Vi6NodeBudgetIT` stays green.
- Given both full integration suites, when they run 3 times in a row, then every run is green.

## Implementation Notes

- The bound with fall damage off is 16 blocks, the depth the snapshot is sure to hold under a path. A choice of the implementation: no fall on a Vi6 map is known to need more.
- Built on the Story 7.22 branch, whose test proves it; both stories go to `bot` in the same pull requests.

## Spec Change Log

## Review Triage Log

## Verification

**Commands:**
- `./gradlew build` in both repositories -- expected: green after each merge
- both full integration suites -- expected: green once after each NekotineCore change, 3 runs in a row at the end
