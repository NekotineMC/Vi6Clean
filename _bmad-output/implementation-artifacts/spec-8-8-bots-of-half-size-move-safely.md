---
title: 'Bots of half size move safely'
type: 'bugfix'
created: '2026-12-29'
status: 'in-review'
route: 'dispatch'
baseline_commit: '6feeed8 (Vi6Clean), 576011b (NekotineCore)'
---

## Intent

**Problem:** A thief bot with the `minifier` rune is half as big, falls half as fast and steps half as high. The walker takes it for a full-size body. It leaves by two of the five exits, gets stuck at two of the seven spawns, and can stay in the water of Jardin for good (`half-size-bots-report.md`).

**Approach:** Option B of the report, first half. `Body` tells its size and its gravity, a normal player's by default. `PathWalker` reads them, with the step height, on each tick.

**Never:** Change the path search or the measured tables (Epic 10). Chase what is left to Story 8.9: Camion, the hop after a small step down, the plate at its own block's edge, stairs from the wrong side.

## Open work that names this story

- [x] `deferred-work.md`, Epic 7 retro F6: bodies of half size are not in the route sweep. They are now, with their own lists of known failures.
- The open action items of `sprint-status.yaml` do not name 8.8; all are done.

## The fix

`Body.getScale()` and `Body.getGravity()` are default methods with a normal player's values, 1 and 0.08. `BotControlPort` reads the `SCALE` and `GRAVITY` attributes. `PathWalker` asks for them where it needs them and keeps neither, by the causes of the report:

| Cause | What now follows the body |
|---|---|
| 1. A bobbing small body does not count as floating | The depth it floats at |
| 1. It hangs for good with no key held | An answer that waits for a body in the air to land is taken after the stuck delay. Before, the wait had no end |
| 2. Aims that only hold a wide body | The bands of plates and of posts, a hop's landing beside posts included, and every test of its box |
| 3. Turning back in mid-jump | A point counts as flown over up to the height of the body's jump, not one block |
| 3. Flights reckoned too short | The two flights the walker simulates, and the stretch a sprint-jump needs |
| 4. Staying in a hole | In front of a landing it cannot step up to but can jump up to, a body on the ground jumps |

- **The size may change on the way.** A path's aims depend on the body's width, so the path is read again when the size changes. A straight line is given up when the step height is no longer the one its jumps were chosen for: this was the explained EMP failure of the report.
- **A hop's band stays a normal player's** in `Hop`, since the search makes it. The walker moves it by the difference in half width, toward the posts.
- **A body with no gravity** (the portable teleporter) never comes down, so a simulated flight would never end. Flights reckon with 0.01 at least, vanilla's gravity under slow falling.
- `BlockModel.postGap` takes a half width. The old signature stays, for a normal player.
- The jump out of a gap holds for every body: at a step height of 0.6 a full-size one also jumps out of a hole one block deep. In Vi6 a full-size thief steps up 1.1 and never needs it.

## The full-size walk that ended a tick earlier in the trial

`ENTERING WALK 189 10 93 -> 197 9 120`, 212 ticks, 211 in the trial and in this version. **A big dripleaf, not the walker.** In the measurement both sizes walk a route side by side, and both land on the dripleaf at `196 9 117`. It tilts 10 ticks after the first body steps on it. The half-size partner now lands on it at tick 191 instead of 193, so the leaf gives way under the full-size body at tick 201, while that one still walks off it, and it drops onto the next floor a tick sooner. Up to there the two walks are the same.

Walked by the full-size body alone, that route and the 843 others are the same before and after, at every tick and every position. The full sweep, whose bodies walk alone, is the same byte for byte too.

## Before and after

Today's code was measured again first, since Story 8.7 came in between: it gives the report's numbers.

| Half size | Before | After |
|---|---|---|
| Routes that arrive, of 844 (full size: 841, the same ones) | 640 | **778** |
| Out by Jardin, `WALK` and `FASTEST` | 40 / 79 | **79 / 79** |
| Out by Secretariat | 0 / 39 | **39 / 39** |
| In from Hangar | 18 / 36 | **36 / 36** |
| In from Secretariat | 17 / 38 | **38 / 38** |
| Out by Camion | 0 / 45 | 0 / 45 |
| The 446 other routes of the report's sample | 446 | 446 |
| `FASTEST` against full size, routes that arrive before and after | +12% | +6% |
| Hop courses (full size: 2,545 / 2,545) | 2,368 | **2,504** |
| Whole jobs: got out | 12 / 12 | 12 / 12 |
| Theft to way out, median (full size: 440 ticks, 22 s) | 1,006 ticks, 50 s | **600 ticks, 30 s** |
| Theft to way out, mean (full size: 455 to 495 ticks) | 1,106 ticks | 1,083 ticks |
| Time to get in, worst | 125 ticks | 54 ticks |
| Flights from a guard: hit within 30 s, median | 34 / 37, 25 ticks | 34 / 37, 25 ticks |

