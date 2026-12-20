# Story 7.16 search layer: triage of three reviews

Inputs: `7-16-search-claude-adversarial.md` (ADV), `7-16-search-claude-edges.md` (EDG), `7-16-search-opencode.md` (OC).
Code: NekotineCore `85e0508` (`git show`, not the working tree; `PathWalker` is out of scope), Vi6 `HEAD` `src/main`. Line numbers are `AStarSearch.java` at `85e0508` unless another file is named. I re-traced every finding; nothing was run.

Three facts the verification turned on:
- **Every non-floor cell packs `low = high = 1`.** That covers OPEN, EDGE, BLOCKED and LIQUID (`PassageGrid.read` ~2290, `Reading.OPEN` and the others = `(kind, 1, 1, 0)`). So a climb take-off's `floor = y - 1 + high(y - 1)` is `y` whatever sits under the rung: ladder, vine, air or stone.
- **`landing(x, y, z)` returns `y + 1` when the feet cell itself `holds`.** That is the case for a non-climbable EDGE plate or a SCAFFOLD cell. So a same-level diagonal landing never has an EDGE or SCAFFOLD **feet** cell; only its **head** cell can be faced.
- **The heuristic is not admissible.** `heuristic` = octile × `cheapest`, with `cheapest = min(scale, gapCostPerBlock)` = 1 at WALK and 0.674 at SPRINT/FASTEST. A diagonal hop costs `hypot(a, b) × gapCostPerBlock`. For off-octile shapes the octile distance is larger than the Euclidean one: (2,1) gives 2.414 against 2.236, and (3,1) 3.414 against 3.162. `relax` never reopens CLOSED nodes (1977). OC's "clean" reading is wrong: `cheapest` is a lower bound per block, but octile is not a lower bound on planar distance.

## Table

