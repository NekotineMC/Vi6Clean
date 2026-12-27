---
title: 'Story 7.4: Bots jump gaps'
type: 'feature'
created: '2026-12-06'
status: 'done'
baseline_commit: '4498979be3dbe70a20ad8382565198b97d6e39e0'
nekotinecore_baseline_commit: '6d6d2d8964b5ecc4e507834bc0b4103325df8e2e'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A* has no move across a gap, so a 1- to 3-block gap a player jumps is a wall or a long detour for a bot. Path costs are distances with fixed extras, so a search returns the shortest path, not the fastest at the caller's pace.

**Approach:** A* adds an axis-aligned gap jump (hint `PathMove.GAP_JUMP`) and costs every move by its travel time at the pace the caller passes through the pathfinder port. The walker recognises a gap from geometry (two consecutive points more than one block apart on one axis): it sprints the run-up when the gap needs it, jumps from the take-off edge and holds forward and sprint through the air.

## Boundaries & Constraints

**Always:** A gap jump goes from a standable take-off over 1 to 3 axis-aligned gap columns onto a standable landing: same level up to 3 gaps, one level up up to 2, lower by 1 to `MAX_DROP` up to 3. Every gap column is `OPEN` from `min(y - 1, landing y)` to `y + 2` (no floor and nothing poking up into the arc), the take-off `OPEN` from y to y+2, the landing from its feet to `max(y, landing y) + 2`; no door in any of them. The rule is asked about the gap columns at every feet level from `min(y, landing y)` to y+1 and about the landing column's levels fallen through. A gap needs sprint when it is more than 1 block. Decision (human, 2026-12-06): a search offers only moves usable at its pace, so at `WALK` the only gap jumps are 1-block gaps (walked, no sprint); at `SPRINT` and `FASTEST` all gap jumps; a walker at `WALK` given a path with a gap that needs sprint never sprints for it and gets STUCK on the take-off. `PathFinder` gets a `find(from, to, rule, pace)` default method that ignores the pace and calls the 3-argument one; `AStarPathFinder` overrides it, and its 3-argument call uses `WALK`. The walker passes its pace to every search. Move costs stay in walk units (walking one block costs 1, so `PathRule.cost` keeps its meaning): every existing move is scaled by the pace's speed against walking, a gap jump costs its horizontal distance at sprint-jump speed (walking speed for a 1-block gap at `WALK`). The heuristic stays admissible under the cheapest per-block move. Every movement is keys held through the control port, no velocity set (NFR1). A body that cannot sprint, with a gap that needs sprint as its current point, gets STUCK before it leaves the take-off.

**Never:** No diagonal gaps, neo, ladder or head-hitter jumps. No any-angle paths (7.5). No Vi6 changes (7.6 sets Vi6 paces). No sprint-jump cost beyond sprint speed for `FASTEST` flat moves (sprint-jumping pays only on long stretches; 7.5 may revisit). No change to how vanilla mob paths are followed.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Flat gaps | 1-, 2-, 3-block gap, same level | One `GAP_JUMP` point on the landing; bot clears it, no fall |
| Up | 2-block gap onto a block one level up | `GAP_JUMP`; bot clears it |
| Too wide | 4-block flat gap, 3-block up gap | No gap jump; detour or unreachable |
| Low ceiling | Solid at y+2 over a gap column | No gap jump |
| Faster than detour | FASTEST, 2-block gap vs a longer walk round | Path jumps the gap |
| Hungry | `canSprint()` false, current point a 2-block gap | STUCK on the take-off, no fall |
| WALK pace | 2-block gap, short detour exists | Search at WALK detours; walker at WALK on a foreign path with that gap: STUCK on the take-off |
| Rule refuses a gap column | `allows` false over the gap | No gap jump |

</frozen-after-approval>

## Code Map

