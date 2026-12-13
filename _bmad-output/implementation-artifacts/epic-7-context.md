# Epic 7 Context: Bots move like players

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Bots only walked, followed block centres in 45° zigzags, and found no path through several block shapes players use. Because bot sight respects what Vi6 hides, a guard moving at walking speed rarely catches a thief who breaks line of sight, and a leaving thief bot can take a long time to escape (about 1500 ticks before the epic, the baseline Story 7.11 re-measures) or never reach some exits. This epic makes bots move like players. The walker sprints, moves at its fastest pace (sprint-jumping where it pays), jumps gaps and sneaks. A* takes diagonal step-ups and drops, returns any-angle paths, reads real collision shapes, starts from ladders, and passes thin posts off the block centre. Bots also climb ladders, vines and scaffolding, take parkour jumps and swim. Vi6 chasing guards and fleeing thieves move as fast as they can, and stuck bots recover. Most of the work is in NekotineCore `core` (`fr.nekotine.core.navigation`, `fr.nekotine.core.combat`), behind the existing pathfinder port and walker. The rest is in `bots` (sprint resync) and in Vi6's chase and thief brains and their ITs. The epic runs after Epics 1-6 and before Epic 8, whose 2v2 with real players should start from bots that sprint, reach every exit and do not get stuck.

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
- Story 7.11: The unattended run shows the movement gains

## Requirements & Constraints

- The walker follows any `PathResult`, a vanilla mob's included. It keeps its own cursor and infers steps, jumps, drops and doors from the geometry and the world. On top of that it sprints or moves at its fastest pace when asked, jumps gaps, sneaks, climbs, swims, and follows diagonal and any-angle paths.
- The caller picks the pace (walk, sprint or fastest) per walk and can change it mid-walk. How the walker reaches "fastest" is its own business, so faster movements can be added later without changing callers. When the body cannot sprint (not enough food), the walker falls back to the fastest movement it still can do. It never tries a jump the body cannot clear: it reports STUCK on the take-off instead of falling.
- Real inputs only. Every movement is a real serverbound packet, sent on change. No velocity is ever set, and jumps get their impulse from the server's own physics. After the server clears sprinting, the bot resends START_SPRINTING on a later tick, and only while a vanilla client could sprint, so a hungry bot sends no flood of packets.
- A path never skips a step, drop, door, sneak point or climb, and never cuts a blocked corner. Every block the body passes over or through must be allowed by the caller's rule, passages and forbidden regions included. Lava and other non-water liquids still block. A body never stands on top of a wall or fence.
- Path cost is travel time at the caller's pace (walking, sprinting, climbing or swimming speed), so a search returns the fastest path, not the shortest. Long searches at sprint and fastest pace must stay within `AStarPathFinder.DEFAULT_NODE_BUDGET` on Solar Industries.
- Acceptance is measured in ticks, never wall clock. A walk passes only with no STUCK report, no `PlayerFailMoveEvent` refusal, no fall and no fall or drowning damage. Every test gives the same result on 3 runs in a row, and the Vi6 soak test stays green: 4-bot and 6-bot games reach a result with no exception in the log.
- Library behaviour is tested in `bots-test-host` with purpose-built test structures. Vi6 behaviour is tested in Vi6 ITs that use bots only as a driver. Real-map spots (Camion, Jardin, Secretariat, the Jardin pond, the Hangar crate, the end rod) are checked on Solar Industries, which tests reach through the map, not through the dev-only dimension name. Story 7.11 summarizes the dev-server checks in `dev-server-check-7-11.md`.
- Most stories close named entries in `implementation-artifacts/deferred-work.md`. When a story starts, grep that file and the open sprint-status action items for its number.
- Non-goals: keeping a bot's velocity across a relative teleport; thief pace and stamina management outside a chase; switching a guard to another thief while it searches; `ClientTrackModule` fixes.

## Technical Decisions

- **Path contract:** pathfinders return Paper's `Pathfinder.PathResult`, which walkers treat as read-only. A pathfinder may expose a Nekotine sub-interface with per-point hints (gap jump, sneak, climb, parkour jump). Walkers may read these hints but must still work without them. Path points stay block positions. Any offset from the block centre, such as when passing a post or standing on a slab, is derived from the block's shape where it is needed.
- **One pathfinder port, swappable implementations:** the caller supplies the passability and cost rule for each search. Callers of the port and of the walker must not change when the algorithm changes. Story 7.5 picks between an any-angle search and line-of-sight smoothing and records why. Off-thread searches read only a world snapshot taken on the main thread, call the caller's rule only on that snapshot, and complete on the main thread. Collision shapes are read once per search, from that snapshot.
- **Strategies drive the control port only:** walkers and the melee controller read and move the body only through the control port. That covers movement, aim and hands, plus location, velocity, on-ground, look and step height. The melee controller positions the bot through the walker's moving goal and passes its caller-set pace to the walker.
- **Tick model:** strategies run only inside the per-bot tick event. Same-tick writes are settled by a fixed priority: for aim, the walker writes first and melee overrides it.
- **Main thread:** controls, packets and flushes run on the main thread. Only a path search may run elsewhere.
- **Boundaries:** `core` stays Paper-API only and unpinned. NMS stays in `fr.nekotine.core.bot.internal`, and points cross modules as Bukkit `Location`. Vi6 brains act only through bot controls and player commands, and no Vi6 game-logic file special-cases bots.
- **Repository:** every NekotineCore change ships with its gitlink commit in the same Vi6Clean PR. Story PRs target the `bot` branch.

## Cross-Story Dependencies

- 7.1 (sprint) comes before 7.3 (fastest pace). 7.3 defines the pace that 7.4 costs paths by and that 7.6 uses for chases and searches.
- 7.12 and 7.13 follow up 7.4 and run before 7.5. 7.12 checks gap jumps on a server, and 7.13 checks the node budget at sprint paces. 7.6 depends on 7.13.
- 7.3's sprint-jumping extends along any-angle segments once 7.5 ships. 7.5's shortcuts must respect gap jumps, sneak points and climbs.
- 7.6 moves the `Vi6ChaseIT` fight helpers into a shared IT support class, which later Vi6 ITs reuse.
- 7.8 (collision shapes, step height read through the control port, with Vi6 raising it to 1.1 in the map phase) underpins 7.9, 7.10 and 7.18. 7.10 reruns the Story 5.6 exit probe.
- The exits come in order. 7.18 (passing posts on the Camion ledge) comes before 7.14, whose vine climb completes the route to Camion. 7.14 also closes the 7.8 edge-cell goal entry. 7.15 extends climbing to scaffolding and the other `Tag.CLIMBABLE` blocks. 7.16 opens Jardin and Secretariat, and 7.17 gets a thief out of the Jardin pond. `Vi6StealIT` counts each of these exits as reachable once its story ships.
- 7.11 closes the epic. It reruns the soak test and the Solar Industries spots that the earlier stories target, and closes or retargets the Hangar crate entry.
