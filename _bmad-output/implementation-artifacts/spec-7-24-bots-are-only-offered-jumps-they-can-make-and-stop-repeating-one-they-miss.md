---
title: 'Story 7.24: Bots are only offered jumps they can make, and stop repeating one they miss'
type: 'bugfix'
created: '2026-12-22'
status: 'done'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: '0a9f11d49c66e39e59f6d84a66a615189b20b935'
baseline_commit_nekotinecore: '41dca83a2c6fbb84804d31751a5374722886f941'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A bot that reaches a take-off from the landing's side (up a ladder, then back over it) presses jump while it still moves away from the landing, and falls short. The walker then searches again, gets the same path and repeats the miss forever.

**Approach:** The walker goes back to the take-off block's centre and runs up before it leaps. A walk that misses the same leap 3 times ends `STUCK`.

## Boundaries & Constraints

**Always:**
- The fix is in `PathWalker`. The search and its reach law do not change: no hop bots make today is refused.
- Only a body moving backward along the leap when it is due to press goes back, at most once per take-off. Every other press is on the same tick as today.
- "The same leap" is the same take-off and landing cells. The count lives for one walk to a goal, survives new searches and a moving goal, and is cleared when that leap is landed or a new walk starts.
- Only a leap that comes down short counts as a miss (decided by the user, 2026-12-22). A push or a teleport is never counted.
- A stray caused by a push, a teleport or a first or second miss is still answered by a new search (Story 7.17).
- Real inputs only; ITs use the real walker and real blocks.

**Never:**
- A tighter `ParkourReach` law or a change in `AStarSearch`.
- Leaps off ladder rungs, neos, and followed paths (`follow` never searches again).
- Vi6 brain changes (Story 7.21); the per-spawn routes (Story 7.22).

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| The map's hop | 130 9 159 to 130 15 151, `FASTEST` | Goes back, leaps, arrives; no fall, no STUCK |
| Flat 3-block gap | Same ladder and slab, landing level | Same |
| Run-up from behind | Any existing hop row | Pressed on the same tick as today |
| Take-off on a leaf plate | Moving backward past the seam | Holds the press until it no longer moves back, stays on the plate |
| 3 misses of one leap | Landing gone each time the body flies | `STUCK` when it comes down the third time |
| 2 misses, then landed | Landing back on the third try | Arrives |
| Miss while the goal moves | A new path lands as the body does | The miss still counts |
| 3 teleports off a walk | No leap in flight | 3 searches, arrives |

</frozen-after-approval>

## Code Map

- `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/PathWalker.java`
  - `drive`, gap branch: `seam` presses on position alone (`pastTakeOff >= seams`, `onHopLine`). `lineUpYaw`, `bandYaw`, `sidePlate`, `runUpCrossesThePlate` set the heading before the press. `previous` is the body's last location, `null` right after `adopt`.
  - `tick`: a landed search is adopted before `offPath` is asked, so a miss must be read before the adoption. `offPath`, `strayKeys` and `offPathPending` are the stray's re-search; `adopt` resets the walk's state on each path.
  - `walkTo` (fresh), `follow`, `stop` go through `leaveGoalMode`: clear the count there.
- `NekotineCore/core/src/test/java/fr/nekotine/core/navigation/PathWalkerTest.java`: stray rows from line 6543.
- `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/PathWalkerIT.java`: `parkourWalk` (step height, settle), `assertParkourWalk`, `swimWalk` (walks to a goal, teleports), `Walk.before` (per-tick hook).
- `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6ParkourIT.java`: `walksTo(Route)` walks and asserts a map route.
- Read only: `ParkourReach`, `AStarSearch.diagonalHop`.

## Tasks & Acceptance

**Backlog hits:** none for "7.24" in `deferred-work.md` or the open `action_items`. One entry this story settles, from 7.12: a bot already past `GAP_TAKEOFF` jumps a wide gap from zero speed. Measured below: it lands. Add the row and close it.

**Execution:**
- [x] `PathWalkerIT` -- the course: ladder 4 high under a wall, bottom slabs on it, landing 3 out and 1 aside, half a block up; also straight, on the other side, and flat 3-block gap -- fails first
- [x] `PathWalkerIT` -- 3 misses, 2 misses then landed, 3 teleports: the landing block is taken away in flight and put back -- the endless retry fails first
- [x] `PathWalkerIT` -- standing start 0.35 past the take-off centre, 1- to 3-block gaps -- closes the 7.12 entry
- [x] `Vi6ParkourIT` -- the map's route -- fails first
- [x] `PathWalker` -- the run-up, then the miss count, with their Javadoc
- [x] `PathWalkerTest` -- same press tick when not moving back, the plate, the moving goal, the count's resets
- [x] `deferred-work.md` -- close the 7.12 entry; add the ladder exit found below
- [x] `sprint-status.yaml` -- 7.24 done

