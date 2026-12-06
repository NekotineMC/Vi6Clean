---
title: 'Story 7.2: Diagonal step-ups and drops (octile paths)'
type: 'feature'
created: '2026-12-06'
status: 'done'
baseline_commit: 'e28c166aa268893d63de605f30d343375000e221'
nekotinecore_baseline_commit: 'ad95c1b01253a23c0e9279af56e0886443d66619'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** `AStarSearch` steps up and drops only on straight moves; diagonals stay on one level. A bot climbs a diagonal staircase or leaves a corner ledge in a zigzag, and a diagonal staircase of isolated blocks has no path at all.

**Approach:** Let A* step up one block or drop up to `MAX_DROP` blocks on a diagonal, with a strict corner rule: both side columns clear (open, no door) for feet and head at every level the body passes through, neither end a door, and the rule asked about every side and edge block the feet pass through. The walker already infers step and drop from geometry; it changes only if the ITs show it cannot follow a diagonal step or drop.

## Boundaries & Constraints

**Always:** Same-level moves, straight steps and straight drops keep their rules and costs. A diagonal step-up costs `DIAGONAL_COST + (STEP_UP_COST - WALK_COST)`; a diagonal drop costs `DIAGONAL_COST + drop * DROP_COST_PER_BLOCK`. Hints are `STEP_UP` and `DROP`, as for straight moves. The octile heuristic stays admissible. Fixed neighbour order, deterministic paths. `core` stays Paper-API only.

**Never:** No gap jumps (7.4), any-angle smoothing (7.5), collision shapes (7.8), sneak (7.9). No diagonal into, out of, or through a door. No change to `PathRule`'s signature or to callers.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Diagonal step-up | Target standable at y+1; source head-above (y+2) open; both sides open at y, y+1, y+2; target feet and head open | `STEP_UP` move, cost √2 + 1 |
| Diagonal drop | Target column open from landing y-d to y+1, solid floor at y-d-1, d ≤ 3; both sides open at y-d .. y+1 | `DROP` move, cost √2 + 0.5·d |
| Side not clear | A side cell at any of those levels is solid, blocked or a door | No diagonal move; the path goes around or straight |
| End is a door | Source feet or target feet/head is a door | No diagonal move |
| Rule | Rule refuses a side at any feet level passed (step-up: y, y+1; drop: y-d .. y), the target edge or a fall level | No diagonal move |
| Same level standable | Target standable at y | Existing diagonal walk rule only; no step-up/drop considered |

</frozen-after-approval>

## Code Map

- `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/astar/AStarSearch.java` -- `expand()`: straight loop (i 0..3) does walk / step-up / drop; diagonal loop (i 4..7) only same-level walks via `standable`, `clear` (OPEN feet+head), `allowed`. Reuse `standable`, `allowed`, `fallAllowed`, `relax`, the drop-scan pattern. Class Javadoc "Walking model" describes the moves and what the rule is asked about.
- `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/PathRule.java` (line ~14), `PathMove.java` (`STEP_UP`/`DROP` Javadoc), `astar/AStarPathFinder.java` (line ~32), `NekotineCore/README.md` line 94 (French, "Déplacements") -- describe diagonal steps and drops.
- `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/PathWalker.java` -- `drive()` jumps when the next point is higher, on ground, within `STEP_REACH` (1.2) horizontally of its centre; a diagonal start is 1.41 away, so it walks ~0.2 then jumps. `reached()` waits for landing on drops. Expected to work unchanged.
- `NekotineCore/core/src/test/java/fr/nekotine/core/navigation/astar/AStarSearchTest.java` -- `Grid` (`solid`, `set`), `search`, `points`, `assertAdjacent`; existing `noDiagonalPastACorner`, `noDiagonalPastASideTheRuleForbids`, `noDropThroughAForbiddenEdgeOrFall` are the patterns.
- `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/PathFinderIT.java` -- `course(Structure)`, `find(...)`, `point(...)`, `assertAdjacent`; `PathWalkerIT.java` -- `walkCourse`, `Walk`, `spawn`, `find`, `MoveEvents.fails`; structures via `BotMovementIT.Structure.fill` relative to the centre column, `FEET_Y = FLOOR_Y + 1`.

## Tasks & Acceptance

**Execution:**
- [x] `core/.../astar/AStarSearch.java` -- in the diagonal loop, when the target is not standable at y, try a diagonal step-up, else a diagonal drop, per the matrix; update the class Javadoc -- AC 1
- [x] `core/.../PathRule.java`, `PathMove.java`, `astar/AStarPathFinder.java`, `NekotineCore/README.md` -- document diagonal steps and drops and the blocks the rule is asked about
- [x] `core/src/test/.../AStarSearchTest.java` -- unit tests for every matrix row: hints and the diagonal chosen over a straight detour on a diagonal pillar staircase; side blocked at each level (feet, head, above head; each fall level); door at either end; rule refusing a side at y+1 and at a fall level; a 4-block diagonal drop refused -- AC 1, 3
- [x] `bots-test-host/.../PathFinderIT.java` -- a `diagonalCourse(Structure)`: pillars at (1,1), (2,2), (3,3) of heights 1, 2, 3 on the platform, goal on the platform at (5,5); the path has diagonal `STEP_UP`s and a diagonal `DROP`. With a 2-high pillar at (2,1), the (1,1)->(2,2) diagonal is not used -- AC 2, 3
- [x] `bots-test-host/.../PathWalkerIT.java` -- a bot walks the diagonal course from (0,0) to (5,5) three times: ARRIVED each time, same feet trace, no STUCK, no `PlayerFailMoveEvent` -- AC 2, 4
- [x] NekotineCore gitlink in Vi6Clean -- commit on a NekotineCore branch, then `git add NekotineCore` in the Vi6 story branch

