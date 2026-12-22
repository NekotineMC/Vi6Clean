---
title: 'Story 7.21: A roaming thief paces up when walking finds no way'
type: 'feature'
created: '2026-12-22'
status: 'in-progress'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: '27e099b2fa9caabb0c4945ada996492b0d36d015'
baseline_commit_nekotinecore: '41dca83a2c6fbb84804d31751a5374722886f941'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-7-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** `RoamingBrain` never sets a pace, so a thief searches only at `Pace.WALK`. A goal behind a gap that only a sprint jump clears gives a partial path: the thief walks to its dead end and picks another goal. The Camion and Jardin spawns get in only at `FASTEST`.

**Approach:** When a thief's walking search lands partial, the brain searches the same goal again at `FASTEST`. If that reaches it, the walker runs the leg at `FASTEST` and goes back to `WALK` when the leg ends. Otherwise nothing changes.

**Decisions (human, 2026-12-22):**
- Every thief walk may pace up: entering, roaming, going to an artefact, leaving.
- A paced-up thief that crosses its entrance stays at `FASTEST` until it reaches its goal: the search the brain starts there, under the inside rule, is at `FASTEST`.

## Boundaries & Constraints

**Always:**
- Vi6 only; a NekotineCore change is raised to the human first.
- The pace changes only after a `FASTEST` search has reached the goal. A goal reached at `WALK`, or at no pace, keeps today's path, pace and stamina use.
- At most one extra search per walk, plus the walker's own search when it does pace up.
- The pace is `WALK` at every end of a leg: arrived, STUCK, new goal, steal, push-through, role change (but entering to inside, the same leg), chase start or end, death, left, phase end, halt.
- A body that cannot sprint (`Body.canSprint()` false) starts no second search. One that runs out mid-leg walks on and stops STUCK at the take-off (Story 7.3).

**Never:**
- Guards, and `ChaseBrain`'s own walks (fleeing is already `FASTEST`).
- The Hangar spawn and the per-spawn entrance IT (7.22).
- Any other pace or stamina strategy; picking goals by reachability; bot chat (8.3).
- A change to the walker's 40-tick wait for a first path.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Behavior |
|---|---|---|
| Sprint-only goal | 130 9 159 to 130 15 151 | Searches at `FASTEST`, sprint-jumps, arrives, back at `WALK` |
| Walkable goal | 130 9 159 to 126 16 105 | One search, never `FASTEST`, never sprints, food never drops |
| Goal no pace reaches | 130 9 159 to 141 9 147 | Never `FASTEST`; walks the partial path, then a new goal |
| No stamina at the search | Food 6 or less | No second search; as today |
| Stamina out mid-leg | Food runs out before the jump | STUCK on the take-off, no fall, `WALK`, new goal |
| Partial path ends first | Walker STUCK while the second search runs | Waits for its answer, then runs or picks a new goal |
| Entrance crossed at `FASTEST` | Thief from the Camion or Jardin spawn | Same goal, still `FASTEST` inside, `WALK` once there |
| Leg interrupted | Guard seen, steal, phase end, halt | Pending answer dropped; `WALK` unless fleeing |

</frozen-after-approval>

## Code Map

- `src/main/java/fr/nekotine/vi6clean/bot/RoamingBrain.java`
  - `walkTo` in `tick` twice (role change ENTERING to INSIDE, new goal) and in `walkToExit`; `walker.tick()` in `tick`, and twice in `thiefInside`.
  - `walker.stop()`: role change, push-through, steal, `walkToExit`, `idle`. An artefact is not a separate walk: it is a roam area, stolen on the way.
- `src/main/java/fr/nekotine/vi6clean/bot/ChaseBrain.java`: do not change. `startFlee` and `engage` call `roaming.halt` before `setPace(FASTEST)`, so `idle` may set `WALK`; `endFlee` and `disengage` set `WALK`.
- `NekotineCore/core/.../navigation/PathWalker.java` (read only):
  - `getPath()` is the adopted path right after `tick()`; `canReachFinalPoint()` false means partial.
  - `setPace` with a goal searches again at the next tick, never over a gap, and keeps the old path until then. `newerGoalPending` ignores a pace change, so the old partial path can end STUCK first: the brain then calls `walkTo` again.
  - `search` passes `canSprint() ? pace : WALK`.
- `RoamAreas.areas` (package-private) lists the goals; `RoamAreas.pick` draws with the brain's `RandomGenerator`, which an IT can aim.
- ITs to reuse: `Vi6Fights.round` and `watch`, `Vi6PathRulesIT.hold`, `Vi6TestHooks.place`, `Vi6StealIT.steal` and `stealWith`.

## Tasks & Acceptance

**Backlog hits** (`deferred-work.md`, open `action_items`, for "7.21" and "pace"):
- Hangar spawn entry (2026-12-13): non-goal, closed by 7.22; its pace-up half is this story.
- Three "sprint-paces" entries (paperweight lock, FAWE join race, FAWE workaround): non-goals, matched by spec name only. No open `action_items` hit.

**Execution:**
- [x] `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6PaceUpIT.java` -- write the matrix ITs with the real brain, walker and map; the sprint-only one must fail first -- both sides of the rule
- [x] `src/main/java/fr/nekotine/vi6clean/bot/PaceUp.java`, `src/test/java/fr/nekotine/vi6clean/bot/PaceUpTest.java` -- the decision, free of `Ioc`, with unit tests over the matrix -- testable without a server
- [x] `src/main/java/fr/nekotine/vi6clean/bot/RoamingBrain.java` -- apply it to thief walks and reset the pace on every way out; update the Javadoc