**Acceptance Criteria:**
- Given the course and the map's route, when a bot walks them, then it arrives, 3 runs in a row.
- Given a landing that is never there, when a bot has missed it 3 times, then the walker reports `STUCK`, 3 runs in a row.
- Given the rows of Stories 7.4, 7.14, 7.16, 7.17 and 7.23, when the full suites run, then they stay green 3 runs in a row.

## Implementation Notes

- Vi6 map, final fix: 130 9 159 to 130 15 151 arrives in 106 ticks, then hops back off the landing to 126 15 146. The body coasts after `ARRIVED` and rests at 130.73 15 152.18, on the slab with its centre in the next block; a search from there reaches what one from the landing's centre does. Ordinary run-ups coast as far (deferred).
- Every leap counts toward the 3, rung leaps and neos too: the "Never" row is read as leaving how they are driven alone, not as letting them repeat for ever.
- A body off the line of a diagonal hop and past its seam, steered back onto it, now also goes to the centre before it presses. `PathWalkerTest.aHopIsNotLeapedUntilTheBodyStandsOnItsLine` moved its fake body backward that way and now does not.

## Spec Change Log

- 2026-12-22: approved by the user, relayed by the Story 7.21 session: only short leaps count as misses; implemented in this session alone, one Opus reviewer at the end.

## Review Triage Log

One Opus reviewer covered the three layers (user's choice). Verification order: full suites 3 times before the patches; after them each full suite once and the touched classes 3 times.

| Finding | Verdict | Route and evidence |
|---|---|---|
| A path adopted while the body backs away leaps on backward speed | medium | patch: the step is read from the walk's own last tick; unit row |
| A push or short teleport in mid-leap counts as a miss | medium | patch: a flight step past what the air gives marks the leap pushed; unit row |
| `backing` never ends if the centre is blocked | low | patch: a body stopped on the way back leaps; unit row |
| An off-line diagonal run-up makes an extra trip back | low | rejected: fits "only a body moving backward"; noted above |
| A body that touches the landing and slides off is never counted | low | deferred with the coast entry: "landed" clears the count by the frozen block |
| `backing` stale on a leaf plate | low | patch: cleared there |
| Moving-goal row does not pin the read-before-adoption order | low | patch: the new path runs over the block the body falls to |
| Teleport IT row has no leap | low | rejected: the unit rows cover teleports in a leap |
| Other untested branches (water, `WALK`, second take-off) | low | rejected: same code path as covered rows |
| `coasts` drops the column check on both legs | low | rejected: arrival and the rest on the block are still asserted |

## Design Notes

**First task, the measurement (2026-12-22).** None of the three suspects is at fault. The search charges the hop 2.36 blocks and the raised landing leaves 2.96 of carry, so it is rightly offered. The walker presses at the wrong moment: it enters the slab from the south, 0.38 past its centre, so already past the seam, moving north at 0.19 a tick.

Every landing within 3 blocks aside and 4 out of that slab, half a block up and level, 54 rows, `FASTEST`, step height 1.1:

| Walker | Offered hops missed |
|---|---|
| Today | 4: (-1,3), (0,3), (1,3) half a block up; the flat 3-block gap |
| Hold the press while moving back | 1: the flat 3-block gap |
| Go back to the block's centre, then run up | 0 |

With the hold alone the map's hop already comes down at z 151.24, where 150.70 is enough. Standing starts at 0, 0.35 and 0.6 past the centre land 1- to 3-block gaps with today's walker: backward speed is the cause, not the missing run-up.

**Found, not fixed here:** the search offers a climb exit from a ladder's top onto a floor on the open side, 2 cells from the wall. The walker cannot take it and stops `STUCK`; it does not loop.

## Verification

**Commands:**
- In `NekotineCore`: `gradlew build`, then `gradlew integrationTest` -- green, 3 runs in a row
- In Vi6Clean: `gradlew build`, then `gradlew integrationTest` -- green, 3 runs in a row, never at the same time as the other
