---
title: 'The walker follows a list of points'
type: 'refactor'
created: '2026-12-27'
status: 'review'
context: []
---

## Intent

**Problem:** `PathWalker.Track` is a record of parallel arrays that share one index. Many entries mean something only when another array says so: a reader has to know that `gapLo` counts only where `aimed`, `plateLo` only where `plates`, and what sets `leaves` and `plates` apart.

**Approach:** item [02](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/02-track-as-a-list-of-points.md). `Track` keeps `source`, `world`, `reaches` and a list of points. A point says where it is, where the body aims, how it is reached, its band or none, its plate or none.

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

## What a point is now

`Track` is `source`, `world`, `reaches` and a list of `Point`. All types are private and nested in `PathWalker`.

| Part of `Point` | Says | When there is none |
|---|---|---|
| `x`, `y`, `z` | The block of the body's feet | |
| `aimX`, `aimZ` | Where the body aims | |
| `band` (`Hop.Band`) | Where the body's centre must be to reach the point, past a post or on a plate. It aims at the middle | Anywhere in the block; the body aims at the centre |
| `plate` (`acrossX`, `low`, `high`, `aimedAt`) | The leaf's plate it stands on, from where to where the body's centre may be on it, and whether the body aims at it | The point is on no plate |
| `sneak`, `climb`, `drop` | How the body takes the point | |
| `hop` (`Hop`) | What the path says of its parkour hop. Also there where the body does not leap, if another maker of paths names a hop to the next block | The path names no hop |
| `leap` (`diagonal`, `seam`, `pillar`) | How the body leaps to it: off both axes or not, where it presses jump, what it swings round | The body does not leap to it |

- **`leaves` and `plates`** were "aims at the plate" and "is on a plate". They are `point.aimsAtPlate()` and `point.plate() != null`. Where posts took over the aim, `aimedAt` is false and the plate keeps its ends, which the seam needs.
- **`Hop.Band` serves** for posts and leaves: an axis and two ends. A landing's band goes from the path into its point as it is. The walker had its own axis, `alongX`, the opposite of `Hop.Band`'s `acrossX`. Only `acrossX` is left.
- **The reading** keeps positions, hops, leaps, plates and bands in local variables while posts share their room with their neighbours, then makes each point once, after the one before it.
- `shared(a, b)`, the common part of two bands, replaces the same comparison written three times.
- In a leap the two points are `takeOff` and `landing`; elsewhere the point at the cursor is `next` and the one before it `behind`. `from` and `to` are only the ends of a band.

| | Before | After |
|---|---|---|
| Components of `Track` | 21, 18 of them arrays | 4 |
| Components of `Point`, `Plate`, `Leap` | | 12, 4, 3 |
| Lines of `PathWalker.java` | 2979 | 3010 |
| Lines of `readTrack` | 276 | 263 |

The file is longer by the Javadoc of three small types, and by lines that name the points.

## Proofs

Old is the walker of `bot`, new is this one. In lockstep both read the same body, and every key, look, click, search, status, path and thrown error of each call is compared. All of it was run again on the final code, after the review; the numbers are of that run. A server run makes a few calls more or less each time, as searches land on other ticks. Count files: `build/9-5/counts/`.

