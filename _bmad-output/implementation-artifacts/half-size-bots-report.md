# Half-size bots: what goes wrong, why, and how to fix it

Story 8.8, first part. Measured on 2026-12-28 and 29, Vi6Clean `324c8ea`, NekotineCore `0422566`, map Solar Industries, on the test server. No shipped code was changed. Times are game ticks: 20 ticks are one second.

## Conclusion

**The human was right: the problem is much bigger than slow jumps. A half-size thief can hardly get out of the map.**

- **Three of the five exits a bot can use are out of its reach.** To leave, a thief walks, and runs only where walking finds no way. Done like that, a half-size thief never got out by Jardin (0 of 35), Camion (0 of 44) or Secretariat (0 of 33). Hangar and Livraison work. A full-size thief made every one of these walks.
- **Two of the seven thief spawns are bad starts.** Walking in from Hangar or Secretariat, it got stuck every time (0 of 34; full size 34 of 34). The brain then tries again and gets in, 2 to 3 times later than full size.
- **It can stay trapped for good.** In one whole job of 12, it fell into the pond in front of Jardin with its loot and never got out.
- **Leaving takes nearly three times as long:** 61 s after the theft instead of 22 s (median of 12 jobs each).
- **Between two places inside the map it mostly copes:** 429 walks of 440 arrive, against 439 for full size. The first measurement (60 routes, `dev-server-check-8-1.md`) looked only there. That is why it missed the rest.

**Why:** the walker takes every body for a full-size one. A half-size body is narrower, falls half as fast and cannot step up a block. So it aims at spots that no longer hold it, hangs in the air far longer than the walker expects, and stays in holes that a full-size body simply steps out of.

**Recommended: option B,** the walker reads the size and the gravity of the body it drives. A rough trial of it cured 138 of 204 failed walks and broke none. It needs 2 stories.

One thing is a rule of the game, not a fault: a half-size thief steals in 20 s instead of 10, human or bot, because the capture advances by the thief's size (`Artefact.java:225`).

## 1. The body itself

Raw keys, no walker. Both bodies have the step height of Vi6's map phase (1.1 blocks, halved by the rune).

| | Full size | Half size |
|---|---|---|
| Box, width by height | 0.6 x 1.8 | 0.3 x 0.9 |
| Steps up without a jump | 1.0 | 0.5 |
| Highest step it jumps onto, of those tried | 1.25 | 2.125 |
| Jump height | 1.25 | 2.17 |
| Time in the air, landing level | 12 ticks | 21 ticks |
| Jump length, walking | 1.90 | 3.81 |
| Jump length, sprinting | 3.42 | 6.18 |
| The same, landing 1 block lower | 3.99 | 6.85 |
| Walking, sprinting | 0.216, 0.281 blocks a tick | the same |
| Sprint-jumping, open sky | 0.349 | 0.313 |
| Sprint-jumping under a ceiling 2 blocks up | 0.327 | 0.359 |
| Fall of 3 blocks | 9 ticks | 13 ticks |
| Fall of 16 blocks | 22 ticks | 31 ticks |
| Fall damage from 10 blocks, where it is on | 7 of 20 health | 7 of 10 health |

- The lengths are the centre's way from the press of the key until the feet are back at the height they left. The orchestrator's reckoning (2.2 blocks, 21 ticks, 6.2 blocks) is confirmed.
- **Under a low ceiling** a sprint-jump goes 1.45 (ceiling at 2), 1.85 (2.5) and 3.09 blocks (3) at full size, and 3.10, 4.14 and 5.67 at half size: there is much more room over a small head.
- Fall damage is off in Vi6's map phase. It counts only for other users of the library.

## 2. Simple courses

39 courses at each pace, 9 starts each, both sizes side by side: floors, 1-wide bridges with turns, corridors, stairs, gaps, ladders, drops, water. The search had a path for 111 of the 117.

