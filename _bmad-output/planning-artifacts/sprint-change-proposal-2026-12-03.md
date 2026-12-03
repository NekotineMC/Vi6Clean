# Sprint Change Proposal: a movement and path-finding epic (2026-12-03)

Status: approved 2026-12-04, applied to `epics.md`, `sprint-status.yaml` and `deferred-work.md`
Trigger: Epic 6 retro action item 15 (F1)
Mode: batch, with scope decisions taken in conversation
Scope: moderate (backlog reorganization; no rollback, no MVP change)

## 1. Issue summary

Epic 6 closed without the walker sprint story that a human decision (2026-12-01, while planning Story 6.1) had moved into a dedicated story. No `epics.md` section or `sprint-status.yaml` key was ever created (retro F1). Bots still only walk:

- Since the Epic 6 retro fixes (bot sight respects what Vi6 hides; a lost target is searched at its last seen location), guards no longer track thieves through walls. At equal speed, a guard rarely catches a thief that breaks line of sight (`deferred-work.md`, last entry of `spec-epic-6-retro-bot-sight-and-lost-target.md`).
- On the dev server, a sprinting human outruns the guard (`dev-server-check-6-3.md`), and chases rarely end in a kill (`dev-server-check-6-4.md`: four kills in two games).

Path finding also falls short of where players go:

- A* walks 8-way on flat ground, but step-ups and drops are straight moves only, and the walker follows block centres without smoothing, so bots move in 45° zigzags rather than straight lines.
- A* treats thin non-full blocks as passable: a bot got stuck inside an end rod (106 10 175 on solar_industries).
- A* returns partial paths near several exits: ladder starts (Hangar, Camion), trapdoor floors (Jardin, Secretariat), a slab ceiling only a sneaking player fits under (Livraison). A leaving thief bot needed about 1500 ticks to escape (Story 5.6).
- A guard got stuck by a crate near the Hangar (154 9 111) with no way around found.

## 2. Impact analysis

- **Epics.** A new Epic 7, "Bots move like players", goes before the closing epic. The closing epic "Bots are ready for real players and future adopters" becomes Epic 8, and its stories 7.1 and 7.2 become 8.1 and 8.2. Epics 1-6 are not reopened. Epic 8 now runs after Epics 1-7.
- **Stories.** Eleven new stories (below). Epic 8's story text is unchanged except the numbers and its "runs after" line.
- **SPEC (`specs/spec-bots/SPEC.md`).** No conflict. Sprint and sneak are already body controls (FR8).
- **Requirements (`epics.md`).** FR11 is amended: the walker can sprint, move at its fastest pace, jump gaps and sneak, and follows diagonal and any-angle paths. The FR coverage map adds Epic 7 to FR9, FR10 and FR11.
- **Architecture (`ARCHITECTURE-SPINE.md`).** No conflict. AD-6/AD-7 already let the pathfinder implementation change behind the port; AD-8 already puts the walker under the control port.
- **UX.** None.
- **Code.** Mostly NekotineCore `core` (`fr.nekotine.core.navigation`, `fr.nekotine.core.combat`) and `bots` (sprint resync); Vi6 `ChaseBrain`, its ITs and shared IT support.
- **Deferred work.** The entries listed per story below are scheduled; the F10 entry ("Do it when Epic 7 adds fight tests") is retargeted to Story 7.6.

## 3. Recommended approach

Direct adjustment: add the epic and renumber. The movement stories come first: sprint (7.1), diagonal step-ups and drops (7.2), the fastest pace (7.3), gap jumps (7.4) and any-angle paths (7.5). The Vi6 stories follow: chasing guards and fleeing thieves move as fast as they can (7.6) and stuck bots recover (7.7). Block-shape passability, the largest piece, is split in three and comes last: collision shapes (7.8), sneak-height gaps (7.9) and ladder starts (7.10). The run check (7.11) closes the epic, because it re-runs the spots 7.8-7.10 fix. Risk: medium for 7.5 (a path-algorithm change under every brain) and 7.8 (passability under every search), mitigated by the soak test and Story 7.11. Effort: eleven stories, most of them smaller than an Epic 5 story.