| id | source | file:line | sev | class | issue | fix / reason |
|---|---|---|---|---|---|---|
| T1 | ADV-1, EDG-1 | `parkourLanding` 1406-1450 | high | patch | Down-landing (`ly < y`): the landing column is never read at `ly+2..y+1` (and `y+2`), so a lintel or lip at take-off head height passes. `gapJumps`' `columnOpen(ly..max(y,ly)+2)` refuses the same jump. | For `ly < y`, require the landing column `OPEN` from `ly+2` to `y+1`, and cap the apex with `ceilingRise(lx, lz, y, floor)` too. Test: a 2-down hop with a stone at landing `y+1` gives no `PARKOUR`. |
| T2 | ADV-2, EDG-2 | `diagonalHop` 1506-1508, `parkourStand` 1887 | medium | patch | Diagonal landing: no face check. A faced **head** cell (an open trapdoor at `y+1`) is landed through its plate. Feet-level EDGE and SCAFFOLD are already refused by `landing()` (T33). | Require the landing's feet and head `OPEN` (`clear`) unless it is a post-band landing, as the walked diagonal does. Test: a (2,2) hop with `OPEN_TRAPDOOR_WEST` at landing head gives no hop; same grid without it hops. |
| T3 | EDG-3 (OC-"clean" contradicted) | `heuristic` 2005-2008; class Javadoc 235 | medium | patch | Octile × `cheapest` overestimates (2,1), (3,1) and (3,2) hops by up to 7.6 %, with no reopening: suboptimal paths, against the Boundary "heuristic stays admissible". | Euclidean planar distance × `cheapest` (consistent, since every move costs at least that), or octile × `1/sqrt(4-2√2)` ≈ 0.9239. Fix the Javadoc. Test: assert `h(start) <= cost` on a goal one (2,1) hop away, and add an A*-vs-Dijkstra cost comparison on a hop-rich grid if a seam exists. |
| T4 | ADV-3a | `expand` 709 + `parkourJumps` 1369 / `parkourLanding` | medium | patch | Climb take-off has `floor = y` (see fact 1), so the landing limit is `y+1.05` and a climb jump **one level up** is offered at every pace. That contradicts the class Javadoc (187) and the matrix ("same level or lower"), and `ParkourReachIT` measures only `climb-N` and `climb-N-down`. | Pass `climbing` into `parkourLanding` and refuse `ly > y` out of a climb cell; the body can climb one rung and leap level. Test: ladder take-off, landing block at `y`, 2 columns out: no `PARKOUR` to `y+1`. |
| T5 | ADV-3b | `ceilingRise` 1656 | — | dismiss | "A vine over a vine gives floor `y-1`, so the ceiling cap is 1.2." False: an OPEN cell packs `high = 1`, so `floor = y` and the cap is 0.2, as for a ladder. | Fact 1. |
| T6 | ADV-4, EDG-5 | `airOrWater` 1704; `arcRise` 1632; diagonal void 1529 and platform 1535; `ceilingRise` 1665 | medium | patch | LIQUID is accepted at the body's own feet and head levels (`y`, `y+1`) and as free sky at `y+2`. The Decision allows water **below** the take-off only, and `ParkourReachIT` measured water at `FLOOR_Y` only. A waterfall or flooded channel is "flown". | In gap and swept columns, LIQUID only at `y-1`; require OPEN at `y..y+1`; LIQUID at `y+2` stops the arc. Tests: water at `y` in the gap column gives no hop; water at `y-1` hops (see T17). Re-run C2 `Vi6ParkourIT` (Jardin) after. |
| T7 | ADV-5 | `diagonalHop` 1571-1580 | medium | **decision** | A (1,1) neo (1.414 ≤ 1.85) is offered at WALK. `ParkourReachIT` measured neos only fast; no test pins it. Vi6 leaves at WALK. | Options below. |
| T8 | ADV-6, EDG-8, OC-1 | `diagonalParkour` 1470-1490, `diagonalHop` 1496-1590 | medium | patch | On open floor every swept cell is a "platform": up to 196 columns per expansion at sprint (68 at WALK) are scanned, each with ~6 cached reads and 3 `allowed()` calls, before `voids == 0` drops the hop. `allowed` → `idOf` allocates node slots for `y+1`/`y+2` cells. `postBand` also runs before the cheap `landing` gate. | Gate first: `landing == y`, then `parkourStand`, then `postBand` only when needed. Per direction, read the 4×4 `y-1` void mask once and skip `(a, b)` rectangles with no void. Run `ceilingRise`/`allowed` only after geometry passes. Behaviour-preserving: the existing suite must stay identical. |
| T9 | EDG-7 (ADV-6 mentions) | `diagonalHop` ~1561; test `noParkourHopOverAColumnTheRuleForbids` 3335 | low | patch | Diagonals ask the rule at `y+2`, which is not a feet level. Straight hops ask `y..y+1` (`gapsAllowed`), and the Javadoc says feet levels. | Ask `y..y+1` only, and drop `(2,3,2)` from the test (record the re-pin in the spec log). |
| T10 | ADV-7 | `postBand` 1123 vs `postCell` 968 | low | patch | A band landing over a leaf, scaffold or slab support becomes a POST-feet/head node that `expand` does not route to `postMove` (`postCell` needs a SOLID floor). A straight WALK then leaves through the post. | Require `grid.cell(x, y-1, z) == Cell.SOLID` in `postBand`, as `fliesTheStrip` does via `postCell`. Test: a chain at landing head over an open-trapdoor support gives no band landing. |
| T11 | ADV-8, OC-2 | `diagonalHop` 1504-1516, `fliesTheStrip` 1166 | low | defer | An equal diagonal asks only the x-axis band or strip, and an unequal one only the dominant axis, so the rotated Secretariat window is under-offered. It never offers an unsafe move; Secretariat (b) works. | Out of scope for the map. The B6 walker aims at one axis, so a fix needs a walker change too. Record in `deferred-work.md` (post-band symmetry). |
| T12 | ADV-9 | platform 1537, `parkourReaches` 1697 | low | defer | Landing and platform heights use `low`, so a stair's high half near the take-off is under-read (slab take-offs only). It is 7.4's `low` convention. | Changing it means changing the 7.4 rule too. Record in `deferred-work.md` with T11. |
| T13 | EDG-4 | `neoPillar` 1598-1604 | medium | patch | `Cell.BLOCKED` counts as a pillar. In the real world, BLOCKED means cobweb, fire, lava, powder snow, cactus, berry bush, closed fence gates, no data, or `Passage.BLOCKED`. Real full blocks read SOLID (A1b). The neo's box rubs or enters a hazard. | Accept only the full SOLID cube. Use `solid()` in fixtures (neo tests already do). Test: cobweb or fire (BLOCKED) at the `neoRow` pillar gives no `PARKOUR`. Do not touch the walker's B3 `Kind.BLOCKED` acceptance (another session; harmless once the search stops offering). |
| T14 | EDG-6 | `parkourLanding` 1449, `diagonalHop` 1587 | medium | **decision** | A hop costs planar distance × `gapCostPerBlock` with no jump premium. At sprint, 0.674 < 0.769 walk, so a hop beside any void beats the walked line, and at WALK a (2,1) hop (2.236) beats the walked L (2.414). Bots jump rims they could walk, and each jump is a walker failure point. This is the spec's cost model as written. | Options below. |
| T15 | ADV-11, EDG-9 | Vi6 `ChaseBrain.java` 412-435, 559-574 | low | patch | C1 regression: `exitSpots` now includes fallback spots (`through != null`), which ChaseBrain never walks on. A fleeing thief can spend a STUCK walk on Couloir's `107 13 197`, and a guard's `cutRetreat` can aim at it. Before C1, Couloir had no spot. | In ChaseBrain, filter `through() != null` out of `exitSpots(map, world)`. This restores pre-C1 flee and retreat behaviour and is the smallest brain change. Test: an existing ChaseBrain unit or IT seam, or a note in C1 if none. |
| T16 | EDG-10 | Vi6 `RoamingBrain.java` 201, 237-263 | low | defer | Push-through robustness: a single exit loops walk → push → walk, and the `goalMode != mode` branch stops the walker without `releasePush` (no live path today). The face concern is mostly covered, since Bukkit `isPassable` is false for plates and panes. | Defer to the Vi6 leave-robustness item (with T30). |
| T17 | EDG-11 | `AStarSearchTest` 3527 `pond` | low | patch | The "gap over water" unit rows put water at `y-2`; the gap column's `y-1` is default OPEN, so LIQUID is never read. | Add a row with LIQUID at `y-1`: hopped at every pace, refused with void and no floor, never landing in the water. It pins T6's allowed half. |
| T18 | EDG-12 | `AStarSearchTest` 3399 | low | patch | `aNeoIsNotJumpedWhenBothSideColumnsAreBlocked`: `(2,1,0)` is outside the (2,1) rectangle; `(2,1,2)` alone refuses. | Drop `(2,1,0)`, rename to what it tests, and add a one-side-blocked control. |
| T19 | OC-7 | `AStarSearchTest` 3418-3424 | low | patch | The `(3,1,2)` iteration forbids the goal, so it passes whatever the sweep does. | Assert `!reached()` for that entry, and add a head-level swept cell (e.g. `(2,2,2)`), which T9's change keeps meaningful. |
| T20 | EDG-13, OC-6 | `ParkourReachIT.java` 185-190, 214-217 | medium | patch | The rows the constants rest on are measured, not asserted (`gap-4`, `gap-1-walk`/`gap-2-walk`, `ceil-2-1`/`ceil-2-2`, `secretariat`, `ceil-2-too-high`, `diag-2-2`, `neo-1-1`, `neo-blocked`, `climb-*`). A Paper physics change would silently invalidate the search. The water loop adds `water-1`/`water-2` twice. | Assert the constant-backing rows (one per family), and drop the redundant loop. Copy the measured matrix into the spec's Implementation Notes: the report is gitignored. Needs one `bots-test-host` IT run. |
| T21 | ADV-10, EDG-14, OC-3, OC-4, OC-5 | see details | low | patch | Javadoc and comments contradict the code. | Rewrite each sentence listed in the details. |
| T22 | ADV-10 | Vi6 `RoamAreas.java` 141-143 | low | patch | `exitFallback` claims a tie-break "by x, then y, then z". The code keeps the first strict minimum in `boxColumns` order (distance, x, z), then y, then `SIDES` order. | Reword the Javadoc to the real order. |
| T23 | OC-3 (behaviour part) | `diagonalHop` 1521-1565 | low | defer | The full bounding rectangle is charged, including cells the body never enters, so some hops are under-offered. It is safe, and A1 pinned it deliberately. | Revisit only if a map shows a refused human diagonal. `deferred-work.md`. |
| T24 | EDG-15 (edge 1) | `BlockModel.java` 259-262 | — | dismiss | Kelp, seagrass and bubble column stay BLOCKED, so a weedy pond refuses the hop. | A1 decision: "WATER only". This is the conservative choice, not a defect. |
| T25 | EDG-15 (edge 2) | `BlockModelTest` | low | defer | No unit test pins `read()` (WATER → LIQUID, LAVA → BLOCKED, post tags). `PathFinderIT` covers them on a server. | Next BlockModel touch. |
| T26 | OC-8 | `BlockModel.ofShape`, `vine(...)` | — | dismiss | "Weeping and twisting vines read FLOOR." Vanilla gives them `noCollission()`, so the collision shape is empty and they read OPEN, like vines. | No such reading exists. |
| T27 | OC-9 | Vi6 `RoamAreas.holds` 297-303 | — | dismiss | Shape-based `climbFaces == 0` vs the search's material `climbable`. They differ only for an EDGE-shaped CLIMBABLE block that is not a ladder. Vines, weeping and twisting vines have no collision (OPEN); scaffolding is SCAFFOLD; ladders have a face. No vanilla block reaches the divergence. | Equivalent on every real block. |
| T28 | OC-10 | Vi6 `RoamAreas` 279-303, `RoamingBrain` 337 | low | defer | The `holds` rasterisation runs before the cheap passability tests, and exit spots are scanned per brain per round on the main thread. Unmeasured. | Measure a "Go" tick on the dev server first. Vi6 perf item. |
| T29 | OC-11 | Vi6 `RoamAreas.passable` 305 | low | defer | Bukkit `isPassable` lets fire, cobweb and berry-bush cells through where A* reads BLOCKED. This predates 7.16, and the leave cycles on it. | Vi6 leave-robustness item (with T16 and T30). |
| T30 | OC-12 | Vi6 `RoamingBrain` 237-289 | low | defer | A leave never re-checks `canLeaveMap()` and never bounds its cycles. This predates 7.16 and is documented. | Vi6 leave-robustness item. |
| T31 | OC-13 | Vi6 `RoamAreas` 122-136 | — | dismiss | Exit spots ignore the path rule. That is informational, and correct today (`thiefInside` with leaving = `none()`). | Not a defect. |
| T32 | ADV-10 (behaviour part) | `ceilingRise` 1665 | low | defer | A ladder rung at `y+2` counts as free sky. Its plate does collide, and diagonals never face-check it. Straight hops check faces to `y+2` via `entersFree`. | It needs a rung hung alone over air in a swept column, which is rare. `deferred-work.md`. The Javadoc half is in T21. |
| T33 | ADV-2 (scaffold sub-claim) | `landing` 1758 | — | dismiss | "A diagonal lands in a SCAFFOLD (or feet-level EDGE) cell." `landing(lx, y, lz)` returns `y+1` when the feet cell `holds`, so `diagonalHop`'s `landing != y` refuses it. A straight landing onto a scaffold therefore stands on its top. | Fact 2. |