- `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/astar/AStarSearch.java` -- `expand()` straight loop (i 0..3) is where the gap jump goes, after walk/step/drop; reuse `standable`, `clear`, `allowed`, `fallAllowed`, `relax`. Costs `WALK_COST`, `DIAGONAL_COST`, `STEP_UP_COST`, `DOOR_COST`, `DROP_COST_PER_BLOCK` become pace-scaled; `heuristic()` multiplies octile by the cheapest per-block factor. `search(...)` gains a `Pace` (overload keeps the old signature for `AStarSearchTest`). Class Javadoc "Walking model" lists moves.
- `.../navigation/astar/AStarPathFinder.java` -- `find` passes the pace to `AStarSearch.search`; snapshot box margins are already wider than a 4-block jump; Javadoc says "No ... jumps over gaps".
- `.../navigation/PathFinder.java` -- add the default 4-argument `find`. Implementers: `PathWalkerTest.ManualFinder`, `MeleeControllerIT.CountingFinder` (should forward the pace).
- `.../navigation/PathMove.java` -- add `GAP_JUMP`. `PathRule.java` Javadoc lists the blocks a rule is asked about.
- `.../navigation/PathWalker.java` -- `search()` calls `finder.find(..., rule, pace)`; `drive()` writes jump and sprint; `movement()`/`sprintJumps()` (gap points break stretches already, since `|dx| > 1`); `reached()`/`isDrop()` treat a lower gap landing as a drop (needs ground). Class Javadoc "Paths" and "Pace".
- `NekotineCore/core/src/test/.../astar/AStarSearchTest.java` -- `Grid` (stone floor, open above), `search(...)` helpers, `passages`; `.../navigation/PathWalkerTest.java` -- `FakeBody` (`canSprint`, on-ground, location), `ManualFinder`.
- `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/PathWalkerIT.java` -- `structure()`/`clear`, `spawn`, `Walk`, `MoveEvents.fails`, `PacedRun`; `PathFinderIT.java` -- hinted moves asserts.
- `NekotineCore/README.md` -- the navigation section (French) describes A* moves and paces.
- Deferred work: no entry names Story 7.4. The Story 5.6 exit-probe entry (parkour exits) stays with 7.10.

## Tasks & Acceptance

**Execution:**
- [x] `core/.../navigation/PathMove.java`, `PathFinder.java`, `PathRule.java` -- `GAP_JUMP`, the paced `find` default, rule Javadoc.
- [x] `core/.../astar/AStarSearch.java`, `AStarPathFinder.java` -- gap jumps, pace-scaled costs, admissible heuristic, Javadoc.
- [x] `core/.../navigation/PathWalker.java` -- pass the pace to searches; gap run-up sprint, take-off jump once the body is `GAP_TAKEOFF` (about 0.3) past the take-off centre on the gap's axis and on the ground at its level, sprint and forward held in the air, STUCK when it cannot sprint for a gap that needs it.
- [x] `core/src/test/.../AStarSearchTest.java` -- the matrix's A* rows (each gap size and level, too wide, ceiling, rule refusal, door), pace changes the chosen path, fastest beats a longer detour, determinism.
- [x] `core/src/test/.../PathWalkerTest.java` -- jump only at the take-off edge, sprint held on the run-up and in the air for a 2-block gap, not for a 1-block gap at WALK, STUCK when hungry, pace forwarded to the finder.
- [x] `bots-test-host/.../PathWalkerIT.java`, `PathFinderIT.java`, `MeleeControllerIT.java` -- a structure with 1-, 2-, 3-block flat gaps, a 2-block gap one level up and a gap under a y+2 ceiling: the bot clears each gap (feet never below the take-off level), no STUCK, no `PlayerFailMoveEvent`, and no path jumps the low-ceiling gap; FASTEST picks a 2-block gap over a longer detour; a hungry bot gets STUCK on the take-off. `CountingFinder` forwards the pace.
- [x] `NekotineCore/README.md` -- docs.
- [ ] NekotineCore gitlink in Vi6Clean -- NekotineCore branch, then `git add NekotineCore` in the Vi6 story branch.

**Acceptance Criteria:**
- Given the gap structure in `bots-test-host`, when a bot walks each path, then it clears every gap with no fall, STUCK report or `PlayerFailMoveEvent`, and no path jumps the gap under the low ceiling.
- Given a 2-block gap and a detour on foot that takes longer, when a search runs at FASTEST, then the path jumps the gap.
- Given these tests and the Vi6 soak test, when they run 3 times in a row, then they give the same result each time and the soak test stays green.

## Implementation Notes

- NekotineCore commit `d26482b` on `feat/bots-7-4-gap-jumps`; Vi6 gitlink staged.
- Added beyond the literal Always rule (stricter, not contrary): landing lower, no gap column may have a `SOLID` floor at the landing level. Otherwise a ledge with ground below is a "gap jump" that at WALK (cost 2) undercuts a drop plus a walk (2.5), so every ledge became a jump and broke Story 5.2/7.2 tests.
- The walker treats any axis-aligned point more than one block from the one before as a gap; four older `PathWalkerTest` tests that used sparse two-point paths now use dense straight paths.
- `GAP_TAKEOFF` = 0.3. Sprint for a gap is held at SPRINT, and at FASTEST when the body can sprint; STUCK at once on the ground when the current point is a sprint gap and the pace is WALK or `canSprint()` is false.

## Spec Change Log

## Review Triage Log