**Every walk of both sizes arrived, none fell. But half size is more than 10% slower in 58 of the 111.** Mean ticks:

| Course | Pace | Full | Half |
|---|---|---|---|
| Full blocks up 8 | `WALK` | 74 | **158** |
| Full blocks up 6, two blocks deep | `SPRINT` | 61 | **124** |
| Stairs up 8 | `WALK` | 55 | 57 |
| Stairs down 8 | `WALK` | 66 | 84 |
| Flat floor of 18 | `FASTEST` | 56 | 73 |
| Bridge 1 wide, legs of 5, two turns | `SPRINT` | 55 | 74 |
| 4 gaps of 2 blocks, 1-block floors | `SPRINT` | 71 | 105 |
| Ladder up 7 | `WALK` | 105 | 93 |
| Ladder down 7 | `WALK` | 73 | 68 |
| Swim 8, bank one block up | `WALK` | 83 | 91 |

So the first guess was half right: stairs cost little, but **full blocks cost double**, since each needs a jump of 17 ticks or more.

## 3. The hop courses of NekotineCore

The suite's own courses (`OneBlockLandingIT`, `HopInATurnIT`, `HopBesidePostsIT`, `LandingCeilingIT`), run with both bodies.

| Course | Full | Half |
|---|---|---|
| One-block landings | 432 / 432 | 400 / 432 |
| One-block landings, other hops | 135 / 135 | 135 / 135 |
| Onto stairs | 72 / 72 | 72 / 72 |
| Onto a floor that goes on | 135 / 135 | 135 / 135 |
| Out of a turn, `WALK` | 225 / 225 | 225 / 225 |
| Out of a turn, `SPRINT` | 405 / 405 | 403 / 405 |
| Out of a turn, `FASTEST` | 405 / 405 | 403 / 405 |
| Beside posts, over water | 9 / 9 | 9 / 9 |
| Beside posts, over a fence | 18 / 18 | 14 / 18 |
| Beside posts, up under a slab | 9 / 9 | **0 / 9** |
| Beside posts, up past a ladder | 18 / 18 | **2 / 18** |
| Diagonal beside posts or round a pillar, straight | 72 / 72 | **39 / 72** |
| The same, out of a turn | 70 / 70 | **32 / 70** |
| Under a ceiling | 540 / 540 | 499 / 540 |
| **All** | **2,545 / 2,545** | **2,368 / 2,545** |

## 4. The routes of Solar Industries

**Searches.** All 23,690 routes a thief's brain can ask for, at both step heights. A half-size thief has a path wherever a full-size one has. It is even offered 212 more, all to `121 13 156`, by jumping where the full-size one may only step up; they were not walked.

**Walks.** Both sizes walk the same route at the same time, with the real rune. A body off its path gets a new search, as in the game.

| Set | Routes | Full arrived | Half arrived | Half fell on |
|---|---|---|---|---|
| Sample: one route in 40 | 498 | 497 | 472 | 20 |
| Exits and entrances, drawn at random | 520 | 520 | **365** | **129** |
| Full sweep: 302 routes with all 851 special moves half-size paths use | 302 | 299 | 270 | 17 |
| All, each route counted once | 1,290 | 1,286 | **1,086** | |

Of the 520 walks to an exit or in from a spawn:

| | Pace | Full | Half |
|---|---|---|---|
| Out by Hangar | `WALK` / `FASTEST` | 31 / 31, 41 / 41 | 30 / 31, 39 / 41 |
| Out by Livraison | `WALK` / `FASTEST` | 42 / 42, 35 / 35 | 42 / 42, 35 / 35 |
| Out by Jardin | `WALK` | 35 / 35 | **0 / 35** |
| Out by Jardin | `FASTEST` | 39 / 39 | 39 / 39 |
| Out by Camion | `FASTEST` only | 44 / 44 | **0 / 44** |
| Out by Secretariat | `FASTEST` only | 33 / 33 | **0 / 33** |
| In from Hangar | `WALK` / `FASTEST` | 16 / 16, 17 / 17 | **0 / 16**, 17 / 17 |
| In from Secretariat | `WALK` / `FASTEST` | 18 / 18, 16 / 16 | **0 / 18**, 16 / 16 |
| In from the five others | both | 153 / 153 | 147 / 153 |