## Details

**T1 grid (verified).** Take-off at `(0,5,0)` on stone. Gap column `x=1` is void. Landing column `x=2` has stone at y 2, air at 3-5, and stone at `(2,6,0)`.
- `landing(2,5,0)` reads levels 4 and 3 as OPEN and level 2 as holding, so it returns `ly = 3 = y-2`.
- `parkourStand` reads 3 and 4, and `ceilingRise(…, 3)` reads 5 (OPEN, apex 1.25).
- `entersFree` levels 3..6 see no faces on stone.
- So `PARKOUR` is offered. The body's front reaches `x = 2.0` after about 1.2 blocks of flight, near its apex, head-first into the stone at y 6.

When `ly = y-3`, level `y` is also unread (`landing` only asked `holds`).

**T2 refinement.** Neither EDG-2's scenario (plate at the landing **feet**) nor ADV-2's scaffold case reaches `diagonalHop`'s body: `landing()` returns `y+1` (T33). What remains is a faced cell at the landing's **head** (y+1): a top-half open trapdoor, or any EDGE whose feet cell below is OPEN. That still violates "no diagonal enters an edge cell" and the faces Boundary.

**T3 numbers.** Overestimates by shape, as octile over Euclidean:

| shape | octile | Euclidean | ratio |
|---|---|---|---|
| (2,1) | 2.414 | 2.236 | 1.080 |
| (3,1) | 3.414 | 3.162 | 1.080 |
| (3,2) | 3.828 | 3.606 | 1.062 |

