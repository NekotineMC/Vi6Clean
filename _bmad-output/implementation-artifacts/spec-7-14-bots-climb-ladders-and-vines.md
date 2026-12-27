---
title: 'Story 7.14: Bots climb ladders and vines'
type: 'feature'
created: '2026-12-13'
status: 'done'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: 'a59679a73d7aa683e1c63143e316f7b5a4fb96b7'
baseline_commit_nekotinecore: '289d4743b8fa1fbdc20f22920df8f9f8991760ee'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A* has no move up or down a ladder or vine column, refuses to enter a ladder cell heading into its leaf (so a goal in a ladder at the end of a 1-wide corridor is unreachable, the Story 7.8 edge-cell entry), and the walker only slides down a column it starts a walk on. Exits only a climb reaches stay closed to thief bots; `Vi6StealIT` lists only Hangar and Livraison as reachable.

**Approach:** A climb cell is a passable, climbable feet block (`Tag.CLIMBABLE` minus scaffolding, as today) with a passable head and at least one press face (a ladder's leaf, a vine's attached horizontal faces). A* gains climb moves along a column of climb cells, hinted with a new `PathMove.CLIMB` and costed at climbing speed at every pace; the column is entered from a neighbour (at its foot, mid-column on the same level, or from the top) and left onto a floor at either end. The walker presses into a press face (or toward the exit floor at the top) to climb, releases every key to slide down, and steps off at the ends.

**Decisions (2026-12-13, human):**
- Camion must climb. Dev-map probe: the vine column is `104 14..15 142` and `104 15 143` (west face, against solid 103); `104 14 143` is solid; `103 16 143` is standable inside the Camion box (x 102-103, y 16-22, z 142-153); `103..105 17 142` are top slabs. With step height 1.1, A* could step `104 14 142 -> 104 15 143 -> 103 16 143` with no climb. The Camion route's path must hold at least one `CLIMB` point: a rise out of a climb cell into the cell above it or onto a floor beside it is a climb move (hinted `CLIMB`, climb cost), never a `STEP_UP` or walked rise; if A* still finds a non-climbing route, adjust the rules until it climbs and record why in Implementation Notes.
- Spec kept whole (~2400 tokens), split into three opencode packages as in Story 7.18.
- Two more real-map ladders (2026-12-13, human, after the Camion vines went green): bots also climb (1) the Hangar ladders to Cargaison — ladder `130 9..13 106` (facing south, wall north), then ladder `129 14..15 106` (facing east, wall west) whose foot `129 13 106` is an open top trapdoor (facing east) over air down to `129 8`; the bot goes from the top of the first ladder into the second (beside it, one level up) and steps off west onto `128 15 106`'s top (`128 16 106` air, `128 17 106` air); and (2) the Camion ladder `129 10..13 149` (facing south, wall north at `129 * 148`), whose top floor is the bottom slab `129 14 148`, about 1.5 above the last rung's feet level. Hangar route (human, 2026-12-13): a body cannot jump from mid-ladder, it would fall; the bot climbs ladder 1, steps off onto the wall top behind it (`130 14 105`, standing on `130 13 105`, the ordinary top exit), and from the ground there jumps into ladder 2 (`129 14 106`, diagonal) — no ladder-to-ladder move from the rungs. A* gains a jump from a floor into a climb cell at its level (diagonal allowed for it) and a top exit onto a floor up to the step height above the level over the column top; the Camion vine test stays.

## Boundaries & Constraints

**Always:** `core` uses the Paper API only. Real inputs only, never velocity; no sneak held on a column (it stops the slide). Ticks, not wall clock (NFR10). Walkers still infer climbs without hints (a point straight above or below in the same column while the body is in a climbable block). Start and goal settling (Story 7.10) is unchanged. NekotineCore commit on `feat/bots-7-14-climbing` off its `bot`; gitlink in the same Vi6 PR (Vi6 branch `feat/bots-7-14-climbing` off `bot`, PR to `bot`). New ITs green 3 runs in a row.

**Never:** No scaffolding, twisting/weeping vines or other climbables beyond ladder and vine in tests (Story 7.15). No parkour (7.16), no swimming (7.17). No diagonal move into or out of a climb cell. No drop off the bottom of a column that ends above the floor (beyond the 7.10 settle). No change to Vi6 game logic or brains. A ladder entered across its leaf stays refused.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Ladder up | Floor, ladder column 5 high on a wall, goal on the wall top | Path: foot, 5 CLIMB points up, exit onto the wall top; reached |
| Ladder down | Reverse of the above | Enter from the top, CLIMB points down to the foot; reached; no fall damage |
| Vine up/down | Same with a vine (face toward the wall) | Same |
| Mid entry | 1-wide ledge beside the column halfway up | Path may step from the ledge into the column at its level, then climb |
| Leaf against approach | Only approach crosses the ladder's leaf | Column not used (partial or other route) |
| No press face | Vine with only `up=true` (hanging, no horizontal face) | Not a climb cell: not climbed |
| Head blocked | Solid block 2 above a column cell | Column stops there |
| Corridor-end goal | Goal in a ladder cell (with floor) at the end of a 1-wide corridor, leaf ahead | Reached |
| Cost | Same route by a climb or a walk around | Climb costed `WALK_SPEED / CLIMB_UP_SPEED` per block up, `WALK_SPEED / CLIMB_DOWN_SPEED` down, unscaled by pace |
| Ladder to ladder | Ladder 1's top exits onto a floor; from that floor, a climb cell of ladder 2 on the same level, straight or diagonal, with no floor under it (open air or an open trapdoor) | Path: climb ladder 1, exit onto the floor, then a jump into ladder 2 (`CLIMB` point) from the ground; the bot never drops into the gap below ladder 2 |
| Top onto a raised floor | Last rung's feet at y; beside the column, a floor whose top is at most the step height above y+1 (a bottom slab at y+1) | Path exits onto it with a `CLIMB` point; reached |
| Not a trapdoor | Goal in an open trapdoor's edge cell, leaf ahead | Unchanged (refused): only climbable targets are exempt |

</frozen-after-approval>

## Code Map

Core paths under `NekotineCore/core/src/main/java/fr/nekotine/core/navigation/`.