- "`FASTEST` only": no walking path leads there, for either size. Couloir is out of every bot's reach.
- **How the 155 walks failed:** 112 ended `STUCK`, 43 were still going round after 2,000 ticks (100 s). 42 of those 43 climb towards Camion, fall, climb again and fall again.
- **Time of the walks that arrive:** 2% longer at `WALK`, 12% longer at `FASTEST`; the worst took 1.8 times as long. At `FASTEST` it is in the air 58% of the time in the exits set, against 32%.
- **How sure:** 30 routes were in two sets. All 60 of those walks ended the same way twice, 59 of them on the same tick.

## 5. A thief's work, with the real brain

**The whole job,** 12 games of each size, same spawns and same seeds, no guard in sight:

| | Full | Half |
|---|---|---|
| Got in | 12 / 12 | 12 / 12 |
| Time to get in, median and worst | 43, 54 ticks | 50, 128 ticks |
| Stole | 12 / 12 | 12 / 12 |
| Time standing for the theft | 198 ticks | 398 ticks |
| Got out | 12 / 12 | **11 / 12** |
| Theft to way out, median | 438 ticks (22 s) | 1,224 ticks (61 s) |

The one that did not get out stole Idole, walked to Jardin and fell into the pond. It was still there 6,400 ticks later (5 min 20 s), when the trial stopped, after 1,241 failed walks. The others that failed at one exit walked on to the next until one worked.

**Fleeing from a guard bot,** 37 spots 5 to 10 blocks apart, up to 600 ticks, until the first hit:

| | Full | Half |
|---|---|---|
| Hit within 30 s | 34 / 37 | 34 / 37 |
| First hit, median | 25 ticks | 26 ticks |

A chase is no worse for the small body. It has half the health, though, so it lives through half as many hits.

**An EMP in the middle of a walk,** the rune off and on again every 100 ticks (an EMP lasts 100), on 200 routes that both sizes finish: 198 arrive.

## 6. Why: the causes, with their traces

Line numbers are those of NekotineCore `0422566`, in `core/src/main/java/fr/nekotine/core/navigation/`. The 204 different routes that half size failed end in 22 places; for each cause at least one walk was read tick by tick.

### Cause 1. A small body never counts as floating: 41 routes

Jardin's pond and the way in from Hangar, at `WALK`. The body drops into the water exactly where its path says, and stays there bobbing until it is `STUCK`:

`y 8.59, 8.53, 8.52, 8.54, 8.60, 8.64 ... 8.74 ... 8.56 ... 8.61`, the path point never counted as reached.

- `PathWalker.java:387`, `AFLOAT_DEPTH = 0.45`: a body floats when 0.45 blocks of water stand over its feet.
- `PathWalker.java:2432` lets it swim up as soon as the water is deeper than 0.4 of its eye height. That is 0.65 at full size, but 0.32 at half size. So it bobs with 0.15 to 0.37 blocks of water over its feet, never 0.45.
- `reached` (`:2333`) waits for a landing on that point, and a body that neither stands nor floats has not landed.

### Cause 2. It aims at spots that hold only a wide body: 55 routes, and most missed hops beside posts

Secretariat's window (39 routes) and the trapdoor above Jardin's pond (16).

