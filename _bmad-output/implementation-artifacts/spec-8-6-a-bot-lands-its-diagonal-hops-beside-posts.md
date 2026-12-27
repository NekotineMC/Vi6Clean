---
title: 'A bot lands its diagonal hops beside posts'
type: 'bugfix'
created: '2026-12-27'
status: 'review'
context: []
---

## Intent

**Problem:** `PathWalker.fly` brakes in the air for a landing with nothing behind it. Beside posts that drops the body short. At `FASTEST`, over a fence and a pane, straight and out of a turn (Story 9.4): `3x1` and `1x3` land 47 of 110, `2x2` 93, a `1x1` round a pillar 48, a `3x1` with a pillar beside its landing 18. With the brake off they land 110, 110, 110, 103 and 110.

**Approach:** the brake takes the landing's band into account. Nothing else of the flight changes.

**Non-goals:** the other hop faults of Story 9.4, new moves, what the search offers, the brake onto a leaf's plate, the 1b choice of the walker (it still does not swing there).

## What reading suggests, to be measured

- The brake already works with the aim, which is the band's middle. It was made for the centre of a block, where a body may touch down well short of the aim and still stand on the block. The band beside posts lies at the landing's near edge, so a body slowed for it comes down before the block.
- The band is always on the take-off's side of the posts, across the hop's longer axis. So the posts stand behind it and stop the body, as a wall one block further does, for which the brake is not used. The landing's own cell is left out of that check today.

If this holds, the smallest fix is that a landing's own posts count as what catches the body. If it does not, say what does.

## Settled

- The walker does not look at blocks again for what the path says: the landing's `Hop.band` tells that there are posts.
- A hop onto a landing without posts keeps every key it has today.
- If the measurements ask for more than the brake's target, stop and report.

## Tasks

1. **Before:** the rig of Story 9.4, the same starts, on today's code. All shapes the search offers beside a fence, a wall and a pane, straight hops too, with air behind and with a floor behind, at each pace, straight and out of a turn. And the landings the brake was made for: one block with air behind it, no posts (the courses of `OneBlockLandingIT`).
2. **The fix,** with a unit test that fails on today's code: no backward key onto a landing beside posts, and still one onto the same landing without.
3. **After:** the same runs, side by side with before. No shape may land less often.
4. **A test on a bot,** in `HopBesidePostsIT`: `3x1`, `1x3`, `2x2` and 1b with air behind, which fails on today's code. Only what lands every time is asserted; what does not is written here.
5. `deferred-work.md`: close the brake's entry, and correct the numbers of the entries that included it (1b among them).

## Proof

- The full sweep, once: no trace changes, since no path of the map takes such a hop. If one does, stop.
- `ParkourReachIT` once with `-Pnekotine.measurePhysics`.
- Lockstep against today's walker, over the sweep's sample and the hop courses: the only differences are ticks of the brake onto a landing with a band.

## The cause

Traced tick by tick, today's code, `FASTEST`. Positions are from the take-off's centre.

- **`3x1`, straight, start 0, onto a fence.** The body brakes for 4 ticks, 1.00 to 1.33 along x. It is over x 2.123 at 0.121 above the landing, and needs 2.2 to have the block under its box. The next tick it is below the block's top, against its side.
- **`2x2`, straight, start 2.** The same: 4 ticks of brake, x 1.189 at the last height over the landing, 1.2 needed.
- **`1x1` round a pillar, straight, start 0.** It brakes for 5 ticks while it slides along the pillar, which holds it at x 0.2: the brake reckons with its speed along the hop's line, most of it along z, and backward pushes it away from the landing, to x 0.05.

So half of the hypothesis holds: the brake aims at the band's middle, only 0.1 to 0.25 past where the block begins to hold the body, and the body comes down before the block. **The other half does not:** posts alone do not save a body that is not braked at all. One that meets them high in the air turns round, since forward heads for the aim, which is behind it now, and runs off the near edge. Without the brake, `3x0` beside a fence falls from 23 of 27 to 0, `1x1` out of a turn from 28 to 21, and a pane one block high is stepped onto. The brake is needed there, for another place.

## The fix

