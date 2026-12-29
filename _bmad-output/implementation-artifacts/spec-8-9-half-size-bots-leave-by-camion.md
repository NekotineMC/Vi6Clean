---
title: 'Half-size bots leave by Camion'
type: 'bugfix'
created: '2026-12-29'
status: 'done'
route: 'dispatch'
baseline_commit: '87afd6a (Vi6Clean), d14d7fe (NekotineCore)'
---

## Intent

**Problem:** Since Story 8.8 a thief with the `minifier` rune gets nearly everywhere, but never out by Camion, and a few other spots still make it fall or stop.

**Approach:** Second half of option B of `half-size-bots-report.md`. Each miss is traced, then cured in `PathWalker`.

**Never:** Change the path search or the measured jump tables (Epic 10). Lose a route that arrives today, at either size.

## Open work that names this story

- [x] `deferred-work.md`, Story 7.30: full-size bots slide off the ledge at `112 14 142 -> 110 14 142`. No entry names 8.9, but the epic's trace points there. Closed: the same cure serves both sizes.
- The open action items of `sprint-status.yaml` do not name 8.9.

## Camion: three causes, not two

**1. The ledge, `119 14 142`.** The body lands at z 142.42 and heads for its aim at 143.0. It moves 0.22, then 0.25, then 0.26 a tick toward it, and is at 143.15 before it turns. There its box leaves the ledge.

*Cure:* past posts on a ledge, the walker reckons the next step across. If the tick after could not hold the body on the ledge, it steers so that the body coasts to rest on its aim, and the rest of the push goes along the ledge.

**2. The foot of the ladder, `111 10 147`.** The fall recorded there is a drop of one block, and the body climbs again. One route of the 45 did end there: a body 0.9 high slid under the wall that carries the ladder, where it cannot jump.

*Cure:* a body less than a block high jumps into the rungs from the middle of the cell, where there is room for it under their wall.

**3. The vines at the end, `104 15 142 -> 104 15 143`.** Seen only once the ledge was cured: all 45 routes then failed here. Half the gravity makes the climb a third faster. The body rose out of the top of the vine before it was across to the next one.

*Cure:* on its way across, the body lets go of the wall when one more press would carry it out of its cell.

## The other misses: all cured

| Spot | Cause | What the walker does now |
|---|---|---|
| Hop after a small step down, 32 starts | The body leaves the higher floor and falls so slowly that it glides over the one block it should jump from | It leaps on its last tick with ground, if the fall would carry it over |
| `108 10 188`, the same on the map | On stairs, the narrow box leaves the upper half 0.15 past the centre, and jump was pressed at 0.3 | It leaps from the upper half before its box leaves it |
| Plate at its own block's edge, `137 13 175` | The body stands beside the plate. The walker only looked at the stairs behind it, low enough to step on | It jumps over the plate in its way |
| Stairs from the wrong side, `110 9 187` | The high half faces the body: a full block, taken for half a one. The walk went back and forth and never ended `STUCK` | Stopped by a rise it cannot step up but can jump, it jumps |
| Area `121 13 156` | The plate shape again. The box left the plate 1.205 blocks from the step, and the walker jumps within 1.2. From the other side the body flew over the plate, which counted as reached | It jumps before it leaves a plate, and lands on one its next jump has to start from |

## Before and after

| | Before | After | Full size |
|---|---|---|---|
| Half-size routes that arrive, of 844 | 778 | **844** | 841 |
| Out by Camion, the report's 45 | 0 | **45** | 45 |
| Mean way out by Camion | never | 383 ticks | 358 ticks |
| To and from `121 13 156`, of 411 | 281, and 1 without end | **411** | no path to it |
| Hop courses, of 2,545 | 2,504 | **2,536** | 2,545 |
| Starts on the Camion ledge that fall at `FASTEST`, of 240 | 3 | **0** | 14 before, **0** now |
| Whole jobs: got out | 96 / 96 | 96 / 96 | 96 / 96 |
| Theft to way out, median | 534 ticks, 27 s | **482 ticks, 24 s** | 448 ticks, 22 s |
| Theft to way out, mean | 964 ticks, 48 s | **505 ticks, 25 s** | 477 ticks, 24 s |
| Theft to way out, slowest tenth | from 2,165 ticks | from 621 ticks | from 579 ticks |

