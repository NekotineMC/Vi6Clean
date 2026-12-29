# Half-size bots: what goes wrong, why, and how to fix it

Story 8.8, first part. Measured on 2026-12-28 and 29, Vi6Clean `324c8ea`, NekotineCore `0422566`, map Solar Industries, on the test server. No shipped code was changed. Times are game ticks: 20 ticks are one second. Story 8.7 came to `bot` afterwards and is not in these numbers; it only changes the aim at a plate beside a low floor.

## Conclusion

**The human was right: the problem is much bigger than slow jumps. A half-size thief can leave by only two of the five exits, and needs more than twice as long.**

- **Three of the five exits a bot can use are out of its reach.** To leave, a thief walks, and runs only where walking finds no way. Done like that, a half-size thief never got out by Jardin (0 of 35), Camion (0 of 44) or Secretariat (0 of 33). Hangar and Livraison work. A full-size thief made every one of these walks.
- **Two of the seven thief spawns are bad starts.** Walking in from Hangar or Secretariat, it got stuck every time (0 of 34; full size 34 of 34). The brain then tries again and gets in, 2 to 3 times later than full size (3 jobs, played twice).
- **It can stay trapped for good.** In one whole job of 24, it fell into the pond in front of Jardin with its loot. From there no search found a way to any exit.
- **Leaving takes more than twice as long:** 51 s after the theft instead of 22 s (median of 24 jobs each, the trapped thief counted as the slowest).
- **Between two places inside the map it mostly copes:** 429 walks of 440 arrive, against 439 for full size. The first measurement (60 routes, `dev-server-check-8-1.md`) looked only there. That is why it missed the rest.

**Why:** the walker takes every body for a full-size one. A half-size body is narrower, falls half as fast and cannot step up a block. **Most often it aims at spots that only hold a wide body** (122 of the 204 failed routes). It also bobs in water without the walker noticing (42), glides past the block it should jump from (26), and stays in holes that a full-size body simply steps out of (14).

**Recommended: option B,** the walker reads the size and the gravity of the body it drives. A rough trial of it gave back every exit and spawn but Camion, and the typical thief got out in 30 s instead of 51. **It needs 2 stories, and the second counts as much as the first:** the thieves that try Camion still lose 55 to 85 s there.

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

So the first guess was half right: stairs cost little, but **full blocks take 1.5 to 2.1 times as long to climb**, since each needs a jump of 17 ticks or more.

## 3. The hop courses of NekotineCore

The suite's own courses (`OneBlockLandingIT`, `HopInATurnIT`, `HopBesidePostsIT`, `LandingCeilingIT`), run with both bodies. A hop counts as missed as the suite counts it: the walk did not arrive, the body came too low, or it braked where it should not.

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
| All, each route counted once (not a picture of the map: 520 were picked at exits and spawns) | 1,290 | 1,286 | **1,086** | |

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
- **Time of the walks that arrive:** 2% longer at `WALK`, 12% longer at `FASTEST`; the worst took 1.8 times as long. On those routes it is in the air 49% of the time at `FASTEST`, against 35%.
- **How sure:** 30 routes were in two sets. All 60 of those walks ended the same way twice, 59 of them on the same tick.

## 5. A thief's work, with the real brain

**The whole job,** 12 games of each size with the same spawns and seeds, no guard in sight. The 12 were played twice: the answers of the search come at slightly different ticks, so no game is the same twice.

| | Full | Half |
|---|---|---|
| Got in | 24 / 24 | 24 / 24 |
| Time to get in, median and worst | 42, 55 ticks | 50, 128 ticks |
| Stole | 24 / 24 | 24 / 24 |
| Time standing for the theft | 198 ticks | 398 ticks |
| Got out | 24 / 24 | **23 / 24** |
| Theft to way out, median | 438 ticks (22 s) | 1,024 ticks (51 s); 61 s in the first 12, 49 s in the repeat |

The one that did not get out stole Idole, walked to Jardin and fell into the pond. In the repeat, the same thief fell in too and got out again. In the first run it bobbed there for about 10 s, came to rest in a bubble column under leaves at `186 9 103`, and did not move until the trial stopped, 5 min 20 s after the fall. In that time it asked for a way out about 1,240 times, and no search found one from that spot. Why none does was not looked for. The others that failed at one exit walked on to the next until one worked.

Full size also has walks that end short, in 6 of its first 12 jobs: mostly because some goals of the map have no way to them for any bot.