- **Jardin, `187 10 102`:** the body aims at x 187.37 and falls past the plate at x 187.36 to 187.38. The plate ends at 187.1875. A half-width of 0.3 still rests on it from there, one of 0.15 does not.
- **Secretariat, `199 13 150`:** the path gives the body x 198.75 to 199.14. A small body stands on that ledge only from x 198.85 on. It also stays 12 ticks in the air instead of 3, swings to 199.29, back to 198.75, and falls four blocks. Then it starts again, three times, and is `STUCK`.
- **Where:** `physics/BlockModel.java:95` (`BODY_HALF_WIDTH = 0.3`), used for the plates in `PathWalker.java:2669`, for the room beside posts in `BlockModel.postGap` (`:622`), which also fills the `Hop.Band` of the search, and for `holds`, `level` and the rest through `PathWalker.java:371`.

### Cause 3. It stays in the air twice as long as the walker reckons: 91 routes, and the slow sprint-jumps

Camion (43 routes), the way in from Secretariat (21), and stepping stones all over the map (18; 4 single cases among them were placed here by where they end, not by a trace), and the stairs at `108 10 188` (9). Four assumptions work together:

- **It turns back in mid-air.** `reached` (`PathWalker.java:2348`) counts a point as passed only while the body is less than 2 blocks above it. A half-size jump rises 2.17. For those ticks the walker still heads for a point the body has already flown over, so it brakes itself. On a flat floor the step falls from 0.31 to 0.08 blocks a tick in mid-jump (ticks 31 to 36 of the course "floor 18"). **This is the slow sprint-jump of fault 2.**
- **The braking reckons with normal gravity.** `GRAVITY = 0.08` (`:360`) in the flight simulations at `:1858` and `:1999`. The body has 0.04.
- **It jumps with too little room.** `SPRINT_JUMP_STRETCH = 5.0` (`physics/ParkourReach.java:104`, used at `PathWalker.java:2050` and `:2135`), while the jump alone is 6.18 long.
- **It expects to touch the ground after a small step down.** A path may go half a block down onto the block it then jumps from. The small body takes 5 ticks to fall that half block, glides past the edge and never gets to press the jump. Seen on the stairs at `108 10 188`, and it is all 32 misses of the one-block landings in section 3. `walk` (`:2103`) does nothing about it.

**Camion, `119 14 142`:** the jump carries the body past the middle of the landing (z 142.5) to z 142.23. It steers back while still in the air, lands moving backwards at 0.24 a tick, slides off the edge at z 143.15 and falls five blocks.

### Cause 4. It cannot step out of a hole: 14 routes, and why so many misses end the walk

- **After a missed hop,** `fly` (`PathWalker.java:1923`) walks on towards the landing "from wherever the flight came down" and presses no jump. At full size the body steps up the block in front of it. At half size it pushes against it until it is `STUCK`. Seen at `115 9 134`: it jumps one step, flies over two blocks of floor, lands in the gap behind, and stays. This is what makes the misses of cause 3 final.
- **Stairs from the wrong side** (3 routes to `113 13 187`): the search and `walk` (`:2111`) read a step up at the low half of stairs, whichever side the body comes from. That is the known limit "Stairs are judged the same from every side" of `deferred-work.md` (Story 7.29). The block `109 9 187` is such a stair: met from its side, at its middle, it is a full block high. The body rocks in front of it and does not even end `STUCK`, because its point changes back and forth.
- **Standing behind an open trapdoor's plate** (11 routes from the area `137 13 175`, 4 of them at `FASTEST`): the body falls into the hole and pushes against the plate at the edge of its own block. `walk` looks at the floor of the next block (stairs, half a block up, so no jump), not at the plate in between, a full block high. In the game few thieves would start from that very spot.

### What is left

3 routes were not traced: two to `171 10 158` and one to `197 9 120`. The trial of option B cured all three.

### Which change of the rune does it

55 failing walks, up to 4 from each place, walked with only some of the values halved. The number still failing:

| Halved | Still failing, of 55 |
|---|---|
| Size alone | 11 |
| Gravity alone | 2 |
| Step height alone | 4 |
| Size and gravity (step height stays 1.1) | 15 |
| Size and step height | 28 |
| Gravity and step height | 23 |
| All three, the rune | 55 |