**Acceptance Criteria:**
- Given a diagonal neighbour one block higher or up to the drop limit lower, when A* expands a position, then it steps or drops diagonally only under the matrix's corner, door and rule conditions, at the matrix's cost.
- Given the diagonal staircase and ledge in `bots-test-host`, when a path is requested, then it uses diagonal step-ups and drops, and the walker follows it to arrival with no STUCK report and no `PlayerFailMoveEvent` refusal.
- Given the same structure with one side of a diagonal blocked, when a path is requested, then it does not cut that corner.
- Given these tests, when they run 3 times in a row, then they give the same result each time.

## Implementation Notes

- `AStarSearch.expand()`: the diagonal loop keeps the same-level walk when the target is standable at y; else, when standable at y+1, `diagonalStepUp`; else `diagonalDrop`. Helpers `sidesOpen` (both side columns `Cell.OPEN` over a level range) and `sidesAllowed` (rule over a level range). Strictness choices: the block above the source head, the target feet/head and every level of the target drop column must be `Cell.OPEN` (not merely passable), so no diagonal touches a door anywhere.
- `PathWalker` is unchanged: the walker ITs pass with it as is.
- The ITs force the path over the course with a cost rule (`PathFinderIT.OVER_THE_COURSE`: platform feet level costs 10 per position). Without it, walking round the pillars on the floor is cheaper (about 8.2 against 11.6), so A* would never climb them. The rule only adds cost; the walker test passes it to `find` too.
- Unit tests: `climbsADiagonalPillarStaircase` (with a straight staircase detour present), `aDiagonalStepUpCostsLessThanAStraightStepAndAWalk`, `noDiagonalStepUpPastABlockedSideOrADoor` (SOLID/BLOCKED/DOOR at each side and level y..y+2, above the head, door at either end), `noDiagonalStepUpPastASideTheRuleForbids` (y+1 and y), `dropsDiagonallyOffACorner` (plus a 4-block diagonal drop refused), `noDiagonalDropPastABlockedSideOrADoor`, `noDiagonalDropPastASideEdgeOrFallTheRuleForbids`. A mutation check (side checks disabled) fails 4 of them.

## Spec Change Log

## Review Triage Log

| # | Source | Finding | Verdict | Route / evidence |
|---|---|---|---|---|
| 1 | ECH | Side and fall-level rule costs are computed but not charged | low | rejected: same as the existing straight drop fall levels and diagonal walk sides; `PathRule.cost` is "the extra cost of moving into that position", and sides are not moved into. Charging them adds cost terms no caller has asked for (Vi6's rule is a pure box check) |
| 2 | ECH, BH | No test of a door at the source of a diagonal drop | low | patch: one test case; today covered only by the early return before the diagonal loop |
| 3 | ECH | Claim "door at either end" tested for every row | low | merged with 2 (patch) |
| 4 | BH | Spec untracked; spec `in-review` vs sprint-status `in-progress` | false | spec is the claims file, committed at step 5; sprint-status moves to `review` at step 5, its `in-progress` is correct mid-review |
| 5 | BH | Diagonal steps and drops happen only at outside corners; not documented | low | patch docs + a pinning test. Verified: a diagonal onto a wide step has the step as a side at y, refused. By design (frozen corner rule), so no code change |
| 6 | BH, VG | Target column `Cell.OPEN` checks (drop edge, fall levels, step target head) untested | medium | patch: VG shows deleting `clear(nx, y, nz)` in `diagonalDrop` passes every test |
| 7 | BH | Negative tests assert only `!hops`; IT blocked-corner test passes for a floor-only path | low | patch: add `reached()`/`assertAdjacent` and assert the IT path keeps the top pillar |
| 8 | BH, VG | Diagonal step and drop costs are not pinned | medium | patch: VG shows step priced 2 or drop priced `WALK_COST + 0.5d` passes every test; add bracketing path-choice tests |
| 9 | BH | `PathRule` Javadoc vague about levels; rule asked about floorless positions | low | patch: direct doc correction |
| 10 | BH | Walker IT covers only a 3-block diagonal drop; test coupling and duplicated `hops` helper | low | rejected: `PathWalkerIT` already reuses `PathFinderIT.course`; extra walker drops add IT time for a case the walker treats the same way |
| 11 | BH | Class Javadoc says a step needs the block above the head clear; straight checks passable, diagonal `OPEN` | low | patch: direct doc correction |

## Design Notes

Levels a diagonal step-up passes: feet at y rising to y+1, so sides must be open at y, y+1 (feet) and y+2 (head at the top); the rule is asked about the sides at y and y+1. A diagonal drop: the body leaves at y and falls past the sides to y-d, so sides must be open from y-d to y+1 and the rule is asked at y-d..y. This is stricter than physics needs, by design: no corner is ever cut.

## Verification

**Commands:**
- `cd NekotineCore && gradlew.bat build` -- expected: green (Spotless, `core` unit tests)
- `cd NekotineCore && gradlew.bat integrationTest` 3 times -- expected: green each time
- `gradlew.bat` then `gradlew.bat build` in Vi6Clean -- expected: green; `gradlew.bat integrationTest` green (soak test unaffected)

## Verification Result

- NekotineCore: `gradlew build` green; `gradlew integrationTest --rerun-tasks` green 3 times in a row (after the review patches).
- Vi6Clean: `gradlew` and `gradlew build` green. `gradlew integrationTest` failed once with 2 intermittent failures, then the 2 suites passed 2 reruns: `Vi6FleeIT.aThiefKeepsRoamingWithAnInvisibleGuardInSight` (known pre-existing flake, logged under Story 7.1) and `Vi6StealIT` (thief stuck in the Jardin pond under the trapdoor floor; A* reads trapdoors as solid, Story 7.8; deferred).
