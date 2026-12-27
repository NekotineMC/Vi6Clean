# Epic 7 Context: Bots move like players

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Bots that only walk, zigzag at 45° and miss routes players take are replaced by bots that move like players: the walker sprints, moves at its fastest pace (sprint-jumping where it pays), jumps gaps, sneaks, follows diagonal and any-angle paths, squeezes past thin posts, climbs ladders, vines and scaffolding, takes parkour jumps and swims; A* reads real block shapes and offers those moves. Vi6 chasing guards and fleeing thieves move as fast as they can, stuck bots recover, and thief bots reach every exit and entrance. The work is mostly NekotineCore `core` (pathfinder and walker, behind the existing ports), with Vi6 brain and IT changes; it runs after Epics 1-6 and before Epic 8, whose 2v2 with real players needs bots that move well.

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
- Story 7.24: Bots are only offered jumps they can make, and stop repeating one they miss
- Story 7.21: A roaming thief paces up when walking finds no way
- Story 7.19: Bots take deeper drops where fall damage is off
- Story 7.22: Every Solar Industries thief spawn reaches its entrance
- Story 7.23: Bots cross the Jardin's west hedge over trapdoor leaf tops
- Story 7.26: Every route on Solar Industries is tried before the epic closes
- Story 7.28: A bot's clicks keep working
- Story 7.29: The search offers only what a body can do, and all of it
- Story 7.25: Bots land sprint jumps on one-block landings
- Story 7.30: Bots make the hops they come to in a turn
- Story 7.27: The walker reads from top to bottom
- Story 7.11: The unattended run shows the movement gains

## Requirements & Constraints

- The walker follows any `PathResult` (a vanilla mob's included), keeps its own progress cursor, and infers step, jump, drop, door, climb, swim and parkour from point geometry and the world; per-point hints from the Nekotine sub-interface may be read but the walker must still work without them.
- Pace (walk, sprint, fastest) is chosen by the caller; the choice of movement within fastest (sprint-jump, sprint, walk) is made inside the walker so faster moves can be added without changing callers. A body that cannot sprint (food, Vi6 stamina) falls back to the fastest move it can still do, and refuses moves that need sprint with a STUCK report rather than falling.
- A* costs every move by its travel time at the requested pace, so it returns the fastest path, not the shortest; a move costs what it takes, with no arbitrary extras. Long searches at any pace on Solar Industries must stay within `AStarPathFinder.DEFAULT_NODE_BUDGET`.
- A* only offers a move the walker can actually take; a move offered must be walked by a real bot on a server, not only proven on a grid.
- Real inputs only: no velocity set, no teleport, no position calls; every movement is a real packet and server physics give the impulse. Walking tests assert no STUCK report, no `PlayerFailMoveEvent` refusal and no fall.
- Determinism: every new test (library and Vi6) gives the same result 3 runs in a row; the Vi6 soak test stays green. The integration server runs at 1000 TPS, so measure in ticks and never let a result depend on how long async searches take.
- Each story closes the deferred-work entries it names; a fix that a tests-only story uncovers becomes a new story the human decides on.
- Non-goals: keeping velocity across a relative teleport, thief pace/stamina management (except Story 7.21's pace-up), switching a guard's target while searching, `ClientTrackModule` fixes.

## Technical Decisions

- Pathfinder is one `core` port returning Paper's `PathResult`; the caller supplies the passability and cost rule per search (Vi6's entrance/exit rules stay in Vi6). Off-thread searches read only a main-thread world snapshot (block shapes read once per search from it) and complete on the main thread.
- Walkers and melee controllers are strategies driving the control port only; the port exposes location, velocity, on-ground, look and step height, and `bots` maps it 1:1 onto the AD-4 controls. Strategies run only inside the per-bot tick event; same-tick writes resolve by fixed priority (walker aim first, melee overrides).
- Packages: `fr.nekotine.core.navigation` (pathfinder, walker, control port), `fr.nekotine.core.combat` (melee), `fr.nekotine.vi6clean.bot` (Vi6 brains). Points cross modules as Bukkit `Location`; NMS stays in `bot.internal`.
- Measured physics values (jump heights, hops, standing heights on slabs/trapdoors) belong in the existing physics classes, not new magic numbers; offsets such as off-centre post passing are derived from the block's collision shape where needed, and path points stay block positions.
- Step height is read from the body's `STEP_HEIGHT` attribute (Vi6 raises it to 1.1 in the map phase); a rise within it is walked, not jumped. Fall damage is off in Vi6's map phase (basis for Story 7.19's deeper drops).
- Library tests live in `bots-test-host` (`PathFinderIT`, `PathWalkerIT`) and never depend on Vi6; Vi6 ITs (`Vi6StealIT`, `Vi6SwimIT`, `Vi6ChaseIT`, soak) use bots only as drivers and reach maps through `map()`, never the dev-server dimension name.
- Commits are Conventional Commits; every NekotineCore change ships with its gitlink bump in the same Vi6Clean PR; bots story PRs target `bot`.

## Cross-Story Dependencies

- 7.12 runs after 7.4 and before 7.5; 7.13 must land before 7.6 (fastest-pace chases depend on its node-budget numbers).
- 7.3's fastest pace extends to any-angle segments once 7.5 ships; 7.4's costs reuse 7.3's paces.
- The Camion route needs 7.18 (ledge past wall columns) plus 7.14 (vine climb); 7.14 and 7.16 retarget the 7.10 climbing/parkour exits; 7.16's Jardin and Secretariat exits cross open trapdoor leaf tops.
- 7.21 depends on 7.24: at `FASTEST` a thief meets a hop the walker misses and retries forever (2026-12-22).
- 7.22 depends on 7.17 (swimming), 7.21 (pace-up) and 7.19 (deeper drops: the Prototype spawn's only ways in are roof hatches with a 5 to 6 block fall).
- 7.25 was split from 7.22 (2026-12-23): the Camion overshoot is a landing fault of every sprint onto a one-block landing.
- 7.17's close-out (`Vi6SwimIT` green, including the same-exit assertion) waits on 7.23; 7.23 first reproduces the hedge stall on `bot` without 7.17 to tell a 7.16 gap from a 7.17 regression.
- 7.19 must keep 7.13's node budget.
- 7.26 is triaged (2026-12-23, `route-sweep-7-26.md`): 7.25 keeps its scope, its other causes go to 7.28 (clicks), 7.29 (search) and 7.30 (walker), a closed list, and the Secretariat exit needs no trapdoor closed.
- Remaining order: 7.28, 7.29, 7.25, 7.30, 7.27, 7.11. 7.25 and 7.30 both change `PathWalker`; each fix story shortens the known failures of `Vi6RouteSweepIT`, so they run one at a time.
- 7.27 changes no behaviour and runs after 7.25, 7.28, 7.29 and 7.30; it compares walks on the routes 7.26 covers.
- 7.11 comes last: it checks all movement gains in the soak test and on the dev server, and feeds Epic 8.
