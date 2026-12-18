All done — three consecutive green runs, everything calibrated on the real server. Full results below.

## Timing table (all rows deterministic: min = median = max across 3 rounds)

`dist`/`rise` = the jump's planar distance and apex above take-off feet; `air` = flight ticks; `head` = run tick the head first touched the ceiling / blocks past the press; the sprint key drives one SPRINT and FASTEST jump identically.

| move | pace | air | dist | b/t | rise | head | outcome |
|---|---|---|---|---|---|---|---|
| gap-1 / gap-2 / gap-3 | SPRINT/FASTEST | 11 | 3.34 | 0.30 | 1.25 | – | landed |
| gap-4, gap-5 | SPRINT/FASTEST | – | – | – | 1.25 | – | fell |
| gap-1-walk, gap-2-walk | WALK | 11 | 1.85 | 0.17 | 1.25 | – | landed |
| gap-3-walk | WALK | – | – | – | 1.25 | – | fell |
| rise-1-1 / rise-1-1-walk | SPRINT / WALK | 8 | 1.18 / 1.31 | 0.15 / 0.16 | 1.25 | – | landed |
| rise-1-2 | SPRINT/FASTEST | 8 | 2.49 | 0.31 | 1.25 | – | landed |
| rise-1-2-walk, rise-1-3, rise-1-3-walk, rise-2-1/2/3 | – | – | – | – | 1.25 | – | fell |
| drop-1 … drop-4 (walked off) | WALK | 13/14/16/17 | 2.22/2.42/2.81/3.01 | 0.17–0.18 | – | – | landed |
| flat-jump | SPRINT/FASTEST | 11 | 3.34 | 0.30 | 1.25 | – | landed |
| flat-jump-walk | WALK | 11 | 1.85 | 0.17 | 1.25 | – | landed |
| step-up / step-up-walk | SPRINT / WALK | 8 | 0.74 / 1.31 | 0.09 / 0.16 | 1.25 | – | landed |
| run-off-1 / -2 / -3 | SPRINT | 4/6/8 | 0.84/1.26/1.70 | 0.21 | 0 | – | landed |
| run-off-1 / -2 / -3-walk | WALK | 4/6/8 | 0.65/0.97/1.31 | 0.16 | 0 | – | landed |
| water-1 (walk), water-2 (sprint) | – | 11 | 1.85 / 3.34 | 0.17 / 0.30 | 1.25 | – | landed |
| ceil-2-1 | SPRINT/FASTEST | 3 | 1.06 | 0.35 | **0.20** | 37t / 0.48 | landed |
| ceil-2-1/2/2/3-walk, ceil-2-2, ceil-2-3 | – | – | – | – | 0.20 | touched | fell |
| secretariat (straight dz2, slab, ceil 2.5) | SPRINT/FASTEST | 3 | 1.06 | 0.35 | **0.70** | 38t / 0.77 | landed |
| secretariat-walk | WALK | – | – | – | 0.70 | 48t/0.35 | fell |
| **win-25-straight (0,2)** | SPRINT/FASTEST | 3 | 1.06 | 0.35 | 0.70 | 38t / 0.77 | **landed** |
| **win-25-2-1, win-25-1-2** | SPRINT/FASTEST | 3 | 1.06 | 0.35 | 0.70 | 38t / 0.77 | **landed** (edge catch, see note) |
| **win-25-2-2** | SPRINT/FASTEST | – | – | – | 0.70 | 38t / 0.77 | **fell** |
| **win-30-straight / 2-1 / 1-2 / 2-2** | SPRINT/FASTEST | 8 | 2.49 | 0.31 | **1.20** | 41t / 1.63 | **landed** (all four) |
| ceil-25-2, ceil-25-2-walk, ceil-25-3, ceil-2-too-high | – | – | – | – | ≤0.70 | touched | fell |
| diag-1-1 / 2-2 / 3-3 | SPRINT/FASTEST | 11 | 3.34 | 0.30 | 1.25 | – | landed |
| diag-2-2-walk | WALK | 11 | 1.85 | 0.17 | 1.25 | – | landed |
| diag-2-1 / 3-1 / 3-2 (shallow) | SPRINT/FASTEST | 11 | 3.34 | 0.30 | 1.25 | – | landed |
| neo-1-1 / neo-1-2 | SPRINT/FASTEST | 11 | **1.88 / 2.54** | 0.17 / 0.23 | 1.25 | – | landed |
| neo-2-1 | SPRINT/FASTEST | – | – | – | – | – | fell |
| neo-blocked (two pillars) | SPRINT/FASTEST | – | – | – | – | – | none (pins into wall, never jumps) |
| **neo-1-1-walk / neo-1-2-walk** | WALK | 11 | **1.24 / 1.68** | 0.11 / 0.15 | 1.25 | – | **landed** |
| climb-1 / climb-2 (exit walk) | WALK | 11 | 1.74 | 0.16 | 0.25 | – | landed |
| climb-1-down / climb-2-down | WALK | 13 | 2.11 | 0.16 | 0.25 | – | landed |
| climb-1/2/3-fast | SPRINT/FASTEST | 13 | **3.41** | 0.26 | 0.83 | – | landed |
| climb-3 (walk dz4) | WALK | – | – | – | 0.25 | – | fell |
| climb-3-down | WALK | – | – | – | – | – | fell |
| run-walk / run-sprint / run-fastest | WALK/SPRINT/FASTEST | steady **0.22 / 0.28 / 0.36** b/t, ramp 7 / 7 / 15 ticks | | | | | ran |

