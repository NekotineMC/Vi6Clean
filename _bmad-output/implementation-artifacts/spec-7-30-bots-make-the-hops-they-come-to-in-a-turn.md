---
title: 'Bots make the hops they come to in a turn'
type: 'bugfix'
created: '2026-12-23'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A bot that turns into a hop leaps without its full speed and drops short, or steps off beside the take-off (cause D of `route-sweep-7-26.md`: `109 11 188 -> 111 12 188` and `192 10 117 -> 194 11 117` at `WALK`).

**Approach:** Story 7.30 of `epics.md`, whose acceptance criteria are the contract. Measure the speed at the leap after a turn first, then choose between a longer line-up and a search that charges the turn, and record why. The code is `PathWalker` in NekotineCore `core`.

**Non-goals:** reorganising `PathWalker` (7.27), the roof leap `100 18 154 -> 102 18 154`, the hop faults Story 7.25 recorded after a step down, and any failure this story did not cause, which goes to `deferred-work.md`.

</frozen-after-approval>

## Implementation Notes

Open work that names this story in `deferred-work.md` (none in the open action items of `sprint-status.yaml`):

- [x] A side entry leaps by position, not speed (7.16 review, W7), whose slow case `109 11 188 -> 111 12 188` was sent here: fixed, evidence added to the entry.

Two hop faults Story 7.25 recorded were non-goals. One is settled by this fix and closed: the 3-gap sprint one block below its run-up. The other, a diagonal not pressed after a half-block step down, still fails and stays open.

### First task: the speed at the leap, before any fix

Courses in `bots-test-host` on the search's own paths, 9 starts spread over a stride. Blocks a tick along the hop, on the tick jump is pressed, for straight hops:

| Pace | Straight run-up | 45 degree turn | 90 degree turn |
|---|---|---|---|
| `WALK` | 0.22 | 0.21 | 0.18 |
| `SPRINT`, `FASTEST` | 0.28 | 0.27 | 0.20 |

Diagonal hops press at 0.10 to 0.21 at `WALK` and 0.12 to 0.28 above.

**The turn alone makes no hop fail.** On open ground every hop offered lands from every start, at the limit of its reach too. It fails with something else beside it, and then at every pace:

| Straight hop, old code, starts of 9 that land | 45 degrees | 90 degrees | Straight |
|---|---|---|---|
| A block to step onto beside the gap (the azalea) | 3 or 4 | 3 to 5 | not tried |
| 3 gaps, a ceiling 3 above the take-off | 9 | 0 | 9 |
| 1 gap, a ceiling 2 above the gap | 3 | 0 | 4 |

- At `109 11 188` the body climbs half blocks into the turn and presses on its first tick past the seam, at 0.11, with half a block of floor still ahead. A beam caps its jump at 1.2. It misses by 0.03.
- At `192 10 117` the box is still over the next row when it reaches the azalea. The body's step height lifts it on top, and off its take-off's level it never presses.

### The choice: a longer line-up, decided by a forecast

- **A search that charges the turn** would refuse hops the body makes: the speed is there after one more tick on the same block. It would also need the way the body came in the cost of a hop, which A* does not know per cell.
- **A fixed speed or a fixed later seam** would change hops that land today.
- **Chosen:** when it is due to press, the walker reckons the flight from its last step, the ceiling over it and the landing's height (`PathWalker.runsOn`). It presses if that lands. If not, it runs on, as long as the next step still ends on the take-off. A hop that lands today is pressed on the same tick as before.
- **Beside the row** (`PathWalker.onHopLine`): a body more than 0.2 off a straight gap's row lines up on it first, as for a diagonal, but only where a block beside the gap is within its reach.
- **One change in the search.** Behind the fall at `109 11 188` was a dead end: the hop lands west of a glass pane, and the next pane is closed on that side. `AStarSearch.postMove` forgot which side a hop came down on. It now keeps it along the whole strip, and offers another way to `113 12 186`, at `WALK` too.

Straight run-ups press on the same tick, at the same place and speed, in every course but the low ceiling, where 5 starts of 9 fell before.

### After the fix

Every course lands from every start: `HopInATurnIT`, at the three paces. On the old code 24 of its courses fail. The azalea hop on the map (`Vi6ParkourIT`) lands from 8 starts of 8, against 1 of 8.

The forecast also reads the plate of an open trapdoor, so four hops onto or off panels that fell one block now land.

