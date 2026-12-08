# Epic 7 Context: Bots move like players

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Bots still only walk, follow block centres in 45° zigzags, and find no path through several block shapes players use (thin blocks, trapdoor and slab floors, sneak-height ceilings, ladder starts). Since bot sight respects what Vi6 hides, a guard at walking speed rarely catches a thief who breaks line of sight, and a leaving thief bot can take about 1500 ticks to escape. This epic makes bots move like players: the walker sprints, moves at its fastest pace (sprint-jumping where it pays), jumps gaps and sneaks; A* takes diagonal step-ups and drops, returns any-angle paths, reads real collision shapes and starts from ladders. Vi6 chasing guards and fleeing thieves move as fast as they can, and stuck bots recover. The work is mostly NekotineCore `core` (`fr.nekotine.core.navigation`, `fr.nekotine.core.combat`) behind the existing pathfinder port and walker, plus `bots` (sprint resync) and Vi6 `ChaseBrain` and its ITs. It runs after Epics 1-6 and before Epic 8 (the 2v2 with real players), which should start from bots that sprint, reach the exits and do not get stuck.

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
- Story 7.11: The unattended run shows the movement gains

## Requirements & Constraints

- The walker follows any `PathResult` (including a vanilla mob's), keeps its own cursor, and infers step, jump, drop and door from geometry and the world. It now also sprints or moves at its fastest pace when the caller asks, jumps gaps, sneaks where a path needs it, and follows diagonal and any-angle paths.
- Pace is a caller choice (walk, sprint, fastest), settable per walk and changeable mid-walk. How "fastest" is achieved is decided inside the walker, so faster movements can be added later without changing callers. When the body cannot sprint (not enough food), it falls back to the fastest movement still possible; it must not attempt a gap that needs sprint and should report STUCK instead of falling.
- Real inputs only: every movement is a real serverbound packet sent on change; no velocity is ever set; jumps get their impulse from the server's own physics. Sprint resync after the server clears sprinting is a real START_SPRINTING packet on a later tick, and only while a vanilla client could sprint (no packet flood when hungry).
- Path moves must never skip a step, drop, door or sneak point, never cut a blocked corner, and every block the body passes over or through must be allowed by the caller's rule (passages and forbidden regions included).
- Path cost becomes travel time at the caller's pace, so a search returns the fastest path, not the shortest.
- Acceptance is measured in ticks (never wall clock), with no STUCK report and no `PlayerFailMoveEvent` refusal. Every test gives the same result on 3 consecutive runs, and the Vi6 soak test (4- and 6-bot games reach a result with no exception in the log) stays green.
- Library behaviour is tested in `bots-test-host` with purpose-built test structures; Vi6 behaviour in Vi6 ITs using bots only as a driver; real-map checks on the dev server, written up in `dev-server-check-7-11.md`.
- Several stories close named entries in `implementation-artifacts/deferred-work.md`; grep it (and open sprint-status action items) for the story number when the story starts.
- Non-goals: parkour beyond basic axis-aligned gap jumps (no diagonal gaps, neo, ladder or head-hitter jumps), ladder climbing, swimming; keeping velocity across a relative teleport; thief stamina and pace management outside a chase; switching a guard to another thief while searching; `ClientTrackModule` fixes.

## Technical Decisions

- **Path contract:** pathfinders return Paper's `Pathfinder.PathResult`. Walkers treat it as read-only. A pathfinder may expose a Nekotine sub-interface with per-point hints (gap jump, sneak); walkers may read hints but must still work without them.
- **One pathfinder port, swappable implementations:** the caller supplies passability and cost rules per search; callers of the port and the walker must not change when the algorithm changes (any-angle search vs. post-hoc line-of-sight smoothing is decided and justified in Story 7.5). Off-thread searches read only a main-thread world snapshot, call the caller's rule only on it, and complete the result on the main thread. Block collision shapes are read once per search from that snapshot.
- **Strategies drive the control port only:** walkers and the melee controller read and move the body only through the control port (movement, aim, hands, plus location, velocity, on-ground, look). The melee controller drives positioning through the walker's moving goal and passes a caller-set pace/sprint option to it.
- **Tick model:** strategies run only inside the per-bot tick event; same-tick writes resolve by fixed priority (for aim, walker first, melee overrides).
- **Main thread:** controls, packets and flushes on the main thread; only a path search may run elsewhere.
- **Boundaries:** `core` stays Paper-API only and unpinned; NMS stays in `fr.nekotine.core.bot.internal`; points cross modules as Bukkit `Location`. Vi6 brains act only through bot controls and player commands, and no Vi6 game-logic file special-cases bots.
- **Repository:** NekotineCore changes ship with their gitlink commit in the same Vi6Clean PR; story PRs target the `bot` branch.

## Cross-Story Dependencies

- 7.1 (sprint) precedes 7.3 (fastest pace), which defines the pace option 7.4 costs paths by and 7.6 uses for chases and searches.
- 7.3's sprint-jumping extends along any-angle segments once 7.5 ships; 7.5's smoothing must respect 7.4's gap jumps and 7.9's sneak points.
- 7.12 and 7.13 follow up 7.4 (server checks of gap jumps, node budget at sprint paces) and run before 7.5; 7.6 depends on 7.13.
- 7.6 moves the `Vi6ChaseIT` fight helpers into a shared IT support class, which later Vi6 ITs (7.7, 7.10) can reuse.
- 7.8 (collision shapes) underpins 7.9 (sneak gaps) and 7.10 (ladder starts); 7.10 reruns the Story 5.6 exit probe with 7.8-7.10 together.
- 7.8 also makes A* and the walker read the body's step height (`STEP_HEIGHT`, 1.1 in Vi6's map phase): a rise within it is walked, not jumped, and does not stop a sprint-jump stretch (human decision 2026-12-08, moved out of 7.5).
- 7.11 closes the epic: it re-runs the soak test and the solar_industries spots (Hangar crate 154 9 111, end rod 106 10 175) that 7.7-7.10 target, and closes or retargets the Hangar crate entry.