| # | Source | Finding | Verdict | Route / evidence |
|---|---|---|---|---|
| 1 | VG | No test keeps the cursor on a gap landing while the body is airborne one level above it (`isFlat` gap clauses) | medium | patch: `PathWalkerTest` gap path turning after the landing; airborne at landing + 1 keeps heading to the landing, turns once landed |
| 2 | VG, BH | `AStarPathFinder.find(..., null)` rejection untested; default and A* check order differ | low | patch: null-pace `assertThrows` in `PathFinderIT` bad-call test; check order rejected (no caller meets it) |
| 3 | BH, ECH | `walkTo` searches at the walker's pace when the body cannot sprint, so a hungry bot gets wide-gap paths and goes STUCK despite a detour | medium | patch: search at WALK when the body cannot sprint (human decision 2026-12-06: only paths usable at the bot's pace); STUCK check kept for a path already held |
| 4 | BH | `setPace` mid-`walkTo` keeps a path found at a faster pace; at WALK it goes STUCK at the next wide gap | medium | patch: a pace change in goal mode forces a new search at the next tick |
| 5 | ECH | A search started mid-air over a gap settles its start in the pit; adopted after landing, the bot walks back into the pit | medium | patch: no search starts while the body is airborne with a gap as its current point |
| 6 | BH | No run-up required: a wide gap from a standing start or right after a turn may fall short | maybe-false (medium) | defer: needs an IT with a standing start and a 90° turn onto a 3-block take-off |
| 7 | BH | Jumps onto a lower landing are untested on a server | medium | defer: verification gap; add a lower-landing lane to `PathWalkerIT` |
| 8 | BH | Weaker heuristic at SPRINT/FASTEST plus gap scans may exhaust the node budget on long searches | maybe-false (medium) | defer: compare node counts on a long solar_industries search at FASTEST vs WALK (Vi6 uses FASTEST from 7.6) |
| 9 | BH, ECH | Sparse straight paths now read as gap jumps (hints ignored) | low | rejected: the frozen Approach infers gaps from geometry; vanilla mob paths are adjacent points |
| 10 | BH, ECH (x2) | Ceiling at y+3 clips the arc, up jumps included; doc says no head-hitter | false | apex head is y + 3.05 for flat and up jumps alike, clipped where vertical speed is near 0 (Design Notes); a head-hitter is a ceiling at feet + 2, which is rejected |
| 11 | BH | A missed jump is detected only by the stuck delay | low | rejected: the existing 40-tick stuck delay reports it; earlier detection adds state |
| 12 | BH | Vi6 bots now jump 1-block gaps at WALK with no Vi6 check | false | human decision 2026-12-06; Vi6 ITs and soak green |
| 13 | BH | Rule not asked about the landing column at y+1 | low | rejected: feet-region rules allow y+1 over an allowed landing in practice; fix widens queries |
| 14 | BH | Physics constants lack a source | low | rejected: vanilla walk/sprint speeds and Story 7.3's measurement, in the spec's Design Notes |
| 15 | BH | Patch lacks the Vi6 story files; mixed path prefixes | false | the review diff excludes `_bmad-output` on purpose; it is not applied anywhere |
| 16 | ECH | Mid-air start (no floor within 3) expands gap jumps from a floorless take-off | low | rejected: walks from such a start were already offered; the body falls either way; fix adds a guard |
| 17 | ECH | `setPace(WALK)` mid-air releases sprint over a gap | low | rejected: air acceleration barely changes; rare |
| 18 | ECH | A take-off laterally offset sweeps the adjacent column | low | rejected: a 1-wide approach keeps the box within 0.2; open sides need a ceiling only over the side; fix adds a guard |

## Design Notes

Speeds (blocks per tick): walk 0.2158, sprint 0.2806, sprint-jump 0.32 (Story 7.3: about 3.85 blocks per 12-tick jump). A pace's scale is walk speed over its speed: WALK 1, SPRINT and FASTEST 0.769. A gap jump of n gap blocks covers n + 1 blocks: at sprint-jump speed that is (n + 1) × 0.674 walk units (2 gaps: 2.02, against 3 walking). The cheapest per-block factor is then 0.674 at SPRINT and FASTEST; at WALK it stays 1 (a 1-block gap at walking speed costs its 2 blocks), so WALK searches keep today's costs and heuristic.

The arc's head peaks at y + 3.05, so a block at y+3 clips it by 0.05 near the apex, where vertical speed is near 0: harmless, as in Story 7.3. A take-off at `GAP_TAKEOFF` 0.3 leaves the body on the block for up to one more tick at 0.5 blocks per tick (the box leaves the block past 0.8).

## Verification

**Commands:**
- `cd NekotineCore && gradlew.bat build` -- expected: green
- `cd NekotineCore && gradlew.bat integrationTest --rerun-tasks` 3 times -- expected: green each time
- `gradlew.bat`, then `gradlew.bat build` and `gradlew.bat integrationTest` in Vi6Clean -- expected: green (soak test)

## Verification Result

- NekotineCore (after the review patches, `691e1c9`): `gradlew build` green; `gradlew integrationTest --rerun-tasks` green 3 times in a row.
- Vi6Clean: `gradlew`, `gradlew build` and `gradlew integrationTest` green, soak test included.