- `PathMove.java` -- add `CLIMB` (last): "up or down a ladder or vine column, or into one from beside or above it".
- `astar/CellGrid.java` -- `default int climbFaces(x,y,z)` = 0: the `BlockModel.NORTH|EAST|SOUTH|WEST` faces a body in that block can press into.
- `astar/SnapshotView.java` (`climbable` line 122) -- `climbFaces`: a ladder → its leaf face (the `faces` bit its reading already has); a vine → its true horizontal `MultipleFacing` faces; else 0. Only where `climbable` is true.
- `astar/AStarSearch.java` --
  - `PassageGrid` (~1237): delegate `climbFaces`, 0 where the rule overrides (as `climbable`, `CLIMBABLE` bit line 1254).
  - Constants: `CLIMB_UP_SPEED = 0.1176`, `CLIMB_DOWN_SPEED = 0.15` (blocks/tick). Costs unscaled by `scale`, like sneak.
  - `climbCell(x,y,z)`: `grid.climbable` and `cell(y).passable()` and `cell(y+1).passable()` and `climbFaces != 0`.
  - `expand` (line 511): if the current cell is a climb cell: up to `(x,y+1,z)` if a climb cell; down to `(x,y-1,z)` if a climb cell; top exit straight to `standable(nx,y+1,nz)` when `cell(x,y+2,z).passable()` and `crosses(...)` at y+1..y+2 (hint `CLIMB` per the decision, cost one climb-up block: `WALK_COST * WALK_SPEED / CLIMB_UP_SPEED`); side exit/entry on the same level to a standable or climb cell straight, through `crosses` at y..y+1. Then (from any cell) entries: straight same-level into a climb cell with no `SOLID` floor (CLIMB, walk cost); from the top: straight from a standable cell at y into `(nx,y-1,nz)` when it is a climb cell and `(nx,y,nz)`, `(nx,y+1,nz)` are passable (CLIMB, walk + one climb-down). A climb cell with a `SOLID` floor is also standable, so same-level walks into and out of it and drops out of it keep their existing rules; but every rise out of a climb cell (straight `STEP_UP` or walked rise one level up) is replaced by the top exit above (hint `CLIMB`, climb cost), per the decision. No diagonals into or out of a climb cell (extend the `!= Cell.OPEN` guard at line 588). Package D, on the human's 2026-12-13 line, then adds three moves: the jump up from a standable cell into the climb cell over its head, the diagonal leap into a column foot with no `SOLID` cell under it (`jumpsIn`: both side columns open and allowed, the source's head room free, the target's leaf not on the back faces), and the raised top exit onto a floor one level above the feet; the leap is the only diagonal a column ever takes, and never one out.
  - `crosses` (line 825): the "face ahead" refusal is skipped when the target is `grid.climbable` (the entry face stays checked: crossing a leaf is still refused). This closes the 7.8 edge-cell entry for ladders.
  - Walking-model and Costs Javadoc: climb cells, moves, costs; the start/goal settle paragraph unchanged.
- `astar/AStarPath.java` -- map the `CLIMB` move to its hint (as the other moves).
- `PathWalker.java` --
  - `Clearance` (line 320): `default int climbFaces(World,x,y,z)` = 0; `WORLD_CLEARANCE` reads it as `SnapshotView` does (share one static helper in `astar/BlockModel` or `SnapshotView`, Paper API only).
  - `Track` (line 419): `boolean[] climbs` — point i is a climb point when hinted `CLIMB`, or (no hint) when point i-1 is in the same column one level apart and either end's feet block is climbable. `needsGround(i)` false for climb points; `isDrop` excludes them.
  - `tick` (line 677)/`drive` (line 1227): when the body's feet block is climbable (on the ground at the column's foot too: a body standing at the foot must press to start climbing; fixed after the first Vi6 run went STUCK at Camion's vine foot): cursor point above the body's level in its column → face a press face (first in N,E,S,W order of `climbFaces`), forward held, sprint/jump/sneak released; cursor point in a neighbouring column above the body's level (top exit) → face it, forward held; cursor point below in its column → neutral (slide). A climb point at or below the body's level is walked into, never sprinted or leapt at. The 7.10 `descending` rule stays. `reached` for a climb point: block and level match, ground not needed. Package D's `Climb` is `{NONE, PRESS, ENTER, JUMP_IN, EXIT, RISE, TRAVERSE, SLIDE}`: ENTER holds forward into a press face of the cell *over* the head and jumps, JUMP_IN aims the diagonal climb point and jumps, RISE blends the press and the aim (`pressYaw`) and jumps until the feet clear a raised exit's floor.
  - `lookAhead`/lines and sprint-jump stretches end at a climb point (as sneak points do).
  - Class Javadoc: "never ... climbs" becomes the climb behaviour.
- Tests: `core/src/test/.../astar/AStarSearchTest.java` (`Grid` fake: climbable cells with faces), `PathWalkerTest.java` (`clearance` fake): exact compares only. `bots-test-host/.../PathFinderIT.java`, `PathWalkerIT.java` (templates `ladderSlideWalk` line 322, `postLedgeWalk` line 1594, structure helpers; add Story 7.14 to both class headers).
- Vi6 `src/integrationTest/java/fr/nekotine/vi6clean/it/` -- new `Vi6CamionIT.java`, renamed `Vi6ClimbIT.java` by Package D (templates `Vi6PostLedgeIT`, `Vi6PathRulesIT.hold`, `Vi6MapSpots.map()`); `Vi6StealIT.java` line 70 `REACHABLE_EXITS` adds `"Camion"`, line 67 Javadoc.
- `_bmad-output/implementation-artifacts/deferred-work.md` -- close lines 186-187 (7.8 edge-cell goal), 189-190 (climbing half; parkour stays for 7.16), 197-198 (mid-vine Vi6 test), each with a one-line Story 7.14 note.

## Tasks & Acceptance

**Execution** (opencode packages; each owns only its files):

*Package A (first; NekotineCore core + bots-test-host):*
- [x] `PathMove`, `CellGrid`, `SnapshotView`, `AStarSearch`, `AStarPath` -- climb cells, moves, costs, `crosses` exemption, Javadoc.
- [x] `AStarSearchTest` -- every matrix row with exact points, moves and costs.
- [x] `PathFinderIT` -- real ladder and vine columns: up and down paths carry CLIMB on every column point; corridor-end ladder goal reached; leaf-against-approach not used.

