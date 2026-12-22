---
title: 'Story 7.22: Every Solar Industries thief spawn reaches its entrance'
type: 'bugfix'
created: '2026-12-22'
status: 'in-progress'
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
- [ ] Hangar spawn (2026-12-13): prove 7.17 fixed it with the real brain, then close it.
- [ ] Prototype (162 16 167): diagnose, then fix as the human decides.
- [ ] Camion spawn to 126 16 105 at `FASTEST`, STUCK at 124 10 106 after a gap jump (maybe-false): walk it with the real walker, then fix or close.
- [ ] Entrance box entered in mid-jump loses the jump (maybe-false): check whether any entrance box lies under a jump; if none does, close it.

**Execution:**
- [ ] `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6SpawnEntranceIT.java` -- the per-spawn class, before any fix -- only Prototype is expected to fail
- [ ] Prototype diagnosis -- blocks, player's route, refusing rule, smallest fix; STOP for the human
- [ ] Fix as decided, then entries 3 and 4

**Acceptance Criteria:**
- Given a thief on its Hangar spawn, when infiltration starts, then it swims off the slab, crosses the Hangar box and is inside.
- Given every thief spawn, when a search runs at `WALK` then `FASTEST` under `thiefOutside`, then one of them crosses the trigger box of its entrance.
- Given every thief spawn, when a real roaming thief starts there, then it is inside, having crossed its own box.
- Given both full integration suites, when they run 3 times in a row, then every run is green.

## Implementation Notes

- The search test aims at a standable cell in the box or, for a hatch, on the floor below it, and asks that the path cross the box.
- Spec written from the human's brief of 2026-12-22, which settled its scope; not held for a separate approval.

## Spec Change Log

## Review Triage Log

## Verification

**Commands:**
- `./gradlew build` -- expected: green after each merge
- `./gradlew integrationTest --tests '*Vi6SpawnEntranceIT'` -- expected: green after the fix
- `./gradlew integrationTest`, and the same in `NekotineCore/bots-test-host` -- expected: green 3 runs in a row at the end; both once after any NekotineCore change