## 4. Detailed change proposals

### 4.1 `epics.md`, Requirements Inventory, FR11

OLD:
- FR11: `core` provides a walker strategy that follows any `PathResult`, including a vanilla mob's. It keeps its own progress cursor and infers step, jump, drop and door from the point geometry and the world. (AD-6, AD-8)

NEW:
- FR11: `core` provides a walker strategy that follows any `PathResult`, including a vanilla mob's. It keeps its own progress cursor and infers step, jump, drop and door from the point geometry and the world. It can sprint, or move at its fastest pace (sprint-jumping where it pays), when its caller asks, jumps gaps, sneaks where a path needs it, and follows diagonal and any-angle paths. (AD-6, AD-8; amended 2026-12-03, Epic 7)

### 4.2 `epics.md`, FR Coverage Map

OLD:
- FR9: Epic 5 - Bots roam the map autonomously and respect entrance and exit rules
- FR10: Epic 5 - `core` pathfinder port returning `PathResult`
- FR11: Epic 5 - `core` walker strategy

NEW:
- FR9: Epic 5 - Bots roam the map autonomously and respect entrance and exit rules; Epic 7 - they reach the exits and get unstuck
- FR10: Epic 5 - `core` pathfinder port returning `PathResult`; Epic 7 - diagonal and any-angle paths, gap jumps, block shapes, sneak gaps, ladder starts
- FR11: Epic 5 - `core` walker strategy; Epic 7 - sprint, fastest pace, gap jumps, sneak, diagonal and any-angle paths

### 4.3 `epics.md`, Epic List

Insert before the current Epic 7 entry, and renumber that entry to Epic 8:

> ### Epic 7: Bots move like players
> Bots sprint, move at their fastest pace and jump gaps, take diagonal steps and drops, and walk straight lines instead of block-centre zigzags. Chasing guards and fleeing thieves move as fast as they can, and stuck bots recover. Path finding then reads real block shapes, crosses sneak-height gaps and starts from ladders. The epic is mostly NekotineCore `core` work behind the existing pathfinder port and walker; its last story checks the gains in the unattended run and on the dev server.
> **FRs covered:** FR9, FR10, FR11 (amended)
>
> ### Epic 8: Bots are ready for real players and future adopters
> (text unchanged)

### 4.4 `epics.md`, new Epic 7 section (inserted before the closing epic)

## Epic 7: Bots move like players

Bots still only walk, move in 45° zigzags, and find no path through several block shapes players use. This epic makes them move like players: the walker sprints, moves at its fastest pace, jumps gaps and sneaks; A* takes diagonal step-ups and drops, returns any-angle paths, reads real block shapes and starts from ladders. Vi6 chasing guards and fleeing thieves move as fast as they can, and stuck bots recover. Parkour beyond basic gap jumps, ladder climbing and swimming stay out of scope. It runs after Epics 1-6 and before Epic 8.

### Story 7.1: The walker can sprint, and a bot keeps sprinting after a hit

**Implements:** FR11 (amended), FR8 (sprint), NFR1, NFR10

As a plugin developer,
I want the walker to sprint when I ask, and my bot to keep sprinting after a hit as a client does,
So that my bots chase and flee at player speed.

**Acceptance Criteria:**

**Given** a walker following a path with sprint turned on (settable per walk and changeable mid-walk)
**When** it moves forward on flat ground
**Then** it holds the sprint key, the body covers the distance at sprint speed (measured in ticks against a walking run), and it releases sprint when it stops or writes neutral movement
**And** the melee controller passes a caller-set sprint option to the walker it drives

**Given** a bot holding the sprint key
**When** the server clears sprinting (a sprint hit by `attack()`, damage, a cancelled `PlayerToggleSprintEvent`)
**Then** the bot resends START_SPRINTING as a real packet on a later tick, as a client does, but only while a vanilla client could sprint (moving forward, enough food), so a hungry bot sends no packet flood (NFR1)

