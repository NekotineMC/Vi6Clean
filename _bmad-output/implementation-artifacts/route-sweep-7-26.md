# Story 7.26 route sweep: what fails on Solar Industries, by cause

Date: 2026-12-23, on `bot` at `60bc965` (NekotineCore `1ba61ee`). Made by `Vi6RouteSweepIT` (`gradlew integrationTest -Pvi6.fullSweep --tests '*Vi6RouteSweepIT'`), same result 3 runs in a row, down to the position of each body at each tick of the failed walks.

- Every failing pair, move and point: `src/integrationTest/resources/route-sweep/full.txt`, the list of known failures the test holds the map to.
- Every special move with its result: `route-sweep-7-26-moves.txt`, beside this file.

## Numbers

- 103 roam areas, 6 exits, 7 thief spawns and 3 guard spawns, read from the map: 45,320 searches at `WALK` and `FASTEST`. **39,078 pairs are reached, 6,242 are not.**
- The found paths use 558 distinct special moves, 737 counting each side a route comes from. **707 arrive, 6 fall a block and go on, 20 fail, 4 could not be walked:** three drops past `185 10 172` (cause F) and one way past the bars at `181 9 185` (cause C).

| Kind | Arrived | Fell, went on | Failed | Not walked |
|---|---|---|---|---|
| Drop | 472 | | | 3 |
| Parkour | 73 | 6 | 7 | |
| Past a post | 59 | | 11 | 1 |
| Gap jump | 45 | | 2 | |
| Climb | 40 | | | |
| Sneak | 17 | | | |
| Swim | 1 | | | |

The server refused no move. Eleven results come from a start on the move's own run-up, because every walk ended just before it; the lists say which.

A walk is given the route the search found, once. It starts at rest at the route's start, with full food. A bot in a game may search again after a failure; the sweep does not.

## Causes

Routes are counted out of the 39,078 reached. A route that is *found* but fails is the worse case: the bot does not know and tries it again, where an unreached goal is given up.

### A. A bot can use its hands 9 times per connection, then never again

- **Seen:** from some point on, bots stood in front of closed doors. A direct test clicked a door 15 times, one second apart: the server heard 9.
- **Cause:** Paper limits how fast a player may click by comparing packet times. The packet reads its time when it is decoded from the network; `BotBody.useItemOn` builds it directly, so its time is always 0 and every click looks simultaneous. The code of `useItem` goes through the same limiter.
- **Effect:** in a `/bot run`, bots stay connected from game to game. After 9 clicks a bot opens no door for the rest of the run.
- **Scope:** NekotineCore `bots`. Not a movement fault. The sweep resets the limiter before each walk, so it does not show in the known list.
- **Recommendation: fix, first.** Small: give the packets a time.
- **Fixed 2026-12-23 by Story 7.28.** The sweep no longer resets the limiter.

### B. A sprint overshoots a one-block landing (Story 7.25)

- **Where:** `121 14 105 -> 123 15 105`, `FASTEST`. The bot lands on the slab or just past it, slides off and falls to y 10.
- **Effect:** 91 routes, all to `126 16 105`. At `WALK` the same jump works, so roaming is not affected; chases and flights are.
- **Recommendation: Story 7.25,** as planned.
- **Fixed 2026-12-23 by Story 7.25:** the walker brakes in the air.

### C. A carpet at head height is read as air

- **Where:** a carpet over something that is no floor: iron bars (`181 10 184`, `180 10 185`), tripwire (`124..126 10 184`), scaffolding (`103 10 187`), and `167 10 174`.
- **Seen:** the search passes a body under the carpet. The body's step height (1.1) lifts it on top, one level above its path, and it stops there STUCK.
- **Effect:** 673 routes. `104 10 186` is found from everywhere and **never reached, at any pace** (415 routes). The others are at `WALK`, so they hit ordinary roaming.
- **Recommendation: fix story.** The search should count a carpet as an obstacle at head height.

### D. A hop taken in a turn leaves without its speed

