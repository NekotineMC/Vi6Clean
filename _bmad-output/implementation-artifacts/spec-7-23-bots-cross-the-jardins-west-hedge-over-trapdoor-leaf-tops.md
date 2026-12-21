---
title: "Story 7.23: Bots cross the Jardin's west hedge over trapdoor leaf tops"
type: 'bugfix'
created: '2026-12-21'
status: 'in-progress'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: '5c7a222c7836fb8e1b9d2d14ddd35ab0a072acdd'
baseline_commit_nekotinecore: 'c5bde11dd19bad844b95c9e39f7d4b7e46f2b240'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
  - '{project-root}/_bmad-output/implementation-artifacts/spec-7-17-bots-swim.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A thief bot leaving the Jardin west over its hedge stalls on the moss carpet and is STUCK after about 40 ticks, so `RoamingBrain` gives up its first exit and `Vi6SwimIT`'s same-exit assertion fails. The reproduction (Implementation Notes, R1) traces this to the walker: `PathWalker.aimLeaves` aims a leaf point at the middle of its plate's band without regard to the block beside it, so the body's box runs against the leaves block beside the plate (186 10 103). Collision stops it there, and since the rise (1.0625) is within its step height (1.1), vanilla's step-up lifts it onto the carpet. Up there it never counts the point as reached.

**Approach:** Write the `bots-test-host` course IT first, while it still fails. Then the walker clips a leaf point's band against the neighbouring columns' collision at the body's level, the way `aimPosts` narrows a band past a post, so the body stands on the plate in the room that is really there. `Vi6SwimIT`'s same-exit assertion is the real-map finish line.