### Unit tests

Four tests asked for a press the forecast delays. `aSecretariatShapedCappedStraightHop...` and `aCappedRiseHop...` press under a ceiling 2 above the gap, from a place where real bodies fall: they now run on one step, then press. `aHopThatComesDownShortOfTheLandingsCentreIsNotBraked` starts 0.1 further on. `aClimbableEdgeAtTheCeilingLevelCapsNoHop` is unchanged: it found a rung read as a ceiling.

`ParkourReachIT.measureFarPlateLandings` pinned the misses of the old press onto far panels. 16 of its 121 rows changed, all for the better: more hops stand, none that stood falls, and the search still offers none that falls. Its five rows of misses now ask for what is measured.

### Sweep

| | 7.25 | 7.30 |
|---|---|---|
| Pairs not reached, of 45,320 | 4,875 | 4,875 |
| Special moves, each side counted | 747 | 743 |
| Arrived | 732 | 739 |
| Fell a block, went on | 7 | 2 |
| Failed | 8 | 3 |
| Lines in the known list | 122 | 112 |

Ten lines are gone: the five of cause D's failures, and five of its falls that recover. No line is new. Four moves are no longer offered: the hop onto `111 12 188` and the way past its panes, each from two sides. The goals behind them are reached another way at both paces.

What stays, and why:

- `161 6 163 -> 161 6 161` and `189 10 96 -> 189 10 99`, `FASTEST`: the landing is a trapdoor panel on the far edge of its cell. The body presses as late as its take-off allows and comes down short of the panel all the same, then walks up the block it fell. Refusing them is the search's reach law, not the turn.
- `100 18 154 -> 102 18 154`: the roof leap, a non-goal.
- `139 11 186` (two lines) and `185 10 119 -> 186 11 119` are no hops: cause I's area spot, and a step up.

### A phase that moved, found on the way

Lining up beside *any* block, even one beside the landing, changed where a bot came down before the Camion ledge, and it then slid off that ledge from 5 starts of 32. The old code has the same fault on the ledge alone, 6 starts of 200. The line-up was not needed there, so it now looks only at the gap's own columns, as high as the head goes: 32 of 32 arrive, as before. The ledge itself is in `deferred-work.md`.

### Results, 2026-12-23, on the final code

- `gradlew build` green in both repositories.
- NekotineCore: the whole integration suite green, 288 tests. `HopInATurnIT` green in 4 runs in a row. An earlier full run failed on `measureFarPlateLandings` alone, whose expectations changed as said above.
- Vi6Clean: the whole integration suite green, 211 tests, the full sweep included.
- `Vi6RouteSweepIT` with `-Pvi6.fullSweep`: 3 runs, green, every report file the same byte for byte.

## Review Triage Log

One reviewer (blind hunter), 2026-12-23.

| Finding | Verdict | Evidence and outcome |
|---|---|---|
| The landing's side of a pane is kept for one step only | medium | True. Kept along the strip now, with a test on the second pane |
| The forecast uses the ground's friction on the tick after a touch-down | medium | True. Fixed as `brakeOnLanding` does |
| Ceilings are read as full cells | low | True. It reads the block's bottom now |
| Straight full-speed hops no longer fly as today | false | Measured: every straight course presses as before, but under the low ceiling where 5 of 9 fell. Now said in the Javadoc |
| The landing's own row is not checked for a block beside it | false | Tried: it made needless line-ups. Heading for the landing's centre, the body is in its row by then. Comment added |
| The courses do not check that the path takes the hop | medium | True: 16 courses took another. They now require it, and the diagonal from a right angle is replaced |
| Only the first lane's path is checked | low | True. Fixed |
| The azalea starts are spread across the way, not along it | medium | True. Fixed |
| `109 11 188 -> 111 12 188` has no test of its own | false | The search no longer offers it. The sweep, sample included, walks the routes that took it |
| Formatting, a misnamed local | low | True. Fixed |
| The class Javadoc contradicts the code | low | True. Fixed |
| One sentence re-wrapped 50 lines of Javadoc | low | True. In its own paragraph now |
| Duplicated flight reckoning | low | True. Deferred to look at in Story 7.27 |
| Unit tests missing for some branches | low | Last-tick rule added. The rest is flown by `HopInATurnIT`, `OneBlockLandingIT` and `ParkourReachIT` |