In `PathWalker.fly`, for a landing whose `Hop` has a band, the brake counts the way along the band's own axis, to where the posts stop the body, as if it flew on through them. It is held while the body would come down more than its own width, 0.6, past that. The coast does not count: posts stop it. A landing without a band keeps its formula. The brake's direction, its keys, what may catch the body behind and the heading are as before.

**The number.** 0.6 is the body's width: its back would be where its front stops. It was chosen after seeing 0.35, 0.5 and 0.65 on 198 lines (a narrower set than below), not before; 0.6 itself was only measured on the final code. All four are close: starts landed of 5,445, today 4,113.

| Past the posts | Starts landed | Lines that land less often | Starts lost |
| --- | --- | --- | --- |
| 0.35 | 5,282 | 5 | 25 |
| 0.5 | 5,307 | 5 | 26 |
| **0.6** | 5,343 | 5 | 14 |
| 0.65 | 5,347 | 2 | 8 |

0.65 loses fewer, but nothing in the physics gives it.

## Before and after

`build/8-6/BrakeMeasureIT.java`, 27 straight starts and 28 out of a turn, each body watched 30 ticks after its walk; one that slides off is a miss. Files: `m1-today-0.txt` and `m4-new-0.txt`, 4,726 lines each, one for each shape, run-up and pace, of which the search offers 1,154. All in all 26,189 landings of 31,735 before, 30,269 after. **No line without posts changed**, nor any marked `behind: floor`. Of the lines marked `behind: on`, whose path goes on past the landing, `3x0` lands every start now (17 to 23 of 27 and 0 of 28 before), and `2x3` beside a fence goes from 0 to 4 of 27 and from 0 to 6 of 28.

Two blocks of posts, air behind. In each cell: `WALK` / `SPRINT` / `FASTEST`, before > after; `-` is not offered.