The jobs are 96 seeds from all spawns, each played at both sizes on both codes. That is why the numbers before differ from those of Story 8.8, which played 12: 530 to 600 at the median. The capture itself still takes a half-size thief twice as long: that is a rule of the game.

The nine hop courses that still count as missed are those of `floor-that-goes-on.txt`. They land; the body brakes, and rightly (spec 8.8).

## Full size

841 of the same 844 routes arrive, before and after. **45 walks differ, all on their way out by Camion, and all first differ on the ledge at `119 14 143`.** They steer aside there and arrive 1 to 128 ticks sooner; the 128 is a body that used to fall. The other 799 are the same at every tick, positions and keys. The full sweep's lists of known failures for full size are unchanged.

## What the half-size sweep still shows

99 lines before, 90 now. Two lines are new, and neither is a lost route: both are met on routes whose body used to stop earlier. They are the ladder foot met from `110 9 150`, and the row of trapdoors at `140 10 187`. Both bodies fall back, go on and arrive. Both spots are in `deferred-work.md`.

## Tests that stay

- `PathWalkerSmallBodySpotsTest`: 11 tests, one per cause. 10 fail on the walker of `d14d7fe`; the last guards a slow body beside posts, which must not be steered.
- `OneBlockLandingIT` has no known half-size miss left: its list is gone, so one that comes back fails.
- `Vi6HalfSizeThiefIT` also walks out by Camion from every area with a way there, 100 routes, fails on a fall off the ledge, and no longer leaves out `121 13 156`.
- `Vi6RouteSweepIT`: the two half-size lists.

## Review Triage Log

Pass 1, 2026-12-29: one independent reviewer, who read the code and ran nothing. No high finding.

| # | Finding | Verdict | Route |
|---|---------|---------|-------|
| 1 | The glide over a take-off is reckoned too long, so a full-size body may leap early off a slab | medium | patch, unit test |
| 2 | The same reckoning uses the limits of a straight hop for a diagonal one | low to medium | patch |
| 3 | A sprint-jump pressed on a tick that steers aside is pushed the wrong way | medium | patch: none on such a tick, unit test |
| 4 | The ledge is looked for beside the point only, not beside the body | low to medium | patch |
| 5 | The push back is reckoned at a sprint for a hungry body | low | patch |
| 6 | A body down in a gap also gets the heading for the ledge | low | patch: only on the point's level |
| 7 | A carpet on the take-off counts as a higher floor | low | patch |
| 8 | The test of stairs on a line never takes a line | medium | patch. The new test found a fault: the stairs a line meets need not be a point of the path |
| 9 | The ledge test does not check the way along it, nor the other axis and side | medium | patch |
| 10 | The normal bodies of the tests only step 1.1 | low to medium | patch: 0.6 too |
| 11 | `Vi6HalfSizeThiefIT` stays green when a thief falls off the ledge and comes back | low to medium | patch |
| 12 | Three comments are broken or out of date | low | patch |

## Verification

On the final code, 2026-12-29, everything 3 times in a row, as this is the last story of Epic 8. All green, no failure to explain:

| Check, 3 rounds | Tests |
|---|---|
| NekotineCore `build` and full `integrationTest` | 1,029, of which 9 measurements skipped by flag |
| `ParkourReachIT`, `-Pnekotine.measurePhysics` | 7 |
| Vi6Clean `build` and full `integrationTest` | 348, of which the 2 full sweeps skipped by flag |
| Full route sweep, both sizes, with the samples | 4 |

**On the dev server, 2026-12-29,** one human and five bots, 3v3, build of `4483752`, two thieves with the `minifier` rune. The human found the result alright. The log has no error and no message of a stuck bot.

The round was short, 69 s of infiltration: guard bots killed two of the three thieves, no artefact was stolen, and the log does not say by which exit a thief left. The human watched one bot leave by Camion: it got out alright, but a shortcut would have been much faster (see `deferred-work.md`, this spec: it is the path search, for a bot of any size). The way off the covered counter (Story 8.7) is shown by the tests only.
