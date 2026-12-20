# Epic 7 Context: Bots move like players

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Bots used to only walk, move in 45° block-centre zigzags, and find no path through block shapes players use every day (thin posts, trapdoor and slab floors, sneak-height gaps, ladders), so guards could not catch a sprinting thief and leaving thieves got stuck near exits. This epic makes bots move like players. The walker sprints, moves at its fastest pace (sprint-jumping where that pays), jumps gaps and sneaks. A* takes diagonal step-ups and drops, returns any-angle paths, reads real collision shapes, starts from ladders, squeezes past thin posts, climbs ladders, vines and scaffolding, takes parkour jumps, swims, and takes deeper drops where fall damage is off. Vi6 chasing guards and fleeing thieves move at fastest pace, and stuck bots recover. The work is mostly NekotineCore `core` navigation and combat behind the existing pathfinder port and walker. The last story checks the gains in the unattended run and on the dev server, so that Epic 8's 2v2 with real players starts from capable bots.

## Stories

- Story 7.1: The walker can sprint, and a bot keeps sprinting after a hit
- Story 7.2: Diagonal step-ups and drops (octile paths)
- Story 7.3: The walker can move as fast as it can
- Story 7.4: Bots jump gaps
- Story 7.12: Gap jumps hold up on a server: lower landings, standing starts and turns
- Story 7.13: Path searches at sprint paces stay within the node budget on Solar Industries
- Story 7.5: Any-angle (Euclidean) paths
- Story 7.6: Chasing guards and fleeing thieves move as fast as they can
- Story 7.7: Stuck bots recover
- Story 7.8: A* reads blocks by their collision shape
- Story 7.9: Bots sneak through sneak-height gaps
- Story 7.10: Paths start from ladders, and thief bots reach the exits
- Story 7.18: Bots walk past thin posts off the block centre
- Story 7.14: Bots climb ladders and vines
- Story 7.15: Bots climb scaffolding
- Story 7.16: Bots take parkour jumps
- Story 7.17: Bots swim
- Story 7.21: A roaming thief paces up when walking finds no way
- Story 7.22: Every Solar Industries thief spawn reaches its entrance
- Story 7.19: Bots take deeper drops where fall damage is off
- Story 7.11: The unattended run shows the movement gains

## Requirements & Constraints

- **The walker (amended):** it follows any `PathResult`, including a vanilla mob's. It can sprint, move at its fastest pace, jump gaps and sneak, and it follows diagonal and any-angle paths. The caller picks a pace: walk, sprint or fastest. At fastest pace, the walker picks the best movement for each stretch inside itself, so a faster movement can be added later without changing callers. When the body cannot sprint (low food, Vi6's asthma), it falls back to the fastest movement it can still do.
- **Real inputs only:** every movement is a real serverbound packet (sprint, jump, sneak, keys). The walker never sets a velocity or a position, and the server's own physics provide the impulse. After the server clears a bot's sprint, the bot resends START_SPRINTING only while a vanilla client could sprint, so a hungry bot sends no packet flood.
- **Path safety:**
  - Every move A* offers must be one a bot can actually take: the body box is clear for feet and head at every level it passes, the caller's rule is asked about every block crossed (passages and forbidden regions included), and no shortcut skips a step, drop, door or sneak point.
  - A move the body cannot make (a gap that needs sprint while it cannot sprint) gives a STUCK report on take-off, not a fall.
- **Fastest path, not shortest:** a move costs its travel time at the requested pace. A gap jump costs exactly its time, with no extra charge. Climbing and swimming are costed at their own speeds.
- **Node budget:** long searches at sprint and fastest pace on Solar Industries stay within `AStarPathFinder.DEFAULT_NODE_BUDGET`, and deeper drops must not break that.
- **Determinism and verification:**
  - Each story's tests give the same result on 3 consecutive runs.
  - The Vi6 soak test (4-bot and 6-bot games to a result, with no exception in the log) stays green.
  - Typical walker acceptance: the bot arrives with no STUCK report, no `PlayerFailMoveEvent` refusal and no fall.
  - Measure in ticks, never wall-clock time, and assert no timing.
- **Test placement:** library behaviour is tested in NekotineCore `bots-test-host` structures. Vi6 behaviour (chases, exits such as Camion, Jardin and Secretariat in `Vi6StealIT`, Hangar spawn) is tested in Vi6 integration tests on the Solar Industries map. That map is reached through `map()`, never through the dev-only dimension name `vi6clean:solar_industries`. Checks that need a real client run on the dev server and are summarized in `dev-server-check-7-11.md`.
- **Human decisions to respect:**
  - Guard bots run at fastest pace when roaming too, not only in chases (7.11).
  - A roaming thief whose walking search finds no way re-searches at fastest pace for that leg only, and never paces up for a goal no pace reaches (7.21).
  - Players drop off any block when that is faster, and fall damage is off in Vi6. The drop bound is read from the world's `FALL_DAMAGE` game rule at snapshot time, and stays 3 when fall damage is on (7.19).