**No single value explains it; they make each other worse.** A full step height hides most misses, because the body can walk out of them.

### On the search

It gives the small body the full-size paths. That is safe as far as reach goes: the small body jumps further, higher and fits everywhere. But its costs are wrong: a jumped block counts 8 ticks (`astar/AStarSearch.java:145`) and takes the small body 17 or more. So it does not avoid full blocks as it should.

## 7. What changes while a path is being followed

The rune, or an EMP that cuts it (5 s for the tool), changes at once:

| What | Half → full | Noticed by the walker? |
|---|---|---|
| Size of the box, eye height | 0.3 x 0.9 → 0.6 x 1.8, eyes 0.81 → 1.62 | No, except the eye height for swimming |
| Gravity | 0.04 → 0.08 | No |
| Step height | 0.55 → 1.1 | Yes on each step, and in the next search. But no new search is asked for, and a straight line keeps the jumps it was checked with |
| Health | 10 → 20 at most | No |
| Speed of a theft | half → full | Not needed |

**One of the two EMP failures is explained:** at tick 200 the rune comes back, and the body follows a straight line that was checked while it could step up a block. It walks into the block at `153 9 189` and never jumps. The jumps of a line are fixed when it is made (`PathWalker.java:1454`, `PathLine.jumpsBefore`, `:390`). The other ends on a ladder at `166 10 169`; not traced further.

Losing the rune under a low ceiling is no danger today: no path goes where a full-size body does not fit.

### Other effects that change a bot's movement

Found by reading; none was measured. Bots buy nothing, so tools reach them only through a human.

| Effect | Changes | Who can have it |
|---|---|---|
| Generator KoTH taken by the thieves (`LightKothEffect.java:58`) | Walking speed x 0.8 | Bot guards |
| Speed tool (`SpeedHandler.java:37`) | Movement speed +10% | A guard that buys it: humans |
| Portable teleporter (`PortableTeleporterHandler.java:232`) | Gravity, speed and jump to 0 while it works | Guards. Bots get this rune but do not use it |
| Tazer, bear trap (`TazedStatusFlag`) | Every move refused for a time | Bot thieves hit by a human guard |
| Delimiter cage (`DelimiterHandler.java:137`) | A push back from the wall | Bot thieves in the cage of a human guard |
| Pants (`PantsHandler.java:69`) | Sneaking speed | A thief that buys them: humans |
| Asthma (food) | No sprint without food | Bot thieves. The walker handles it |
| Double jump (`DoubleJumpHandler.java:71`) | A second jump | No: bots do not press it |

## 8. What the small body could do and the bot never tries

Counted from the shapes of the blocks, not walked, so read them as an order of size. Only places a thief can get to count.

| | Count |
|---|---|
| Blocks where only the small body can stand (full size: 19,448) | 2,341, of which 583 a sneaking full-size body fits |
| Separate openings of that kind next to a place a thief gets to | 383 |
| ... with two ends that no path joins today | 115 |
| ... that would save a detour of more than 10 blocks | 8 |
| Steps of 1.1 to 2.1 blocks with no path up today | 269 |
| ... with a detour of more than 10 blocks today | 81 |
| Straight jumps of 5 or 6 blocks with no path today | 5 |
| ... with a detour of more than 10 blocks today | 15 |

## 9. Ways to fix it

### A. Leave the step height alone

`step_height_multiplier: 1` in `minifier.yml`: the small thief steps up a block like everyone else.

- **Cures:** 94 of the 204 failed routes, measured. Jardin works again, and nearly always the way in from Secretariat (20 of 21).
- **Leaves:** Camion (0 of 45) and Secretariat (0 of 39) stay out of reach, and so does the way in from Hangar at `WALK` (0 of 18). 15 routes that worked before now fail. In all, 719 of 844 arrive; it is 640 today, 778 with the trial of B, 841 at full size.
- **Cost:** one line, no story, nothing in the library, no risk for full-size bots.
- **But** it changes the rune for humans too, who would get a better one. That is a decision about the game, not about bots.