**Secretariat window answer:** the straight 2-cell hop lands at 2.5 of headroom exactly as on the map (1.06 blocks, apex capped 0.70, head touched 0.77 blocks past the press). The (2,1)/(1,2) diagonals *do* land under the 2.5 ceiling, but only by the lip: touchdown is centred ~1.99 — the raised floor's near edge catches the box and the settle slides it in. The (2,2) — what the search offers — **falls short and drops into the void** at 2.5, and lands only when the ceiling is raised to 3.0 above the slab top (arc rises to 1.20 then; head still grazes). Note: 3.0 cannot be a full-block face (bottoms sit on integer levels), so the 3.0 rows hang a row of top-slabs; the next whole-block ceiling is 3.5, which no longer caps the arc at all (free apex 1.25 fits).

**Walking neos (T7):** both land on the corrected rig — the earlier "landed" numbers came from a rig that measured a ground walk-around; the honest air swing lands (1,1) at 1.24 and (1,2) at 1.68 walked. Related finding: a pillar in the **run's own file** (which `diagonalHop` also accepts, `i == 0`) is not swung — the body lands on top of it; the rig now models the `j == 0` side pillar, whose edge the turn genuinely clears.

## Assertions added (all retuned to this measured ground truth)
- Outcomes: gap controls; gap-3 landed @3.34 / gap-4 fell; gap-2-walk landed / gap-3-walk fell; apex 1.25 both paces; ceil rows 0.20-cap; secretariat 0.70-cap landed / walk fell; diag set; neo-1-1 @1.88, neo-1-2 @2.54 landed, neo-2-1 fell, neo-blocked none; climb boundary (walk 1.74/2.11 landed, sprint 3.41 even dz4, walk dz4 fell, climb-3-down fell); water arcs unchanged; flat-jump/step-up/run-off timing bands; rise matrix landed/fell.
- New: 8 window rows (landed/fell per above), win-25-2-2 distance and win-30-2-2 dist 2.49 @ rise 1.20; `assertCeiling` (new helper) pins the head-touch mark on win-25-straight, win-25-2-2 and win-30-2-2; `assertSpeed` (new helper) pins steady ground pace vs `WALK_SPEED` 0.2158 and `SPRINT_SPEED` 0.2806, and the **bunny-chain 0.36 b/t — above `SPRINT_JUMP_SPEED` 0.32** — with its 15-tick ramp.
- Rig fixes shipped with this iteration: side-pillar NEO geometry, CLIMB rise measured from the rung exit, `outcome()` "none" no longer misfires on climbs, `diag-rise-2-2` removed, pace label fixed, duplicated water cases gone, `GROUNDED_TICKS` deleted.

## Verification
`spotlessApply` clean; `:bots-test-host:integrationTest --tests "*ParkourReachIT"` green **3 consecutive runs** (53.4 s, 59.5 s, 59.5 s; 0 failures, 0 errors). Only `ParkourReachIT.java` is modified, uncommitted, on `feat/bots-7-16-measure`.

## "M" paragraph for the spec's Implementation Notes

> **M (measure).** `ParkourReachIT` now measures the real-server ground on which P2 rebuilds A* costs as travel times: ~70 geometries × 3 rounds at 1000 TPS, tick-deterministic (every min = median = max), report at `bots-test-host/build/it-server/build/reports/parkour-reach.md` + CSV trace. Ground speeds: walk **0.22** b/t (constant 0.2158, 7-tick ramp), sprint **0.28** (0.2806, 7), FASTEST chained sprint-jumps **0.36** — the chain is *faster* than the single-jump `SPRINT_JUMP_SPEED` 0.32 and needs 15 ticks to reach it. Single jumps: reach 3.34 (sprint) / 1.85 (walk) with 11 air ticks, apex 1.25 both paces; ceiling caps confirm `PARKOUR_BODY` 1.8 (apex = ceiling bottom − 1.8: 0.20 and 0.70 measured); `PARKOUR_LANDING_MARGIN` 0.2 explains the marginal lands (gap-2-walk, diag-2-2-walk, the window diagonals all catch the floor's near lip at centre ≈1.99 and slide in). Cell-to-cell: step-up 8 ticks, flat jump keeps full reach, run-offs 4/6/8 ticks per 1/2/3-block drop, walked drops 13–17. Neo: the swing rounds a side pillar (`j == 0`) — (1,1) 1.88, (1,2) 2.54 landed sprint, **1.24 / 1.68 landed walking** (T7: walking neos are physically real); a pillar in the run's own file is jumped *onto*, not swung, and a run shut in by two pillars never leaves the ground. Climb exits reach dz 2 walking (1.74) and dz 4 with the sprint key (3.41). **Secretariat window:** under the map's 2.5-ceiling the apex caps at 0.70 and carries only 1.06 blocks — straight dz2 and the lip-caught (2,1)/(1,2) land, the **(2,2) the search offers falls short** and drops into the void; the (2,2) lands only from ≥3.0 of headroom (arc 1.20, 8 ticks, 2.49 blocks). Head-touch marks (0.77 past the press at 2.5, 1.63 at 3.0) are asserted, including on the fell rows. All constant-backing rows are pinned by assertions (T20); the suite runs 3× and is green on every run.