No route of either size that arrived before is lost. The mean hardly moves because 5 of the 12 thieves try Camion, which costs them about 1,900 ticks: Story 8.9.

The 66 routes left: Camion 45 (2 of them fail on the way there), the stairs and the small step down at `108 10 188` and `110 9 187`, and the trapdoor plate at `137 13 175`.

## What Story 8.9 should know

- **Camion, `119 14 142`.** The body turns from z 142.4 toward its aim at a full sprint, passes z 143.15 where its box leaves the ledge, and falls. The aim is right; the sideways step is too fast. This is the known slide of full-size bots there (`deferred-work.md`, Story 7.30), with a ledge half as forgiving. Slowing the step across a post's band near its edge should serve both.
- **It then falls again further on**, up the climb at `111 10 147 -> 112 15 147`, so curing the ledge alone may not be enough. 22 falls in 2,000 ticks, half at each spot.
- **The small step down** is the only miss left in the hop courses: 32 starts of 432 in `half-size/one-block-straight.txt`. The body falls half a block in 5 ticks, glides over the block it should jump from, and falls or gets stuck behind it.
- **The nine others of the courses** (`floor-that-goes-on.txt`) land. They brake, and rightly: past a landing of 2 by 2 the floor goes on to one side, which holds a wide box and not a narrow one.
- **The area `121 13 156`** is offered to a small step height only (212 routes, never walked by the report). The body misses the way in at `122 11 158 -> 122 12 157`: it lands between two trapdoor plates under a hatch, whose ceiling stops the jump out. The plate shape again. A thief that roams there ends stuck and picks another goal. `Vi6HalfSizeThiefIT` names it as its one exception.
- **The known failures of the half-size sweep** are the list to work from. The sweep gives no new path to a body off its route, so it shows more misses than a game: many of them "went on and arrived".
- **A walk can still go round without end**, at the stairs of `110 9 187`: the point changes back and forth, so the stuck count starts anew. That is not the hang in the water, which is cured.

## Verification

On the final code, 2026-12-29:

| Check | Result |
|---|---|
| NekotineCore `build`, `integrationTest` | green, 331 tests, 9 of them measurements skipped by flag |
| New unit tests, `PathWalkerBodySizeTest` | 16; 15 fail on the old walker, the last guards the new code against a flight without end |
| The changed classes of NekotineCore | green, 3 times in a row |
| `ParkourReachIT`, `-Pnekotine.measurePhysics` | green |
| Vi6Clean `build`, `integrationTest` | green, 227 tests, the two full sweeps skipped by flag |
| `Vi6RouteSweepIT`, `Vi6HalfSizeThiefIT` | green, 3 times in a row |
| Full route sweep, full size | the same as before, byte for byte: 45,320 routes, 365 walked, every tick |
| Full route sweep, half size | green against its new list: 23,690 routes, 356 walked |

**What the lasting tests add:** about 80 s to the 200 s of NekotineCore's suite, 70 s to the 220 s of Vi6Clean's, and 3 minutes to the full sweep, which runs on request.

## Review Triage Log

Pass 1, 2026-12-29: one independent reviewer, who read the code and ran nothing.

| # | Finding | Verdict | Route and evidence |
|---|---------|---------|--------------------|
| 1 | The half-size lists of the sweep are not in the tree | right, known | added |
| 2 | The brake beside posts uses the band of a wide body | medium | patch: the leap keeps the moved band. It cured the last 5 misses beside a fence |
| 3 | A body runs on over its take-off up to 0.8, where a narrow box has left it at 0.65 | medium | patch, unit test |
| 4 | The jump out of a gap dies in front of a trapdoor's plate: pushed against it, the body counts as braked and lets go of forward | medium | patch: no brake for the plate until it lands, unit test |
| 5 | The lists of known hop misses do not say how a walk missed, so a worse failure stays green | medium | patch: the status and the brake are part of each line |
| 6 | Reading a path again is unsafe for a vanilla mob's path, whose points may change | low | patch: the points are kept from the first reading |
| 7 | The delay for an answer that waits in the air counts on from an older count | low | patch: it starts at 0 |
| 8 | `Vi6HalfSizeThiefIT` skips routes with no path in silence, and does not check that its thieves are small | low | patch: their exact number, and the size |
| 9 | The moved band is wrong on a floor narrower than a block that ends it | low | deferred, no known case |
| 10 | A body bigger than 1.67 is never inside a scaffolding column | low | left: such a body does not fit one; the guide says that paths are not made for it |
| 11 | A body on a carpet with a jump just under a whole number of blocks does not count a point as flown over | low | left: costs speed only |
| 12 | `postGap` with five parameters only forwards | low | kept: public API, and the search's own call |
