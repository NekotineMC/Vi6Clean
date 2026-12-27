---
title: 'A bot lands its diagonal hops beside posts'
type: 'bugfix'
created: '2026-12-27'
status: 'in-progress'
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
