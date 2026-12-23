---
title: 'Story 7.22: Every Solar Industries thief spawn reaches its entrance'
type: 'bugfix'
created: '2026-12-22'
status: 'done'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: 'fe13503259ba83827302e8526dee288d3e4ed78e'
baseline_commit_nekotinecore: 'b345008654c532782ff7e3940ed867c27cac9c2f'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A thief bot can stay on its spawn for a whole infiltration. No test walks a thief from each spawn through its entrance; the Prototype spawn is known to reach no roam area at any pace.

**Approach:** First one IT class covering every thief spawn of the map config. Then diagnose what fails, show the human, fix, and settle the related deferred entries with evidence.

## Boundaries & Constraints

**Always:**
- The spawns come from the map config, never a hard-coded list.
- For each spawn: (a) a search to its entrance trigger box, at `WALK` then `FASTEST`; (b) a thief with the real brain and walker starts on its own spawn, crosses the box and is inside. No teleport into the box.
- The Prototype diagnosis is report only. The human sees it, with a recommended fix, before any fix is built.
- Real inputs only; measure in ticks; no result depends on how long a search takes.
- Entries 3 and 4 are fixed or closed on evidence, not on reading alone.

**Never:**
- A new movement capability, or a fix that is a story of its own (7.19 deeper drops, 7.20 closing trapdoors): propose it through correct-course.
- A map edit without the human's agreement.
- Bot chat about unreachable entrances (8.3); other maps.

**Decisions (human, 2026-12-22):**
- Prototype is fixed by Story 7.19 (deeper drops), built before this story closes.
- A thief from the Prototype spawn may get in by the FabLab hatch or its own; from every other spawn, by the entrance of its spawn.
- Secretariat: the cause is verified before anything is changed.
- The Camion overshoot (entry 3) is confirmed and becomes Story 7.25 (2026-12-23); this story closes without it.

</frozen-after-approval>

## Code Map

- Map data (`test-bundle/plugins/Vi6Clean/Maps/SolarIndustries/Vi6Map.yml`), 7 spawns, 11 entrances. Trigger boxes `min..max`:
  - Hangar spawn 107.5 9 96.5, box 107 9 101..109 11 102. Camion 99.5 18 147.5, box 104 16 142..105 22 153. Secretariat 203.5 12 146.5, box 198 13 145..199 15 148. Couloir 107.5 13 200.5, box 106 13 196..109 15 197. Jardin 189.5 10 93.5, box 188 10 101..191 12 102. Livraison 171.5 9 203.5, box 167 9 196..175 11 197.
  - Prototype spawn 162.5 16 167.5, box 171 14 157..174 15 160, blocking box right above it: a hatch entered by falling through. Nothing stands in it.
  - Hatches with no spawn of their name: FabLab 156 14 162..158 15 165, HangarToit, Donnees, OpenSpace.
- `game/phase/Vi6PhaseInMap.java` (move check): an entering thief gets inside through any entrance's trigger box.
- `bot/RoamingBrain.java`: goals are areas inside the map; entering to inside restarts the walk to the same goal at the same pace. `bot/PaceUp.java`: `WALK`, then `FASTEST`. `bot/Vi6PathRules.thiefOutside`: nothing forbidden.
- `NekotineCore/core/.../navigation/astar/AStarSearch.java`: `MAX_DROP` is 3.
- Reuse: `Vi6TestHooks.goToInfiltration(spawn)`, `Vi6Fights.watch`, `Vi6MapSpots`, and from `Vi6PaceUpIT` `Aim`, `areas()`, `reaches`, `holding`.

## Tasks & Acceptance

**Backlog hits** (`deferred-work.md` and open `action_items`, for "7.22"): four entries, all tasks; no open `action_items` hit.
- [x] Hangar spawn (2026-12-13): prove 7.17 fixed it with the real brain, then close it.
- [x] Prototype (162 16 167): diagnose, then fix as the human decides.
- [x] Camion spawn to 126 16 105 at `FASTEST`, STUCK at 124 10 106 after a gap jump (maybe-false): after 7.19, which changes the route, walk it with the real walker, then fix or close: confirmed, moved to Story 7.25.
- [x] Entrance box entered in mid-jump loses the jump (maybe-false): check whether any entrance box lies under a jump; if none does, close it.

**Execution:**
- [x] `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6SpawnEntranceIT.java` -- the per-spawn class, before any fix -- only Prototype is expected to fail
- [x] Prototype diagnosis -- blocks, player's route, refusing rule, smallest fix; STOP for the human
- [x] Secretariat: diagnose the missed jump, STOP for the human, then fix
- [x] Entry 4, measured
- [x] After 7.19: `Vi6SpawnEntranceIT` accepts FabLab from Prototype; entry 3; entry 4's fix (the walk goes on under the new rule until its path lands, and `stall` starts anew on a first path)