The worst case over all angles is `sqrt(4 - 2√2)` = 1.0824. A T14 surcharge of at least 0.18 × `cheapest` on every `PARKOUR` would also make each hop cost at least its octile. That alone would restore consistency, but do not rely on it: fix the heuristic.

**T4 why the fix is cheap.** The search can always climb one more rung and take the level leap. Refusing `ly > y` out of a climb cell removes no reachable landing that matters. It aligns with the Javadoc (187) and the matrix row.

**T6 caution.** The Jardin's pond surface is at y 8, which is `y-1` of the y 9 bank, so the probed route should survive. But the C2 `Vi6ParkourIT` must be re-run after this patch. The A1b WALK route `190 9 103 → 188 9 104` sweeps columns whose water levels were not recorded in the spec.

**T8 counts.** Rectangle cells, excluding the take-off and landing, for each (a,b):

| (a,b) | (1,1) | (1,2) | (2,1) | (1,3) | (3,1) | (2,2) | (2,3) | (3,2) | total |
|---|---|---|---|---|---|---|---|---|---|
| cells | 2 | 4 | 4 | 6 | 6 | 7 | 10 | 10 | 49 |

That is 49 per direction, and ×4 directions = 196 per expansion at sprint. At WALK, the reach pre-check keeps only (1,1), (1,2), (2,1) and (2,2): 17 × 4 = 68. Grid reads are cache hits after the first. The real cost is the `allowed`/`idOf` slot allocation for `y+1`/`y+2` cells, plus `PathRule.allows` on first touch. OC-1's "about 8 lookups plus a solve" for `postBand` applies only to POST cells; on plain cells `gapBand` returns null after 2 reads. The reorder is still right.