**Given** the sprint tests in `bots-test-host`
**When** they run 3 times in a row
**Then** they give the same result each time (NFR10)

**Deferred work closed:** the sprint resync entries of Stories 1.6 and 1.7, and the Story 6.1 entry for the walker sprint story. The `PathWalker` Javadoc no longer says it never sprints.

### Story 7.2: Diagonal step-ups and drops (octile paths)

**Implements:** FR10, FR11 (amended), NFR10

As a plugin developer,
I want A* to step up and drop on diagonals too,
So that a bot climbs a diagonal staircase or a corner ledge in a straight diagonal line, not a zigzag.

**Acceptance Criteria:**

**Given** a diagonal neighbour one block higher or up to the drop limit lower
**When** A* expands a position
**Then** it may step up or drop diagonally only when both sides are clear for feet and head at every level the body passes through, and neither end is a door; the move costs the diagonal cost plus the straight move's extra, and the rule is asked about both sides

**Given** a diagonal staircase and a diagonal ledge in `bots-test-host`
**When** a path is requested
**Then** it uses diagonal step-ups and drops, and the walker follows it to arrival with no STUCK report and no `PlayerFailMoveEvent` refusal

**Given** the same structure with one side of a diagonal blocked
**When** a path is requested
**Then** it does not cut that corner

**Given** these tests
**When** they run 3 times in a row
**Then** they give the same result each time (NFR10)

### Story 7.3: The walker can move as fast as it can

**Implements:** FR11 (amended), NFR1, NFR10

As a plugin developer,
I want to ask the walker for its fastest pace,
So that my bots move as fast as a skilled player, not just a sprinting one.

**Acceptance Criteria:**

**Given** a walker whose caller picks its pace (walk, sprint, or fastest)
**When** the pace is fastest
**Then** on each stretch of the path the walker uses the fastest movement the body can do there: sprint-jumping where it pays (a straight run on one level, along an axis or a diagonal, and along any-angle segments once Story 7.5 ships, with headroom for the jump arc and no step, drop, door or sneak point within it), sprinting where it does not, and walking when the body cannot sprint; the choice is made inside the walker, so a faster movement can be added later without changing callers
**And** while sprint-jumping it jumps again as soon as the body lands, keeping the sprint key and the heading, so the server's own physics give the impulse (no velocity is set, NFR1)

**Given** a turn, a step, a drop, a door, a sneak point or a low ceiling ahead within the jump's reach
**When** the walker approaches it at fastest pace
**Then** it stops jumping early enough to land before it and takes it as a normal move, with no overshoot, STUCK report or `PlayerFailMoveEvent` refusal

**Given** a straight corridor and the same corridor with a low ceiling in `bots-test-host`
**When** a bot walks each at sprint pace, then at fastest pace
**Then** fastest pace covers the open corridor in fewer ticks than sprint pace, and under the low ceiling it does not jump at all

**Given** these tests
**When** they run 3 times in a row
**Then** they give the same result each time (NFR10)

### Story 7.4: Bots jump gaps

**Implements:** FR10, FR11 (amended), NFR1, NFR10

As a plugin developer,
I want paths and the walker to include basic jumps across gaps,
So that a two-block gap is no obstacle for a bot, as it is none for a player.

**Acceptance Criteria:**

**Given** a straight (axis-aligned) gap with no floor between two standable blocks
**When** A* expands the take-off block
**Then** it may add a gap jump of up to 3 blocks on the same level, up to 2 blocks onto a block one level higher, and up to 3 blocks onto a lower block within the drop limit, only when the take-off and landing are standable, the whole jump arc is clear for feet and head, and the rule allows every block the body passes over; a gap jump carries a per-point hint

**Given** the A* costs (today: distance, with a fixed extra for step-ups, doors and drops)
**When** this story adds gap jumps
**Then** every move costs its travel time at the pace the caller asks for (walk, sprint or fastest, as in Story 7.3), so a search returns the fastest path, not the shortest; a gap jump costs exactly the time it takes, with no extra charge
**And** a test pins that, at fastest pace, a path that jumps a 2-block gap is chosen over a detour on foot that takes longer