- **Non-goals:**
  - keeping velocity across a relative teleport;
  - thief pace and stamina management (except the 7.21 pace-up);
  - switching a guard to another thief mid-search;
  - `ClientTrackModule` fixes.

## Technical Decisions

- **Ports stay stable:** pathfinders return Paper's `Pathfinder.PathResult`, and implementations swap behind one port. Callers of the port and of the walker do not change when the algorithm changes, for example when choosing Theta*-style search or line-of-sight smoothing for any-angle paths, a choice recorded in the completion notes.
- **Hints are optional:** per-point hints (gap jump, sneak, climb, parkour) go through the Nekotine `PathResult` sub-interface. A walker may read them but must still work without them, inferring step, jump, drop and door from geometry and the world.
- **Points stay block positions:** off-centre offsets (thin posts) and standing heights (slabs) are derived from block shapes where they are needed, and are not stored in the points.
- **World access:** off-thread search reads only a world snapshot taken on the main thread. Each shape is read once per search from that snapshot, the caller's rule is called only on it, and the result completes on the main thread. Everything else (controls, the tick event, inbound writes) runs on the main thread.
- **Strategy layering:**
  - Strategies live in `core` (`fr.nekotine.core.navigation`, `fr.nekotine.core.combat`). They depend only on the Paper API and drive the body only through the control port, never `bots`.
  - The step height (the `STEP_HEIGHT` attribute, raised to 1.1 by Vi6 in the map phase) is read through the control port, and the search gets it from the walker.
  - The melee controller passes its caller-set pace and sprint options to the walker it drives.
- **Tick model:** strategies run only inside the per-bot tick event. Same-tick writes to a control group resolve by fixed priority; for aim, the walker writes first and melee overrides it.
- **NMS stays in `fr.nekotine.core.bot.internal`:** the sprint resync lives in `bots`. Points cross module boundaries as Bukkit `Location`.
- **Vi6 brains** read game state only through Vi6's public API and act only through bot controls and commands. No Vi6 game-logic file special-cases bots.
- **Repository mechanics:**
  - NekotineCore changes ship with their gitlink commit in the same Vi6 PR, and story PRs target `bot`.
  - Commits follow Conventional Commits.
  - The `bots` dev bundle stays matched to Vi6's.

## Cross-Story Dependencies

- **Movement foundations:** 7.1 (sprint) comes before 7.3 (fastest pace), and 7.3 comes before 7.4 (gap jumps, costed per pace). 7.12 verifies 7.4 on a server; if a lane fails there, it records the failure and stops for a human decision. 7.13 measures node budgets and must finish before 7.6. 7.5 extends 7.3's sprint-jumping to any-angle segments.
- **Block-shape chain:**
  - 7.8 (collision shapes, step height) underpins 7.9 (sneak gaps), 7.10 (ladder starts, exit probe), 7.18 (thin posts), and the climbing stories 7.14 and 7.15.
  - 7.14 closes the 7.8 edge-cell goal entry, and its Camion route depends on 7.18's ledge pass.
  - 7.16 takes over the parkour half of 7.10's exits (Jardin, Secretariat).
  - 7.17 handles the Jardin pond (swimming). 7.21 adds the roaming thief's pace-up. 7.22 gets every Solar Industries spawn, the Hangar slab included, to its entrance, and depends on 7.17 and 7.21 (split 2026-12-20).
  - 7.19 must respect 7.13's node budget.
- **Vi6 work:**
  - 7.6 moves the fight helpers out of `Vi6ChaseIT` into a shared IT support class, keeping one `vi6Bots()` and one round set-up.
  - 7.7 touches the melee controller retry, guard search at a last-seen spot, and forcefield gates (`ForcefieldHandler#placeField`).
  - 7.11 closes the epic and depends on all the others. It re-runs the Hangar crate (154 9 111) and end-rod (106 10 175) spots, and closes or retargets the Story 6.3 Hangar crate entry.
- **Other epics:** Epic 7 builds on the Epic 5 pathfinder, walker and control port and on the Epic 6 melee controller and chase brains. Epic 8 runs after it. Each story closes specific `deferred-work.md` entries, as named in its epic section.