**Fleeing from a guard bot,** 37 spots 5 to 10 blocks apart, up to 600 ticks, until the first hit:

| | Full | Half |
|---|---|---|
| Hit within 30 s | 34 / 37 | 34 / 37 |
| First hit, median | 25 ticks | 26 ticks |

A chase is no worse for the small body. It has half the health, though, so it lives through half as many hits.

**An EMP in the middle of a walk,** the rune off and on again every 100 ticks (an EMP lasts 100), on 200 routes that both sizes finish, 193 of them inside the map: 198 arrive. 14 of them ended before the first change.

## 6. Why: the causes, with their traces

Line numbers are those of NekotineCore `0422566`, in `core/src/main/java/fr/nekotine/core/navigation/`. The 204 different routes that half size failed end in 22 places; for each place a walk was read tick by tick, by the author or by the independent reader. The reader's check moved about 70 routes from cause 3 to cause 2.

### Cause 1. A bobbing small body does not count as floating: 42 routes

Jardin's pond and the way in from Hangar, at `WALK`. The body drops into the water exactly where its path says, and stays there bobbing until it is `STUCK`:

`y 8.59, 8.53, 8.52, 8.54, 8.60, 8.64 ... 8.74 ... 8.56 ... 8.61`, the path point never counted as reached.

- `PathWalker.java:387`, `AFLOAT_DEPTH = 0.45`: a body floats when 0.45 blocks of water stand over its feet.
- `PathWalker.java:2432` lets it swim up as soon as the water is deeper than 0.4 of its eye height. That is 0.65 at full size, but 0.32 at half size. So it bobs with 0.15 to 0.37 blocks of water over its feet, never 0.45.
- `reached` (`:2333`) waits for a landing on that point, and a body that neither stands nor floats has not landed.
- It takes the size and the low gravity together: with only one of them halved, these walks arrive.
- **Once it even hangs for good,** on the way from `192 9 108` to `197 9 120`: from tick 88 on the body bobs in the water with no key held, and is not even `STUCK` after 2,000 ticks. By reading: `midFlight` (`:2326`) stays true, so the new path is never taken (`:1136`), and the wait for it skips the stuck count.
- **At Jardin the search is the first cause.** It gives a body with a low step height another path. All 35 full-size walks take a dry hop, `190 9 103` to `190 10 101`; all 35 half-size ones are sent through the pond or over the trapdoor above it. `AStarSearch.java:1701` charges a hop onto a far plate more when the body cannot step up a block, and the dry hop is then too long. Hangar's pond is on the path of both sizes.

### Cause 2. It aims at spots that hold only a wide body: 122 routes, and most missed hops beside posts

Camion (43 routes), Secretariat's window (39), the way in from Secretariat (21), the trapdoor above Jardin's pond (16), and three single ones.

- **Camion, `119 14 142`:** the next point, `118 14 142`, holds a wall, so the walker aims beside it, at z 143.15. The landing ends at z 143.0. A body with a half-width of 0.3 still stands there, one of 0.15 does not. It lands well, between z 142.5 and 142.7, walks back towards its aim, slides off and falls five blocks. **A full-size body does the same walk back, and its width holds it.** With only the size halved and normal gravity, all four walks tried fail the same way.
- **Secretariat, `199 13 150`:** the path gives the body x 198.75 to 199.14. A small body stands on that ledge only from x 198.85 on. It also stays 12 ticks in the air instead of 3, swings to 199.29, back to 198.75, and falls four blocks. After the third such miss the walker gives up (`LEAP_TRIES`, `:252`).
- **In from Secretariat, `201 11 147`:** the landing is the plate of an open trapdoor, x 201.0 to 201.19. The body aims at x 201.37 and falls past it. Full size misses that plate too, and steps up out of the hole.
- **Jardin, `187 10 102`:** the plate ends at x 187.19, the body aims at 187.37 and falls past into the pond.
- **Where:** `physics/BlockModel.java:95` (`BODY_HALF_WIDTH = 0.3`), used for the plates in `PathWalker.java:2669`, for the room beside posts in `BlockModel.postGap` (`:622`), which also fills the `Hop.Band` of the search, and for `holds`, `level` and the rest through `PathWalker.java:371`.

### Cause 3. It stays in the air too long to touch its take-off: 26 routes, and the slow sprint-jumps

Stepping stones all over the map (17 routes) and the stairs at `108 10 188` (9).

