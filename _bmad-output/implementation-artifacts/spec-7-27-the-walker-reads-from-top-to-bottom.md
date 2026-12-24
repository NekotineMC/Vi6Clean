---
title: 'The walker reads from top to bottom'
type: 'refactor'
created: '2026-12-23'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** `PathWalker` is 4,854 lines, half of them comments, and each move is spread over many small methods: a fix to one move needs the whole class in mind.

**Approach:** Story 7.27 of `epics.md`, whose acceptance criteria are the contract. `tick` chooses the move, each kind of move is one method that reads top to bottom, guard clauses first. Single-use helpers that do not meet the Code style of `NekotineCore/AGENTS.md` are inlined, comments that repeat the code are deleted, measured values and the reasons behind surprising choices stay. Nothing a bot does may change: its keys and positions are recorded tick by tick before the first edit and compared at each step.

**Non-goals:** any fix or new move (a bug found goes to `deferred-work.md`), new classes or interfaces for the moves, `AStarSearch`, the roof leap towards Couloir.

</frozen-after-approval>

## Implementation Notes

Open work that names this story in `deferred-work.md` (none in the open action items of `sprint-status.yaml`):

- [x] The walker reckons a flight twice, in `runsOn` and in `brakeOnLanding` (7.30 review): share it only if the result is simpler to read and every value stays the same. Looked at, not shared, entry closed: only four lines are the same, and a shared method would need both starts and two results.

### How it reads now

- `tick` is the whole decision, in labelled sections: the last leap, a new path, the points reached, arrival, a leap the body cannot fly, the bank, a stray, the stuck delay, then one if/else chain that picks the move, and the door.
- One method a move: `exitDrive` (out of the water onto a bank), `climb`, `runUp`, `leapOffRungs`, `fly`, `walkLine`, `dropOntoPlate`, `walk`. A leap is two of them, on the take-off and in the air: they share nothing but the hop, and `drive` used to mix them.
- `readTrack` reads the path once, in five sections (hints, leaves, posts, aims, leaps). It was seven passes that handed up to 13 arrays to each other.
- `Movement` and `Brake` are gone: each move sets its own keys. `Climb` stays, because the bank exit and the stuck delay ask whether the body climbs before any key is written.

Private methods still called once, and why:

| Method | Why |
|---|---|
| the eight moves | the exception for behaviours one tick chooses between |
| `chooseClimb` | says which climb, before the bank exit and the stuck delay; `climb` then writes its keys |
| `leapMissedForGood`, `followLine` | five or more guard clauses that end the question, not the tick: inlined they would nest five deep |

### How the behaviour was held

1. **Traces.** `Vi6RouteSweepIT` now writes every tick of every walk to `*-traces.txt`: position at full precision, ground, the keys held, heading and look. Two baseline runs of the full sweep on the old code gave the same files byte for byte: 368 routes walked, 92,573 ticks.
2. **Lockstep.** The sweep walks few climbs, swims and banks. A throwaway harness (not committed) put a facade in the place of `PathWalker` that ticks the old and the new class on the same body, with the same search results, and compares every write, status, search asked and exception. It ran under the unit suite after each step, one kind of move at a time: leaps and walks, climbs, the bank exit, the tick, the path reading, the comments. It fails on a planted change (`HOP_BRAKE` 3.1 to 4).

Values that may differ, each explained and none seen in a run:

- The heading along a plate nailed beside a straight gap's row is reckoned from the direction itself, not from `(x + 1) - x`: at most the last bit of a float.

### Size of `PathWalker.java`

| | Before | After |
|---|---|---|
| Lines | 4,854 | 3,033 |
| Comment lines | 2,184 | 867 |
| Methods, nested types included | 165 | 104 |
| Private methods called once | 58 | 11 |
| Longest methods | `drive` 211, `aimPosts` 162, `walk` 149, `aimLeaves` 97 | `readTrack` 331, `tick` 221, `runUp` 175, `fly` 95 |

### Results, 2026-12-24

| Old against new | Compared | Differences |
|---|---|---|
| Full sweep traces, before and after the review fixes | 368 routes, 92,573 ticks | none, byte for byte |
| Lockstep, NekotineCore's integration suite with `ParkourReachIT` (before the review fixes) | 608,764 calls | none |
| Lockstep, Vi6Clean's integration suite (final `PathWalker`) | 76,031 calls | none |
| Lockstep, unit suite (each step, and final) | 2,379 calls | none |

In lockstep, one unit test that counts block reads fails, since two walkers read twice; it passes on the real class. `Vi6FleeIT.aGuardCatchesAThiefFleeingBehindAWall` failed in the lockstep run, with a second server running and no difference between the walkers: its known failure under load. It passes in the final run.

Once on the final code, merged with `bot`:

- `gradlew build` green in both repositories.
- Vi6Clean: the whole integration suite with the full sweep green, 211 tests; 4,875 pairs not reached and the 112 known lines unchanged.
- NekotineCore: the whole integration suite green, 288 tests, `ParkourReachIT` included.
- `Vi6RouteSweepIT`, the only test class whose code changed: green in 3 runs, same traces.

No test expectation changed. No bug was found.

## Review Triage Log

One reviewer (blind hunter), 2026-12-23. By reading, it found no difference in keys, status or searches for finite coordinates and a rule that does not throw.

| Finding | Verdict | Evidence and outcome |
|---|---|---|
| The neo search, the ceilings and the post sides read cells the old code stopped before, so a rule that throws there now ends the tick | low | True. The reads stop where they did |
| NaN goals and NaN recorded charges are judged the other way | low | True. The comparisons are written as before |
| The heading along a side plate is not bit-identical | low | True. Kept, explained above |
| `Clearance.water` says `BlockModel` has no water kind | low | True, older than the story. Fixed |
| The class Javadoc promises a look on each tick | low | True. Fixed |
| "No block step closer" is 0.1 block | low | True. Fixed |
| `runUp` lists three delays of four | low | True. Fixed |
| `gliding` can start without a brake | low | True. Fixed |
| Lost: why a stray does not ask `swimsUp` | medium | True: the shortcut would chain searches. Restored |
| Lost: why neos are read after the aims | medium | True. Restored |
| Lost: what settles the provisional values | low | True. Restored |
| `180f : 0f` has no reason | low | True. Comment added |
| Two test comments name removed methods, one is badly wrapped | low | True. Fixed |
| `leapMissedForGood`, `followLine`, `climbing` are called once | false | Deliberate, reasons above. `climbing` is now `chooseClimb`, since it was easy to confuse with `climb` |
| `readTrack` is long, with nested ternaries and unnamed slots | low | The ternaries are gone and the slots named. Its length is the style asked for: labelled sections, no arrays handed around |
| The arrival test is one long condition | low | True. Its parts are named |
| The trace misses a walk's last keys, door clicks, mid-walk paths, a hungry body | medium | True. The lockstep compares those; the Javadoc says what the trace leaves out |
| The lockstep harness is not kept, nor what it covered | low | It needs the old class beside the new one, so it cannot stay. What it covered is above |