| Shape | Run-up, starts | Fence | Wall | Pane |
| --- | --- | --- | --- | --- |
| 1x1 | straight, 27 | 27 > 27 / 27 > 27 / 27 > 27 | 27 > 27 / 13 > 27 / 13 > 27 | 27 > 27 / 27 > 27 / 27 > 27 |
| 1x1 | turn, 28 | 28 > 28 / 28 > 28 / 28 > 28 | 28 > 28 / 7 > 28 / 7 > 28 | 28 > 28 / 28 > 28 / 28 > 28 |
| 1x1 pillar at 1 | straight, 27 | 27 > 27 / 3 > 27 / 3 > 27 | 27 > 27 / 1 > 27 / 1 > 27 | 27 > 27 / 5 > 27 / 5 > 27 |
| 1x1 pillar at 1 | turn, 28 | 28 > 28 / 21 > 26 / 21 > 26 | 28 > 28 / 5 > 27 / 4 > 27 | 28 > 28 / 20 > 28 / 19 > 28 |
| 2x1 | straight, 27 | 27 > 27 / 27 > 27 / 27 > 27 | 26 > 27 / 26 > 26 / 26 > 26 | 27 > 27 / 27 > 27 / 27 > 27 |
| 2x1 | turn, 28 | 28 > 28 / 28 > 28 / 28 > 28 | 26 > 28 / 27 > 25 / 27 > 25 | 28 > 28 / 28 > 28 / 28 > 28 |
| 2x1 pillar at 2 | straight, 27 | - / 27 > 27 / 27 > 27 | - / 26 > 26 / 26 > 26 | - / 27 > 27 / 27 > 27 |
| 2x1 pillar at 2 | turn, 28 | - / 28 > 28 / 28 > 28 | - / 27 > 25 / 27 > 25 | - / 28 > 28 / 28 > 28 |
| 1x2 | straight, 27 | 27 > 27 / 27 > 27 / 27 > 27 | 25 > 27 / 26 > 24 / 26 > 24 | 27 > 27 / 27 > 27 / 27 > 27 |
| 1x2 | turn, 28 | 28 > 28 / 28 > 28 / 28 > 28 | 27 > 28 / 27 > 27 / 27 > 27 | 28 > 28 / 28 > 28 / 28 > 28 |
| 1x2 pillar at 1 | straight, 27 | - / 27 > 27 / 27 > 27 | - / 27 > 27 / 27 > 27 | - / 27 > 27 / 27 > 27 |
| 1x2 pillar at 1 | turn, 28 | - / 28 > 28 / 28 > 28 | - / 28 > 28 / 28 > 28 | - / 28 > 28 / 28 > 28 |
| 2x2 | straight, 27 | - / 25 > 27 / 25 > 27 | - / 22 > 27 / 21 > 27 | - / 26 > 27 / 26 > 27 |
| 2x2 | turn, 28 | - / 20 > 28 / 20 > 28 | - / 15 > 28 / 15 > 28 | - / 22 > 28 / 22 > 28 |
| 2x2 pillar at 2 | straight, 27 | - / 25 > 27 / 25 > 27 | - / 22 > 27 / 21 > 27 | - / 26 > 27 / 26 > 27 |
| 2x2 pillar at 2 | turn, 28 | - / 20 > 28 / 20 > 28 | - / 15 > 28 / 15 > 28 | - / 22 > 28 / 22 > 28 |
| 3x1 | straight, 27 | - / 16 > 27 / 15 > 27 | - / 9 > 27 / 8 > 27 | - / 20 > 27 / 19 > 27 |
| 3x1 | turn, 28 | - / 6 > 28 / 6 > 28 | - / 3 > 28 / 3 > 28 | - / 7 > 28 / 7 > 28 |
| 3x1 pillar at 3 | straight, 27 | - / 7 > 27 / 6 > 27 | - / 3 > 27 / 2 > 27 | - / 10 > 27 / 9 > 27 |
| 3x1 pillar at 3 | turn, 28 | - / 2 > 28 / 1 > 28 | - / 1 > 28 / 1 > 28 | - / 3 > 28 / 2 > 28 |
| 1x3 | straight, 27 | - / 5 > 27 / 5 > 27 | - / 3 > 27 / 3 > 27 | - / 6 > 27 / 6 > 27 |
| 1x3 | turn, 28 | - / 17 > 28 / 16 > 28 | - / 10 > 28 / 9 > 28 | - / 21 > 28 / 20 > 28 |
| 1x3 pillar at 1 | straight, 27 | - / 27 > 27 / 27 > 27 | - / 27 > 27 / 27 > 27 | - / 27 > 27 / 27 > 27 |
| 1x3 pillar at 1 | turn, 28 | - / 28 > 28 / 28 > 28 | - / 28 > 28 / 28 > 28 | - / 28 > 28 / 28 > 28 |
| 3x2 | straight, 27 | - / 2 > 27 / 2 > 27 | - / 0 > 27 / 0 > 27 | - / 11 > 27 / 10 > 27 |
| 3x2 | turn, 28 | - / 5 > 28 / 5 > 28 | - / 3 > 28 / 3 > 28 | - / 6 > 28 / 6 > 28 |
| 2x3 | straight, 27 | - / 4 > 27 / 4 > 27 | - / 2 > 27 / 2 > 27 | - / 5 > 27 / 5 > 27 |
| 2x3 | turn, 28 | - / 2 > 28 / 2 > 28 | - / 0 > 28 / 0 > 28 | - / 12 > 28 / 11 > 28 |
| 2x0 | straight, 27 | 27 > 27 / 23 > 23 / 23 > 23 | 27 > 27 / 27 > 27 / 27 > 27 | 27 > 27 / 27 > 27 / 27 > 27 |
| 2x0 | turn, 28 | 28 > 28 / 28 > 28 / 28 > 28 | 28 > 28 / 28 > 28 / 28 > 28 | 28 > 28 / 28 > 28 / 28 > 28 |
| 3x0 | straight, 27 | - / 23 > 27 / 23 > 27 | - / 17 > 27 / 18 > 27 | - / 23 > 27 / 23 > 27 |
| 3x0 | turn, 28 | - / 0 > 28 / 0 > 28 | - / 0 > 28 / 0 > 28 | - / 0 > 28 / 0 > 28 |

Three long and up half a block beside posts (`m5-*`): straight 24 of 27 before, 27 after; out of a turn 0 of 28 before, 28 after, for each kind of post. It was the brake there too. `4x0` beside posts is not offered.

## The starts that are lost

14 lines land less often, by 1 or 2 starts. Counted start by start, with every repeat, 50 that landed no longer do. The 14 lines are 4 cases; a pillar at 2, a post at the feet or the head only and `SPRINT` give the same starts again.

