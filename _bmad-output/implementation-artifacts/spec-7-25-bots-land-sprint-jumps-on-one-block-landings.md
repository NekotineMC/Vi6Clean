---
title: 'Bots land sprint jumps on one-block landings'
type: 'bugfix'
created: '2026-12-23'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A sprinting bot that hops onto a landing one block long with air behind it slides off (cause B of `route-sweep-7-26.md`: `121 14 105 -> 123 15 105` at `FASTEST`, then STUCK at `124 10 106`).

**Approach:** Story 7.25 of `epics.md`, whose acceptance criteria are the contract. Measure one-block landings first, then choose between a brake in the air, a search that refuses the hop, or both, and record why. The code is `PathWalker` in NekotineCore `core`.

**Non-goals:** hops taken in a turn (7.30), reorganising `PathWalker` (7.27), the roof leap `100 18 154 -> 102 18 154`, and any failure this story did not cause, which goes to `deferred-work.md`.

</frozen-after-approval>

## Implementation Notes

Open work that names this story in `deferred-work.md` (none in the open action items of `sprint-status.yaml`):

- [x] Camion spawn to `126 16 105` at `FASTEST` (from 7.21 and 7.22): fixed here, walked from 8 strides by `Vi6ParkourIT`. Closed.
- [x] A bot coasts off a single block after `ARRIVED` (from 7.24): the brake counts the coast. The courses watch the body for 30 ticks after the arrival. Closed.
- [x] The diagonal hop from the pit at `124 10 105` (from 7.22), "look at it again": no bot falls in the pit any more and no route of the sweep takes the hop. The entry stays open, low.

### First task: the measurement, before any fix

Courses in `bots-test-host`, on the search's own paths, 9 starts spread over a stride. "Lands" means the body never went below the landing and rested on it 30 ticks after the walk. Landing one block long, path ending there:

| Hop, sprinting | Level run-up | Half a block down onto the take-off | One block down |
|---|---|---|---|
| 1 gap, level | 0 of 9 | 0 | 6 |
| 1 gap, one up | 7 | 3 | 7 |
| 1 gap, one down | 0 | 1 | 5 |
| 2 gaps, level | 7 | 3 | 7 |
| 2 gaps, one up | 8 | 6 | 9 |
| 2 gaps, one down | 3 | 0 | 8 |
| 3 gaps, level | 9 | 2 | 6 |
| 3 gaps, one down | 6 | 7 | 7 |
| Diagonals (1,1), (1,2), (2,2) | 9 | 9 | 9 |
| Diagonal (2,1) | 9 | 4 | 9 |
| Diagonals (3,1), (3,2) | 9 | 9 | 8 or 9 |

- `SPRINT` and `FASTEST` give the same results, to a start or two.
- At `WALK` every offered hop lands: straight or diagonal, 9 of 9.
- A stepping stone between two gaps, and a landing whose path turns, fail as often as a landing the path ends on.
- **A landing two blocks long, or longer, never fails** after a level run-up. Only the air one block past the landing matters.

### The choice: a brake in the air, and no refusal

- **A refusal** would take away hops a player makes, and with them the way to `126 16 105` at `FASTEST`. The hop is not out of the body's reach: it only has too much speed.
- **The plates' brake as it is** (`HOP_BRAKE`, a rule of thumb on the last step) does not know how long the flight still lasts, so it could stop a 3-gap hop short of the block.
- **Chosen:** `PathWalker.brakeOnLanding` computes the rest of the flight. On each tick in the air it asks where the body would come to rest if forward were held until the touch-down: the fall gives the ticks left, the last step gives the speed. It holds backward for that tick only if the body would rest more than half a block past the landing's aim. A long hop that comes down short of that is never braked.
- It brakes only when nothing one block past the landing would catch the body: no floor at the landing's level or one below, no wall. So a hop whose landing goes on keeps its keys, tick for tick: 15 such courses hold no backward key.

A neo (a hop round a pillar) is not braked: its heading swings in the air, and the sweep's all arrive. On ice the body still slides off, as it does off a plate's ledge.

The slab at `130 15 151` of Story 7.24 has a floor behind it (`130 14 152`), so the brake leaves that hop alone and the bot still rests past its edge, on the next block. `Vi6ParkourIT` keeps that test as it was.

### After the fix

Every row above lands 9 of 9 after a level run-up, and so does every straight hop over 1 or 2 gaps after a step down. What still fails after a step down fails the same onto a long floor, so it is the take-off, not the landing: see `deferred-work.md`.

### The eight unit tests

A brake on *every* one-block landing broke eight tests. This one breaks one of them, since the other seven fly no hop that would overshoot. `PathWalkerTest.aHopTheGroundHoldsIsFlownWhole` jumped onto a single block with air behind it and asked for forward all the way. Its subject is that a full floor is not braked *for its width*, so its floor now goes on by one block. The other seven are unchanged.

### Sweep

Unreached pairs: 4,875 before and after. Moves that arrive: 731 before, 732 after, of 747. Known list: 123 lines before, 122 after. The line gone is `GAP_JUMP FASTEST 121 14 105 -> 123 15 105 by 120 12 106`. No line is new.

### Results, 2026-12-23, on the final code

- `Vi6RouteSweepIT` with `-Pvi6.fullSweep`: 3 runs, green, every report file the same byte for byte.
- The Camion walk, 8 starts each: green in the same 3 runs and in the full suite.
- `OneBlockLandingIT`: green alone and in the full suite.
- `gradlew build` and the whole integration suites green in both repositories: 209 tests passed in Vi6Clean, 285 in `bots-test-host`.
- One earlier full Vi6 run, beside two other servers, failed `Vi6FleeIT.aGuardCatchesAThiefFleeingBehindAWall`. No hop is in its trace. It passes alone 3 times of 3 with the brake and 3 of 3 without: the known load weakness, noted in its `deferred-work.md` entry.

## Review Triage Log

One reviewer (blind hunter), 2026-12-23.

| Finding | Verdict | Evidence and outcome |
|---|---|---|
| The sweep still lists `121 14 105 -> 123 15 105` | medium | The sweep was still running. Line gone, both lists updated |
| The 7.24 test of `130 15 151` relies on a coast the brake removes | false | A floor lies behind that slab: no brake, same coast, second leg still from past the edge. Checked with a stricter assertion, which failed |
| The class Javadoc says only plates brake | medium | True. Fixed, `previous` too |
| A one-block scaffolding landing is not braked | low | True, a one-word fix. Done |
| One corner block, a post or a flower pot past the landing suppresses the brake | low | True for a body that passes beside it. No map case: the sweep's hops all land. Deferred |
| Ice is neither handled nor documented | low | True. Now said in the Javadoc |
| The forecast uses the sprint's push when the body no longer sprints | false | It then overrates forward by 0.006 a tick, which brakes a hair more. The real body lands every course |
| The unit test does not check where the braked body ends | low | True. Fixed |
| No course turns on the landing; the misses after a step down are not in a course | low | Two turning courses added. The misses are older faults: deferred with their numbers |
| No course has a lower floor past the landing | low | Two added: no brake, and the bot walks on |
| The course test leaks listeners when a wait fails | low | True. Fixed |
| The spec has no results | medium | The runs were not over. Results below |
| The neo exclusion is explained only in the spec | low | True. Comment added |