**Decisions (human, 2026-12-21):**
- Reproduce first on NekotineCore `bot` without 7.17, with the real `PathWalker` on the real hedge at WALK and FASTEST. Done: a Story 7.16 gap, identical on both bases (R1).
- Story branches `feat/bots-7-23-hedge` in both repos are cut from the 7.17 story-branch tips (7.17 also changed `AStarSearch`/`PathWalker`, and the finish line is 7.17's `Vi6SwimIT`).
- OpenCode packages, default model, one concern each; Claude runs the full IT suites; scope added mid-story becomes a new story through correct-course.

## Boundaries & Constraints

**Always:**
- `core` uses the Paper API only. Real inputs only (NFR1). Measure in ticks (NFR10).
- The band is clipped from block collision shapes already read (`LineBlocks`/`Clearance`, `BlockModel` constants); no new magic numbers. A neighbour flush with the plate top, or a step that leaves `level()` unchanged (a carpet alone), does not clip.
- Story 7.4-7.17 behaviour and tests stay: `Vi6ParkourIT` Jardin hops, the leaf-plate rows of `PathWalkerIT`, `SwimReachIT`.
- New ITs green 3 runs in a row.

**Never:**
- No `AStarSearch` change unless a package proves the walker cannot hold a clipped band; that would go to the human first.
- No change to `reached`/`arrived` tolerances.
- No Vi6 brain change.
- Non-goals from the start-of-story grep: the Story 7.2 Jardin pond entry and the T25 entry (7.17's C1 closes them); the 7.14 Hangar-shaft descent and climbing-coverage entries; the closed 7.8 edge-cell and 7.10 climbing/parkour entries.
- A leaf cell whose band clips to nothing (the search offering a stand no body can hold) is not built here; it becomes a deferred-work entry.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Hedge course | Real `PathWalker`, the Jardin hedge rebuilt in `bots-test-host` | ARRIVED at WALK and FASTEST, no STUCK, no `PlayerFailMoveEvent`, health unchanged |
| Plate beside a full block a level higher | Leaf point, neighbour leaves+carpet | Aim inside the clipped band (187.3..187.4375 on the map); the body stands at the point's level |
| Plate beside air or a flush floor | Existing leaf rows | Aim unchanged |
| Jardin on the real map | `Vi6SwimIT` | Leaves through the first path's exit |

</frozen-after-approval>

## Code Map

Core sources under `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/`.

- `PathWalker.java`:
  - `aimLeaves` :2388-2413 builds the band (plate footprint ± `BODY_HALF_WIDTH` ∓ `FLOOR_OVERLAP`) on the plate's thin axis. This is the fix site.
  - `aimPosts` (after it) intersects or replaces the band. Keep that order and the intersection rule.
  - `writeAims`, `seamTakeOffs` :2435 read the band. A clipped band must still seam a hop off the plate correctly (the 185,11,102 PARKOUR take-off at FASTEST).
  - `reached` :2850 (level must equal the point's y; column must match when unaimed), `level()` :2791, `drive`. Read these; don't change them.
- `astar/BlockModel.java`: `postGap` :586 is the band-from-footprint precedent. `BODY_HALF_WIDTH` 0.3, `FLOOR_OVERLAP` 0.05. Moss carpet reads `Kind.OPEN` (:310).
- `astar/AStarSearch.java`: `standable` :2717 and `holds` :2782 accept the plate top. Unchanged.
- Tests:
  - `core/src/test/.../PathWalkerTest.java` for the aim unit rows.
  - `bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/PathWalkerIT.java`: `Walk` :147. The leaf-plate rows start at :3490 and :3730-3860.
- Vi6: `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6SwimIT.java`, unchanged. Its same-exit assertion is the finish line.

## Tasks & Acceptance

**Execution.** One OpenCode session per item, default model, in a fresh worktree cut from the story-branch tip with `bots-test-host/test-bundle` copied in. Scratch files go under the worktree's `build/`. After each package: merge, `:core:test`, then a short review by Claude plus one reviewer, logged below.

- [ ] I1 `PathWalkerIT` -- the hedge course. Build the Jardin's blocks 1:1 at an offset:
  - an open east-facing bottom trapdoor over a 1-deep pit;
  - full azalea leaves one cell west, with a moss carpet on top;
  - a west-facing top-half open trapdoor (over its bottom-half twin) one cell further west and one cell north;
  - a floor 2 below beyond it.

  Start on the floor south of the first trapdoor. Rows at WALK and FASTEST assert ARRIVED, no STUCK, no `PlayerFailMoveEvent` and health unchanged, and log the path. Commit them red, with the failing tick recorded -- the test comes before the fix.
- [ ] W1 `PathWalker` + `PathWalkerTest` -- `aimLeaves` clips the band against the neighbour columns along the plate's thin axis. A neighbour's collision that rises into the body's box above the point's level (a top that would change `level()`) or at head height bounds the band. Javadoc updated. Unit rows: the hedge plate (band 187.3..187.4375), a plate beside air, a plate beside a carpet-only neighbour, and a plate beside a flush full block.
- [ ] V1 Vi6 -- no code change. `Vi6SwimIT` runs green with the same-exit assertion, after the gitlink bump.

**Acceptance Criteria:**
- Given the probe path (187,9,104 → 187,10,103 → 186,11,103 → 185,11,102 → 184,9,102), when the real walker follows it at WALK and FASTEST, then it arrives with no STUCK and no refusal.
- Given I1's rows and `Vi6SwimIT`, when each suite runs 3 times in a row, then all are green each time.
- Given NekotineCore `build` and `integrationTest`, and Vi6 `gradlew`, `build` and `integrationTest`, then all are green.

## Implementation Notes

**R1 (reproduction, Claude), 2026-12-21.**
- Setup: a scratch Vi6 probe IT (`Vi6HedgeProbeIT`, not committed) using the real `AStarPathFinder` and `PathWalker` on the IT map under the thieves' leaving rule, with a bot of step height 1.1. It was run once on NekotineCore `bot` `3b07219` and once on the 7.17 tip `c5bde11`. Both runs match tick for tick.
- Search: from 187 9 104 to 184 9 102 the path is `START 187,9,104 → STEP_UP 187,10,103 → STEP_UP 186,11,103 → WALK (PARKOUR at FASTEST) 185,11,102 → DROP 184,9,102`.
- Blocks:
  - 187 9 103 is `spruce_trapdoor[facing=east,half=bottom,open=true]`: a plate at x 187.0..187.1875, top y 10, over the pond.
  - 186 10 103 is `flowering_azalea_leaves` (full) with `moss_carpet` at 186 11 103 (top 11.0625). The carpet row runs 186 11 102..105.
  - 185 10 102 is `spruce_trapdoor[facing=west,half=top,open=true]` (x 185.8125..186, top 11.0), and 185 9 102 is its bottom-half twin.
  - The 187 10..11 103 cells are air.
- Trace at WALK, keys F:
  - Ticks 3-4: the body stands at y 10.0 at x 187.41 → 187.34, on the plate and clear of the leaves.
  - Tick 5: the move would carry the box's west edge from 187.038 to 186.964, into the leaves at 186 10 103 (x 186..187, y 10..11). Collision blocks it, and step-up resolves it: the body ends at x 187.26, y 11.0625, on the carpet, its box hanging 0.036 over column 186. It never enters the leaves.
  - From tick 8 it circles the aim x ≈ 187.09 (z 103.32..103.57), with yaw flipping 157.9 ↔ −22.1.
  - Tick 44: STUCK. `PlayerFailMoveEvent`: none.
- FASTEST (keys F+sprint): the same, lifted at tick 4 and STUCK at tick 43.
- Cause:
  - `aimLeaves`'s band for 187,10,103 is x 186.75..187.4375, with its middle at 187.09. A body aimed there would have its box at x 186.79..187.39, overlapping the leaves, which collision forbids at y 10, so step-up (1.1 ≥ 1.0625) lifts it onto the carpet as soon as its box reaches x 187.
  - `reached` then fails on level for point 1 (11 vs 10) and on column for point 2 (blockX 187 vs 186).
  - The clear band at the point's level is x 187.3..187.4375, and the body stood in it at ticks 3-4. The search's offer is takeable, so the walker is at fault.
- Verdict: a Story 7.16 gap, not a 7.17 regression.

## Spec Change Log

## Review Triage Log

## Verification

**Commands:**
- `gradlew :core:test` (NekotineCore) -- green after each merge.
- `gradlew :bots-test-host:integrationTest` and Vi6 `gradlew integrationTest`, run by Claude -- once per batch, then 3 runs in a row at the end, with `Vi6SwimIT` fully green.