**Acceptance Criteria:**
- Given a thief on its Hangar spawn, when infiltration starts, then it swims off the slab, crosses the Hangar box and is inside.
- Given every thief spawn, when a search runs at `WALK` then `FASTEST` under `thiefOutside`, then one of them crosses the trigger box of its entrance.
- Given every thief spawn, when a real roaming thief starts there, then it is inside, having crossed its own box (or FabLab's, from Prototype).
- Given both full integration suites, when they run 3 times in a row, then every run is green.

## Implementation Notes

- The search test aims at a standable cell in the box or, for a hatch, on the floor below it, and asks that the path cross the box.
- Package 1 (025a95e), 3 runs, same result: Hangar, Couloir and Livraison get in at `WALK`, Camion and Jardin at `FASTEST`. Two fail: Prototype (search and walk), and Secretariat (walk only), which was not expected.
- Secretariat: the hop 202 12 146 to 200 13 146, onto the top edge of an open trapdoor, is offered at `WALK`; the body leaves the ground at x 202.03, comes down 0.2 short, falls to y 11, climbs back and repeats (88 legs).
- Prototype, measured 2026-12-22: from the rim at y 15 the hatch falls 6 blocks (5 onto a trapdoor edge, 5.94 onto carpet); `AStarSearch.MAX_DROP` (3) is the only rule that refuses it, and no way off the roof has drops of 3 or less. A body driven by keys falls in, is inside at y 14.92 and lands unhurt (11 of 12; the other was flush with a glass corner). With the cap at 6 the search reaches 91 areas at `WALK`, 94 at `FASTEST`, and the real thief got in; 76 of those 91 paths enter by the nearer FabLab hatch, not Prototype. Fixing it is Story 7.19.
- Entry 4: Camion's box lies under a jump; the thief turns inside in the air. Whether the jump is lost is still to be checked.
- Secretariat, measured 2026-12-22 (never worked, back to 7.17): the search offers the one-block-up hop at `WALK` without charging the way to the plate, on the far side of the landing block (`gapJumps`; `parkourLanding` offers it again). At `WALK` it lands only when pressed below x 201.79; the walker presses near 202.03. Sprinting lands from every press tried. The three-miss rule never counts past one: the walk ends STUCK in the pit and the next one starts anew.
- The human's observation, checked: the bot does climb back to 202 12 146 and presses 9 % slower (backing up to x 202.6 only), but the first try at full speed misses too, and so do full-speed presses at the same place. The early press is the cause; the short run-up adds about 0.03 of the 0.25 block missing.
- Secretariat and Story 7.16's leaf rule (found by the human, 2026-12-22): `leafLanding` (package A5) accepts a plate on the far side when `caught` finds a floor beyond it. That covers a body that flies too far, not one that falls short, and no caller charges the way to the plate, as `bandOffset` (A6) does beside posts. The Jardin hop onto 190 9 101 falls short too, onto grass one step below, and steps up; under 200 12 146 there is a 2-block pit.
- Secretariat fixed 2026-12-23 in the search (`farLand`): the way to a far panel is charged, unless ground one step below saves a short body. Measured with the real walker first (`ParkourReachIT.measureFarPlateLandings`, 1936 hops). A walking thief gets in on its first try.
- Entry 4, measured 2026-12-22: true. The role change releases the keys (2 ticks at 20 TPS, 4 to 22 at 1000). Only Camion's and Jardin's boxes lie at a jump. Camion's jump in flight lands with up to 10 ticks without keys and falls short from 11; from the ledge at z 146 it is never pressed at 20 TPS. The stairs at y 11 catch the thief, which walks on. One of 15 rounds at 1000 TPS ended STUCK: the new path landed in mid-fall. A first path that lands on the 40th tick of waiting is adopted and reported STUCK at once: `stall` is not reset.
- Entry 4 matters more after 7.19: a thief from Prototype changes role in mid-fall through the hatch.
- Entry 3 reproduces: all 13 walks that reached it ended STUCK at 124 10 106, with and without the brain. The hop to 123 15 105 overshoots to x 124.36 and falls to y 10.
- Mistimed sprint leaps, diagnosed 2026-12-23. Jardin by 188: a post beside the trapdoor's plate made the walker take the plate for a full block, so the press point lay past the edge (24 of 24 on a course). Camion by z 146: on the last grounded tick the body's box has already left the block, and the press was refused though a jump still takes. One walker change makes both, 16 of 16.
- Entry 3, still there with deeper drops: at `FASTEST` 8 bare walks of 8 land at 124.3 on the one-block slab under 123 15 105 and slide off it. At `WALK`, which a roaming thief uses there, 8 of 8 arrive. Any sprint onto a landing one block long with air behind it does this: a 1-block gap fails 24 of 24. A brake in the air cures it, and changes 8 unit tests: a story of its own, for the human to decide.
- Spec written from the human's brief of 2026-12-22, which settled its scope; not held for a separate approval.

- Final verification 2026-12-23: both full suites green 3 runs in a row (272 and 207 tests), then once more on the final code with the fall damage rule's server tests (274 and 207).

## Spec Change Log

## Review Triage Log

Each package is read by the main session and one Opus reviewer that did not write it.

**Package 1, `Vi6SpawnEntranceIT` (025a95e).** Both reds, Prototype and Secretariat, confirmed as real failures of the bot.

| Finding | Verdict | Route and evidence |
|---|---|---|
| Green says nothing of how many tries a thief needed | medium | patch: at most 2 legs that had a path; every green run entered on its first |
| The aim keeps the first two areas that work, hiding the rest | medium | patch: the two nearest areas must both be reached by the spawn's entrance |
| The starting state and place are not checked | medium | patch: `ENTERING`, on the config's spawn point |
| `target()` mixes the finder's floor rule with Bukkit's passability | low | patch: a carpeted box would be a false red |
| Held chunks follow the box's centre, not its corners | low | patch |
| A spawn with no entrance fails the whole class | low | patch: checked per spawn |
| Any damage before the entrance fails | low | patch: teleports only; damage is reported |
| `crossed()` reads block heights, not the body's, over slabs | low | patch: Javadoc only; no spawn is affected and the walk covers it |
| Camion may cross its box on the partial `WALK` path, so its walk does not prove the pace-up | low | rejected: the search row and `Vi6PaceUpIT` cover it |

**Package 2, `ParkourReachIT.measureFarPlateLandings` (NekotineCore 163bfe2).** Numbers recomputed from the raw hops by the reviewer; sound.

| Finding | Verdict | Route and evidence |
|---|---|---|
| The rule must reach `gapJumps` too, which asks no reach | high | done in package 3 |
| (3,2) passes the 0.5 charge by 0.034, never flown | medium | patch: flown |
| The step-floor exemption is unflown where it decides at a sprint | medium | patch: two rows |
| A near panel one up at a sprint falls in 3 of 8 phases | medium | walker fault, older: traced, then deferred |
| Side panels on diagonals, equal diagonals with the floor on the other axis: unflown | low | patch: rows |
| The report tests 0.8125, not the 0.5 rule; only one row is asserted; needless rows | low | patch |

**Package 3, the search rule (NekotineCore 3930be0).** With it Secretariat gets in on its first try.

| Finding | Verdict | Route and evidence |
|---|---|---|
| Leaps off a ladder onto a far panel stay undercharged: their reach has no slack | medium | patch: the whole 0.8125, lower landings included |
| A diagonal line that rubs an obstacle loses the extra | low | patch |
| Two unit grids do not match the map; `FAR_LAND`'s Javadoc | low | patch |
| A near-panel take-off is counted in `gapJumps`: untested | low | kept, unit rows |
| `Vi6ParkourIT` searches at step 0.6, the bot at 1.1 | low | patch in Vi6 |
| A walked diagonal onto a far panel over a gap asks no landing rule | medium | older: deferred with the trace |
| A body that can no longer sprint still takes a raised hop searched at a sprint | low | older: deferred |

**Packages 2 and 3 with the final charges (NekotineCore 2c41503).** Windows recomputed: 0.6 off a floor, 0.9 off a rung.

| Finding | Verdict | Route and evidence |
|---|---|---|
| A walked gap off a near panel onto a far one, one level down, is still offered | medium | patch: `gapJumps` answers as `parkourLanding` does |
| A rubbing line under a low ceiling: offered by the search, refused by the walker | medium | patch: one number for both; it was widened by package 3 |
| A take-off from a carpet or closed trapdoor counts as a level higher than it is | low | deferred, no map case |
| Rubbing hops onto a far panel that would probably land are refused | low | accepted: unmeasured, errs on refusing |
| `ruleCharge` and `farLand` differ for a rung over a saving floor; Javadoc | low | patch |

**Package 4, the leaps from Jardin and Camion (NekotineCore 2d14c14, 50f218e).** No course of 262 lost a leap; nothing to stop the merge.

| Finding | Verdict | Route and evidence |
|---|---|---|
| A path landing on the late tick may still lose the leap | low | deferred |
| A landing's plate beside a post gets no brake | low | older: deferred |
| A late press onto a one-block landing is not measured | low | Story 7.25's first task |
| Two Javadoc sentences say too much | low | patch |

## Verification

**Commands:**
- `./gradlew build` -- expected: green after each merge
- `./gradlew integrationTest --tests '*Vi6SpawnEntranceIT'` -- expected: green after the fix
- `./gradlew integrationTest`, and the same in `NekotineCore/bots-test-host` -- expected: green 3 runs in a row at the end; both once after any NekotineCore change