**Given** a path with a gap jump
**When** the walker follows it
**Then** it lines up with the gap, sprints the run-up when the gap needs it (more than 1 block), jumps from the edge of the take-off block, holds forward and sprint through the air, and lands on the landing block, with no velocity set (NFR1)
**And** when the body cannot sprint (not enough food) it does not try a gap that needs sprint, and reports STUCK instead of falling

**Given** a test structure in `bots-test-host` with 1-, 2- and 3-block flat gaps, a 2-block gap one level up, and a gap with a low ceiling over it
**When** a bot walks each path
**Then** it clears every gap and arrives with no fall, STUCK report or `PlayerFailMoveEvent` refusal, and no path jumps the gap under the low ceiling

**Given** these tests, and the Vi6 soak test
**When** they run 3 times in a row
**Then** they give the same result each time, and the soak test stays green (NFR10)

### Story 7.5: Any-angle (Euclidean) paths

**Implements:** FR10, FR11 (amended), AD-6, AD-7, NFR10

As a plugin developer,
I want paths that go straight between corners at any angle,
So that bots move like players instead of in 45° segments.

**Acceptance Criteria:**

**Given** the options (an any-angle search such as Theta* in `AStarSearch`, or line-of-sight smoothing of a finished `PathResult`, which a vanilla mob's path would also get)
**When** the story picks one
**Then** the choice and its reasons are recorded in the completion notes, and callers of the pathfinder port and the walker do not change (AD-6)

**Given** a straight shortcut between two path points
**When** it is taken
**Then** the whole body width swept along the line stays on one level over standable floor with clear feet and head, every block it crosses is allowed by the caller's rule (passages and forbidden regions included), its cost is its Euclidean length plus the rule's costs, and no step, drop, door or sneak point is skipped

**Given** an open room in `bots-test-host`
**When** a bot walks between two corners at a non-45° angle
**Then** it stays within half a block of the straight line, the path length is within 5% of the Euclidean distance, and at fastest pace it sprint-jumps along the line

**Given** a rule that forbids a region between the two corners
**When** a path is requested
**Then** no shortcut crosses the region

**Given** these tests, and the Vi6 soak test
**When** they run 3 times in a row
**Then** they give the same result each time, and the soak test stays green (NFR10)

### Story 7.6: Chasing guards and fleeing thieves move as fast as they can

**Implements:** FR12, FR9, NFR10

As a Vi6 player,
I want guard bots to run as fast as I do,
So that a thief bot or a human thief can be caught after breaking line of sight.

**Acceptance Criteria:**

**Given** a guard bot engaged on a thief or searching for one, or a thief bot fleeing a guard
**When** it moves
**Then** its walker runs at fastest pace (Story 7.3), and its path searches use the same pace (Story 7.4), so it keeps up with a human who moves as fast as possible
**And** a thief bot out of stamina (Vi6's asthma) gets no special handling: the walker falls back to the fastest movement the body can still do, as Story 7.3 requires

**Given** a thief bot fleeing along the far side of a wall, with a guard bot starting behind it, both at fastest pace
**When** the chase runs
**Then** the guard lands at least one hit within a set number of ticks, on 3 consecutive runs (NFR10)

**Given** the fight test helpers in `Vi6ChaseIT` (`spots`, `placeThief`, `blocked`, `install`, `watch`, `cancel`, `Hits`)
**When** this story adds its fight tests
**Then** they move into a shared IT support class, and the ITs keep one `vi6Bots()` and one round set-up

**Deferred work closed:** "Guard bots walk as fast as thieves" (Epic 6 retro fixes) and the Epic 6 retro F10 helpers entry.

### Story 7.7: Stuck bots recover

**Implements:** FR9, FR12, NFR10

As a Vi6 player,
I want bots that get stuck to find another way or give up,
So that a bot never stands still for the rest of a chase.

**Acceptance Criteria:**

**Given** a melee controller whose walker is stuck
**When** the body cannot hit its target, because it is out of reach or out of sight
**Then** it searches again on the retry period, with a `bots-test-host` test of a target behind a wall within reach

**Given** a guard searching for a lost thief
**When** the thief was last seen mid-air or on a ledge edge
**Then** the guard walks to the standable block below that location, with an IT where the thief is lost mid-air

**Given** a guard engaged on a thief it sees but cannot reach, standing still
**When** its walker stays stuck for a set number of ticks
**Then** the guard drops the target or moves to a reachable spot near it, with an IT of a still thief on an unreachable ledge in sight

**Given** an active forcefield gate placed with `ForcefieldHandler#placeField`
**When** a roaming guard's path crosses it
**Then** the guard walks through before its stuck timer runs out

**Deferred work closed:** the Story 6.3 MeleeController stuck-retry entry, the Story 6.2 unreachable-thief entry, the Epic 6 retro raw-last-seen entry and the Story 5.4 forcefield entry.

### Story 7.8: A* reads blocks by their collision shape

**Implements:** FR10, FR9, AD-7, NFR10

As a plugin developer,
I want the A* path finder to judge blocks by their collision shape,
So that bots neither walk into thin blocks nor give up on floors a player stands on.

**Acceptance Criteria:**

**Given** a block whose collision shape is not a full cube (end rod, chain, iron bars, pane, lantern, trapdoor, slab, stairs)
**When** A* reads it
**Then** it blocks the feet or head level if its collision shape meets the body's box there, is passable if its collision shape is empty, and is a floor if its top supports the body (closed trapdoors, bottom slabs)
**And** it reads each shape once per search, from the main-thread snapshot (AD-7)

**Given** a test structure in `bots-test-host` with an end rod and a chain in a corridor, a trapdoor floor and a slab floor
**When** a bot walks each path
**Then** it goes around the thin blocks and across the floors, and arrives with no STUCK report and no `PlayerFailMoveEvent` refusal

**Given** these tests, and the Vi6 soak test
**When** they run 3 times in a row
**Then** they give the same result each time, and the soak test stays green (NFR10)

**Deferred work closed:** the Story 6.3 end-rod entry.

### Story 7.9: Bots sneak through sneak-height gaps

**Implements:** FR10, FR11 (amended), NFR10

As a plugin developer,
I want paths to go under ceilings a sneaking player fits under,
So that bots reach places players reach by sneaking.

**Acceptance Criteria:**

**Given** a gap a standing body does not fit under but a sneaking body does (a slab ceiling 1.5 blocks up)
**When** A* searches through it
**Then** the path crosses it, and each point inside it carries a sneak hint

**Given** a path with sneak hints
**When** the walker follows it
**Then** it sneaks from before the first hinted point until the body has left the last one, then stands up, and never sprints or jumps while sneaking

**Given** a test structure in `bots-test-host` with a slab-ceiling gap
**When** a bot walks the path
**Then** it arrives with no STUCK report and no `PlayerFailMoveEvent` refusal, on 3 consecutive runs (NFR10)

### Story 7.10: Paths start from ladders, and thief bots reach the exits

**Implements:** FR10, FR9, NFR10

As a Vi6 player,
I want a thief bot to leave the map soon after a capture,
So that a round with bots ends the way a round with players does.

**Acceptance Criteria:**

**Given** a search that starts on a ladder or vine
**When** A* resolves the start
**Then** it starts from the floor the body can reach without climbing, instead of returning a partial path

**Given** a test structure in `bots-test-host` with a ladder start
**When** a bot walks the path
**Then** it arrives with no STUCK report, on 3 consecutive runs (NFR10)

**Given** the Story 5.6 probe (a thief bot leaving the test map after a capture)
**When** it is rerun with Stories 7.8-7.10
**Then** the thief leaves through the first exit it picks unless that exit needs parkour beyond Story 7.4's gap jumps, and the exits it reached are recorded in the completion notes

**Deferred work closed:** the Story 5.6 partial-path entry.

### Story 7.11: The unattended run shows the movement gains

**Implements:** FR9, FR13, NFR10, NFR11

As the operator,
I want to see that bots move better in a real run,
So that Epic 8's 2v2 with real players starts from bots that sprint, reach the exits and do not get stuck.

**Acceptance Criteria:**

**Given** the soak test with 4-bot and 6-bot games
**When** it runs with the Epic 7 movement
**Then** every game reaches a result with no exception in the log (NFR10)

**Given** the dev server with the new jar
**When** the operator runs unattended games and re-runs the Hangar crate (154 9 111) and end rod (106 10 175) spots on solar_industries
**Then** thief bots leave soon after a capture, chasing guards and fleeing thieves move at fastest pace, guards still land hits, no bot stays stuck at either spot, and the outcome is summarized in `dev-server-check-7-11.md` (NFR11)

**Given** the Story 6.3 Hangar crate entry
**When** this story completes
**Then** it is closed if the spot is fixed, or retargeted with the new evidence

### Non-goals of Epic 7

- Parkour beyond the basic gap jumps of Story 7.4 (diagonal gaps, neo jumps, ladder or head-hitter jumps), ladder climbing and swimming.
- Keeping a bot's velocity across a relative teleport (Story 6.1 entry; low priority, stays deferred).
- Thief pace and stamina management: when a thief bot spends or saves stamina, and how fast it roams outside a chase.
- Switching a guard to another thief while it searches (brain logic, not movement; stays deferred).
- NekotineCore `ClientTrackModule` fixes (parked until the bots work is done).

### 4.5 `epics.md`, renumber the closing epic

- `## Epic 7: Bots are ready for real players and future adopters` → `## Epic 8: ...`
- "It runs after Epics 1-6 are done." → "It runs after Epics 1-7 are done."
- `### Story 7.1: Bots fill a 2v2 in front of real players` → `### Story 8.1: ...`
- `### Story 7.2: The adopter guide matches the shipped bots API` → `### Story 8.2: ...`

### 4.6 `sprint-status.yaml`

OLD:

```yaml
  epic-7: backlog
  7-1-bots-fill-a-2v2-in-front-of-real-players: backlog
  7-2-the-adopter-guide-matches-the-shipped-bots-api: backlog
  epic-7-retrospective: optional
```

NEW:

```yaml
  epic-7: backlog
  7-1-the-walker-can-sprint-and-a-bot-keeps-sprinting-after-a-hit: backlog
  7-2-diagonal-step-ups-and-drops-octile-paths: backlog
  7-3-the-walker-can-move-as-fast-as-it-can: backlog
  7-4-bots-jump-gaps: backlog
  7-5-any-angle-euclidean-paths: backlog
  7-6-chasing-guards-and-fleeing-thieves-move-as-fast-as-they-can: backlog
  7-7-stuck-bots-recover: backlog
  7-8-a-star-reads-blocks-by-their-collision-shape: backlog
  7-9-bots-sneak-through-sneak-height-gaps: backlog
  7-10-paths-start-from-ladders-and-thief-bots-reach-the-exits: backlog
  7-11-the-unattended-run-shows-the-movement-gains: backlog
  epic-7-retrospective: optional

  epic-8: backlog
  8-1-bots-fill-a-2v2-in-front-of-real-players: backlog
  8-2-the-adopter-guide-matches-the-shipped-bots-api: backlog
  epic-8-retrospective: optional
```

Action item `epic-6-retro-item-15-create-a-new-epic-for-movement-and-path` → `status: done`.

### 4.7 `deferred-work.md`

The F10 helpers entry: "Do it when Epic 7 adds fight tests." → "Scheduled in Story 7.6." The other entries are closed by their stories as listed above, not in this change.

## 5. Implementation handoff

- **Scope:** moderate (backlog reorganization).
- **This change (sm):** apply 4.1-4.7 in one planning-only commit on `bot`, pushed without a PR.
- **Then (dev):** start Story 7.1 with `bmad-build`. When each story starts, grep `deferred-work.md` and open action items for its number, as AGENTS.md requires.
- **Success criteria:** `epics.md` and `sprint-status.yaml` agree on Epics 7 and 8; retro item 15 is done; every deferred movement entry is either scheduled in a story above or listed as a non-goal.
