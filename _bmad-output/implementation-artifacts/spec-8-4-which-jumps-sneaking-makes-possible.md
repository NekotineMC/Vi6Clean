---
title: 'Which jumps sneaking makes possible'
type: 'feature'
created: '2026-12-24'
status: 'in-review'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: '9cd9e90 (Vi6Clean), 67456d8 (NekotineCore)'
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A sneaking player lands jumps a standing one cannot, and nobody knows which, nor what they would open on Solar Industries. The search also offers a hop from a slab under a ceiling over its landing that no standing body makes, and the walker reads carpets and landing tops otherwise than the search.

**Approach:** Measure hops with a real bot and raw inputs, list where headroom stops bots on the map, and write a note the human decides on. Then correct the two faults, whatever the note says.

## Boundaries & Constraints

**Always:** Ticks, never wall clock. `PathWalker` keeps one method a move, read top to bottom. Every change of the route sweep's known failures is explained.

**Never:** Teach bots to sneak in the air: the human decides, on the note. Reorganise `AStarSearch` (Story 8.5). Change how bots play.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior |
|----------|--------------|---------------------------|
| Old roof gap | Slab `100 17 154` (feet 17.5), landing top 18, barrier 2 above the landing only | Not offered |
| Same, open sky | No barrier | Offered, and landed |
| Same tunnel throughout | The ceiling also covers the flight | Judged as before |
| Carpet over tripwire beside a line | A shorter straight line passes under the carpet | No such line; the walk follows the path |
| Stairs met from the high side | Hop onto them | The walker counts to the highest top, as the search does |

</frozen-after-approval>

## Code Map

Under `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/`:

- `astar/AStarSearch.java` -- `parkourLanding` refuses a lower ceiling over the landing only when `ly > y`; `diagonalHop` caps the apex by the landing's ceiling and never refuses. `parkourReaches` holds the real tops. `CHAIN_REACH` copies the walker's sprint-jump room.
- `astar/SnapshotView.java` -- `reading`: Story 7.29's carpet rule, which the walker lacks. `footprint` depends on it.
- `astar/BlockModel.java` -- the shared model; the rule belongs here.
- `astar/ParkourReach.java` -- `GAP_TAKEOFF`, copied in `PathWalker`.
- `PathWalker.java` -- `WORLD_CLEARANCE.read`/`footprint` read the bare block; `runUp` and `fly` take a landing's `low()`.

Tests, in `NekotineCore/bots-test-host`: `ParkourReachIT`, `OneBlockLandingIT`, `HopInATurnIT` are models. On the map: `Vi6RouteSweepIT`.

## Open work that names this story

- [x] `epic-7-retro-item-20` (carpets, landing tops, press point, sprint-jump room): done here, close it.
- [x] `deferred-work.md`, "A straight line of the walker may pass under a carpet over tripwire": done here, close it.
- `deferred-work.md`, leaps `104 13 195` and `100 18 154`: closed already; its remaining check is this story's.
- `epic-7-retro-item-18`: done before this story.
- `epic-7-retro-item-25` (`AStarSearch` reads top to bottom): non-goal, Story 8.5. It comes first if the human wants sneaking leaps.
- `deferred-work.md`, the Secretariat ability to revisit "after Epic 8", and the thief knocked out at the Jardin exit "before Epic 8": non-goals.

## Tasks & Acceptance

**Execution:**
- [x] `bots-test-host/.../SneakHopIT.java` -- check the 1.5-block box and its tick, then measure the hops -- the facts the decision needs
- [x] `Vi6Clean` probe on the map -- list hops refused or missed for headroom, and what sneaking adds to each route, goal and exit
- [x] `_bmad-output/implementation-artifacts/sneaking-jumps-8-4.md` -- the note, with a recommendation
- [x] `AStarSearch.java` -- compare real heights where a ceiling hangs over the landing
- [x] `BlockModel`, `SnapshotView`, `PathWalker` -- one carpet rule, one landing top, one press point, one sprint-jump room
- [x] Tests for both, first seen to fail
- [x] `route-sweep/*.txt`, sprint records, `deferred-work.md`

**Acceptance Criteria:** those of Story 8.4 in `epics.md`, apart from the human's decision.

## Implementation Notes