- **It glides over the block it should jump from.** A step up counts as done while the body is still in the air at its level (`:2344`), so the walker already heads for the next hop. The small body floats over the stone, comes down behind it, and pushes against the next one. Seen on the ways to `193 10 161`, `114 9 120` and `159 11 112`.
- **The same after a small step down.** A path may go half a block down onto the block it then jumps from. The small body takes 5 ticks to fall that half block and glides past the edge. Seen on the stairs at `108 10 188`, and it is all 32 misses of the one-block landings in section 3. The narrow box adds to it: with normal gravity 2 of 4 still fail there.
- **It turns back in mid-air.** `reached` (`PathWalker.java:2348`) counts a point as passed only while the body is less than 2 blocks above it. A half-size jump rises 2.17. For those ticks the walker still heads for a point the body has already flown over, so it brakes itself. On a flat floor the step falls from 0.31 to 0.08 blocks a tick in mid-jump (ticks 31 to 36 of the course "floor 18"). This costs time, not walks. **It is the slow sprint-jump of fault 2.**

Two more assumptions are wrong for the small body, but no failed walk was shown to come from them: the flight simulations reckon with `GRAVITY = 0.08` (`:360`, used at `:1858` and `:1999`), and a sprint-jump starts with 5 blocks left (`SPRINT_JUMP_STRETCH`, `physics/ParkourReach.java:104`) while the jump alone is 6.18 long.

### Cause 4. It cannot step out of a hole: 14 routes, and why so many misses end the walk

- **After a missed hop,** `fly` (`PathWalker.java:1923`) walks on towards the landing "from wherever the flight came down" and presses no jump. At full size the body steps up the block in front of it. At half size it pushes against it until it is `STUCK`. Seen at `115 9 134`: it jumps one step, flies over two blocks of floor, lands in the gap behind, and stays. This is what makes many misses of causes 2 and 3 final.
- **Stairs from the wrong side** (3 routes to `113 13 187`): the search and `walk` (`:2111`) read a step up at the low half of stairs, whichever side the body comes from. That is the known limit "Stairs are judged the same from every side" of `deferred-work.md` (Story 7.29). The block `109 9 187` is such a stair: met from its side, at its middle, it is a full block high. The body rocks in front of it and does not even end `STUCK`, because its point changes back and forth.
- **Standing behind an open trapdoor's plate** (11 routes from the area `137 13 175`, 4 of them at `FASTEST`): the body falls into the hole and pushes against the plate at the edge of its own block. `walk` looks at the floor of the next block (stairs, half a block up, so no jump), not at the plate in between, a full block high. In the game few thieves would start from that very spot.

### Which change of the rune does it

55 failing walks, up to 4 from each of 20 places, walked with only some of the values halved. It shows which values work together, not how often: the big places count for little here. The number still failing:

| Halved | Still failing, of 55 |
|---|---|
| Size alone | 11 |
| Gravity alone | 2 |
| Step height alone | 4 |
| Size and gravity (step height stays 1.1) | 15 |
| Size and step height | 28 |
| Gravity and step height | 23 |
| All three, the rune | 55 |

**No single value explains it; they make each other worse.** A full step height helps in many places, because the body can walk out of its misses, but not at Camion or Secretariat.

### On the search

It knows nothing of the body but its step height. So it reckons hops with the full-size reach, offers plates and rooms beside posts that hold only a wide body, and sends the small one through the pond at Jardin. Its costs are wrong too: a jumped block counts 8 ticks (`astar/AStarSearch.java:145`) and takes the small body 17 or more. So it does not avoid full blocks as it should.

## 7. What changes while a path is being followed

The rune, or an EMP that cuts it (5 s for the tool), changes at once:

| What | Half → full | Noticed by the walker? |
|---|---|---|
| Size of the box, eye height | 0.3 x 0.9 → 0.6 x 1.8, eyes 0.81 → 1.62 | No, except the eye height for swimming |
| Gravity | 0.04 → 0.08 | No |
| Step height | 0.55 → 1.1 | Yes on each step, and in the next search. But no new search is asked for, and a straight line keeps the jumps it was checked with |
| Health | 10 → 20 at most | No |
| Speed of a theft | half → full | Not needed |

**One of the two EMP failures is explained:** at tick 200 the rune comes back, and the body follows a straight line that was checked while it could step up a block. It walks into the block at `153 9 189` and never jumps. The jumps of a line are fixed when it is made (`PathWalker.java:1454`, `PathLine.jumpsBefore`, `:390`). The other happens wholly at full size, while the EMP lasts: the body sprint-jumps past the ladder at `166 10 169`, climbs it by mistake and ends under a block. That is a weakness of full-size bots.