*Package B (after A; NekotineCore):*
- [x] `PathWalker` -- climb points, press/slide/exit driving, `reached`, Javadoc.
- [x] `PathWalkerTest` -- press face yaw and keys up, neutral down, top exit heading, hintless inference; exact compares.
- [x] `PathWalkerIT` -- `climbWalk(block, up/down)` for ladder and vine, 5-high column against a wall, floor to wall top and back, at `WALK` and `FASTEST`: phases `WALKING, ARRIVED`, `events.fails` empty, health unchanged, the bot's recorded feet passed every column level. Green 3x.

*Package C (after A, alongside B; Vi6; no Gradle until B lands):*
- [x] `Vi6CamionIT` -- a brain-free bot from the ledge east entry (`119.5 14 142.5`, as `Vi6PostLedgeIT`) walks at `FASTEST` with the thieves' exit `PathRule` to Camion's exit spot as the brain picks it (`RoamAreas.standableSpot`: columns whose centre is inside the box, nearest the box centre, lowest standable y; the box is x 102-103 as a `BoundingBox`, so only column 102 qualifies and `103 16 143` is outside it), asserting the spot is inside the box first: `ARRIVED`, no STUCK, no `PlayerFailMoveEvent`, health unchanged; logs the path with its moves, and asserts it holds at least one `CLIMB` point (decision). A second case starts the bot pressed into the vine at `104 15 142` (off the ground) and walks to the same goal.
- [x] `Vi6StealIT` -- Camion in `REACHABLE_EXITS`; `deferred-work.md` as in the Code Map.

*Package D (after the human decision on two more ladders; one session, A* then walker then Vi6):*
- [x] `AStarSearch` -- (1) from a standable cell (x,y,z), a jump into a climb cell (nx,y,nz) with no `SOLID` floor, straight or diagonal (a diagonal needs both side columns open at y..y+2 and allowed at y), the block above the source head passable (hint `CLIMB`, a jumped-walk cost); (2) raised top exit, from a climb cell (x,y,z): straight to `standable(nx,y+2,nz)` whose floor (nx,y+1,nz) has its low top at most the step height above y+1, with (x,y+1,z), (x,y+2,z) passable and `crosses` at y+1..y+3 (hint `CLIMB`, `CLIMB_UP_COST` plus a walk). Javadoc; `AStarSearchTest` rows for both, exact points, moves and costs; a mistimed transfer is no drop (the gap under the second column is not a landing). *[Amended while built: the straight case of (1) is the vertical one -- from a standable cell into the climb cell `(x,y+1,z)` over its head, at `STEP_UP_COST`; the Camion ladder's lowest rung hangs a block over the floor and no same-level floorless cell beside it is reachable. Asked and agreed (2026-12-14), within the "both ladders" decision. Package A's straight same-level entry is left as built: no re-cost, no source-head check.]*
- [x] `PathWalker` -- the transfer: from the ground, jump toward the climb point and press into its face once inside, so the feet never enter a non-climbable block with no floor (record the input sequence kept and why); the raised top exit climbs until the feet clear the floor top, then steps on. `PathWalkerTest` cases; `PathWalkerIT` structures reproducing each (two ladders as at Hangar: ladder 1 against a wall whose top is a floor, ladder 2 offset one column and one level up, diagonal from that wall top, over an open trapdoor above a 4-deep shaft; a ladder whose top floor is a bottom slab one level up), at `WALK` and `FASTEST`, health unchanged, green 3x.
- [x] Vi6 -- rename `Vi6CamionIT` to `Vi6ClimbIT` (git mv), keep its two vine cases, add: a bot on the Hangar floor south of `130 9 106` walks to `128 16 106` (assert standable first), and a bot below the Camion ladder (a standable cell south of `129 10 149`) walks to the floor on `129 14 148`; both at `FASTEST`, `ARRIVED`, no STUCK, no `PlayerFailMoveEvent`, health unchanged, at least one `CLIMB` point, path with moves logged. Probe the cells in the IT world first and fail with what was found if the map differs.

**Acceptance Criteria:**
- Given the matrix rows, when the unit tests run, then each behaves as stated.
- Given the new `PathFinderIT`, `PathWalkerIT` and `Vi6ClimbIT` (`Vi6CamionIT` until Package D renames it)
  tests, when run 3 times in a row, then green each time.
- Given NekotineCore `build` and `integrationTest`, and Vi6 `gradlew`, `build`, `cleanIntegrationTest integrationTest` (with `Vi6SoakIT` and `Vi6StealIT`), then all green.

## Implementation Notes

**Package A (search)** -- done. `PathMove.CLIMB` added; `CellGrid.climbFaces` returns the press
faces of a cell (default 0), `SnapshotView` caches them per block state through the new
`BlockModel.climbFaces(BlockData, World)`, which reads a ladder's facing (a ladder faces *away*
from its wall, so the press face is the opposite one) and a vine's horizontal `MultipleFacing`
faces, and answers 0 for scaffolding, hanging vines and everything not climbable. `AStarSearch`
grew the frozen matrix's rules in `expand`: a column is entered at its own level for
`WALK_COST`, from a floor beside its top for `WALK_COST + CLIMB_DOWN_COST`, and left at its own
level or up and out for `CLIMB_UP_COST` -- never as a `STEP_UP`, so the Camion's rise out of the
vines stays a climb. Climb cells are unscaled by pace, like sneak. Beyond the matrix, and worth
knowing: a climb cell that is not grounded leaves itself only by climbing (no drop, no gap jump,
no diagonal out, no diagonal into a column at all), a fall into a column stops at its rungs
(`PathFinderIT` found the straight drop doing otherwise and `AStarSearchTest
.noDropFallsIntoOrThroughAColumn` now pins it), and `crosses` exempts the far face of a
climbable target so the planks do not block the way in -- while a leaf on the approach face
still refuses the column. `AStarPath` needed no change: it carries the hint through.
`PathFinderIT` adds five Story 7.14 cases (ladder and vine columns climbed up and down, the
corridor ladder goal, a column approached across its leaf unused, press faces read off real
blocks) and the class Javadoc names the story; its wall is 4 high so the top can only come down
the way it came up. `AStarSearchTest` covers every row of the matrix (98 tests). Verified green
with `NekotineCore/gradlew.bat build` and 3 back-to-back `integrationTest --tests "*PathFinderIT"
--rerun` runs, 32 tests each.