**T13.** In the real world, every full cube reads `Kind.FLOOR`, which is SOLID with low 1 and bottom 0, and so passes the SOLID branch. Dropping BLOCKED loses only closed fence gates as pillars.

**T21 sentences to fix (NekotineCore).**
- Class Javadoc 235: "octile … never overestimates". Fix with T3.
- `ceilingRise` comment ~1660 and `arcRise` Javadoc: a ladder rung "holds no collision of its own". It has a 3/16 plate read as EDGE.
- `PassageGrid` Javadoc 2150: "seven cells". `Cell` has eight.
- `Cell.POST` Javadoc: "A fence or a wall". Add panes, bars, chains, lightning rods and end rods (mirror `Kind.POST`).
- `MAX_PARKOUR_GAP` Javadoc 275-277: "fell in the pit at 3, … level up or own". `gap-3` landed; the cap comes from the climb rows and is applied to every straight parkour.
- `PARKOUR_EDGE` Javadoc 315-319 vs `PARKOUR_REACH` 288-292 / `parkourReaches`: the reach is to the point where the box front meets the near face. Word all three the same way.
- `diagonalHop`/`diagonalParkour` Javadoc 1454, 1493 and comment 899, plus `fliesTheStrip` 1160: "columns the body sweeps". The code scans the whole rectangle (T23).
- Class Javadoc "faces are asked as the body crosses them". It is now true for diagonal landings after T2; check the sentence after that patch.
- `AStarSearchTest` comments in `blockedCellsAreNeitherFloorNorPassable` and `passageFloorBridgesAGap` call BLOCKED strips "water".