- **Where, fails:** `109 11 188 -> 111 12 188` at `WALK`, up a few steps then a turn into the hop. The body leaps at 0.16 blocks a tick instead of 0.21 and drops short, every time.
- **Where, fails:** `192 10 117 -> 194 11 117` at `WALK`: turning, the body steps onto the azalea leaves beside the take-off, walks off them and falls in the pond.
- **Where, recovers:** `155 10 129 -> 154 10 130`, `188 10 170 -> 189 10 172`, `109 10 175 -> 107 10 176` at `FASTEST`: the body falls one block and walks up. So do the two hops into the Jardin entrance, `188 10 96` and `189 10 96 -> z 99`.
- **Effect:** 410 routes to `113 12 186` and `113 13 187`: **no bot gets there at `WALK`**, and a thief does not pace up, since the search says walking works. 11 routes to `197 9 120` for the azalea.
- **Recommendation: fix story.** Same family as the 7.16 review finding W7: the line-up checks position, not speed.
- **Fixed 2026-12-23 by Story 7.30:** a body too slow for its leap runs on over its take-off, and lines up where a block beside the gap is in its way.

### E. Heights and ceilings the leap misjudges

- `103 12 192 -> 103 13 195` (`FASTEST`): off a bottom slab, feet at 11.5, onto a stair whose top is 13. A rise of 1.5, the search counts 1. **Every route to the Couloir exit (100) goes through it and falls.** Couloir is not reached at `WALK` either, so no thief leaves by Couloir.
- `104 13 195 -> 104 13 197` (`FASTEST`), next on the same routes: the body falls in the water before the window. Walked only from a start beside it.
- `100 18 154 -> 102 18 154` (`FASTEST`), 19 routes over the roofs to Secretariat: stopped in the air at the landing's edge, probably by its head under the barrier at `102 20 154`. Not proven.
- **Recommendation: fix story** for the first (count the slab's real height). It makes the search refuse Couloir honestly; a thief then goes straight to another exit. **Defer** the other two.

### F. The panel of an open trapdoor in the way

- `186 10 172 -> 185 10 172`, both paces: a row of panel tops to walk on, and the last cell has a panel of its own standing on them. No room for a body. **206 routes, nearly all out of `189 10 172`:** a thief that paced up to get there cannot walk back out.
- `116 10 178 <-> 116 10 180` (`FASTEST`), 50 routes: the hop runs into the panel of the next column.
- **Recommendation: fix story** for the first. **Defer** the second: `FASTEST` only, and other ways exist.

### G. A step up is never offered where the floor below is open too

- **Where:** `196 9 146 -> 197 10 146`, the way into the Secretariat back room. The block `197 9 146` can be walked into at floor level, and its open trapdoor's top can be stood on one level up. The search only offers the lower one.
- **Seen:** a bot pressing forward walks up it, with no jump.
- **Effect:** with the 19 roof routes of cause E, this is why no thief leaves by Secretariat (below).
- **Recommendation: fix story.** One missed step, not a new ability.

### H. The route leaves the search box

- **Where:** between the garden (`192 9 108`, `192 9 112`, `197 9 120`) and 6 areas in the east, both ways, all rules and paces, and from the Secretariat spawn to the garden: 138 pairs.
- **Cause:** the finder looks 16 blocks around the two ends. With 24, all 8 pairs tried are found, both ways.
- **Recommendation: defer.** The bot picks another area. A wider box costs every search more on the main thread.

### I. Areas whose spot nobody can walk to

- **Where:** 9 of the 103 areas are never reached from the rest of the map: `141 9 147` (closed glass case), `190 10 174` and `190 10 177` (fountain), `190 12 130`, `158 6 157`, `144 11 193`, `139 11 186`, `121 13 156`, `110 12 169` (on top of furniture or trapdoors).
- **Cause:** `RoamAreas` takes any standable spot in the box, and an open trapdoor counts as a floor. It is not a movement fault. For the last six it was not checked whether a player could jump there.
- **Effect:** about one goal in 11 is a partial walk, then a new pick.
- **Recommendation: defer,** to a story on area spots.

### By design, not a failure

- `130 15 151`, `154 10 130` and `189 10 172`, and the Camion exit, are reached at `FASTEST` only. A roaming guard never goes there; a thief paces up (Story 7.21).

## The questions this story had to answer

- **Does the Secretariat exit need a trapdoor closed (former Story 7.20)? No.** Today no thief leaves by it: at `WALK` no area reaches it; at `FASTEST` 19 of 103 do, all over the roofs, and all fall at cause E's third jump. With cause G fixed, the search finds the way from `197 10 146` on: ladder, window jump, exit, which `Vi6ParkourIT` already walks from the ladder. `FASTEST` only.
- **7.16 review W7, a side entry to a hop at the limit of its reach.** The map has such hops: (3,1) and (2,2) at `FASTEST`. **They all arrive:** each from every side the found routes come from, and the (3,1) hops from 37 more starts beside the take-off. The (2,2) hop had no such start. W7 is not reproduced there, but cause D is the same weakness on a slower hop.

## Triage

**Accepted as proposed by the human, 2026-12-23.** Later the same day the fix story was split in three: 7.28 (clicks), 7.29 (search), 7.30 (walker); see `sprint-change-proposal-2026-12-23-split-7-28.md`. What is deferred is in `deferred-work.md`.

| Cause | Routes | Decision |
|---|---|---|
| A. 9 clicks | every door | Story 7.28, first |
| B. One-block landing | 91 | Story 7.25 |
| C. Carpet at head height | 673 | Story 7.29 |
| D. Hop in a turn | 421 | Story 7.30 |
| E. Slab height (Couloir) | 100 | Story 7.29; the window and roof jumps deferred |
| F. Panel in the way | 206 + 50 | Story 7.29, both |
| G. Missed step (Secretariat) | exit unused | Story 7.29 |
| H. Search box | 138 pairs | Defer |
| I. Area spots | 9 areas | Defer |

## Limits

- One walk per move and side of approach, so a jump that fails only at some strides can pass here.
- Not tried: a flight before the thief may leave, whose goal its own rule forbids; the new search a thief makes once inside; bodies changed by a rune, such as `minifier`.
- Fall damage is off, as in every map phase.

## After Story 7.29 (2026-12-23)

Causes C, E, F and G are fixed: none of their lines is left. Details in `spec-7-29-the-search-offers-only-what-a-body-can-do-and-all-of-it.md`.

| | 7.26 | 7.29 |
|---|---|---|
| Pairs not reached, of 45,320 | 6,242 | 4,875 |
| Special moves, each side counted | 737 | 747 |
| Arrived | 707 | 731 |
| Fell a block, went on | 6 | 7 |
| Failed | 20 | 9 |
| Not walked | 4 | 0 |
| Lines in the known list | 165 | 123 |

## After Story 7.25 (2026-12-23)

Cause B is fixed: its line is gone and no line is new. Details in `spec-7-25-bots-land-sprint-jumps-on-one-block-landings.md`.

| | 7.29 | 7.25 |
|---|---|---|
| Pairs not reached, of 45,320 | 4,875 | 4,875 |
| Special moves, each side counted | 747 | 747 |
| Arrived | 731 | 732 |
| Fell a block, went on | 7 | 7 |
| Failed | 9 | 8 |
| Lines in the known list | 123 | 122 |

## After Story 7.30 (2026-12-23)

Cause D is fixed: none of its failures is left and no line is new. Two hops onto far trapdoor panels still fall one block and recover. Details in `spec-7-30-bots-make-the-hops-they-come-to-in-a-turn.md`.

| | 7.25 | 7.30 |
|---|---|---|
| Pairs not reached, of 45,320 | 4,875 | 4,875 |
| Special moves, each side counted | 747 | 743 |
| Arrived | 732 | 739 |
| Fell a block, went on | 7 | 2 |
| Failed | 8 | 3 |
| Lines in the known list | 122 | 112 |

## After the roof gap was closed (2026-12-24)

The operator closed the gap at `101 18 154` with barriers at `102 18..19 154`: it was a mistake in the map. `test-bundle/` has the same map since; a block by block comparison finds no other difference.

- Couloir is reached from no area now, at either pace. The 50 areas that had a way went over that gap, and fell.
- `188 10 96 -> 188 10 99` (`FASTEST`) is back in the list: one route there takes another line, presses 0.13 earlier, falls one block and goes on, as its neighbour `189 10 96 -> 189 10 99` does.

| | 7.30 | Now |
|---|---|---|
| Pairs not reached, of 45,320 | 4,875 | 4,925 |
| Special moves, each side counted | 743 | 737 |
| Fell a block, went on | 2 | 3 |
| Failed | 3 | 2 |
