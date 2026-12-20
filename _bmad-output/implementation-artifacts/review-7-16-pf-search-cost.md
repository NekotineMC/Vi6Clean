All measurements are done and cleanup is complete — the `p3base` worktree is removed, the scratch bench and label files are deleted, and `feat/bots-7-16-pf` is clean. Here is the report.

---

# PF — A* cost after P2 (`d7e1215`) vs P3 (`8ffb96d`): measurements, attribution, proposals

## How this was measured

A scratch `AStarSearchBenchTest` (untracked, same file in both trees, run only under `:core:test` — no integration server) drove `AStarSearch.search(grid, NO_BLOCKS, PathRule.ANY, pace, …)` on nine synthetic grids × three paces on two git worktrees (`d7e1215` = after P2, `8ffb96d` = P3 before P2), 5 warm-up + 15 timed repeats per cell, budget 200 000. It recorded `Result.expanded()`, `Result.cost()`, path shape (points, move histogram) and wall time. Worktree removed, bench deleted afterwards.

Caveats for reading the table:

- **Cost units differ across the two trees** (P2's own BREAKING note): pre-P2 prices every pace's walks at 0.769/block and hops at 0.674/block; post-P2 prices walks at the pace's measured ground speed (1.0 / 0.769 / **0.599** per block) and a level flight at a flat **2.374** whatever the pace. Absolute costs are only comparable within a column pair marked "same model".
- **Pre-P2 SPRINT and FASTEST were the same model** — their rows were identical everywhere; P2 made them differ. That convergence→divergence is itself one source of path flips.
- One correction to the brief: the spec's F1 numbers read **1391 expanded / 7.9–11.2 ms → 1477 / 16.8–20.3 ms** (nodes +6%, time ×1.8); the "~79" in the F1 note is **ticks of standstill** in the IT, not milliseconds of search.

## 1. The table

Expanded nodes and `ms_min` (per search), **before → after P2**; µs/exp = time per expansion on same-shape cells:

| Grid | Pace | Expanded ×ratio | Wall ms ×ratio | Path change |
|---|---|---|---|---|
| open-64, corner→corner (45°) | WALK | 62 → 62 (1.00) | 0.56 → 0.55 | none |
| | SPRINT | 1069 → 1051 (0.98) | 4.17 → 4.10 | none |
| | FASTEST | **1069 → 62 (0.06)** | **4.17 → 0.24** | none — same path |
| oblique-64, 51×18 diagonal, flat | WALK | **52 → 684 (13.2)** | **0.15 → 1.88 (12.3)** | none |
| | SPRINT | 936 → 910 (0.97) | 2.97 → 2.99 | none |
| | FASTEST | 936 → 684 (0.73) | 3.07 → 2.21 | none |
| holed-64, 20% void | WALK | 184 → 339 (1.84) | 1.30 → 2.30 (1.77) | none (7 PARKOUR both) |
| | SPRINT | 116 → 61 (0.53) | 1.78 → 1.10 | 31→21 hops, 2→10 walks |
| | FASTEST | **116 → 349 (3.0)** | **1.76 → 4.76 (2.7)** | **31 hops → 0 hops** (walks 2→65) |
| holed-96, 20% void | WALK | **465 → 1501 (3.2)** | **3.05 → 9.43 (3.1)** | 16→11 hops |
| | SPRINT | 260 → 343 (1.32) | 4.08 → 5.04 (1.24) | 48→29 hops |
| | FASTEST | **260 → 1444 (5.6)** | **3.96 → 20.3 (5.1)** | **48 hops → 0 hops**, 52→102 points |
| maze-41 (1-wide corridors) | W/S/F | 249 → 249 all | flat (±3%) | none; µs/exp 3.2–4.1 → 3.2–4.0 |
| maze-81 | W/S/F | 1478/1509/1509 → 1482/1506/1482 | 5.36/6.27/5.82 → 5.03/5.67/5.33 | none |
| rooms-55 (factory-like: doors + hole patches, oblique goal) | WALK | 611 → 810 (1.33) | 1.90 → 2.43 (1.28) | none |
| | SPRINT | 846 → 921 (1.09) | 3.59 → 3.76 (1.05) | none |
| | FASTEST | 846 → 814 (0.96) | 3.57 → 3.32 (0.93) | 1 GAP_JUMP+1 PARKOUR → all-walk |
| long-96 gallery, forced hops | WALK | 374 → 374 (unreachable both) | 0.99 → 1.19 | none |
| | SPRINT | 416 → 428 | 1.78 → 1.95 | 6 GAP_JUMP → 1 GAP_JUMP + 2 PARKOUR + 8 walks |
| | FASTEST | 416 → 415 | 1.79 → 1.69 | 6 GAP_JUMP → 1 + 1 PARKOUR + 11 walks |
| capped-40 (feet+2 ceiling, gap every other column) | SPRINT/FASTEST | 21 → 21 | 0.22 → 0.22 | 18 hops both — but cost 25.8 → **13.2** (see §3) |

## 2. Where the growth comes from

**It is not per-node cost.** On every cell where both searches expand the same nodes (both mazes, long-96 WALK, rooms SPRINT) the time is flat (±5%), and µs/expanded is 3.2–4.1 before and after. The added `hopCost` branch, `Math.hypot` vs max/min, and the deleted run-up premium wash out to noise in a hot JVM. F1's same-node ×1.8 wall-time therefore does **not** reproduce in a clean benchmark; the honest reading is that F1's IT measurement was environment-bound (async search thread contending with a 1000-TPS tick loop, cold first-run JIT), which is consistent with F1's own conclusion that the test decided on latency and flipped on near-identical trees.

**It is the heuristic shape, and it is worst off-axis.** Pre-P2 `h = octile × cheapest` exactly matches the 8-way walking metric; post-P2 `h = hypot × cheapest`. On pure ground with an oblique goal (oblique-64 WALK, where the *weight* is unchanged at ×1.0) expansions grew **×13 and wall time ×12 with zero path change** — every detour node inside the f-ellipse now costs less f than before relative to g, so the window fills. The holed-64/96 WALK cells (×1.8/×3.2) are the same effect plus rim hops becoming pricier than the walks around them.

**A second, larger growth is the intended T14 flip — hop chains rewrite to walk detours on hole-heavy maps at FASTEST.** P2 prices a level flight at 2.374 (≈ 0.71/block even at full 3.34 reach) while FASTEST walks cost 0.599/block, so holed-96 FASTEST went from 48 PARKOUR hops (52 points) to **101 pure walks (102 points)**: a 2× longer, non-monotone route through a weaker heuristic → **×5.6 nodes, ×5.1 time**. Not "more parkour candidates" (P2 changed no offer set — only prices) but *fewer hops taken and a longer frontier*.

**One accidental win worth knowing about:** at FASTEST, `cheapest` (0.5994) now *equals* the walked cost per block, so on flat monotone ground all nodes tie at f = C\* and the existing tie-break (f, then lower h, then id) descends straight to the goal: open-64 FASTEST collapsed 1069 → 62 (×0.06). It only holds when the goal direction is axis- or 45°-aligned (hypot matches the octile metric there); oblique goals still pay the shape penalty.

## 3. A correctness finding this bench exposed

The spec says P2's heuristic "keeps it admissible". It does for walks and full flights — but **not for ceiling-capped hops**, which cost `CAPPED_TICKS×TICK = 0.647` for a ≤ 2-block flight (≈ 0.32/block), well under the heuristic's assumed 0.599–0.711/block floor. In capped-40 (ceiling at feet+2 over a gap-every-other-column corridor) the returned path costs **13.2 while h at the start was 27.0** — a ×2 overestimate. Since `relax` never reopens CLOSED nodes, optimality in capped-arc regions is already not guaranteed after P2 (pre-P2 *was* consistent there, hop cost scaled with distance). On the factory map (Secretariat-style low ceilings) this can silently return a suboptimal flee path — the mirror risk of the F1 standstill.

## 4. Proposed fixes (none implemented)

**PF-1. Octile-shaped, consistent heuristic — restores optimality-preserving admissibility at zero behavioural cost.** `h = octile(dx,dz) × min(ground scale, hopCost/octile-offset over the hop shapes the pace offers)` → ≈ 0.983 / 0.695 / 0.599. Every non-capped edge's cost ≥ its octile h-drop (walks exactly, hops with slack: (3,1) hop 2.374 ≥ 2.374 equality at SPRINT's 0.695 floor), so no-reopen stays optimal. Expected: kills the pure-shape regression — oblique-64 WALK 684→≈52, holed-96 WALK 1501→≈500, rooms WALK 810→≈611; keeps FASTEST's plateau win (weight unchanged where ground-bound). One function; re-pin only cells that pin heuristic arithmetic (`theHeuristicNeverOverestimatesTheWay` still passes by construction; exact-cost pins are untouched since path *choices* don't change — a consistent, still-admissible h never changes the optimal path).