| What | Result |
|---|---|
| Lockstep, the 661 unit tests of `core` | 3,009 calls, no difference |
| Lockstep, `PathWalkerIT`, `HopInATurnIT`, `LandingCeilingIT`, `OneBlockLandingIT`, `HopBesidePostsIT` and the throwaway hop courses of Story 9.4 | 413,336 calls, no difference |
| Lockstep, the sweep's sample and `Vi6ParkourIT` | 18,235 calls, no difference |
| Old and new reading of the same path, part by part, on 1,060,000 random worlds, each path with its hints and as a plain one, from three body places | 7,440,000 readings, 19,274,796 points, no difference. 2,662,383 points have a band, 1,572,624 a plate (40,671 not aimed at, 40,020 of them with a band across the plate's other axis), 2,558,409 a leap, 73,629 a pillar, 46,935 a seam pressed early |
| The sweep's sample against `baseline-9-5` | Its five files are the same, byte for byte |
| `:core:test` | 661 green after each commit of the walker; 1.0 s before and after |
| `PathWalkerIT` 96, `HopInATurnIT` 3, `LandingCeilingIT` 2, `OneBlockLandingIT` 4, `HopBesidePostsIT` 4 | Green |
| `ParkourReachIT` with `-Pnekotine.measurePhysics` | Green, 7 tests |
| `Vi6NodeBudgetIT`, three runs each, in turn, before the review | 5.1 to 5.2 s with the new walker, 5.1 to 5.3 s with the old one. It times searches only and never walks |

The old reading kept the plate's own axis in a local variable only. The throwaway copy of the old walker hands it out, so the axis is compared for every plate, also where posts took over the aim.

No test is edited.

**Nothing new is allocated in `tick`:** by reading, the diff adds no `new` outside `readTrack` and the two helpers it calls (`shared`, `besidePosts`), and the loops over points go by index, so they make no iterator.

## Review

An independent review found no change of behaviour. Its findings are about reading, and all are fixed, with no change of logic.

| # | Finding | Fix |
|---|---|---|
| 1 | `from` and `to` were both the points of a move and the ends of a band | `takeOff` and `landing`, `behind` and `next`; a plate goes from `low` to `high`; the indexes of `readTrack` are `firstBeside` and `lastBeside`. `behind` and not `last`: `last` is already the index of the path's last point |
| 2 | `gap` was set for a diagonal hop too | `Point.leap`, record `Leap`. The key of `leapMisses` is `LeapEnds`, its field `pressedLeap`. `hop` says where it is set without a leap |
| 3 | A comment broken by the formatter | Rewrapped; it was the only one |
| 4 | Two `drop`s and two `hop`s in `readTrack` | `fromAbove`, `parkourLeap`, and `landingBand` for the band of its landing |
| 5 | `plates` held bands | `plateBands` |
| 6 | What a plate's ends are | In `Plate`'s Javadoc and in `runUp`; `edge` is `takeOffPlate` in the seam |
| 7 | When a pillar is null | Its Javadoc names the landing among posts |
| 8 | `Hop.Band` spoke of posts only | Its Javadoc is wider; `Hop.band` is still for posts |
| 9 | `inBand` needs a band | Said in a line |

## Full checks, once, on the final code

2026-12-27, with `bot` as of `794919d` taken in, each run on a freshly staged server.

| | Result |
|---|---|
| NekotineCore | `gradlew build` green, 661 unit tests; whole integration suite with `-Pnekotine.measurePhysics` green, 308 tests, none skipped |
| Vi6Clean | `gradlew build` green, 122 unit tests; whole integration suite with the full sweep green, 228 tests, none skipped |
| Full sweep against Story 9.4 | All ten reports the same, byte for byte: traces (90,686 lines), moves, failed walks, summary, known failures |
| Full sweep against the baseline before Story 9.4 | The same, but for the parts of each hop that 9.4 added to `*-moves.txt` |

Story 9.4's last full run had started in the world of the run before it, a fault of the harness since fixed. This sweep confirms its comparison on a fresh world.

## Departures

- **`hop` stays on the point, not in `leap`.** A path of another maker may name a parkour hop to the next block along an axis, which is no leap. Today the walker does not climb such a point as a bank, and that stays.
- `isGap`, `isDrop` and `isDiagonal` are `leap != null`, `drop` and `leap.diagonal()`, worked out with the track. `needsGround()` combines two of them when asked.
- `reached` and `lineMayPass` keep an index: they look at the point before. `distanceTo`, `horizontalDistanceTo` and `inBand` moved onto the point.

## Not checked

- Allocation was read, not measured.

## Open work

Open entries of `deferred-work.md` that concern `PathWalker`, all non-goals:

| Entry (source spec) | Why not here |
|---|---|
| 7-16: `ThiefBrain.walkFlee` does not use `rewalkTo` | Vi6's brain |
| 7-22: a body that can no longer sprint takes a hop one up that only a sprint makes | A fix to a move |
| 7-23: a body coasts after `ARRIVED` | A fix to a move |
| Epic 7 retro: 26 movement limits with no known map case | Closed as known limits |
| 8-3: a bot whose searches all fail says nothing | No path, so no track |
| 8-4: no test of a carpeted panel beside a plate or a post in front of the walker | A test of the shared block reading |
| 9-4: the brake in the air drops a diagonal landing beside posts short | Story 8.6 |
| 9-4: hops that often miss (past a ladder, under a slab or a trapdoor) | Fixes to moves or to the search |
| 9-4: a rule that returns a null passage leaves a strayed walk WALKING | A fix; the order of `tick` does not change here |
| 9-4: `OneBlockLandingIT.aSprintLandsStraightHops` failed once | Not explained yet; the class ran here, see the proofs |