- The spec was not approved by a human at the checkpoint: the session that started this one settled the scope, and no question was open.
- **The rule.** `ParkourReach.comesDownUnder`: under a ceiling over the landing only, one tick of the fall must fit between the landing's top and the ceiling less the body. It replaces the refusal for `ly > y`, so it also offers one-block rises under 2 blocks of room, which a standing body lands 5 times of 5. The diagonal hop does without it: the reach law refuses the hops a body misses there, and the rule would only refuse the corner (1,1), which it lands.
- **A dropped move.** Paper drops one move of the first jump after a teleport and does not tell the client. The bot went back a tick and flew longer, so the old gap was landed standing in the first tables. `BotBody.apply` sends the move again, once a teleport. Settled here, since every test that teleports a bot before a hop could pass or fail wrongly.
- **Carpets.** `BlockModel.read(BlockView, ...)` holds the rule; `SnapshotView` and `PathWalker` both read through it.
- **The probe of the map** was a second pass of hops for a 1.5-block body in `AStarSearch`, and a test asking every route of the sweep both ways. Neither is committed.
- **Seen to fail first:** the old gap (missed from 9 starts of 9 at both sprinting paces), the walk past the carpets, the brake over stairs.

### What the bot's lost tick had hidden in older tests

- `PathWalkerIT.theBotMakesTheWindowSTwoByDiagonal...` pinned the block a flight one tick short came to rest in. The bot arrives on the same cell, touches no pane, and coasts over the next block's edge. The test asks for the arrival and the ledge now.
- `SwimReachIT` pinned a bob's phase. The first tick is true now, so the float band is 0.221 to 0.375 (0.228 to 0.368 before), and which way a body ends stuck at a bank 2 blocks high varies. Every bank is climbed, or not, as before.
- `Vi6ChaseIT.aGuardSearchesALostThiefWhereItLastSawIt` failed once with both suites running at once: the test's thread woke more than 10 ticks late, after the guard gave the thief up. That assertion is on the main thread and counts only since `epic-7-retro-item-18`. It reads the point on the ticks themselves now.

### Route sweep

4,925 unreached pairs of 45,320, as before. Moves: 737 before, 741 after. Three hops are offered for the first time, one block up under a ceiling, and arrive: `108 11 188 -> 108 12 185`, `172 11 160 -> 174 12 160`, `175 12 159 -> 177 12 159`. Two known failures change, both because a bot loses no tick after a teleport any more (36 places in the old traces, none now), and comes to the hop at another point of its stride:

| Line | Why |
|---|---|
| gone: `188 10 96 -> 188 10 99 by 189 10 93` | Lands |
| new: `109 10 175 -> 107 10 176 by 112 9 175` | Falls one block and goes on to arrive, as Story 7.26 saw at this hop |

## Spec Change Log

## Review Triage Log

Three reviewers, 2026-12-24.

| Finding | Verdict | Evidence and outcome |
|---|---|---|
| One block up with 1.81 of room is refused, but short hops land | low | True: they get under on the way up. Refused before too. Said in the Javadoc |
| The rule refuses the corner (1,1), which lands | medium | True. Taken out of the diagonal hop; (1,1) added to `LandingCeilingIT` |
| No test sees the rule in the diagonal hop | medium | The same cause: it could refuse nothing else there |
| Level hops under a landing's ceiling are under-offered | low | True, older. Deferred |
| `everyHopOfferedUnderACeilingLands` passes with nothing offered (3 reviewers) | medium | True. It names hops that must be offered and hops that must not |
| It looks at one lane only | low | True. Any lane with a path now has all three walked |
| Its skip covers the diagonal (3,1) too (2 reviewers) | medium | True. Narrowed; (3,1) passes |
| An assertion was removed from the Secretariat corner test | medium | True. It now asserts the only way there is off the floor under the window |
| `runUp`'s highest top has no test (2 reviewers) | medium | True. Unit test added, and hops onto stairs from both sides on a server |
| The carpet rule has few direct tests | low | Rejected: `PathFinderIT` covers its branches, and it is one method now. The carpet walk is tried at `FASTEST` too |
| The carpet test looks at the feet's cell, not the box | low | Rejected: a body that brushes them is held or lifted, and the walk would fail |
| The move is sent again in more cases than the comment says (2 reviewers) | medium | True. Once a teleport at most |
| Records and note not in the diff | false | The story was not over |
| `SneakHopIT`'s table asserts nothing and is not documented | low | True. Three rows asserted, `AGENTS.md` and the build file say when it runs |
| A panel beside an open flight is not checked two levels up when the landing's ceiling is lower | medium | True, for hops this story newly offers. The flight's own rise decides now |
| A level hop from one ceiling to a lower one | medium | By reading. Deferred |
| A leap off rungs onto stairs counts the lowest top | low | True, older. Deferred |
| The walker's area of a carpeted panel has no test | low | Deferred |

## Verification

- `gradlew build` and `gradlew integrationTest` in both repositories, once, on the final code
- `gradlew integrationTest -Pnekotine.measureJumps --tests '*ParkourReachIT'` in NekotineCore, once
- `gradlew integrationTest -Pvi6.fullSweep --tests '*Vi6RouteSweepIT'`, once
- New and changed test classes, 3 times in a row