### B. The walker reads the body it drives (recommended)

`Body` tells its size and gravity, and `PathWalker` uses them for the box, the aims, the length of a flight, the floating depth and the points it flies over. A body down in a gap jumps out of it. The search stays as it is.

- **Cures, from a rough trial** (a throwaway patch of about 100 lines, never committed): **138 of the 204 failed routes, and no route got worse.** The 39 failed walks out by Jardin, the 39 out by Secretariat and the 39 in from Hangar and Secretariat all arrive. `FASTEST` walks take 6% longer than full size instead of 12%. Hop courses: 2,499 of 2,545 instead of 2,368; of the 46 left, 9 land but brake where they should not, and 32 are the small step down.
- **Leaves:** Camion (43 routes), because the trial brakes too early and comes down 0.15 short; it needs a proper reckoning of the long flight. The hop after a small step down (9 routes), the trapdoor plate (11) and the stairs from the wrong side (3). Some walks still fall once and get there at the second try.
- **Stories: 2.** First the body's size and gravity in the walker, with half-size bodies in the hop courses and in the route sweep, which would then guard it. Then the long flight (Camion), the small step down, the plates and the stairs.
- **Library API:** two new methods on `Body` (size and gravity). With default values of a normal player, no other user of the library has to change anything.
- **Risk for full-size bots:** low, and easy to check. In the trial, 843 of 844 full-size walks ended on the same spot, 836 on the same tick; the 8 others wait for a search in mid-walk, whose answer comes at a different tick each time, or differ by one tick. The full sweep compares every tick of every walk.

### C. The search and its tables take a body too

B, and `ParkourReach`, `BlockModel` and `AStarSearch` get the body as a parameter, with every table measured again at half size.

- **Cures:** what B cures, plus better choices: fewer full blocks, longer and higher jumps, and the way into the openings of section 8.
- **Leaves:** nothing known, but it was not tried.
- **Stories: about 5**, by the size of the stories that built these tables: the parameter, the measurements at half size, the hop laws, the openings, the costs.
- **Library API:** breaks. `PathFinder.find` takes a body instead of a step height, `Hop` and `ParkourReach` change.
- **Risk for full-size bots:** high. Every constant that was measured one by one moves.

### Not kept as an option

Holding half-size bots to moves that are safe for them (no hops, no water, no plates). Camion and Secretariat can only be reached by hops, so it would give those exits up for good.

### Recommendation

**B, in 2 stories.** The first story gives back Jardin, Secretariat and the two spawns, and about half of the lost speed. The second one is needed for Camion, which the trial did not cure. The library changes little, and the sweep can show that full-size bots move as before. C would mostly add new abilities, which is another decision; it can come later on top of B. A is worth taking only if you want the rune to change for humans too.

If half-size bots must not spoil games before B is done, the cheap stopgap is that a bot never draws this rune.

## Not measured

- **The dev server and real players.** All of this ran on the test server, as fast as it can. The brain walked at the paces it uses in the game.
- **`PathWalkerIT`, `ParkourReachIT`, `SneakHopIT` and `SwimReachIT` at half size:** their expectations are written for one body.
- **Every route.** 1,290 of the 21,000 or so that have a path were walked. The full sweep covers each special move once, not each approach to it.
- **Drowning.** One half-size body drowned during a first run of the exit walks, which did not record why; most likely its walk was over and nothing drove it any more. In the later runs no body ran out of breath while it walked (288 of 300 at the lowest).
- **Other cases:** the rune at other sizes than half, other maps, several bot thieves in one game.
- **Whether a guard finds a small thief harder to hit or to see.**
- **The openings of section 8** were counted, not walked.

## Where the raw output is

In the shared notes folder of the bots sessions, names starting with `8-8-`: the measuring tests, their raw output, the scripts that made these tables, and the trial patch.