## Decisions

**T7: WALK (1,1) neo.**
- (a) Refuse a neo (`walls > 0`) at WALK until one is measured. This is safe, and Vi6's WALK leave routes use no neo per A1b.
- (b) Add `neo-1-1-walk` (and `neo-1-2-walk`) to `ParkourReachIT`. Keep the (1,1) offer if it lands, add a `PathWalkerIT` WALK neo row, and assert the row (T20).
- (c) Accept as is and record it as a known unmeasured offer.

**T14: hop cost premium.**
- (a) Keep the spec's model (planar distance at sprint-jump speed) and accept rim-hopping as a known behaviour.
- (b) Add a per-hop surcharge to `PARKOUR` (e.g. `(STEP_UP_COST - WALK_COST) × scale`, as a jumped walk pays). A hop then wins only on real savings. This changes the Boundary sentence, needs a Spec Change Log entry, and re-pins A2's exact-cost tests and `aGapJumpCostsItsTravelTimeAtThePace`. It also makes octile consistent again (T3 details).
- (c) Narrow: refuse a diagonal hop whose landing an adjacent walked move reaches at no greater cost (the (1,1) and rim cases only).

## Fix packages (patch rows)

All are search-only or test-only in NekotineCore unless marked Vi6. None touches `PathWalker`, which another session is editing. After P1a, P1b and P2, re-run `PathFinderIT` and C2 `Vi6ParkourIT` once.

| package | rows | concern |
|---|---|---|
| P1a search guards: landings | T1, T2 | Landing-column checks: the straight down-landing flight levels, and the diagonal landing's faced head. |
| P1b search guards: take-off and sweep | T4, T6, T10, T13 | Climb up-landing, water levels, post band over a non-SOLID floor, BLOCKED pillar. Each has its unit row. |
| P2 heuristic/cost | T3 (+ T14 if (b) is chosen) | Admissible heuristic, its Javadoc and test. |
| P3 perf | T8, T9 | `diagonalParkour` gate order and void mask; the rule asked at feet levels only (re-pin `(2,3,2)`). |
| P4 tests / ParkourReachIT | T17, T18, T19, T20 (+ T7 (b) if chosen) | Unit-test fixes, `ParkourReachIT` asserts and the duplicate loop, the measured matrix copied into the spec. |
| P5 Javadoc | T21 | NekotineCore Javadoc and comments. Do it after P1-P3 so the sentences match the final code. |
| P6 Vi6 brains | T15, T22 | ChaseBrain skips fallback spots; `exitFallback` Javadoc. |

## Counts

- patch: 16 (T1, T2, T3, T4, T6, T8, T9, T10, T13, T15, T17, T18, T19, T20, T21, T22)
- decision: 2 (T7, T14)
- defer: 9 (T11, T12, T16, T23, T25, T28, T29, T30, T32)
- dismiss: 6 (T5, T24, T26, T27, T31, T33)
