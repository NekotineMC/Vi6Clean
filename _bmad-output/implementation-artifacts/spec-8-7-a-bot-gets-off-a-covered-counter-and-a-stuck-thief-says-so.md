---
title: 'A bot gets off a covered counter, and a stuck thief says so'
type: 'bugfix'
created: '2026-12-29'
status: 'in-review'
route: 'dispatch'
baseline_commit: '324c8ea (Vi6Clean), 0422566 (NekotineCore)'
---

## Intent

**Problem:** On 2026-12-28 a fleeing thief stayed on the counter of the Specimen room (`146 10 156`) until it was killed, and said nothing. On the test map 23 of 32 walks from that counter ended `STUCK`.

**Approach:** The walker aims at the part of a plate a body can stand on when a low floor lies beside it. A thief whose flights get it nowhere says that it is blocked, under the chat rules of Story 8.3.

**Never:** Change how a thief flees, or add a test hook to a production class.

## The cause, from a trace

Fault 1 of `dev-server-check-8-1.md` blames `PathWalker.dropOntoPlate`. It is not that method: it never runs there. The positions of the trace are those of `walk`, which holds forward on every tick and turns about at the aim. Two causes, both in `PathWalker.readTrack`:

1. **The plate's band ignored a low floor beside it.** The band is where the body's centre may be to stand on the plate. It was cut clear of a block a full level high only, on the belief that a slab leaves the plate's level free. It does not: a body whose box is over a slab or a closed trapdoor is lifted onto it, and `level()` counts it one level up. The walker aimed at z 155.9, and the lid at z 156 holds the 0.6 wide body up until z 155.7.
2. **The drop was not seen as one.** The counter has a ceiling two blocks over it. `AStarSearch.settle` then leaves the start in the lid's own block, y 10, level with the plate's point. So there was no slow approach and no brake for the plate.

Nothing in this is about trapdoors: a repeater, a daylight detector and a slab did the same.

## The fix

- Any floor beside a plate narrows its band, whatever its height. The numbers come from the block's own box and the body's half width, as for a full block before.
- A path that starts inside a floor's block starts on top of it, for the walker.
- `dropOntoPlate` and the search are unchanged.
- With the real brain and a guard in sight, 15 starts on the counter: the thief stayed there for up to 161 ticks before, 18 at most now.

The first part alone gets the body off the counter. Without the second, a sprinting body overshoots the plate: over a drop, 3 to 6 of 18 starts fell. Both have a unit test.

The unit test `aLeafPlateBesideARiseThatKeepsThePointLevelKeepsItsBand` pinned the wrong belief of cause 1. `aLeafPlateBesideALowFloorIsAimedClearOfIt` replaces it.

## When a fleeing thief is stuck

A thief that may not leave is refused every exit, so each of its flights ends short even when all is well: failed walks alone prove nothing. It is stuck when as many flights in a row as there are exits (5 at least) ended short and it is still within 6 blocks of where the first one ended.

The 6 blocks were measured on Solar Industries, from the 103 roam areas to the 5 exits a thief flees to: from 100 areas the flights end 115.7 blocks apart, from the 3 others, pockets with no way out, 5 blocks at most.

The message and the "once until it gets somewhere" are those of the roaming bot, shared with it: a thief that said it while fleeing does not repeat it while roaming. As for a leaving thief, running about does not count as getting somewhere; reaching a goal or stealing does.

## `/bot run` with no room left

Tested. Bots of the plugin's roster do not count as humans, so the test makes a roster of its own (`new BotRoster()`), whose bots do. `Vi6BotRunIT.aRunFillsTheRoomHumansLeaveAndIsRefusedWithNone` shows the refusal with 6 humans, and with 5 that they stay and one bot is added.

## Open work that names this story

- `deferred-work.md` and the open action items of `sprint-status.yaml` name neither 8.7 nor "before Epic 8" work left for it.
- [x] `deferred-work.md`, the entry of Story 4.4 on the humans-online paths of `/bot run`: the humans kept, the bots added and the refusal are tested here. The rollback of a partial spawn is still untested.
- Non-goal: `deferred-work.md`, Story 7.23, a plate whose band is clipped to nothing is still offered by the search. Unchanged: such a plate keeps its whole band.
- Non-goal: the 15 s of the game against 8 s in the trials. Not reproduced, so not explained. The walk that failed is tried again for each exit, and nothing bounded how often it could fail in a row.
- Non-goal: bodies of half size (Story 8.8).
- Left, in `deferred-work.md`: a body already past the edge of a lid, over the far-side plate, falls when its path hops off that plate. Older than the story.

## Verification

On the final code, 2026-12-29:

| Check | Result |
|---|---|
| The 16 starts of the reproduction, before | 15 `STUCK` at `WALK`, 8 at `FASTEST` |
| The same, after (`Vi6CounterIT`) | none, at either pace |
| NekotineCore `build`, `integrationTest` | green, 316 tests, 9 of them measurements skipped by flag |
| `PlateBesideAFloorIT` | 4 of 4, 3 times in a row |
| `ParkourReachIT`, `-Pnekotine.measurePhysics` | green |
| Vi6Clean `build`, `integrationTest` | green, 223 tests, the full sweep skipped by flag |
| `Vi6CounterIT`, `Vi6BotReportIT`, `Vi6BotRunIT`, `Vi6FleeIT`, `Vi6PaceUpIT` | 51 of 51, 3 times in a row |
| Full route sweep | all ten reports identical, byte for byte, to those of before (`baseline-9-5`): 45,320 routes, 365 walked, none lost |

No route of the sweep goes from a low floor onto a plate beside it, so the sweep shows that nothing else moved, not the fix itself.

## Review Triage Log

Pass 1, 2026-12-29: one independent reviewer, who read the code and ran nothing.

| # | Finding | Verdict | Route and evidence |
|---|---------|---------|--------------------|
| 1 | From the front of the low floor the walker skips the plate's point; a hop off that plate may then never be jumped | refuted for the hops tried | `aBodyHopsOffThePlateBesideALowFloor`: 32 starts of 288 missed on the old walker, 4 now. Those 4 are one start, missed the same way before: deferred |
| 2 | `aFleeingThiefThatGetsNowhereSaysSoOnce` counts flights only after the guard is placed | medium | patch: it counts from before |
| 3 | The narrower band may be stepped over on the way up onto the low floor | refuted | `aBodyCrossesAPlateUpOntoALowFloor`: every pace, two step heights, none misses |
| 4 | The flights counted outlive a round, and a thief that said it is blocked may repeat it after one more flight | low | patch: cleared outside the map, and once said |
| 5 | A thief that said it cannot enter, then gets in while it flees, stays silent if it gets stuck inside | low | patch: the brain remembers which message it said |
| 6 | The same test may see a second, rightful message: the caged thief can arrive at `START` | low | patch: it never draws `START`, and its brain is taken away at the end |
| 7 | `PlateBesideAFloorIT` does not check that a body stands on its start | low | patch: checked. It showed that a body that fell kept its keys for the next walk, also fixed |
| 8 | With the start raised, a post right after it may lose its aim | low | patch: the start is raised after the posts are read |
| 9 | An unused parameter | low | patch |
| 10 | Placeholders in this spec | low | filled in |