Losing the rune under a low ceiling should be rare: every path fits a full-size body on the ground. A small body in mid-jump may be higher than a full-size one fits; none of the 200 walks showed that.

### Other effects that change a bot's movement

Found by reading; none was measured. Bots buy nothing, so tools reach them only through a human.

| Effect | Changes | Who can have it |
|---|---|---|
| Generator KoTH taken by the thieves (`LightKothEffect.java:58`) | Walking speed x 0.8 | Bot guards |
| Speed tool (`SpeedHandler.java:37`) | Movement speed +10% | A guard that buys it: humans |
| Portable teleporter (`PortableTeleporterHandler.java:232`) | Gravity, speed and jump to 0 while it works | Guards. Bots get this rune but do not use it |
| Hog rider (`HogRiderHandler.java:72`) | Rides a steed with its own speed and step height | A guard that buys it: humans |
| Tazer, bear trap (`TazedStatusFlag`) | Every move refused for a time | Bot thieves hit by a human guard |
| Delimiter cage (`DelimiterHandler.java:137`) | A push back from the wall | Bot thieves in the cage of a human guard |
| Pants (`PantsHandler.java:69`) | Sneaking speed | A thief that buys them: humans |
| Asthma (food) | No sprint without food | Bot thieves. The walker handles it |
| Double jump (`DoubleJumpHandler.java:71`) | A second jump | No: bots do not press it |

## 8. What the small body could do and the bot never tries

Counted from the shapes of the blocks, not walked, so read them as an order of size. The first row is the whole box of the map; below it, only places a thief can get to count.

| | Count |
|---|---|
| Blocks where only the small body can stand (full size: 19,448) | 2,341, of which 583 a sneaking full-size body fits |
| Separate openings of that kind with two or more ends, next to a place a thief gets to | 383 |
| ... with two ends that no path joins today | 115 |
| ... that would save a detour of more than 10 blocks | 8 |
| Steps of 1.1 to 2.1 blocks with no path up today | 269 |
| ... with a detour of more than 10 blocks today | 81 |
| Straight jumps of 5 or 6 blocks with no path today | 5 |
| ... with a detour of more than 10 blocks today | 15 |

## 9. Ways to fix it

Options A and B were tried on 844 of the routes: the exits set, the full sweep, and the sample's failures. That holds all 204 failures but only 640 of the 1,086 routes that work today, so its rates are not those of the whole map.

| Half size | Today | A | Trial of B |
|---|---|---|---|
| Routes that arrive, of 844 (full size: 841) | 640 | 719 | 778 |
| Failed routes cured, of 204 | | 94 | 138 |
| Routes that worked and now fail | | 15 | 0 |
| Out by Jardin at `WALK` | 0 / 39 | 39 / 39 | 39 / 39 |
| Out by Secretariat | 0 / 39 | 0 / 39 | 39 / 39 |
| Out by Camion | 0 / 45 | 0 / 45 | 0 / 45 |
| In from Hangar at `WALK` | 0 / 18 | 0 / 18 | 18 / 18 |
| In from Secretariat at `WALK` | 0 / 21 | 20 / 21 | 21 / 21 |
| `FASTEST` against full size, routes that work today | +12% | +13% | +6% |
| Whole jobs: got out | 23 / 24 | not tried | 12 / 12 |
| Theft to way out, median (full size: 22 s) | 51 s | not tried | 30 s |

### A. Leave the step height alone

`step_height_multiplier: 1` in `minifier.yml`: the small thief steps up a block like everyone else.

- **Cures** Jardin, because the search then finds the dry way, and nearly always the way in from Secretariat.
- **Leaves** Camion, Secretariat, the way in from Hangar, and the slowness. 15 routes that work today fail.
- **Cost:** one line, no story, nothing in the library, no risk for full-size bots.
- **But** it changes the rune for humans too, who would get a better one. That is a decision about the game, not about bots.

### B. The walker reads the body it drives (recommended)

`Body` tells its size and gravity, and `PathWalker` uses them for the box, the aims, the length of a flight, the floating depth and the points it flies over. A body down in a gap jumps out of it. The search stays as it is.