**Acceptance Criteria:**
- Given a thief leaving from 130 15 151, when it may leave, then it paces up and leaves the map.
- Given a paced-up thief, when a guard comes into sight and is then lost, then it flees at `FASTEST` and roams again at `WALK`.
- Given the full Vi6 suite, when it runs 3 times in a row, then every run is green.

## Implementation Notes

**Investigation (2026-12-22), a throwaway probe on the real map: 7 spawns and 103 areas against 103 areas and 6 exits, at both paces.**
- How the brain learns: `AStarPathFinder` always returns at least its start point, so "no way" is always a partial path, seen on the tick it is adopted. STUCK with no path at all means the search failed or took over 40 ticks: not an answer, so it stays a new goal, as today.
- Sprint-only goals: areas 130 15 151, 154 10 130 and 189 10 172, and exits Camion and Couloir, from nearly everywhere. About 9 areas and exit Secretariat are reached at neither pace.
- Cost of the second search: median 17 ms and 1 800 nodes, 95th percentile 72 ms, most 18 900 nodes (budget 100 000), off the main thread. About 1 goal in 7 asks for one; about 1 in 35 paces up.
- Stamina: sprinting costs 1 food per 40 ticks down to 6, so 20 food lasts 28 s. A capture caps food at 10: 8 s, so a leaving thief can run out before a far exit's jump.
- Spawns at `WALK`: Hangar, Couloir, Livraison and Secretariat get in (Hangar by swimming, Story 7.17). Camion and Jardin only at `FASTEST`. Prototype at neither: for 7.22.

**Decisions:** while the second search runs, the thief keeps following the partial path, as today, rather than standing still.

**Paused 2026-12-22, waits for Story 7.24** (`sprint-change-proposal-2026-12-22.md`, human decision).
- The ITs are written on the local branch `feat/bots-7-21-it` (commit 2218bbe, `Vi6PaceUpIT`): 3 pass and 8 fail before the brain change. They are not reviewed yet.
- With a throwaway pace-up, all pass but the arrival at 130 15 151: the walker misses the last hop (129 15 148, standing at y 14.5) by 0.06 block, falls to y 9, searches again and never reports STUCK.
- If 7.24 makes the search refuse that hop, 130 15 151 becomes a goal no pace reaches: the sprint-only row then uses 154 10 130, where the jump works, and the ITs starting from or aimed at 130 15 151 need another goal.
- Entering is tested from Jardin, not Camion: a Camion thief's partial walking path already crosses the entrance box.
- The old partial path can end STUCK before the walker's own `FASTEST` search lands: the brain must call `walkTo` on the same goal again.

**Resumed 2026-12-22, once 7.24 was merged.** The hop to 130 15 151 is reached, so no goal was changed.
- `Vi6PaceUpIT` has 15 tests. Out of stamina, the thief stops on the take-off slab, 129 14 148 at y 14.5.
- Breaking the rule on purpose fails the matching tests: guards pacing up, answers kept after an interruption, no restart, no wait at the partial path's end, pace not set back.
- `stopWalk`'s own `reset` is a second safety: every new walk resets too, so removing it alone fails nothing.

## Spec Change Log

## Review Triage Log

Each package was read by the main session and one Opus reviewer.

**Code (`PaceUp`, `RoamingBrain`)**

| Finding | Verdict | Route and evidence |
|---|---|---|
| A tired thief asks as soon as its food comes back, mid-walk | medium | patch: settled on the first partial path; unit row |
| Food gone before the answer still paces up | low | patch: that answer counts as no way; unit row |
| `reset()` could keep the answer with every test green | low | patch: unit row where the next walk asks for nothing |
| Stale docs: `ChaseBrain` Javadoc, `README.md` | low | patch: text only, no `ChaseBrain` code change |
| A stray's `WALK` search lands partial between the pace-up and the walker's `FASTEST` search, and ends first | low | rejected: a few ticks' window, ends as today with a new goal; a looser test would restart after a partial `FASTEST` path |
| The restart may replace a walker search in flight | low | accepted: one more search, at most once per walk |
| An entrance box entered in mid-jump: the fresh walk releases the keys | low, suspected | deferred to 7.22, which walks every spawn's entrance |

**Integration tests (`Vi6PaceUpIT`)**

| Finding | Verdict | Route and evidence |
|---|---|---|
| Nothing shows a guard never paces up | medium | patch |
| The unreachable goal passes with no `FASTEST` search made | medium | patch |
| No interruption while the brain's search is pending; no steal | medium | patch: real answers, delivered late |
| "Partial path ends first" has no IT | medium | patch: same finder |
| Out of stamina: where it stops is not asserted | low | patch |
| Leaving: the paced-up leg may not be the one that left | low | patch |
| Lists read while the main thread adds to them | low | patch |
| `gaveUpWalking` says more than it checks; `noRegeneration` duplicated | low | patch |
| `WALK` searches not counted on the walkable goal | low | rejected: a stray may search again; no `FASTEST` search is what matters |
| Entrance set-up repeats `Vi6Fights.round` | low | rejected: one use |

## Verification

**Commands:**
- `./gradlew build` -- expected: green after each merge
- `./gradlew integrationTest` -- expected: green 3 runs in a row, run on its own