| Case | Before | After | Starts lost | Starts won |
| --- | --- | --- | --- | --- |
| `1x2` beside a wall, straight, `SPRINT` and `FASTEST` | 26 of 27 | 24 | 18, 19, 20 | 4 |
| `2x1` beside a wall, out of a turn, `SPRINT` and `FASTEST` | 27 of 28 | 25 | 18, 19, 20 | 4 |
| `2x1` beside a pane at its feet only, straight, `WALK` | 27 of 27 | 26 | 14 | none |
| `1x2` beside a pane at its feet only, out of a turn, `WALK` | 28 of 28 | 27 | 14 | none |

`2x1` beside a wall, straight, and `1x2` beside a wall, out of a turn, trade one start for another at `SPRINT` and `FASTEST`: 23 lost, 14 won (22 won for `2x1` with a pillar at 2).

- **Beside a wall:** the body lands, touches the wall 3 ticks before the ground, turns round for the aim, and coasts to 1.18 to 1.19, where 1.2 still stands (`2x1`, starts 18 to 20). The band beside a wall is the narrowest.
- **Beside the low pane:** the body meets it 0.12 above the landing, steps onto its top, walks back and falls short.

Both come from the heading in the air and the step up, which this story leaves alone. They are in `deferred-work.md`.

## What still misses

`1x1` round a pillar out of a turn: 26 of 28 beside a fence and 27 beside a wall, so 1b of Story 9.4 lands 108 of 110 over a fence and a pane, against 48 before and 105 with the swing. These misses (starts 3 and 7, and 7) never meet the post: fast along the band's free axis, the body passes beside it and is at z 1.80 to 1.81 just above a landing that holds it to 1.8. The brake counts the band's axis only.

A pane with no arms, two blocks high, measured later at `FASTEST` (`m6-*`): `1x1` round a pillar, `2x2`, `3x2` and `2x3` land every start, straight and out of a turn; before, 5, 26, 10 and 5 of 27, and 19, 22, 6 and 11 of 28. The hop up one block past a ladder, out of a turn, lands the same 94 of 224.

The rest is in `deferred-work.md`, four new entries: posts met high in the air, a pane one block high, a path that goes on through its post, and the `1x1` above.

## Proofs

| Proof | Result |
| --- | --- |
| `PathWalkerHopTest`, three new tests | All three fail on today's walker. The one toward -z also fails with `band.to()` in place of the choice by direction. Pass now, 3 runs |
| `HopBesidePostsIT`, two new tests | On today's walker 38 and 30 walks miss; pass now, 3 runs |
| `:core:test`, `HopInATurnIT`, `LandingCeilingIT`, `OneBlockLandingIT`, `PathWalkerIT` | Pass |
| `ParkourReachIT` with `-Pnekotine.measurePhysics`, once | Pass, 7 tests |
| The sweep's sample against the reference, and `Vi6ParkourIT` | All five files the same |
| Lockstep, sample and `Vi6ParkourIT` | 18,237 calls, no difference |
| Lockstep, the test classes above and the courses of Story 9.4 | 426,299 calls; 2,311 walks differ, each first where today's walker brakes onto a landing with a band and the new one does not |

On the final code, once, after the review: NekotineCore `build integrationTest -Pnekotine.measurePhysics`, 667 unit and 311 integration tests, none failed or skipped; Vi6Clean `build integrationTest -Pvi6.fullSweep`, 122 and 228, none failed or skipped. All ten sweep reports, full and sample, are the same as before the story, byte for byte: no pair lost, no trace changed.

In the lockstep, a walk is no longer compared after its first difference: 87,146 calls.

## Departures

- The fix is not the smallest one the spec hoped for, "a landing's own posts count as what catches the body": it lost 493 starts on 40 lines.
- "No backward key onto a landing beside posts" is not true, and not wanted: a hop too fast for its posts still brakes. The unit test holds a speed that braked before and does not now, a higher one that still does, and a body that a pillar holds.
- "No shape may land less often" is not met: see the starts that are lost.
- `HopBesidePostsIT` asserts 1b out of a turn beside a pane only.
- The starts lost were accepted by the orchestrating session: curing them takes the heading in the air or the step up, not the brake.