- **Cures, from a rough trial** (a throwaway patch of about 100 lines, never committed): see the table. The walks to Jardin no longer end in the pond, which should prevent the trap; the 12 jobs do not prove it, since the trap is rare. **The average time to get out does not change** (57 s with the trial, 56 s in the repeat without it): the 5 thieves that tried Camion took 97 to 114 s in all, the 7 others 17 to 32 s. Getting in takes as long as at full size. Flights from a guard stay the same (33 hits of 37 for both sizes, median 26 ticks against 25).
- **Hop courses:** 2,499 of 2,545 instead of 2,368. Of the 46 left, 32 are the small step down and 5 are diagonals beside posts. 12 are new: 9 land, but brake on a floor that goes on, where they should not, and 3 are among those diagonals.
- **Leaves:** Camion (43 routes, and 2 more that fail on the way there), whose room beside the wall is right in the trial, but only 0.1 blocks wide on either side of the aim: the body comes to it too fast and slides off. Also the hop after a small step down (9), the trapdoor plate (11) and the stairs from the wrong side (3). 58 of the 778 walks that arrive fell at least once on the way, against 51 of 640 today. `WALK` is as fast as before: 3% slower than full size.
- **Stories: 2.** First the body's size and gravity in the walker, with half-size bodies in the hop courses and in the route sweep, which would then guard it. Then Camion, the small step down, the plates and the stairs.
- **Library API:** two new methods on `Body` (size and gravity). With default values of a normal player, no other user of the library has to change anything.
- **Risk for full-size bots:** low. In the trial, 834 of 844 full-size walks were the same in ticks and end. 9 of the other 10 wait for a search in mid-walk, whose answer comes at a different tick each time. One is a tick shorter (212 to 211) in both versions of the trial and in no run without it, so the trial did touch a full-size walk; why was not found. The hop courses at full size all land. The sweep test fails when a walk's outcome changes; it also writes every tick, which the story should compare by hand.

### C. The search and its tables take a body too

B, and `ParkourReach`, `BlockModel` and `AStarSearch` get the body as a parameter, with every table measured again at half size.

- **Cures, by reasoning:** what B cures, plus better choices: the dry way at Jardin, fewer full blocks, longer and higher jumps, and the way into the openings of section 8.
- **Leaves:** not known; it was not tried.
- **Stories: about 5**, by the size of the stories that built these tables: the parameter, the measurements at half size, the hop laws, the openings, the costs.
- **Library API:** breaks. `PathFinder.find` takes a body instead of a step height, `Hop` and `ParkourReach` change.
- **Risk for full-size bots:** high. Every constant that was measured one by one moves.

### Not kept as an option

Holding half-size bots to moves that are safe for them (no hops, no water, no plates). Camion and Secretariat can only be reached by hops, so it would give those exits up for good.

### Recommendation

**B, in 2 stories.** The first story gives back Jardin, Secretariat and the two spawns, should keep the thief out of the pond, and brings back about half of the speed lost at `FASTEST`. The second one is for Camion; a cure for it was not tried yet. **Until then the average thief leaves no faster than today,** since 5 of the 12 tried Camion. The library changes little, and the sweep can show whether full-size bots move as before. C would mostly add new abilities, which is another decision; it can come later on top of B. A is worth taking only if you want the rune to change for humans too.

If half-size bots must not spoil games before B is done, the cheap stopgap is that a bot never draws this rune.

## Not measured

- **How much whole jobs vary.** The same seed gives different times from run to run (997 or 2,169 ticks for one thief). Today's code was played twice 12 times, the trial of B once.
- **Option A in whole games, B with an EMP, and C at all.** Nor A or B on the 446 other walked routes that work today.
- **The dev server and real players.** All of this ran on the test server, as fast as it can. The brain walked at the paces it uses in the game.
- **`PathWalkerIT`, `ParkourReachIT`, `SneakHopIT` and `SwimReachIT` at half size:** their expectations are written for one body.
- **Every route.** 1,290 of the 21,000 or so that have a path were walked. The full sweep covers each special move once, not each approach to it.
- **Drowning.** One half-size body drowned during a first run of the exit walks, which did not record why; most likely its walk was over and nothing drove it any more. In the later runs no body ran out of breath while it walked (288 of 300 at the lowest).
- **Other cases:** the rune at other sizes than half, other maps, several bot thieves in one game.
- **Whether a guard finds a small thief harder to hit or to see.**
- **The openings of section 8** were counted, not walked.

## Where the raw output is

In the shared notes folder of the bots sessions, names starting with `8-8-`: the measuring tests, their raw output, the scripts that made these tables, and the trial patch.