**Package B (walker)** -- done. `Clearance.climbFaces(world, x, y, z)` (default 0, `WORLD_CLEARANCE` reading
`BlockModel.climbFaces`) tells the walker which faces the body's own block has to press into, and `Track`
carries a `climbs` flag per point: the `PathMove.CLIMB` hint, or `infersClimb` -- same column one level apart,
either end's feet block climbable -- so a path from a rule that never hints still climbs. A climb point is no
drop and needs no ground (`isDrop`, `needsGround`), and `reached` takes it on block and level alone: the rungs
hold the body there as it passes, landed or not. `Climb {NONE, PRESS, EXIT, SLIDE}` reads the feet each tick.
PRESS holds forward at `pressYaw` of the block's faces (north, east, south, west, first match) so a ladder's
own box or the wall behind a vine collides and the body rises; EXIT keeps the ordinary aim at the cursor's
floor block and steps off the top; SLIDE writes nothing at all, through `neutral()`. Any climb drives forward
only -- jump takes the body off the column, sprint throws it past the exit, sneak stops it on the rungs -- and
neither a sprint-jump stretch nor a `lookAhead` line crosses a climb point. SLIDE is gated on the *cursor*
being a climb point, so Story 7.10's landed body jumping up through a ladder keeps driving and only the path's
own descent slides; `descending`'s spawn-in-a-column fall keeps its own rule.