**PF-2. Stop pricing FASTEST walks at chain speed when the route does not jump.** `CHAIN_SPEED 0.36` was measured *by chaining sprint-jumps*; a jump-free FASTEST path runs at sprint's 0.2806. Charging walked blocks at 0.7691 at FASTEST (or 0.5994 only while within a chain window of a jump) removes the hop→walk inversion: holed-96/64 FASTEST return to hop-shaped routes (≈260–400 expanded, 52 points, ~4–5 ms), costs become honest measured ticks, and `cheapest` can rise to the hop floor 0.695, shrinking every ground case. This does re-open T14's trade-off at FASTEST — it is a human decision (it contradicts the current re-pins like `aRimHopIsGoneRoundAtEveryPace`), which is why it is listed separately from PF-1.

**PF-3. If more slack is wanted: bounded weighted A\*.** On top of PF-1, use `h' = w·h` with w stated (1.3–1.4): expansions shrink further (~−30–50% on the remaining ellipse cells, e.g. oblique SPRINT ~910 → a few hundred), and the path's travel time is provably ≤ **w× optimal** — an explicit, quotable loss bound. Sound only in combination with PF-1's consistency; must not be stacked on today's overestimating heuristic (the bounds would compound).

**PF-4. Plug the capped-hop hole explicitly.** Either (a) let `relax` reopen a CLOSED node when a cheaper g arrives (a few lines; restores the optimality guarantee for *any* h, including today's, at a small per-relax cost — µs/exp headroom is large per §2), or (b) floor a capped flight's price at what progress it buys (`max(CAPPED_TICKS·TICK, offset×cheapest)` when credited toward h) — but note the true fix there re-litigates M's measured 3-tick arc, so (a) is preferable to (b). If neither lands, document in the P2 note that optimality is guaranteed only where no capped arc is offered.

**PF-5. Consumer-side guard rails (cheap, orthogonal).** F1's test-side fix already ships; the deferred production alternative (thief keeps walking during its async flee search) removes the gameplay consequence of any residual search latency, and an escape-call node budget (~4–8k instead of 100k) caps the worst-case standstill explicitly. Neither changes what A\* returns below budget.

**Recommendation:** PF-1 (+PF-4a if strict optimality under ceilings is required) is the safe, optimal-preserving package; the ×5 hole-field growth needs PF-2, and that one is a modelling decision for the human because P2 deliberately bought T14's detour flips with it.

## 5. Housekeeping

- Scratch bench (`core/src/test/.../AStarSearchBenchTest.java`) deleted from both trees; `bench-label.txt` files deleted.
- Baseline worktree `D:/shared/EclipseProjects/NekotineCore-7-16-p3base` removed (`git worktree list` no longer shows it); this worktree is on `feat/bots-7-16-pf`, clean, nothing committed or pushed.
- The two reports are kept at `C:/Users/tonyg/AppData/Local/Temp/opencode/bench-d7e1215.txt` and `bench-8ffb96d.txt` if you want to re-check any row.