---
title: 'The walker follows a list of points'
type: 'refactor'
created: '2026-12-27'
status: 'in-progress'
context: []
---

## Intent

**Problem:** `PathWalker.Track` is a record of parallel arrays that share one index. Many entries mean something only when another array says so: a reader has to know that `gapLo` counts only where `aimed`, `plateLo` only where `plates`, and what sets `leaves` and `plates` apart.

**Approach:** item [02](../refactors/02-track-as-a-list-of-points.md). `Track` keeps `source`, `world`, `reaches` and a list of points. A point says where it is, where the body aims, how it is reached, its band or none, its plate or none.

**Non-goals:** any change in what is computed or pressed, moving the reading of plain paths apart (Story 9.6), a class per kind of move, an interface.

## Settled

- The types are private and nested in `PathWalker`. No object is made while ticking: the points are built once, with the path.
- An optional part replaces a flag: no band means the body aims at the centre; no plate means no plate. No value can be read where it means nothing.
- **`leaves` and `plates`** become one thing, the point's plate, which also says whether the body aims at it. A post may take that aim over; the plate still ends where it ends.
- A band is the same thing for a post and for a leaf: an axis and two ends. `Hop.Band` says just that, so it is used if it reads well; if it does not, the spec says why.
- Questions about a point (`isDrop`, `isGap`, `isDiagonal`, `needsGround`) live on the point and are worked out when the track is built.
- A method that takes an index only to read arrays takes the point. `cursor` stays an index.
- The reading of a path builds its points in one go where it can. If a later pass has to change an earlier point (posts share their band with their neighbours), what is unfinished stays in local variables of the reading, and a point is made once, finished.

## Proof

- Search answers of the 45,320 pairs: unchanged by nature, the search is not touched. Its files are the same.
- Old and new walker in lockstep, as in Story 7.27: no difference at all, over the sweep's sample, the hop courses and the unit tests.
- `*-traces.txt` and `*-moves.txt` of the full sweep the same as the baseline, byte for byte.
- No test is edited. None names `Track`.

## Open work

List the entries of `deferred-work.md` that name `PathWalker`, each a non-goal.