**Amended after the first Vi6 run**, which went STUCK at Camion's vine foot. A body standing on a floor of
its own inside a column, its cursor the climb point above it, now presses that face and rises: `climb()` no
longer answers NONE for every grounded body. The foot of a ladder or vine column often *is* a floor (there
`104 14 142` is a top slab holding a vine, and the path's first move is the `CLIMB` at `104 15 142`), and with
the old gate the walker aimed straight up the column, pressed nothing, and never left the ground. A grounded
cursor that is no climb point keeps the ordinary drive, so Story 7.10's body walking along a ladder's floor
cell is never asked to climb; a slide still needs the body off the ground, and an exit only applies in the air.
A body walking up to a column on its own level also walks the last step in now: drive toward a climb point at
or below the body's level writes `Movement.WALK` with no jump, since a run (or a leap) carries a bot past a
vine, which has no box to stop it, and a ladder's foot is no wall to hit. A climb point *above* the body is
still entered the ordinary way, jump and all. No search file changed for the walker.

**Amended a second time**, after the next Vi6 run: a bot climbing the Camion vines *fell off the wall* at the
corner. Its path took `104 15 142 -> 104 15 143`, a climb cell of its **own level** beside it, and the walker
aimed straight at that cell's centre: the aim pulls the body away from the wall, a vine has no box to catch it,
so it left the column, sank through the vine and fell to the floor below (the IT's repro: feet 204 to 200 and a
bounce, status `[WALKING, STUCK]`). `Climb` grew `TRAVERSE` for it: a climb cell of the body's own level, off
the ground, that the cursor is on and whose block has press faces is edged along, and `drive` aims it
`pressYaw(faces, dx, dz)` -- the normalised sum of the press vector and the aim vector, a 45-degree diagonal
for the perpendicular case, plain press when the two cancel and plain aim when the sum has no length. A climb
*away* from the pressed wall (a ladder's own column, a vine with no wall behind the aimed face) is not a
traverse and keeps the ordinary aim. `PathWalkerTest` (now 113 tests) pins both sides of it:
`aBodyEdgingAlongTheWallKeepsPressingIntoIt` expects `walking(45f, false)` and
`aClimbCellAwayFromThePressedWallIsAimedStraight` the plain -90-degree yaw; `PathWalkerIT` (now 39 tests) adds
`theBotEdgesAlongTheWallToItsTopExit` over a new `cornerClimbWalk`, which reproduces the Camion corner as built
blocks -- wall at dx -2, vine column dx -1 `FEET_Y..FEET_Y+4`, a sideways vine at `(-1, FEET_Y+4, 1)`, top
slabs capping the column at `FEET_Y+6`, goal `(-2, FEET_Y+5, 1)`. That IT and both unit tests were run with the
`TRAVERSE` branch disabled (a `false &&` on its condition) and fail there, which is the failing-before-fix
evidence for this cause.

Beyond the matrix, and worth knowing: a slide drifts. A ladder's box keeps a sliding body in its column, a vine
has none, so a body stepping off a wall top into a vine descent carries its own momentum about a column off the
wall, slides down there and is back in the column near the foot -- `climbWalk` therefore requires a descent's
feet within one column of the climb while an ascent, steered, must be *in* it. That slack was re-tested with
real inputs after the foot fix: driving the descent (pressing into the wall to hold the bot in the column
instead of releasing every key) makes a *ladder* bounce between two levels until the walk is given up as STUCK,
because pressing a climb face is exactly what makes a body rise. No input keeps a falling body in the column
and gets it down, so the tolerance stays and the descent is asserted at ±1. A climb is never read as stuck:
`distanceTo` is 3D, so the descent keeps `stall` reset on its own.

`PathWalkerTest` (111 tests) adds 10 cases: the yaw of each press face and the north-before-east order, a
climbable with no face climbing nothing, the top exit aiming its floor block, a landed body's own descent
sliding where a jump through still drives, a hinted climb point reached in the air with no block under the body
and the same point not reached on a plain path, and climb points ending a sprint-jump stretch and every
lookahead line; for the amendment, a body grounded at the column's foot pressing its west face exactly as the
same tick in the air does (a plain point two levels above writes the ordinary drive instead) and a fastest-pace
body walking into a climb point where the same floor is otherwise run and leapt along. `PathWalkerIT` adds
`climbWalk`: a 5-high ladder or vine column against a 5-high wall, floor to wall top and back, at `WALK`
and `FASTEST`, class Javadoc naming the story; and `theBotClimbsFromWhereItStandsAtTheColumnFoot`, which spawns
the bot in the column's own foot cell, leaves it standing 20 ticks with nothing driving it, and then orders the
climb. With the two amendments in, `:core:test` is 113 tests and `PathWalkerIT` 39; the final runs are recorded
under Verification.

**Package C (Vi6 ITs)** -- written, amended after the first Vi6 run. `Vi6CamionIT` runs both task
cases through one shared helper: a brain-free guard bot of a fresh `Vi6Fights.round(1)` walks at
`FASTEST` under `Vi6PathRules.thiefInside(map(), true)` from the ledge's east entry `119 14 142`
(the spec pins it; no `Vi6PostLedgeIT`-style entry search, the probe fails loudly if the map moved)
or pressed into the vine at `104 15 142`, to Camion's exit spot as the brain picks it. The first run
failed both cases on the then-pinned goal `103 16 143`: standable, but outside the box — the
`BoundingBox` is x 102..103, so a body at x 103.5 is not contained and only column 102's centre
qualifies (the amended Code Map). `checkRoute` now mirrors `RoamAreas.standableSpot` verbatim in a
test `brainSpot` (package-private in `fr.nekotine.vi6clean.bot`, and `Vi6MapSpots.standableSpot` is
not the same selection: its ray from the box top takes the highest floor, not the lowest standable
y), asserts the spot inside the box and logs it before walking, then checks the three vine-column
cells `Tag.CLIMBABLE` and the ledge entry standable, and holds the route's chunks around start
and goal. The mid-vine case places the bot and orders the walk as soon as the teleport is acked,
asserting in the ordering step that the feet
block is climbable and the body is off the ground — through `Body#isOnGround` (Paper 26.2 deprecates
`Player#isOnGround`). The CLIMB assert unions the `PathMove.CLIMB`-hinted cells of every path the
walker followed, so re-plans cannot hide it; the path with its per-point moves, statuses and climbs
are logged before the asserts. "No STUCK" rides both the final-ARRIVED assert (STUCK is terminal
here, nothing re-goals the walker) and the recorded status transitions. `Vi6StealIT` now lists
Camion in `REACHABLE_EXITS` with its Javadoc fixed; the three Story 7.14 entries in
`deferred-work.md` got their one-line closure notes (7.8 edge-cell goal, 7.10 climbing half —
parkour stays for 7.16 — and the 7.10 mid-vine test). Verified with `javac` only: both files compile
clean, no source warnings, against the fresh `NekotineCore/core/build` classes (Package A landed,
`PathMove.CLIMB` there), the previous Vi6 `main`/`integrationTest` class output, paper-api
26.2.build.65-beta and the harness jar — no Gradle was run, per the package rules. The amended
`checkRoute`/`brainSpot` goal is compile-checked too, not yet executed: the reruns —
`cleanIntegrationTest integrationTest --tests "*Vi6CamionIT"` x3, the Camion-adding `Vi6StealIT`,
and `gradlew`/`build` (Spotless included) were run in the end after Package B's fixes landed, and the runs found
a third cause, of the test rather than of the walker.

**A third run failure, fixed in the test set-up.** With the corner climb working, both cases reached the ledge's
west end and went STUCK there: the body parked at x 103.03..103.06 with feet y 16.27, *off the ground*, yaw
fixed on the goal, for the remaining ticks. The probes added for it (every entity of the goal's surroundings, and
the region again at the walk's end) showed the goal's cell `102 16 147` clear of blocks and of entities -- an AIR
cell over full stone bricks -- and the only things near the bot the bot itself and a marker armour stand of no
size. What held it was the game: `Vi6PhaseInMap.onPlayerMove` cancels every move whose `to` lies in an exit box
for a wrapper that is inside the map and may not leave it, and the test's bot is the round's **guard**, whose
`itemSetup` sets `canLeaveMap(false)`. Cancelled moves freeze the position on both axes, which is the hovering.
The Camion exit box is x 102..103 and the brain's spot lies inside it, so a guard cannot walk there by design.
The alternative is no better: a thief that *may* leave is switched to spectator and its round ends the moment it
steps in (`thiefLeaveMap(ALIVE)`, same handler). Neither is the walker's doing -- the path rule the test orders,
`Vi6PathRules.thiefInside(map(), true)`, is the leaving thieves', which allows exits -- so the fix stays in the
set-up: the main-thread step that orders the walk now also sets the bot's `InMapPhasePlayerWrapper` state to
`InMapState.LEFT`, which takes that one body out of the phase's in-map policing, and the class Javadoc says why.
No assert was relaxed. The phase's own exit rules stay `Vi6StealIT`'s and `Vi6FleeIT`'s to test. Production does
not carry the mismatch: `RoamingBrain` starts a leaving walk only `if (wrapper.canLeaveMap() ...)` and
`ChaseBrain` flees under `thiefInside(map, canLeaveMap())`, so a bot is never searched into an exit box the phase
would cancel. Both cases then arrived: 109 ticks from the ledge's east entry, 53 from the vine, paths of 24 and 9
points with the three `CLIMB` cells `104 15 142`, `104 15 143`, `103 16 143`, no `PlayerFailMoveEvent`, health
unchanged.

The mid-vine start's tick sensitivity did not bite: the walk is ordered in the same main-thread step as the
placement check, so the hanging body is still in the vine when it starts.

**Package D (the two ladders)** -- done, geometry first. Map blocks cannot be read offline and dev-server
RCON was down, so the route was probed from inside an integration test (`Vi6ClimbProbeIT`, one run, then
deleted; the cells it found are kept below and as the routes' own constants, since `build/it-server/logs/latest.log`
is overwritten by every run). It confirms the human's description and
adds one thing: the Camion ladder's lowest rung, `129 10 149` (facing south, wall `129 10..13 148`
smooth_quartz), hangs **a block over** `129 9 149` on gray_concrete_powder -- the column has no foot to
walk into, so the bot has to jump up into the rung above its own head. That move was not in the package's
line, which asked for a straight *or diagonal* entry on the source's own level; no same-level cell beside
`129 10 149` is both floorless and reachable (wall north, open floor south), so the straight case became the
vertical one: `(x,y,z)` standable, `climbCell(x,y+1,z)`, `relax` to `(x,y+1,z)` with `CLIMB` at
`STEP_UP_COST` unscaled, never a walked climb. Asked and agreed with the human (2026-12-14) as part of the
"both ladders" decision; Package A's same-level entry is untouched (no re-cost, no source-head check), so its
cost rows still hold. The Hangar is as described: ladder `130 9..13 106` facing south on the posts at
`130 9..13 105`, `129 13 106` a spruce trapdoor `[facing=east,half=top,open=true]` over air down to
`129 8 106`, ladder `129 14..15 106` facing east on `128 15 106` dark_prismarine, `128 16 106` standable. The
Camion's roof is `129 14 146..148` quartz bottom slabs (surface 14.5). Ladders the route does not use:
`129 14..16 110`, `132 15 110`, `130 9..13 110`, `130 13 102`, `130 10 147`, `126 13 152`, `130 9..12 154`.

`AStarSearch` grew the two package moves plus that entry: the diagonal leap into a column foot gated by the
new `jumpsIn` (both side columns open `y..y+2` and allowed at `y`, the block over the source's head passable,
and the target's own leaf not on the two back faces, so a leap never crosses it) at
`DIAGONAL_COST + (STEP_UP_COST - WALK_COST)` unscaled, and the raised top exit to `standable(nx,y+2,nz)` when
`(nx,y+1,nz)` is a floor no higher than `step`, the column clear to `y+3` and `crosses` at `y+1..y+3`, at
`CLIMB_UP_COST + WALK_COST`. A bottom slab is what makes that exit necessary: the model reads it
`Cell.SOLID` with `high = 0.5` and no blocked faces, so the cell *beside* a column's top is not standable and
no ordinary exit exists, while the cell *above* the slab is. The matrix's "no diagonal into or out of a climb
cell" is now exactly as the human's line reads it: that one diagonal entry, never a diagonal out. `crosses`
and `Track.needsGround` needed no change -- a diagonal entry or a raised exit point is no drop and no gap, so
`reached` takes them on level alone. `AStarSearchTest` grew 7 rows (105 tests); with the three new `relax`
calls stubbed out, exactly the 3 rows that ask for a move failed and the 4 refusals stayed green, then all 7
passed -- the failing-before-fix evidence for the moves.

`PathWalker` drives them as `Climb.ENTER`, `JUMP_IN` and `RISE` (the enum's full set is now
`NONE, PRESS, ENTER, JUMP_IN, EXIT, RISE, TRAVERSE, SLIDE`), read by `entering(world,x,z,level)` from the
cursor and the feet each tick: ENTER is the cell over the head, so the body holds forward into that block's
`climbFaces` and jumps; JUMP_IN aims the diagonal climb point and jumps; RISE is the raised exit, the aim
`pressYaw(faces, dx, dz)` of the body's own block blended with the cursor -- press alone would climb the wall,
aim alone would leave the rungs before the feet clear the slab. The input sequence kept is the ordinary
climb one: forward only, never sprint or sneak, since a sprint throws the body past the exit and sneak stops
it on the rungs; the jump is what Package D adds, and it is released as soon as the cursor is reached, so no
column is ever left with a held jump. `PathWalkerTest` grew 4 cases (117 tests); stubbing `entering` and the
RISE condition failed exactly 3 of them, restored from `PathWalker.java.withD` all 4 passed.

**The raised top exit was expected to be undrivable and is not.** Reading the decompiled `LivingEntity`
(`mc/` in the scratch dir) said a body on rungs is never `onGround`, and both the auto-step in `Entity.collide`
and `jumpFromGround()` require it; `onClimbable()` reads `blockPosition()` = `floor(feetY)`, so a body whose feet
are at the top of a column never sees the slab above its own cell. `PathWalkerIT
.theBotLeapsFromTheRungsOntoALowFloorAboveThem` (a column against a wall, its top floor a bottom slab one level
up) then passed in the real server at `WALK` and `FASTEST`, and the Camion roof exit passed in Vi6: the body
rises on the climb impulse (`handleRelativeFrictionAndCalculateMovement` sets `vy = 0.2` while a climbable block
holds it and the body collides or jumps), clears the slab's top and steps on, no fall, no `PlayerFailMoveEvent`.
The branch, the `RISE` kind and the roof exit case all stay on that evidence, not on the source reading.

`Vi6ClimbIT` (renamed with `git mv`, the vine cases kept, both new routes at `FASTEST`) reads the map first:
one `Route` per case with its `Check`s, and `checkRoute` fails with the `BlockData` it actually found plus the
region dump. Two things it had to learn: the cell under a hung rung is *not* `standable` by
`Vi6MapSpots.passable`, because Bukkit's `Block#isPassable()` calls a ladder solid while the search model (and
a body) does not -- the test's own `fits` reads the head cell passable-or-climbable and the game's `standable`
stays untouched so `brainSpot` still mirrors `RoamAreas.standableSpot`; and a body stood on a bottom slab has
its feet *in the slab's own cell* (y 14.5 with the goal cell 15), so the goal-level assert allows the half block.
Both routes then walk the new moves: the Hangar arrives in 87 ticks along `130 9 107 START, 130 9 106 WALK,
130 10..13 106 CLIMB, 130 14 105 CLIMB, 129 14 106 CLIMB, 129 15 106 CLIMB, 128 16 106 CLIMB` (the leap and both
top exits hinted climbs), the Camion ladder in 47 ticks along `129 9 149 START, 129 10..13 149 CLIMB,
129 15 148 CLIMB` (jump in, climb, raised exit). The class asserts those cells -- `129 14 106` for the leap,
`129 10 149` and `129 15 148` for the two Camion moves -- appear as `CLIMB` points of some path the walker
followed, so a route that found another way cannot pass for the wrong reason. No Vi6 source, game logic or
brain changed; the probe class is deleted.

## Spec Change Log

- 2026-12-13, Package B: `Climb` gained `TRAVERSE` and `pressYaw(int, double, double)`, which the intent and
  the Package B task did not name. The Vi6 run showed a bot falling off the Camion wall at its corner, and the
  design's four modes could not hold a body against the wall and move it along the column at once. Recorded with
  its cause and its repro test under Implementation Notes; the intent (climb with real inputs, never a walked
  rise) is unchanged.
- 2026-12-13, Package C: the test bot's `InMapPhasePlayerWrapper` is set to `InMapState.LEFT` for the walk, which
  the task did not ask for. The task's goal lies inside the Camion exit box and the map phase cancels a guard's
  every step into it (and escapes a thief that may leave), so no bot of a live round could arrive otherwise. The
  asserts, the route and the rule under test are the task's own; recorded under Implementation Notes.
- 2026-12-14, Package D: `AStarSearch` gained a third move, the jump *up* into the climb cell over a standable
  cell's head. The package line asked for a straight or diagonal entry on the source's own level; the map's
  Camion ladder hangs its lowest rung a block over the floor, so the straight case is vertical and the same-level
  one does not exist there. Agreed with the human as inside the 2026-12-13 "both ladders" decision. Package A's
  entry and its cost tests are untouched.
- 2026-12-14, Package D: `Climb` gained `ENTER`, `JUMP_IN` and `RISE`, and a climb point may now be *jumped*
  into. The package line asked for "jump toward the climb point and press into its face once inside", which the
  four existing kinds could not express (they never leave the ground), and the raised exit needed its own aim.
  Recorded with the decompiled-physics prediction that said the raised exit could not be driven and the IT run
  that says it can.
- 2026-12-14, Package D: `Vi6CamionIT` is `Vi6ClimbIT` (the task's `git mv`), its shared helper takes a `Route`,
  and the class carries its own `fits` for the cell under a hung rung (Bukkit calls a ladder impassable, the
  search does not). Same asserts, same rules, two more cases.
- 2026-12-14, review pass 1: the lowest rung of a column hung over the floor now slides off onto the floor under it (`CLIMB`, `CLIMB_DOWN_COST`), so the Camion ladder is left both ways; no gap jump out of a climb cell; `diagonalDrop` stops at a climb cell mid-fall; the walker leaps into a column (`ENTER`, `JUMP_IN`) only on a point the path marks a climb.

## Review Triage Log

Pass 1 (2026-12-14): six layers, blind / edge-case / verification-gap, each run by Claude (C) and by OpenCode (O); duplicates merged into one row, sources listed.

| # | Finding | Sources | Verdict | Route |
|---|---------|---------|---------|-------|
| 1 | A column whose lowest rung hangs over the floor (the Camion ladder) is entered from below but never left downward: a climbing body with no climb cell under it takes no drop (`!climbing \|\| grounded`), so a bot on the Camion roof never comes down that ladder. The spec has every column "left onto a floor at either end". | C-blind | real | patch: CLIMB down from the lowest rung into a standable cell right under it, `CLIMB_DOWN_COST`; unit test |
| 2 | A grounded climb cell takes gap jumps; vanilla clamps horizontal speed to 0.15 on a climbable block, so the take-off is crippled | C-edge, O-edge (carpet foot) | real | patch: no `gapJumps` from a climb cell; unit test |
| 3 | `diagonalDrop` falls through vine climb cells mid-drop (only the landing is guarded); the straight drop stops at the rungs | C-edge, C-gap (guard untested) | real | patch: stop at a climb cell mid-drop like the straight drop; unit tests for both guards |
| 4 | `entering()` returns ENTER/JUMP_IN for any climbable cell, without the path's CLIMB hint; the walker counts cave/twisting vines and faceless vines climbable, the search does not | C-blind, C-edge, O-blind, O-edge | real | patch: ENTER and JUMP_IN only when `track.climbs()[cursor]`; unit test |
| 5 | Untested branches: EXIT unit test can't tell EXIT from the plain drive (no FASTEST variant); `climbing && rise > EPSILON` same-level rise | C-gap, O-blind (ENTER/JUMP_IN unpinned) | real | patch: tests |
| 6 | Comments: Spotless broke several mid-sentence (`jumpsIn` "comes / from", TRAVERSE "wall / it was pressing"); the drop loop says the body "takes" the column though no move lands there; `PathMove.CLIMB` Javadoc omits the exits | C-blind, O-blind | real | patch |
| 7 | `PathFinderIT.climbFacesAreReadOffLaddersAndVines` places blocks it never reads (dead setup) | C-blind, O-blind | real | patch |
| 8 | `Vi6ClimbIT`: listener stays registered if the setup lambda throws after `registerEvents`; `isInsideVehicle` read off the main thread in the log line; Javadoc says "Four" over three bullets; `Route` lacks `@param label` | C-edge, C-blind, O-blind | real | patch |
| 9 | `deferred-work.md` closure notes cite `Vi6CamionIT`, which no longer exists | C-gap, C-blind, O-blind, O-gap | real | patch (orchestrator, docs) |
| 10 | A fall through open air onto a column's rungs is never routed (straight drop breaks at the first climb cell, no move lands there) | O-edge | real, conservative (routes missing, none wrong) | defer |
| 11 | The Hangar shaft column has no way down and out: its foot hangs over the trapdoor shaft, and a body leaves rungs only from the ground | C-blind | real, by design (human: no jump from the rungs) | defer |
| 12 | Coverage: re-planning mid-climb; waterlogged and mixed-face vines | C-blind, O-blind | real, low | defer |
| 13 | Glow lichen gains climb semantics | O-blind | not a defect: glow lichen is not in `Tag.CLIMBABLE` | dismiss |
| 14 | `jumpsIn` does not check `(nx, y+2)` | C-edge | low: a head bump shortens the leap, the rungs still take the body | dismiss |
| 15 | A BLOCKED/POST cell under a column foot is read as a shaft | C-edge | the diagonal leap stays physical over a post; no map case | dismiss |
| 16 | Zero-face climb cell with a cursor two up gets EXIT and stalls | O-edge | the search never plans a climb through a faceless cell | dismiss |
| 17 | Raised exit tests the floor's `high`, the spec says "low" | C-edge, O-edge | code is right: the body steps onto the floor's top | dismiss |
| 18 | Camion-ladder case starts at `129 9 149`, under the rung | C-edge | intended: it is the from-below entry case | dismiss |
| 19 | Hanging start may race; `isClimbing` never asserted | C-blind, O-blind | the hanging start is asserted before the walk; `isClimbing` is trace data, the climbed cells are asserted | dismiss |
| 20 | `pressYaw(0)` returns west; `Vi6ClimbIT` duplicates helpers; same-level entry costs unscaled | O-blind, C-blind | only called with faces ≠ 0; style; the spec leaves climb costs unscaled | dismiss |
| 21 | Camion in `REACHABLE_EXITS` never exercised by a live round; `Vi6StealIT` budget not revisited | O-gap, C-blind, O-blind | `Vi6ClimbIT` walks the brain's Camion spot; `Vi6StealIT` green 3× | dismiss |
| 22 | Spec, gitlink and sprint-status not in the diff / stale; suite counts 174 vs 158 | C-blind, O-blind, O-gap | commit-time bookkeeping (step 5); the counts are explained in Verification | dismiss |

Pass 1 outcome: rows 1-8 patched by the implementer session, row 9 by the orchestrator; rows 10-12 appended to `deferred-work.md`; no `bad_spec` or `intent_gap`, so no loopback (`review_loop_iteration` stays 0).

## Design Notes

Vanilla climbing: in a climbable feet block, a body with horizontal collision (or jump held) rises at ~0.1176 blocks/tick; with no input it slides at most 0.15 blocks/tick (no fall damage); sneaking holds it still. Pressing into a ladder collides with its own box; a vine has no box, so the body presses into the block behind its face — hence the press-face requirement. At the top, pressing toward the exit's floor block (solid, by `standable`) keeps climbing until the body steps onto it.

## Verification

**Commands:**
- `NekotineCore/gradlew.bat build` -- green.
- `NekotineCore/gradlew.bat integrationTest --tests "*PathFinderIT" --tests "*PathWalkerIT" --rerun` x3 -- green; then full `integrationTest` once.
- After the walker fix for the grounded foot (and its tests): `:core:test --rerun`, `build`, `integrationTest --tests "*PathWalkerIT" --rerun` x3 (38 tests each), then full `integrationTest` once (11 classes, 177 tests) -- all green. The combined pair was not re-run separately: the full suite runs both classes in one boot.
- `gradlew.bat`, `gradlew.bat build`, `gradlew.bat cleanIntegrationTest integrationTest --tests "*Vi6CamionIT"` x3, then full `cleanIntegrationTest integrationTest` x3 -- green.
- Package D: the same two suites again, after the three new moves, the three `Climb` kinds and the Vi6 rename.

**Final run of each, after the corner-climb (`TRAVERSE`) fix and the test's
exit-rule fix:**
- `NekotineCore/gradlew.bat build` -- green (tasks current from the run that
  followed the fix, so `spotlessCheck` and `:core:test` covered it: 113 tests,
  0 failures, `PathWalkerTest` among them).
- `NekotineCore/gradlew.bat integrationTest --tests "*PathWalkerIT" --tests
  "*PathFinderIT" --rerun` -- 3 runs in a row green, 27 s, 31 s, 28 s: 39
  `PathWalkerIT` and 32 `PathFinderIT` tests, 0 failures.
- `NekotineCore/gradlew.bat integrationTest --rerun` -- green once, 46 s, all
  11 classes in one server boot.
- `gradlew.bat spotlessCheck test --rerun-tasks` -- green, every task
  re-executed: the plain suite is 4 classes, 95 tests, 0 failures.
- `gradlew.bat cleanIntegrationTest integrationTest --tests "*Vi6CamionIT"` -- 3
  runs in a row green (20 s, 17 s, 19 s), 2 tests, 0 failures each: 109 ticks
  from the ledge's east entry and 53 from the vine, both `ARRIVED`.
- `gradlew.bat cleanIntegrationTest integrationTest` -- green once, 1 m 34 s: 27
  classes, 174 tests, 0 failures, `Vi6CamionIT`, `Vi6StealIT` (Camion in
  `REACHABLE_EXITS`), `Vi6FleeIT`, `Vi6PostLedgeIT` and `Vi6SoakIT` among them.
- The full Vi6 suite is recorded once, not three times, per the repository's
  rerun rule in `AGENTS.md`: one run of each full suite after the fixes, plus the
  three of only the class they touch (`*Vi6CamionIT`).

**Package D runs (2026-12-14).** Test counts are read from the
`test-results/integrationTest` XML files of the run itself, after
`cleanIntegrationTest`, with `@RepeatedTest(3)` counted per invocation (the
Vi6 suite is 95 test methods, 158 invocations):
- `NekotineCore/gradlew.bat spotlessApply build` -- green: `:core:test` 261 tests,
  0 failures (`AStarSearchTest` 105, `PathWalkerTest` 117 among them).
- `NekotineCore/gradlew.bat integrationTest --tests "*PathWalkerIT" --tests
  "*PathFinderIT" --rerun` -- 3 runs in a row green: 42 `PathWalkerIT` (three new
  Package D structures, each at `WALK` and `FASTEST`) and 35 `PathFinderIT` (three
  new real-block routes), 0 failures.
- `NekotineCore/gradlew.bat integrationTest --rerun` -- green once, 47 s: 11
  classes, 184 tests, 0 failures.
- `gradlew.bat` and `gradlew.bat build` -- green (Spotless, the plain suite, the
  jar).
- `gradlew.bat cleanIntegrationTest integrationTest --tests "*Vi6ClimbIT"` -- 3
  runs in a row green, 21 s, 18 s, 21 s: 4 tests, 0 failures each. The Hangar
  route arrives in 87 ticks, the Camion ladder and roof in 47, the two vine cases
  in 109 and 53.
- `gradlew.bat cleanIntegrationTest integrationTest` -- green once, 1 m 29 s: 27
  classes, 158 tests, 0 failures, `Vi6ClimbIT` among them. `Vi6ClimbProbeIT` is
  deleted, so the map geometry now lives only in the routes' own probes.
- The full suites are recorded once each and the touched classes three times, per
  the repository's rerun rule in `AGENTS.md`.
- Note for whoever compares: the Vi6 full-suite entry above (Packages A-C) records
  174 tests for the same 27 classes, and no integration test file changed test
  counts since (`git diff --stat` on `src/integrationTest` is the rename and
  `Vi6StealIT`'s four lines). This run's 158 is the sum of `tests=` in the XML
  files of that run, after `cleanIntegrationTest`; the older figure could not be
  reproduced and is left as it was recorded.

**Two environment snags, not code:** `:clean` could not delete
`build/tmp/.cache/expanded` and `:preparePaperTestServer` refused to sync over
`build/it-server/worlds/world/session.lock`, both held by a Gradle daemon whose
server JVM had just exited. `gradlew.bat --stop` and deleting `build/it-server`
clears them; the runs above are after that.

**After review pass 1 (2026-12-14), run by the orchestrator:**
- `NekotineCore/gradlew.bat build` -- green; `core` unit tests 267, 0 failures (`AStarSearchTest` 108, `PathWalkerTest` 120).
- `NekotineCore/gradlew.bat :bots-test-host:integrationTest --tests "*PathWalkerIT" --tests "*PathFinderIT" --rerun` -- 3 runs in a row green: 43 + 35 tests, 0 failures.
- `NekotineCore/gradlew.bat integrationTest --rerun` -- green once: 11 classes, 185 tests, 0 failures.
- `gradlew.bat`, `gradlew.bat build` -- green.
- `gradlew.bat cleanIntegrationTest integrationTest --tests "*Vi6ClimbIT"` -- 3 runs in a row green, 4 tests each.
- `gradlew.bat cleanIntegrationTest integrationTest` -- green once: 27 classes, 158 tests, 0 failures.
