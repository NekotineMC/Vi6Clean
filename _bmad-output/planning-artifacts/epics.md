---
status: final
stepsCompleted: [1, 2, 3, 4]
inputDocuments:
  - _bmad-output/specs/spec-bots/SPEC.md
  - _bmad-output/specs/spec-bots/test-coverage-boundary.md
  - _bmad-output/planning-artifacts/architecture/architecture-Vi6Clean-2026-11-03/ARCHITECTURE-SPINE.md
  - NekotineCore/bots/README.md
---

# Vi6Clean (NekotineBots) - Epic Breakdown

## Overview

This document breaks NekotineBots down into epics and stories. NekotineBots is the NekotineCore `bots` module, the `core` navigation and combat strategies, and the Vi6Clean bot layer. There is no PRD. `SPEC-bots` (SPEC.md and its companion test-coverage-boundary.md) is the requirements contract, and the architecture spine (AD-1..AD-14) supplies the technical rules. There is no UX document, because bots are command-only by design.

Some files that Epics 1 to 7 name are gone: their story specs and reports, the sprint change proposals, the dev-server checks before 8.1 and the route sweep of Story 7.26. Read them in git at commit `7316072`.

## Requirements Inventory

### Functional Requirements

- FR1: An operator can add N bots, each with a team intent, to a running server with one command and no restart. (CAP-1, AD-14)
- FR2: An operator can list the live bots, including each bot's state (live, or failed per AD-11). (CAP-1, AD-11)
- FR3: An operator can remove bots (chosen ones or all of them) with a command and no restart. (CAP-1, AD-10)
- FR4: A bot joins as a real fake player. It is in `getOnlinePlayers()`, `isOnline()` is true, `Bukkit.getPlayer(uuid)` resolves, `PlayerJoinEvent`/`PlayerQuitEvent` fire, and its UUID is the offline UUID derived from its name. Admission may use Vi6's normal join path. (Constraint, AD-10)
- FR5: Bots get the same team assignment, team balance, phase transitions, scoring and cleanup as humans. No Vi6 game-logic file special-cases bots. (CAP-2, AD-12)
- FR6: With no human connected, bots pick their team and ready up by sending `/game team` and `/game ready` as real chat-command packets, and the lobby advances. The team intent given at spawn is carried out only by the bot's brain. (CAP-2, AD-12)
- FR7: A bot can reach Vi6 handlers gated on `PlayerInteractEvent` (right and left click), `PlayerMoveEvent`, `PlayerItemHeldEvent`, sneak and sprint, and the tool's observable effect occurs. For now this is proven on one representative tool. Per-tool tests for all 37 tools come later, when the user asks for them. Block clicks hit a real block within reach. `Usable` overrides need the registered stack in hand. (CAP-3, test-coverage-boundary)
- FR8: A bot is controlled only through the AD-4 groups:
  - lifecycle: spawn (name, location, wipe flags), remove, list, `Player` handle;
  - movement: heading yaw, forward/back, strafe, jump, sneak, sprint;
  - aim: yaw/pitch;
  - hands: hotbar slot, use item, use item on block + face, left-click/start-break, attack entity, interact entity, swap hands;
  - other: send command, respawn.

  Movement keys, sneak/sprint, look and slot persist until changed. Hands actions and commands fire once. There is no setPosition, teleport or dialog control. (AD-4)
- FR9: With no operator input, a bot travels between map areas on its own for the whole round and respects the map's entrance and exit rules. (CAP-4)
- FR10: `core` provides a pathfinder port. It returns Paper's `Pathfinder.PathResult`, takes the caller's passability and cost rule for each search, and lets implementations be swapped without changing callers. (AD-6, AD-7)
- FR11: `core` provides a walker strategy that follows any `PathResult`, including a vanilla mob's. It keeps its own progress cursor and infers step, jump, drop and door from the point geometry and the world. It can sprint, or move at its fastest pace (sprint-jumping where it pays), when its caller asks, jumps gaps, sneaks where a path needs it, and follows diagonal and any-angle paths. (AD-6, AD-8; amended 2026-12-03, Epic 7)
- FR12: `core` provides a melee controller with which a bot picks a target, aims, positions itself and lands hits that respect the attack cooldown and reach, without being snapped back by the server. Positioning is set by the caller: a standoff distance and a positioning policy. In Vi6, PvP is one-sided: guards are armed, and thieves don't fight back. Guard bots therefore stand as close as possible to the thief and cut off its retreat, and thief bots never attack (they may flee). It is checked in a 1v1 against a human. (CAP-8, AD-8, user decision 2026-11-05)
- FR13: One console command starts an unattended run with 4 or 6 bots and zero humans. The run clears lobby, preparation, in-map and infiltration to a win condition, and the log shows the result with no exception. (CAP-5, AD-14)
- FR14: An unattended run can be repeated. Each run starts from a clean roster with no leftover bots, scoreboard entries or bot player data. (CAP-5)
- FR15: Any Nekotine minigame can spawn, drive, walk, fight with and remove bots through the NekotineCore API without NMS code of its own. A second plugin with no NMS code spawns a bot, makes it use an item and removes it. Vi6 uses the same API for all of its bot work. (CAP-7)
- FR16: Bots are ephemeral. The library removes every bot when its host plugin disables, and nothing persists or restores them. On removal, a bot's saved state and statistics are wiped by default, and each wipe can be turned off per bot at spawn. (Constraint, AD-10)
- FR17: A startup self-test checks every NMS or reflective accessor when the host enables, through a forced roster load. If it fails, the bots module logs loudly and disables itself, every bot API call reports "bots unavailable", and the host keeps running for humans. (Constraint, AD-3)
- FR18: When library bot work fails, the failure is logged once with the bot's name and stack trace. The bot's controls go neutral and it stops ticking, but it stays connected and the roster reports it as failed. A Vi6 brain guards its own tick listener: it catches, logs with bot and game context (such as the phase), and stops that brain. (Constraint, AD-11, AD-12)
- FR19: Vi6 owns test hooks for forcing teams and phase, shortening timers and resetting the game between tests (phase, teams, scoreboard). The hooks depend only on the bot API, and brains never call them. (test-coverage-boundary, AD-13)
- FR20: In preparation, a thief bot picks its entrance with a new Vi6 spawn-select command, which takes an entrance name from the map's thief spawns. Every bot then marks itself ready with a new Vi6 preparation-ready command, separate from the lobby's `/game ready`. Both commands are usable by humans too and need no entity interaction. Preparation ends as soon as all players are ready, without waiting out the timer. (User decision 2026-11-05, AD-12)

### NonFunctional Requirements

- NFR1: **Real handlers only.** Every input reaches the game as a real serverbound packet. It is written inbound into the fake connection's channel pipeline, so ProtocolLib inbound listeners see it, and is then handled by the real `ServerGamePacketListenerImpl.handleX`. No Bukkit event is fabricated, and no direct game-mode, slot, sneak or position call is made. Controls are sent on change, the way a client sends them. (Constraint, AD-4)
- NFR2: **Client-confirmation fidelity.** The bot sends one teleport ack per received position id: the latest id only, on the next tick, never from inside `send()`. A matching id with nothing pending disconnects the bot. It sends a player-loaded ack after join and after each respawn. (Constraint)
- NFR3: **Self-ticking body.** Each tick, the bot resets the listener's awaited position, sends pending acks, runs actions, steps the server's own physics along the movement heading, submits `Pos`/`PosRot` with the current look through `handleMovePlayer` (which fires `PlayerMoveEvent`), and flushes outbound. Refused moves are diagnosed through `PlayerFailMoveEvent`. (Constraint, spine tick diagram)
- NFR4: **Small, compile-checked NMS surface.** About 25 NMS types sit in 2-3 files of one internal package, `fr.nekotine.core.bot.internal`, with minimal reflection. NMS `BlockPos`/`Vec3` never leave that package. Points cross module boundaries as Bukkit `Location`. (Constraint, AD-3)
- NFR5: **One Minecraft version per release.** The `bots` dev bundle matches the host's dev bundle and the server's (Paper 26.2.build.65-beta today). There is no multi-version layer. `core` stays unpinned. (Constraint, AD-1)
- NFR6: **Java only**, no Kotlin. (Constraint)
- NFR7: **Sized for 2v2 to 3v3.** A game has at most 6 players: a lobby fill adds 1-5 bots, and an unattended run uses 4 bots typically and 6 at most. (Constraint)
- NFR8: **Main thread.** Controls, the tick event, roster changes, every `writeInbound` and every flush run on the main thread. The connection's `send()` only records state thread-safely. Only a pathfinder search may run off-thread. (AD-9, AD-7)
- NFR9: **Logging hygiene.** Library log lines start with the bot's name and carry no host or game concepts, with one stack trace per failure. The host adds game context in its own logs. (Constraint, AD-11)
- NFR10: **Determinism.** A scripted-bot test of a tool or phase gives the same result on 3 consecutive runs. A soak test with autonomous bots passes when the game reaches a result with no exception in the log. (Constraint)
- NFR11: **Verification placement.** Checks that need no human run in an integration suite on an in-process Paper server (paper-junit-server). NekotineCore tests the bots module through a tiny host plugin and its own paper-junit-server submodule, with no harness copy and no Vi6 dependency. Vi6 tests test Vi6 and use bots only as a driver. Checks that need a real player or client run on the dev server, driven by console command and checked in the log. (Constraint, AD-13)
- NFR12: **Own implementation.** The body is written from scratch, with no fork of or dependency on rs4t/egors-fakeplayer or similar plugins. Carpet features (chunk loading, auto-eat, follow, restart persistence) are not reproduced. Any snippet copied verbatim keeps its MIT notice, and shaded MIT dependencies (such as Pathetic) ship theirs. (Constraint)
- NFR13: **Repository policy.** `gradlew` builds green before a PR, commits follow Conventional Commits, and every NekotineCore or paper-junit-server change ships with its gitlink commit in the same Vi6Clean PR. Agents push branches and open PRs but never merge. (AGENTS.md, spine conventions)

### Additional Requirements

**Starter / build structure (AD-1, AD-2): first story of Epic 1.** The project is brownfield, so it needs no starter template, but the bots work starts with a repository migration:
- NekotineCore becomes a multi-module repository:
  - `core`: the existing Core code, Paper API only, no paperweight, unpinned;
  - `bots`: paperweight userdev, depends on `:core`, never the reverse;
  - `bots-test-host`: a tiny host plugin for the library's own integration tests;
  - `paper-junit-server`: moved from Vi6Clean into NekotineCore as a submodule.
- Vi6Clean consumes NekotineCore through one submodule plus `includeBuild`, replaces its `project(":NekotineCore")` reference, and reaches paper-junit-server through NekotineCore, keeping no copy of its own.
- Settled by the migration story: Gradle coordinates for `core`/`bots`, lockfiles (`--update-locks` for what changed), a shared version catalog, and Spotless across modules.
- Only the final plugin shades. `core` and `bots` publish plain jars. Vi6Clean shades exactly one copy of each and does its own relocation, so CommandAPI shading and relocation (to `fr.nekotine.core.commandapi` today) move from Core to Vi6. This relies on Paper-plugin classloader isolation.

**Bot body bring-up (verified by the ProtocolLib spike):**
- Build the pipeline on an unregistered `new EmbeddedChannel(false, false)` with `Connection.configureInMemoryPipeline(pipeline, SERVERBOUND)` and `connection.configurePacketHandler(pipeline)`, then `register()` it, so that `channelActive` sets `Connection.channel`. ProtocolLib skips an inactive channel.
- Before `placeNewPlayer`, replace `decoder` with `UnconfiguredPipelineHandler.Inbound` named `inbound_config`. Call `connection.setupOutboundProtocol(GameProtocols.CLIENTBOUND_TEMPLATE.bind(RegistryFriendlyByteBuf.decorator(registryAccess)))`.
- Keep the raw `EmbeddedChannel` for `writeInbound`, because ProtocolLib replaces `Connection.channel` with a proxy. Call `flushOutbound()` on every bot tick and before closing.

**Library API and lifecycle:**
- Public `bots` types expose only Bukkit, Paper and `core` types. Packages: `fr.nekotine.core.bot` (public), `fr.nekotine.core.bot.internal` (NMS), `fr.nekotine.core.navigation` and `fr.nekotine.core.combat` (in `core`), and `fr.nekotine.vi6clean.bot` (Vi6). (AD-3, conventions)
- The roster is an `IPluginModule` in `bots`, resolved through `Ioc`, and resolved eagerly at host enable so the self-test runs. (AD-3, AD-10)
- Every exit takes one path: flush, close the connection, normal quit (`PlayerQuitEvent`), drop from the roster, then apply the wipe flags after the quit save. "Reset state" deletes `world/players/data/<uuid>.dat`, and "reset statistics" deletes the stats and advancements files. Spawn and remove requests made during the tick loop take effect at its end, and `unload()` removes every bot. (AD-10)
- Each host has its own roster, so two hosts on one server run separate rosters. (Constraint)

**Tick model and control priority (AD-5, amended 2026-11-05):**
- The roster is driven by Core's `TickingModule` `TickElapsedEvent`. It fires one per-bot Bukkit event per live bot on the main thread, in spawn order, after acks and before inputs, physics and flush.
- Controls set in the event apply that same tick, and controls set elsewhere apply on the next tick.
- Strategies run only inside the per-bot tick event.
- There is no ownership or claiming. When several writers set the same control group (movement, aim, hands) on a bot in one tick, a fixed priority order decides which write applies, whatever order the listeners ran in. For aim (head direction), the walker's write applies first and the melee controller's write overrides it, so a bot looks along its path unless it is fighting. A writer that sets nothing leaves the lower-priority write in place.

**Strategies (AD-6, AD-7, AD-8):**
- A pathfinder that searches off the main thread reads only a main-thread world snapshot, calls the caller's rule only on that snapshot, and completes the result on the main thread.
- A pathfinder may offer a Nekotine sub-interface with per-point hints. Walkers may read it but must work without it.
- The control port mirrors the movement, aim and hands groups and exposes location, velocity, on-ground and look as world-space values. Its exact method names are set by the first walker story. `bots` ships the bot adapter, which maps the port 1:1 onto AD-4.
- Keep-distance and strafing in melee are done by the walker following a moving goal.
- The pathfinder algorithm for Vi6 is chosen by the navigation story. The candidates are our own A*, a Pathetic adapter (`de.bsommerfeld.pathetic:engine` 5.5.2), a per-map graph, and vanilla through Paper's mob pathfinder.

**Vi6 integration:**
- Vi6 owns its commands, since `bots` ships none: add N with a team intent, list, remove, and start one unattended run. (AD-14)
- Brains read game state only through Vi6's public API and act only through bot controls and player commands. (AD-12)
- Assumptions to verify:
  - Vi6's join listeners (resource-pack send, lobby admission at `Vi6PhaseLobby`) accept a fake player unchanged.
  - The outbound packet sends from `PantsHandler` and `TrapWireHandler` to a bot's `send()` are safe.
- Test-environment changes: `test-bundle/server.properties` needs `spawn-protection=0` (it is 16 today) so that non-op bots can click near spawn. `max-players=20` is enough. (test-coverage-boundary)

**Documentation:**
- The adopter guide is `NekotineCore/bots/README.md`, rewritten from the shipped API in Story 8.2.

**Dev-server demonstration (success signal):**
1. Restart the dev server and see the self-test pass.
2. Run 4 bots unattended, then 6, to a recorded win and a clean log.
3. Have 1-3 bots complete a 2v2 in front of real players.
4. Have a second minigame spawn and drive a bot through the same API.

**Explicitly out of scope (deferred or non-goals):** a mob control adapter, an RL walker, the Paper 26.3 upgrade, inventory-click and drop controls, Maven publishing, `ClientTrackModule` fixes and bot checks against it (parked until after the bots work), entity interaction beyond attack and interact (the minimap ArmorStand), dialogs, F3 path debug, skins and chat, difficulty tiers, anti-cheat, network-client bots, and a unit-test suite.

### UX Design Requirements

None. There is no UX document, and player-facing bot UX is a non-goal (commands only).

### FR Coverage Map

- FR1: Epic 2 - Operator command adds N bots with a team intent
- FR2: Epic 2 - Operator command lists bots and their state
- FR3: Epic 2 - Operator command removes bots
- FR4: Epic 1 - Bot joins as a real fake player with an offline UUID
- FR5: Epic 2 - Bots get human parity in teams, phases, scoring and cleanup
- FR6: Epic 2 - Bots pick a team and ready up through commands, and the lobby advances
- FR7: Epic 3 - Bots drive one representative tool (Portable Teleporter); per-tool tests later
- FR8: Epic 1 - AD-4 control surface through real packets
- FR9: Epic 5 - Bots roam the map autonomously and respect entrance and exit rules; Epic 7 - they reach the exits and get unstuck
- FR10: Epic 5 - `core` pathfinder port returning `PathResult`; Epic 7 - diagonal and any-angle paths, gap jumps, block shapes, sneak gaps, ladder starts, passing thin posts off the block centre, ladder, vine and scaffolding climbing, parkour, swimming
- FR11: Epic 5 - `core` walker strategy; Epic 7 - sprint, fastest pace, gap jumps, sneak, diagonal and any-angle paths, passing thin posts off the block centre, ladder, vine and scaffolding climbing, parkour, swimming
- FR12: Epic 6 - `core` melee controller; Vi6 guards chase and cut off retreat, thieves flee
- FR13: Epic 4 - One command starts an unattended 4-bot or 6-bot run to a win
- FR14: Epic 4 - Repeatable runs from a clean roster
- FR15: Epic 1 - Reusable API with no NMS in hosts, proven by `bots-test-host` (see the scope decisions below)
- FR16: Epic 1 - Ephemeral bots, wipe flags, removal on unload
- FR17: Epic 1 - Startup self-test and loud self-disable
- FR18: Epic 1 (library side), Epic 2 (brain side) - Failure isolation
- FR19: Epic 3 - Vi6 test hooks (force teams and phase, short timers, reset)
- FR20: Epic 4 - Spawn-select and preparation-ready commands; bots end preparation early

### Scope Decisions (2026-11-05)

- **Vi6Clean is the main goal.** No second Nekotine minigame is planned. `bots-test-host` (a plugin with no NMS code of its own) is the reuse proof for FR15. The SPEC success signal "a second minigame spawns and drives a bot" waits until a real second minigame exists. Every library story still keeps the API host-agnostic (AD-3, AD-13) so that the library stays future-proof.
- **Tool-less bots are acceptable for now.** The Vi6 shop is an inventory menu, and the inventory-click control stays deferred (AD-4), so bots buy no tools. Epic 3 tests get their tools through a Vi6 test hook (AD-13), not through the shop.
- **Bots don't wait out preparation (FR20).** Vi6 gains two player commands: one selects a thief entrance by name, and one marks the player ready in preparation.
  - `/game ready` stays lobby-only, because extending it is too broad. Today, preparation readiness is only the "Prêt" inventory-menu toggle, and spawn choice is only the minimap ArmorStand interaction.
  - Bots use only the commands. The ArmorStand interaction stays out of scope, as the SPEC says.
- **The unattended run comes before navigation and melee.** A round can end without PvP. Infiltration's lost timer (`Vi6PhaseInfiltration.java:159-170`) also ends a round in which thieves never steal or move. Bots that stand still therefore complete a full round, and that run becomes the regression baseline. Navigation (Epic 5) and melee (Epic 6) each end by upgrading the run's brains.
- **One representative tool, not 37.** Epic 3 tests a single tool end to end. Automated tests for every tool are a later piece of work, started when the user asks. The library's own tests (Epic 1) already cover each input type in general.
- **Priority order instead of ownership (amends AD-5).** The user dropped the one-owner-per-group rule with its loud failure. Same-tick writes to a control group are resolved by priority: for aim, movement (the walker) first, then melee. `ARCHITECTURE-SPINE.md` AD-5 must be updated to match.
- **Vi6 PvP is one-sided.** Guards have weapons, and thieves usually don't fight back. CAP-8's "keeps distance, strafes" therefore becomes a configurable part of the generic `core` controller. For Vi6, guard bots close in as tightly as possible and cut off the thief's retreat, and thief bots flee rather than fight.
- **Short timers need a seam.** Phase durations are read from immutable config into field initializers (`Vi6PhasePreparation.java:112`, `Vi6PhaseInfiltration.java:56`), so Epic 3 opens with a phase-duration seam that leaves the human defaults unchanged.

## Epic List

### Epic 1: Any Nekotine plugin can spawn, drive and remove a bot
A plugin developer uses NekotineCore's API to spawn a real fake player, drive it with client-equivalent controls, and remove it cleanly, without writing any NMS code. The epic opens with the AD-1/AD-2 multi-module migration (`core`, `bots`, `bots-test-host`, paper-junit-server moved into NekotineCore, CommandAPI shading moved to Vi6). The migration has hard green-build gates: Vi6 `build` and `integrationTest` stay green, the jar holds exactly one `fr.nekotine.core`, and CommandAPI keeps its relocation. Next comes a walking-skeleton bot that only joins and leaves, then the controls, the tick event, the self-test and failure isolation. Library tests run from `bots-test-host`.
**FRs covered:** FR4, FR8, FR15, FR16, FR17, FR18 (library side)

### Epic 2: The operator fills a Vi6 lobby with bots
The operator adds, lists and removes bots on a live Vi6 server. With no human connected, bots pick their team and ready up through `/game team` and `/game ready`, and the lobby advances. Bots stand idle once the round starts; movement comes in Epic 4. The epic checks the join-path and outbound-send assumptions and sets `spawn-protection=0` in the test bundle.
**FRs covered:** FR1, FR2, FR3, FR5, FR6, FR18 (brain side)

### Epic 3: Vi6 tools and phases get regression tests driven by bots
A Vi6 test author forces teams and phase, shortens timers, grants tools, resets between tests, and uses scripted bots to drive one representative tool and the phase machine. The tests give the same result on 3 consecutive runs. The epic opens with a phase-duration seam, because durations are fixed in field initializers today, and that seam must leave the human defaults unchanged.
**FRs covered:** FR7, FR19

### Epic 4: A full Vi6 game runs with zero humans
One console command starts an unattended 4-bot or 6-bot run. In preparation, thief bots pick an entrance through the new spawn-select command, and every bot readies up through the new preparation-ready command, so the phase ends at once. Bots then stand idle, and the infiltration timer brings the round to a recorded result with a clean log. The run can be repeated from a clean roster. The epic covers the two preparation commands, the run command, the brains for each phase, cleanup between runs (using Epic 3's reset), a soak integration test on short timers, and the dev-server demo with 4 and then 6 bots.
**FRs covered:** FR13, FR14, FR20

### Epic 5: Bots move around the map on their own
A spawned bot travels between map areas for the whole round and respects Vi6's entrance and exit rules. The epic builds the `core` pathfinder port (the Vi6 algorithm is chosen in its first story), the control port and bot adapter, the vanilla-like walker, and Vi6's passability rules plus a roaming brain. Its last story upgrades the unattended run from idle bots to roaming ones, with the Epic 4 soak test still green.
**FRs covered:** FR9, FR10, FR11

### Epic 6: Bots fight at melee range
In Vi6's one-sided PvP, a guard bot chases a thief, stays as close as possible, cuts off its retreat, and lands hits within cooldown and reach. Thief bots flee instead of fighting. The epic builds a generic `core` melee controller (with a caller-set standoff distance and positioning policy, driving the walker's moving goal, with melee aim taking priority over the walker's), an integration test against a fleeing scripted bot, and the Vi6 guard-chase and thief-flee brains. Its last story adds the chases to the unattended run, with the soak test still green. A human 1v1 on the dev server is the acceptance gate.
**FRs covered:** FR12

### Epic 7: Bots move like players
Bots sprint, move at their fastest pace and jump gaps, take diagonal steps and drops, and walk straight lines instead of block-centre zigzags. Chasing guards and fleeing thieves move as fast as they can, and stuck bots recover. Path finding then reads real block shapes, crosses sneak-height gaps, starts from ladders, squeezes past thin posts, climbs ladders, vines and scaffolding, takes parkour jumps and swims. The epic is mostly NekotineCore `core` work behind the existing pathfinder port and walker; its last story checks the gains in the unattended run and on the dev server.
**FRs covered:** FR9, FR10, FR11 (amended)

### Epic 8: Bots are ready for real players and future adopters
Bots say in chat when they cannot play or play degraded. 1-3 bots complete a 2v2 in front of real players on the dev server, which closes the SPEC success signal for Vi6. The adopter guide is rewritten against the shipped API, so that a future Nekotine minigame can adopt bots. It starts by measuring which jumps sneaking makes possible.
**FRs covered:** none new; this epic delivers the closing success-signal demo and the adopter-guide requirement.

### Epic 9: The bots' code can be read and reused
The same bots, in code a person can read from top to bottom and other projects can reuse. The tests are made trustworthy first. Then the path carries the geometry of its moves, the walker follows a list of points, and the brains, the controls and the search each lose a layer of guessing or repetition. No bot behaviour changes. It runs between Stories 8.5 and 8.2.
**FRs covered:** none new; no behaviour changes.

### Epic 10: Bots plan for the body they have
Later, on the human's word: the path search takes the body it plans for, so that a half-size thief gets ways of its own.

## Epic 1: Any Nekotine plugin can spawn, drive and remove a bot

A plugin developer uses NekotineCore's API to spawn a real fake player, drive it with client-equivalent controls, and remove it cleanly, without writing any NMS code. The work happens in the NekotineCore repository. Each story ships as a NekotineCore PR to `dev`, plus a Vi6Clean PR that bumps the gitlink.

### Story 1.1: NekotineCore splits into `core` and `bots` modules, and Vi6 shades both

**Implements:** AD-1, AD-2, NFR5, NFR13 (foundation for FR15)

As a Nekotine plugin developer,
I want NekotineCore to be a multi-module build with a Paper-API-only `core` and an NMS `bots` module,
So that a plugin that only uses Core never gets pinned to one Minecraft version, and bot code has a home.

**Acceptance Criteria:**

**Given** the NekotineCore repository
**When** the build is migrated
**Then** it has a `core` module that holds all of today's Core code, uses the Paper API only (no paperweight) and stays unpinned
**And** it has a `bots` module that applies paperweight userdev with the dev bundle Vi6 uses (`26.2.build.65-beta`), depends on `:core`, and holds a placeholder class under `fr.nekotine.core.bot`
**And** `core` has no dependency on `bots` (AD-1)

**Given** `core` and `bots`
**When** they are built
**Then** each produces a plain jar, and neither runs shadow (AD-2)

**Given** Vi6Clean consumes NekotineCore through its one submodule plus `includeBuild("NekotineCore")`
**When** Vi6's `build.gradle.kts` replaces `project(":NekotineCore")` with the new `core` and `bots` coordinates
**Then** Vi6 shades exactly one copy of each module and relocates CommandAPI to `fr.nekotine.core.commandapi` itself, because CommandAPI shading has moved from Core to Vi6
**And** `verifyShadowJarLayout` still passes and still forbids any relocated copy of Core, and the dependency report shows `core` resolved once

**Given** dependency locking
**When** the migration lands
**Then** lockfiles are updated only for what changed (`--update-locks <group>:*`, not a full `--write-locks`), and the lockfile diff is reviewed in the PR
**And** Spotless runs on every NekotineCore module and the build fails on wildcard imports, as it does in Vi6

**Given** the migrated build
**When** bare `gradlew`, then `gradlew build`, then `gradlew integrationTest` run in Vi6Clean
**Then** all three are green, `Vi6SmokeIT`, `Vi6MapIT` and `Vi6ConfigIT` pass, and the jar runs on the dev server unchanged for humans
**And** the Vi6Clean PR commits the NekotineCore gitlink (NFR13)

### Story 1.2: NekotineCore owns paper-junit-server and boots its own test host

**Implements:** AD-1, AD-13, NFR11

As a NekotineCore maintainer,
I want the in-process Paper test harness to live in NekotineCore, with a tiny host plugin booted by it,
So that the bots library can be tested on a real server without depending on Vi6 (AD-1, AD-13).

**Acceptance Criteria:**

**Given** paper-junit-server is a submodule of Vi6Clean today
**When** it moves
**Then** it is a submodule of NekotineCore, Vi6Clean reaches it through NekotineCore (`pluginManagement` `includeBuild` of the nested path), and Vi6Clean keeps no copy or submodule of its own
**And** `gradlew integrationTest` in Vi6Clean is still green
**And** both `AGENTS.md` files (Vi6Clean and NekotineCore) describe the new layout, and the Vi6Clean README says that a clone needs `git submodule update --init --recursive`, because paper-junit-server is now a submodule inside the NekotineCore submodule

**Given** NekotineCore
**When** the `bots-test-host` module is built
**Then** it is a Paper plugin (`paper-plugin.yml`) that shades `core` and `bots` and contains no NMS code of its own
**And** it has its own test-server bundle folder, gitignored except a README that lists what goes in (ProtocolLib, `spawn-protection=0`), on the model of Vi6's `test-bundle/`

**Given** NekotineCore's integration suite
**When** `gradlew integrationTest` runs in NekotineCore
**Then** one in-process Paper server boots with `bots-test-host` and ProtocolLib loaded, and a smoke test asserts the host plugin is enabled

### Story 1.3: A bot joins and leaves as a real player

**Implements:** FR4, FR8 (lifecycle), NFR1, NFR2, NFR3, NFR4, NFR8, NFR12

As a plugin developer,
I want to spawn a bot by name at a location and remove it through the roster,
So that I have a player-shaped stand-in that the server and my plugin treat as a real player.

**Acceptance Criteria:**

**Given** a host plugin resolves the roster through `Ioc.resolve(...)` (the roster is an `IPluginModule` in `bots`)
**When** it spawns a bot named `Bot_Alice` at a location
**Then** the bot joins through `PlayerList.placeNewPlayer` on a fake `Connection` backed by an `EmbeddedChannel`, using the spike's pipeline recipe:
  - the channel is created unregistered, the in-memory pipeline and packet handler are configured, and the channel is registered;
  - before join, `decoder` is replaced with `inbound_config`;
  - `setupOutboundProtocol` is called with the clientbound template.

**And** `PlayerJoinEvent` fires, the bot is in `getOnlinePlayers()`, `isOnline()` is true, `Bukkit.getPlayer(uuid)` resolves to it, and its UUID equals the offline UUID derived from `Bot_Alice`
**And** the API returns a Bukkit `Player` handle, and no public `bots` type exposes an NMS type (AD-3)

**Given** a spawned bot
**When** ProtocolLib is loaded
**Then** ProtocolLib has injected the bot's channel, and a test `PacketAdapter` receives a packet the bot writes inbound, with `event.getPlayer()` matching the bot's UUID

**Given** live bots
**When** the roster is ticked from `TickElapsedEvent`
**Then** each bot resets the listener's awaited position, sends at most one teleport ack per tick (for the latest position id recorded by `send()`, never from inside `send()`), sends a player-loaded ack after join, and calls `flushOutbound()`
**And** `send()` only records state thread-safely, and every `writeInbound` and flush happens on the main thread (AD-9)
**And** a bot left alone for 200 ticks stays connected and is not kicked

**Given** the roster
**When** the host lists bots
**Then** it gets each bot's name, `Player` handle and state

**Given** a spawned bot
**When** the host removes it
**Then** outbound writes are flushed, the connection is closed, `PlayerQuitEvent` fires, the bot leaves the roster, and the log shows no `StacklessClosedChannelException` warning

**Given** NMS and reflective code
**When** the story is reviewed
**Then** it sits only in `fr.nekotine.core.bot.internal`, NMS `BlockPos`/`Vec3` never leave it, and no code or dependency comes from fake-player plugins (NFR4, NFR12)

### Story 1.4: Bots tick in a per-bot event, are ephemeral and fail in isolation

**Implements:** FR16, FR18 (library side), AD-5, AD-10, AD-11, NFR9

As a plugin developer,
I want one main-thread tick event per bot, guaranteed cleanup and isolated failures,
So that my brain logic runs at the right moment, bots never outlive my plugin, and one broken bot never floods the log or stops the others.

**Acceptance Criteria:**

**Given** live bots
**When** a `TickElapsedEvent` fires
**Then** the roster fires one per-bot Bukkit event per live bot, on the main thread, in spawn order, after pending acks are sent and before inputs are applied and physics steps (AD-5)

**Given** a listener spawns or removes a bot during the per-bot tick loop
**When** the loop runs
**Then** the change takes effect only after the loop ends, and no bot is changed while it is being ticked (AD-10)

**Given** a bot leaves through any exit (roster removal, `unload()`, kick, or a server-side disconnect)
**When** it leaves
**Then** it goes through the single exit path: flush, close, normal quit, drop from the roster, then the wipe flags

**Given** a bot spawned with default flags
**When** it is removed and its quit save has completed
**Then** `world/players/data/<uuid>.dat` is deleted, and so are its stats and advancements files

**Given** a bot spawned with "reset state" or "reset statistics" turned off
**When** it is removed
**Then** the matching files are kept

**Given** live bots
**When** the host plugin disables
**Then** the roster's `unload()` removes every bot, and on the next boot no bot exists (nothing restores bots)

**Given** an exception in the library's own per-bot tick work
**When** it is thrown
**Then** it is logged exactly once, as a line that starts with the bot's name followed by the stack trace
**And** the bot's controls go neutral, it stops ticking but stays connected, the roster lists it as failed, and other bots keep ticking (AD-11)
**And** an exception thrown by a host listener of the per-bot event is not caught by the library

**Given** library log lines
**When** they are reviewed
**Then** they carry bot context only, never host game concepts (NFR9)

### Story 1.5: A startup self-test turns bots off loudly when NMS breaks

**Implements:** FR17, AD-3

As a server operator,
I want the bots module to check its NMS accessors when the host enables and to turn itself off if any of them is broken,
So that a Paper update that breaks the internals leaves the game running for humans, with a clear message instead of strange behaviour.

**Acceptance Criteria:**

**Given** a host plugin enables
**When** it resolves the roster eagerly at enable (AD-3), because `ModuleManager` loads modules lazily and only logs constructor errors
**Then** the roster runs a self-test that exercises every NMS or reflective accessor in `bot.internal`, and logs one line saying it passed

**Given** an accessor fails (simulated in a test through an internal fault-injection seam)
**When** the self-test runs
**Then** the module logs a loud error naming the failed accessor and disables itself
**And** every bot API call reports "bots unavailable" instead of throwing an NMS error
**And** the host plugin and the server keep running

### Story 1.6: Bots walk, look, jump, sneak and sprint through real packets

**Implements:** FR8 (movement, aim), NFR1, NFR3

As a plugin developer,
I want movement and aim controls that the server receives exactly as a client's input,
So that my game's `PlayerMoveEvent`, sneak and sprint handlers react to a bot as they would to a human.

**Acceptance Criteria:**

**Given** a bot
**When** the host sets forward/back, strafe, jump, sneak, sprint, a movement heading and a look (yaw/pitch)
**Then** keys, sneak/sprint, heading and look persist until changed, and the heading defaults to the look yaw (AD-4)
**And** changes made inside the per-bot event apply that same tick, and changes made elsewhere apply on the bot's next tick (AD-5)

**Given** sneak or sprint changes
**When** the bot ticks
**Then** a real serverbound player-input packet is written inbound only on change, reaches `handlePlayerInput`, and `PlayerToggleSneakEvent` / `PlayerToggleSprintEvent` fire

**Given** movement keys are held
**When** the bot ticks
**Then** the body computes its next position with the server's own physics along the movement heading, and submits it through `handleMovePlayer` as `Pos`/`PosRot` carrying the current look
**And** `PlayerMoveEvent` fires, and the bot walks onto a block, jumps up a 1-block step and falls down a drop on a flat test structure
**And** there is no `setPosition` or teleport control in the API

**Given** the server refuses a move
**When** `PlayerFailMoveEvent` fires for the bot
**Then** the library logs a diagnosis starting with the bot's name, and a test on a flat, legal walk shows zero refusals

**Given** any input
**When** it is sent
**Then** it is written inbound into the fake connection's channel, a ProtocolLib inbound listener sees it, and no Bukkit event is fabricated and no direct game-mode, slot, sneak or position call is made (NFR1)

### Story 1.7: Bots use their hands, send commands and respawn

**Implements:** FR8 (hands, other), FR15

As a plugin developer,
I want hand, command and respawn controls,
So that a bot can use items, click blocks, attack, run my plugin's player commands and come back after death, all through my normal handlers.

**Acceptance Criteria:**

**Given** a bot with items in its hotbar
**When** the host selects a hotbar slot
**Then** a real carried-item packet reaches `handleSetCarriedItem`, `PlayerItemHeldEvent` fires, and the slot persists until changed

**Given** a bot
**When** the host triggers use item, use item on block + face, left-click/start-break, attack entity, interact entity or swap hands
**Then** each fires once, in the next apply step, as a real packet to its `handleX`
**And** `PlayerInteractEvent` fires with `RIGHT_CLICK_*` or `LEFT_CLICK_*` as expected
**And** a block click on a real block within reach reports that block from `getClickedBlock()`
**And** `EntityDamageByEntityEvent` fires on a target in reach when the bot attacks

**Given** a bot
**When** the host sends a command string
**Then** it travels as a real chat-command packet to `handleChatCommand`, `PlayerCommandPreprocessEvent` fires, and a command the test host registers runs with the bot as its sender

**Given** a dead bot
**When** the host triggers respawn
**Then** the bot respawns through the real respawn packet and sends a player-loaded ack after respawning

**Given** `bots-test-host`, a plugin with no NMS code of its own
**When** its integration test spawns a bot, makes it right-click while holding an item and removes it
**Then** the host's `PlayerInteractEvent` listener sees that item, and the bot is gone afterwards (FR15)
**And** there is no dialog, inventory-click or drop control in the API (deferred per AD-4)

## Epic 2: The operator fills a Vi6 lobby with bots

The operator adds, lists and removes bots on a live Vi6 server. Bots pick their team and ready up through the same commands a player sends, and the lobby advances. Bots stand idle once the round starts. Vi6 bot code lives in `fr.nekotine.vi6clean.bot`.

### Story 2.1: A bot joins the Vi6 lobby like a player

**Implements:** FR4, FR5, AD-3, AD-12

As the operator,
I want Vi6 to run the bots library and admit a bot through its normal join path,
So that bots exist on the Vi6 server without any change to game logic.

**Acceptance Criteria:**

**Given** Vi6Clean depends on and shades `bots`
**When** `Vi6Main` enables
**Then** it resolves the roster eagerly, and the log shows the self-test result (AD-3)
**And** if the self-test fails, Vi6 still enables, humans can play, and bot work reports "bots unavailable"

**Given** a running Vi6 server in the lobby phase
**When** an integration test spawns a bot through the roster
**Then** `Vi6PhaseLobby.onPlayerJoined` adds it to the game, and `Vi6Game.getPlayerList()` contains it
**And** Vi6's join listeners (resource-pack send, the lobby dialog) run without an exception, which confirms the SPEC assumption that join listeners accept a fake player unchanged

**Given** a bot in the game
**When** it is removed through the roster
**Then** `Vi6PhaseGlobal.onPlayerLeft` handles its quit as for a human, and it is no longer in the player list or on the scoreboards

**Given** `test-bundle/`
**When** this story lands
**Then** `test-bundle/README.md` requires `spawn-protection=0`, and the local bundle is updated to match

**Given** all of `src/main/java` outside `fr.nekotine.vi6clean.bot`
**When** the story is reviewed
**Then** no file checks whether a player is a bot (AD-12)

### Story 2.2: The operator adds, lists and removes bots with commands

**Implements:** FR1, FR2, FR3, AD-14, NFR7

As the operator,
I want console and op commands to add N bots with a team intent, list them, and remove one or all,
So that I can fill or clear a lobby without restarting the server.

**Acceptance Criteria:**

**Given** a running Vi6 server
**When** the operator runs the add command with a count N and a team intent (`guard`, `thief` or `any`)
**Then** N bots join with unique names (no clash with online players or existing bots), each carrying its team intent, and no restart happens (FR1, AD-14)

**Given** live bots
**When** the operator runs the list command
**Then** it shows each bot's name, team intent, current Vi6 team and state (live, or failed per AD-11) (FR2)

**Given** live bots
**When** the operator runs remove with a bot name, or with `all`
**Then** the matching bots leave through the roster's single exit path, and the list command no longer shows them (FR3)

**Given** the commands
**When** a non-op player runs them
**Then** they are refused

**Given** an add request that would push the game beyond 6 players (NFR7)
**When** the operator runs it
**Then** it is refused with a message that says why

**Given** the bots module is unavailable
**When** any bot command runs
**Then** it answers "bots unavailable" and changes nothing

### Story 2.3: Bots pick their team and ready up through player commands

**Implements:** FR5, FR6, FR18 (brain side), AD-12, NFR10

As the operator,
I want bots in the lobby to join their intended team and mark themselves ready with the commands a player uses,
So that the lobby advances with no human connected, and the game treats bots exactly like players.

**Acceptance Criteria:**

**Given** a bot spawned with team intent `guard` or `thief`
**When** its Vi6 lobby brain runs in the per-bot tick event
**Then** it sends `/game team guard` or `/game team thief` as a real chat command, followed by `/game ready` (FR6, AD-12)

**Given** a bot spawned with team intent `any`
**When** its brain picks a team
**Then** it reads team sizes through Vi6's public API (`Vi6Game.getGuards()` / `getThiefs()`) and joins the smaller team, or `guard` on a tie

**Given** the intent was handed to the brain at spawn
**When** the bot is added
**Then** nothing but the brain's commands assigns its team, and no code calls `addPlayerInGuards` / `addPlayerInThiefs` for a bot

**Given** 4 bots (intent `any`) and no human
**When** an integration test starts the game
**Then** the teams end up 2v2, every bot is ready, and the phase machine leaves `Vi6PhaseLobby` for `Vi6PhasePreparation` (FR5, FR6)

**Given** a brain throws an exception
**When** its tick listener runs
**Then** the brain catches it, logs one line with the bot's name, its team and the current Vi6 phase, and stops that brain, while the bot stays connected (FR18 brain side, AD-12)

**Given** the same integration test
**When** it runs 3 times in a row
**Then** it gives the same result each time (NFR10)

### Story 2.4: Bots fill a lobby with humans

**Implements:** FR1, FR5, NFR11

As the operator,
I want to add 1-3 bots next to human players and start a 2v2,
So that a round can start when not enough friends are online.

**Acceptance Criteria:**

**Given** the dev server with 1 human in the lobby
**When** the operator adds 3 bots with intent `any`, and the human picks a team and readies up
**Then** the teams balance to 2v2 and the lobby advances to preparation

**Given** the round has started
**When** bots stand idle
**Then** no exception appears in the log, and the operator can remove the bots mid-round, which the game handles as players quitting

**Given** this check needs a real client
**When** it is run
**Then** it runs on the dev server, and its result is recorded in the story's completion notes (NFR11)

## Epic 3: Vi6 tools and phases get regression tests driven by bots

A Vi6 test author sets a game up quickly (teams, phase, short timers, tools), drives scripted bots through the real inputs, and asserts Vi6's behaviour. Tests live in `src/integrationTest/java` and use bots only as a driver (AD-13). One representative tool proves that the tool path works; per-tool tests for the other tools come later, on the user's call.

### Story 3.1: Phase durations can be shortened without changing the game for humans

**Implements:** FR19, AD-13

As a Vi6 test author,
I want a seam that overrides phase durations at runtime,
So that a full round runs in seconds in tests instead of real minutes.

**Acceptance Criteria:**

**Given** phase durations are read from immutable config into field initializers today (`Vi6PhasePreparation.java:112`, `Vi6PhaseInfiltration.java:56`, plus any others found)
**When** the seam is added
**Then** every phase reads its durations through one Vi6 point, which defaults to the configured values, and tests can override it before a phase starts
**And** without an override, durations match `config.yml` exactly, and `Vi6ConfigIT` stays green

**Given** a test overrides the preparation and infiltration lost durations to a few seconds
**When** a game runs through those phases
**Then** each phase ends on the overridden timer

**Given** the seam
**When** the story is reviewed
**Then** it carries no bot concept, and no brain calls it (AD-13)

### Story 3.2: Vi6 test hooks set a game up and reset it between tests

**Implements:** FR19, AD-13, NFR10

As a Vi6 test author,
I want public test hooks to force teams and phase, grant tools, place players, and reset the game,
So that each test starts from a known state, and tests don't leak into each other.

**Acceptance Criteria:**

**Given** the hooks are public Vi6 methods in a test-support class, which settles the spine's "commands vs public methods" deferral for tests
**When** a test calls them
**Then** it can do each of these:
  - put given players on given teams;
  - move the phase machine to a given phase with the state that phase needs (map loaded, thieves given a spawn);
  - give a player a given tool as the registered stack;
  - place a player at a location with Bukkit `teleport`, which the bot acks like a client;
  - force which KoTHs spawn in-map (or inject the random source behind `Vi6PhaseInMap`'s shuffle and probability roll), so that KoTH tests are deterministic.

**And** the hooks depend only on Vi6 and the bot API (AD-13)

**Given** a test has finished, whatever its state
**When** the reset hook runs
**Then** every bot is removed through the roster, the game is back in the lobby with empty teams, the scoreboards have no leftover entries, timer and KoTH overrides are cleared, and no bot player data is left on disk
**And** the reset logic lives in Vi6's main source from the start (the hook only calls it), so that Story 4.4's run command can reuse it unchanged

**Given** two tests that use the hooks
**When** they run in either order
**Then** each passes, and each gives the same result on 3 consecutive runs (NFR10)

**Given** `PhaseMachine.isRunning()` stays false after the first `goTo` (a deferred NekotineCore bug)
**When** the hooks check the phase
**Then** they use `getPhase(...)`, as `Vi6SmokeIT` does

### Story 3.3: Bots drive a representative tool, the Portable Teleporter

**Implements:** FR7, NFR10

As a Vi6 test author,
I want one tool tested end to end with a bot,
So that the whole path (test hooks, bot inputs, tool handler, observable effect) is proven before per-tool tests are written.

**Acceptance Criteria:**

**Given** the Portable Teleporter, chosen because one tool exercises left-click (`HIT_ANY`), sneak, `PlayerMoveEvent` and a server-side teleport that the bot must ack
**When** a test gives a bot the tool as the registered stack (through the hooks) and the bot left-clicks
**Then** a pad is placed, and the tool's charge display drops by one

**Given** a placed pad that the bot aims at
**When** the bot sneaks and left-clicks
**Then** the pad is picked up, and the charge display goes back up

**Given** two placed pads
**When** the bot triggers a teleport between them
**Then** `onPlayerMove` holds the bot in place while it is teleporting, the bot is moved to the target pad, its teleport ack is accepted, and it is not kicked

**Given** a tool that sends Vi6 outbound packets (this tool, or `PantsHandler` / `TrapWireHandler` if it sends none)
**When** a bot is the receiver
**Then** the packets reach the bot's `send()` with no exception, which confirms the SPEC assumption

**Given** the test
**When** it runs 3 times in a row
**Then** it gives the same result each time (NFR10)

### Story 3.4: Bots drive the phase machine, KoTH capture and scoring

**Implements:** FR5, FR19, NFR10

As a Vi6 test author,
I want tests in which bots go through the phases, capture a KoTH and steal an artefact,
So that phase transitions, win conditions and scoring are covered.

**Acceptance Criteria:**

**Given** short timers and 2 bot guards and 2 bot thieves set up through the hooks
**When** the game starts from the lobby with no further hook calls
**Then** it goes through lobby → preparation → in-map → infiltration, ends on the infiltration timer, and returns to the lobby, with the result in the log and no exception

**Given** a KoTH forced to spawn through the hooks, and a bot placed in its zone during in-map
**When** it stays there for the capture time
**Then** the KoTH is captured by its team

**Given** a thief bot that can capture artefacts, placed in an artefact's zone, with no guard inside
**When** it stands there until the capture progress reaches `CAPTURE_AMOUNT_NEEDED` (`Artefact.java`), which is how a human steals
**Then** `ArtefactStealEvent` fires, the scoreboards show the artefact as stolen, and the infiltration lost timer restarts

**Given** a thief bot that steals and then reaches an exit
**When** it leaves the map
**Then** the score records the escape, and the game ends when every thief has left

**Given** every test in this epic
**When** the suite runs 3 times in a row
**Then** each test gives the same result each time (NFR10)

## Epic 4: A full Vi6 game runs with zero humans

One console command starts an unattended run of 4 or 6 bots. The bots clear the lobby, pick their entrances and ready up in preparation through player commands, and then stand idle. The infiltration lost timer brings the round to a recorded result. The run is repeatable from a clean roster, and it becomes the regression baseline for Epics 5 and 6.

### Story 4.1: Players can pick a thief entrance with a command

**Implements:** FR20

As a Vi6 player (human or bot),
I want a command that selects my thief entrance by name during preparation,
So that I can choose an entrance without clicking the minimap ArmorStand.

**Acceptance Criteria:**

**Given** the preparation phase and a player on the thief team
**When** the player runs the spawn-select command with an entrance name from the current map's thief spawns
**Then** their `PreparationPhasePlayerWrapper` selected spawn is set, exactly as clicking that entrance's minimap ArmorStand would set it, and they get the same confirmation message

**Given** the command
**When** a player types its argument
**Then** it suggests the current map's entrance names

**Given** a guard, a phase other than preparation, or an unknown entrance name
**When** the command runs
**Then** it is refused with a message, and nothing changes

**Given** the existing minimap ArmorStand selection
**When** this story lands
**Then** it still works for humans, and the random-spawn fallback still applies when nothing was selected

### Story 4.2: Players can mark themselves ready in preparation with a command

**Implements:** FR20

As a Vi6 player (human or bot),
I want a preparation-ready command that is separate from the lobby's `/game ready`,
So that I can end preparation early without the inventory menu.

**Acceptance Criteria:**

**Given** the preparation phase
**When** a player runs the preparation-ready command
**Then** their `PreparationPhasePlayerWrapper` ready state is set through `setReadyForNextPhase`, the "Prêt" menu toggle shows the same state, and `checkForCompletion()` runs

**Given** every player in the game is ready
**When** the last one runs the command
**Then** preparation completes at once, without waiting for its timer

**Given** `/game ready`
**When** this story lands
**Then** it still affects only the lobby (decided 2026-11-05)

**Given** a phase other than preparation
**When** the preparation-ready command runs
**Then** it is refused with a message

### Story 4.3: Bot brains get through preparation and stay idle in-map

**Implements:** FR20, FR18 (brain side), AD-12, NFR10

As the operator,
I want bot brains that select an entrance and ready up in preparation, then do nothing harmful in-map,
So that a bot-only game reaches the in-map and infiltration phases on its own.

**Acceptance Criteria:**

**Given** a thief bot in preparation
**When** its brain runs in the per-bot tick event
**Then** it reads the entrance names through Vi6's public API, sends the spawn-select command for one of them, and then sends the preparation-ready command (FR20, AD-12)
**And** every random choice a brain makes (here, the entrance) comes from one seedable random source per run, which tests pin, so that brain-driven tests give the same result on 3 consecutive runs (NFR10)

**Given** a guard bot in preparation
**When** its brain runs
**Then** it sends the preparation-ready command

**Given** 2 bot guards and 2 bot thieves with no human
**When** preparation starts
**Then** it completes within a few seconds, and each thief enters through the entrance it selected

**Given** the in-map and infiltration phases
**When** the brains run
**Then** they send no input, and the bots stand where they spawned

**Given** a brain exception in any phase
**When** it is thrown
**Then** the brain logs it once with the bot's name, team and phase, and stops, as in Story 2.3

**Given** the brain code
**When** it is reviewed
**Then** it lives in `fr.nekotine.vi6clean.bot`, uses only the Vi6 public API and bot controls, and never calls the test hooks (AD-12, AD-13)

### Story 4.4: The operator starts an unattended run with one command

**Implements:** FR13, FR14, AD-14

As the operator,
I want one console command that clears any leftover bots, adds 4 or 6 bots and starts the game,
So that I can run a full bot-only game whenever I want, and run it again.

**Acceptance Criteria:**

**Given** a running Vi6 server in the lobby
**When** the operator runs the run command with a count of 4 or 6
**Then** it first resets: leftover bots are removed through the roster, scoreboards hold no leftover entries, and no bot player data is left
**And** it adds the bots with intent `any`, and the game starts through the same path as `/game lobby` (`Vi6Game.start()`) (FR13, AD-14)

**Given** the reset logic
**When** it is implemented
**Then** it lives in Vi6's main source and is shared with the Story 3.2 test reset hook, so there is no second copy

**Given** a game past the lobby, or a count other than 4 or 6
**When** the run command is issued
**Then** it is refused with a message

**Given** a run reaches its result
**When** the game returns to the lobby
**Then** the log shows one summary line from Vi6 (winner, artefacts stolen and escaped, duration), and no exception

**Given** a finished run
**When** the operator issues the run command again
**Then** the second run starts from a clean roster and also reaches a result (FR14)

### Story 4.5: A soak test runs 4-bot and 6-bot games to a result

**Implements:** FR13, FR14, NFR10

As a Vi6 test author,
I want an integration test that plays complete bot-only games on short timers,
So that any regression that stops a round from finishing is caught automatically.

**Acceptance Criteria:**

**Given** short timers from Story 3.1
**When** the soak test runs a 4-bot game and then a 6-bot game in the same server boot, through the run command's code path
**Then** each game goes through lobby → preparation → in-map → infiltration to a result, and the test asserts the summary line and the absence of any logged exception (NFR10)

**Given** the second game in the boot
**When** it starts
**Then** no bot, scoreboard entry or bot player file is left over from the first game (FR14)

**Given** the soak test
**When** it runs 3 times in a row
**Then** it passes each time

### Story 4.6: Unattended runs work on the dev server

**Implements:** FR13, FR14, NFR11

As the operator,
I want to see unattended runs succeed on the real dev server,
So that I know the success signal holds outside the test harness.

**Acceptance Criteria:**

**Given** the dev server restarted with the new jar and no human connected
**When** the operator starts a 4-bot run and then a 6-bot run from the console, with real timers
**Then** each run reaches a recorded result, and the log shows the self-test pass and no exception

**Given** both runs are done
**When** the operator runs a third one
**Then** it starts clean and reaches a result

**Given** these checks need the dev server
**When** they are run
**Then** their results are summarized in a Markdown note under `_bmad-output/`, with no raw log committed (AGENTS.md)

## Epic 5: Bots move around the map on their own

A spawned bot travels between map areas for the whole round and respects the map's entrance and exit rules. The pathfinder, walker and control port are reusable `core` strategies, so mobs can use them later (AD-6, AD-7, AD-8). Vi6 supplies only its rules and brains. The library stories are tested in NekotineCore through `bots-test-host`, and the Vi6 stories in Vi6's suite (AD-13).

### Story 5.1: A control port lets strategies drive a body, with a priority order per control group

**Implements:** AD-5 (amended), AD-8 (foundation for FR9, FR11, FR12)

As a plugin developer,
I want a body-agnostic control port with a bot adapter and a fixed priority between strategies that set the same controls,
So that walkers and fighters drive bots now, and mobs later, without jittering over the same controls.

**Acceptance Criteria:**

**Given** `fr.nekotine.core.navigation` in `core`
**When** the port is defined
**Then** it mirrors AD-4's movement, aim and hands groups, exposes location, velocity, on-ground and look as world-space Bukkit values, and uses Paper API types only
**And** this story fixes the method names, which the spine deferred to the first walker story

**Given** `bots`
**When** it ships the bot adapter
**Then** the adapter maps the port 1:1 onto the bot controls, with no extra behaviour (AD-8)

**Given** a bot, and several writers (brain, walker, melee controller) that set the same control group in one tick
**When** the controls are applied
**Then** a fixed priority order decides which write applies, whatever order the listeners ran in (AD-5, amended)
**And** for aim, the walker's write applies first and the melee controller's write overrides it
**And** a writer that sets nothing in a tick leaves the lower-priority write in place, so a bot looks along its path again as soon as melee stops writing aim
**And** there is no claim, release or ownership error

**Given** the brains from Epics 2-4, which write controls directly
**When** this story lands
**Then** they keep working unchanged, and the Epic 4 soak test is still green

**Given** a strategy
**When** it runs
**Then** it runs only from inside the per-bot tick event, never from its own `TickElapsedEvent` listener (AD-5)

### Story 5.2: A pathfinder port, with an implementation chosen for Vi6

**Implements:** FR10, AD-6, AD-7, NFR8, NFR12

As a plugin developer,
I want a pathfinder interface that returns Paper's `PathResult` and takes my passability rule,
So that I can find paths with game rules applied, and swap the algorithm without changing callers.

**Acceptance Criteria:**

**Given** `core`
**When** the pathfinder port is defined
**Then** `find(from, to, rule)` returns `com.destroystokyo.paper.entity.Pathfinder.PathResult`, and the caller supplies the passability and cost rule for each search (AD-6, AD-7)
**And** a pathfinder may also implement a Nekotine sub-interface with per-point hints

**Given** the candidates (our own A*, a Pathetic adapter, a per-map graph, vanilla through Paper's mob pathfinder)
**When** the story picks one for Vi6
**Then** the choice and the reasons (path quality on a Vi6 map, speed for 6 bots, licence) are recorded in the story's completion notes, and the chosen implementation ships
**And** if Pathetic is shaded, its MIT notice ships with the host jar (NFR12)

**Given** an implementation that searches off the main thread
**When** it searches
**Then** it reads the world only through a snapshot taken on the main thread, calls the caller's rule only on that snapshot, and completes the result on the main thread (AD-7, AD-9)

**Given** a test structure in `bots-test-host`'s world, with walls, a 1-block step, a drop and a door
**When** a path is requested around the walls
**Then** a valid `PathResult` is returned, and a rule that forbids a region makes the path avoid it

### Story 5.3: A vanilla-like walker follows any `PathResult`

**Implements:** FR11, AD-6, AD-8, NFR10

As a plugin developer,
I want a walker strategy that drives a body along a path,
So that my bot (or later a mob) reaches its goal over steps, drops and doors.

**Acceptance Criteria:**

**Given** a body through the control port, and any `PathResult` (including one from a vanilla mob's pathfinder)
**When** the walker follows it
**Then** it writes movement, and aim along the path at walker priority, keeps its own progress cursor, and never modifies the path (AD-6)
**And** it infers each move (step, jump, drop, door) from the point geometry and the world, and uses per-point hints only when they are present

**Given** the test structure from Story 5.2
**When** a bot walks the path
**Then** it reaches the goal, and the walker reports arrival
**And** no `PlayerFailMoveEvent` refusal is logged

**Given** the bot is blocked (the path is obstructed after planning)
**When** it makes no progress for a set time
**Then** the walker reports "stuck", releases the movement controls to neutral, and leaves the decision to the caller

**Given** a goal that moves
**When** the caller updates it
**Then** the walker follows the new goal without a restart, which Epic 6 uses for keep-distance and strafing (AD-8)

**Given** the walker test
**When** it runs 3 times in a row
**Then** it gives the same result each time (NFR10)

### Story 5.4: Vi6 passability rules respect entrances, exits and gates

**Implements:** FR9 (entrance and exit rules), AD-7

As a Vi6 developer,
I want a Vi6 passability rule built from the current map's data,
So that bots find paths that respect the same rules the map enforces on humans.

**Acceptance Criteria:**

**Given** the loaded `Vi6Map` (`getEntrances()` with trigger and blocking boxes, `getExits()`, `getGates()`, `getRoomCaptors()`)
**When** a rule is built for a guard
**Then** it never routes through an exit or an entrance blocking box

**Given** a thief that has not entered yet
**When** a rule is built for it
**Then** it routes only through the thief's selected entrance

**Given** a thief inside the map
**When** a rule is built for it
**Then** it may route to an exit only when the caller asks to leave

**Given** the rule
**When** it is reviewed
**Then** it lives in `fr.nekotine.vi6clean.bot`, reads map data through Vi6's public API, and the pathfinder knows nothing about Vi6 (AD-7)

**Given** a Vi6 integration test on a real map
**When** a guard bot and a thief bot request paths across the map
**Then** each path respects its rule

### Story 5.5: Vi6 bots roam between map areas for the whole round

**Implements:** FR9, FR18 (brain side), AD-12

As the operator,
I want guard and thief bots to walk between map areas on their own,
So that a bot-filled round is watchable.

**Acceptance Criteria:**

**Given** the in-map and infiltration phases
**When** a guard bot's brain runs
**Then** it picks map areas (rooms, artefacts, KoTHs) as goals, using the seedable random source from Story 4.3, walks to each through the walker and the Vi6 rule, and picks a new goal on arrival or when stuck

**Given** a thief bot
**When** infiltration starts
**Then** it walks from its spawn through its selected entrance into the map, and then roams the same way

**Given** a 2v2 bot game on real timers on a Vi6 map
**When** it runs
**Then** every bot keeps travelling between areas until the round ends, and no bot stays stuck for more than a set time without picking a new goal (CAP-4)

**Given** a brain or walker failure
**When** it happens
**Then** the brain logs it once with bot and game context and stops, and the bot stays connected (AD-11, AD-12)

### Story 5.6: The unattended run uses roaming bots

**Implements:** FR9, FR13, NFR10

As the operator,
I want the unattended run to use the roaming brains,
So that bot-only games show real movement and still finish.

**Acceptance Criteria:**

**Given** the run command from Story 4.4
**When** it starts a 4-bot or 6-bot run
**Then** in-map and infiltration use the roaming brains instead of idle ones

**Given** a thief bot that reaches an artefact while roaming
**When** it is next to the artefact
**Then** it stays in the artefact's zone until the capture completes (the way a human steals), and gives up if a guard enters the zone. After stealing, it walks to an exit to leave

**Given** the soak test from Story 4.5
**When** it runs with roaming brains on short timers
**Then** it still passes 3 times in a row, with a result and no exception (NFR10)

**Given** the dev server
**When** the operator runs a 4-bot and then a 6-bot unattended run
**Then** both reach a result with bots visibly roaming, and a summary is recorded in a Markdown note

## Epic 6: Bots fight at melee range

In Vi6, PvP is one-sided: guards are armed, and thieves usually don't fight back. A guard bot picks a thief, aims, stays as close as possible, cuts off its retreat, and lands hits that respect the attack cooldown and reach, without being snapped back by the server. Thief bots flee. The melee controller is a generic, reusable `core` strategy in `fr.nekotine.core.combat`, whose positioning the caller sets. Vi6 supplies who fights whom and how to position. A 1v1 against a human on the dev server is the acceptance gate.

### Story 6.1: A melee controller fights through the control port

**Implements:** FR12, AD-5 (amended), AD-8, NFR10

As a plugin developer,
I want a melee controller strategy that I point at a target and configure with a standoff distance and a positioning policy,
So that my bot (or later a mob) fights at close range in the style my game needs, with no combat code of my own.

**Acceptance Criteria:**

**Given** a body through the control port, and a target entity chosen by the caller
**When** the controller is engaged
**Then** it writes aim at melee priority (overriding the walker's look) and writes hands, aims at the target every tick, and attacks only when the target is within reach and the attack cooldown is ready (AD-5, AD-8)
**And** the port exposes what the controller needs to read cooldown readiness and reach, using Paper API types only

**Given** an engaged controller
**When** it positions the body
**Then** it does so by updating the walker's moving goal (Story 5.3), not by writing movement keys itself (AD-8)
**And** the caller sets a standoff distance (0 means as close as possible) and a positioning policy that turns the target's state into a goal point
**And** the library ships two policies: "close in", which goes straight at the target, and "cut retreat", which places the goal between the target and a retreat point the caller supplies

**Given** the controller is disengaged, or the target dies or leaves
**When** it stops
**Then** it stops writing aim and hands, and the walker's look applies again from the next tick

**Given** a `bots-test-host` integration test with a melee bot ("cut retreat", standoff 0) against a scripted bot that runs toward a fixed retreat point
**When** they run for a set time
**Then** the melee bot gets between the target and the retreat point, and hits land (`EntityDamageByEntityEvent` fires)
**And** consecutive hits are never closer than the cooldown allows, no hit lands beyond reach, and no `PlayerFailMoveEvent` refusal is logged
**And** the test gives the same result on 3 consecutive runs (NFR10)

### Story 6.2: Guard bots chase thieves

**Implements:** FR12, FR18 (brain side), AD-12

As the operator,
I want guard bots to hunt the thieves they meet,
So that bot-filled rounds play out Vi6's one-sided PvP.

**Acceptance Criteria:**

**Given** a guard bot roaming in-map, holding its weapon slot
**When** a thief comes within a set range and line of sight
**Then** its brain engages the melee controller on that thief with standoff 0 and "cut retreat", and the retreat point is always the thief's nearest exit (human decision, 2026-12-01), read through Vi6's public API
**And** any random choice (such as which of two thieves to chase) uses the seedable random source from Story 4.3

**Given** an engaged guard bot
**When** the thief dies, leaves range or line of sight for a set time, or the phase ends
**Then** the brain disengages and returns to roaming (Story 5.5)

**Given** the brains pick targets
**When** they read game state
**Then** they use only Vi6's public API (teams, phase, the player list, map exits and entrances), with no bot branch in game logic (AD-12)

**Given** a brain or controller failure
**When** it happens
**Then** the brain logs it once with bot and game context and stops (AD-12)

**Given** a Vi6 integration test with one guard bot and one thief bot placed near each other in-map
**When** the round runs
**Then** the guard chases the thief and lands hits

The thief side (flee, never attack) was split into Story 6.5 (human decision, 2026-12-01).

### Story 6.3: A guard bot chases a human thief, and a thief bot flees a human guard

**Implements:** FR12, NFR11

As the operator,
I want to play against the bots myself on the dev server,
So that I can confirm the chase feels like playing against a person.

**Acceptance Criteria:**

**Given** the dev server, one human thief and one guard bot in a Vi6 round
**When** they meet in-map
**Then** the bot picks the human as its target, stays as close as possible, cuts off the retreat toward the exit, and lands hits within cooldown and reach, and the log shows no snap-back (CAP-8)

**Given** one human guard and one thief bot
**When** the human approaches
**Then** the bot flees and never attacks

**Given** the checks need a human client
**When** they are run
**Then** the outcome and any tuning changes are recorded in a Markdown note, and this is the acceptance gate for FR12 (NFR11)

### Story 6.4: The unattended run includes chases

**Implements:** FR12, FR13, NFR10

As the operator,
I want unattended runs to use the guard-chase and thief-flee brains,
So that bot-only games show the full game, including PvP.

**Acceptance Criteria:**

**Given** the run command
**When** it starts a 4-bot or 6-bot run
**Then** guard bots roam and chase, and thief bots roam, steal, flee and escape

**Given** the soak test from Story 4.5
**When** it runs with these brains on short timers
**Then** it passes 3 times in a row, with a result and no exception, including rounds in which thieves are caught as Vi6's rules decide (NFR10)

**Given** the dev server
**When** the operator runs a 4-bot and then a 6-bot run
**Then** both reach a result with visible chases, and a summary is recorded in a Markdown note

### Story 6.5: Thief bots flee guards

**Implements:** FR12, FR18 (brain side), AD-12

Split from Story 6.2 (human decision, 2026-12-01): 6.2 ships the guard chase, this story the thief side. It must land before Story 6.3.

As the operator,
I want thief bots to run from the guards they meet,
So that bot-filled rounds play out Vi6's one-sided PvP.

**Acceptance Criteria:**

**Given** a thief bot
**When** a guard comes within a set range and line of sight
**Then** its brain never attacks, and walks away from the guard toward its nearest exit through the walker and the Vi6 rule (`thiefInside(map, canLeaveMap())`), then resumes roaming once no guard has been in range and sight for a set time

**Given** a thief bot already walking out through an exit
**When** a guard comes within range and sight
**Then** it keeps leaving

**Given** the brain reads game state
**When** it looks for guards
**Then** it uses only Vi6's public API, with no bot branch in game logic (AD-12)

**Given** a Vi6 integration test with one guard bot and one thief bot placed near each other in-map, both with the chase brain
**When** the round runs
**Then** the thief flees, the guard chases and lands hits, and the thief never damages the guard

## Epic 7: Bots move like players

Bots still only walk, move in 45° zigzags, and find no path through several block shapes players use. This epic makes them move like players: the walker sprints, moves at its fastest pace, jumps gaps and sneaks; A* takes diagonal step-ups and drops, returns any-angle paths, reads real block shapes, starts from ladders, squeezes past thin posts, climbs ladders, vines and scaffolding, takes parkour jumps and swims. Vi6 chasing guards and fleeing thieves move as fast as they can, and stuck bots recover. It runs after Epics 1-6 and before Epic 8.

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

### Story 7.12: Gap jumps hold up on a server: lower landings, standing starts and turns

**Implements:** FR10, FR11 (amended), NFR1, NFR10

As a plugin developer,
I want the gap jumps of Story 7.4 checked by a bot on a server where they were only checked on a grid, or with a long straight run-up,
So that a path A* offers is one a bot can actually jump.

Runs after Story 7.4 and before Story 7.5. Tests only, unless a case fails (below).

**Acceptance Criteria:**

**Given** gap lanes in `PathFinderIT.gapLane` with a landing 1, 2 and 3 levels below the take-off (gaps of 1 to 3 blocks, within `MAX_DROP`)
**When** a search runs at fastest pace
**Then** the path has one `GAP_JUMP` point, on the lower landing
**And When** a bot walks each lane in `PathWalkerIT`
**Then** it lands on the landing (feet at the landing level, never below it) with no STUCK report and no `PlayerFailMoveEvent` refusal

**Given** a 3-block flat gap and a 2-block gap one level up
**When** a bot at fastest pace starts standing still on the take-off block, and, separately, reaches the take-off through a 90° turn with no straight run-up
**Then** it clears the gap with no fall, STUCK report or `PlayerFailMoveEvent` refusal

**Given** any of these lanes where the bot falls short
**When** the IT shows it
**Then** the story records the case (tick, positions, gap), keeps it as a known failure and stops at an Open Question; a fix (such as A* requiring a run-up, or the walker backing up first) becomes a new story the human decides on, not part of this one

**Given** these tests, and the Vi6 soak test
**When** they run 3 times in a row
**Then** they give the same result each time, and the soak test stays green (NFR10)

**Deferred work closed:** the Story 7.4 entries "Gap jumps onto a lower landing … never by a bot on a server" and, if the run-up tests pass, "A* offers wide gap jumps with no run-up" (otherwise retargeted to the fix story).

### Story 7.13: Path searches at sprint paces stay within the node budget on Solar Industries

**Implements:** FR10, NFR10

As a plugin developer,
I want the node cost of long A* searches at walk, sprint and fastest pace measured on a real map,
So that Story 7.6 can set Vi6 chases to fastest knowing their searches finish within the budget.

Runs after Story 7.12 and before Story 7.6, which depends on it.

**Acceptance Criteria:**

**Given** the SolarIndustries map in a Vi6 integration test and at least 3 long routes (such as a thief entrance to the farthest exit, and a guard spawn to the far side of the map)
**When** each route is searched with Vi6's path rule at walk, sprint and fastest pace
**Then** the test records, per route and pace, whether the goal is reached, the expanded nodes, the path cost, the point count and the gap jumps used, and the numbers are written up in the spec's Implementation Notes

**Given** those numbers
**When** a route at sprint or fastest pace is not reached where walk pace reaches it, or uses more than half of `AStarPathFinder.DEFAULT_NODE_BUDGET`
**Then** the story proposes a fix (heuristic factor, node budget or gap-scan pruning) with its numbers and stops for the human's decision; otherwise it closes with no library change

**Given** the measurement test
**When** it stays in the suite
**Then** it asserts that every route is reached at every pace within the default budget, and asserts no timing

**Given** this test, and the Vi6 soak test
**When** they run 3 times in a row
**Then** they give the same result each time, and the soak test stays green (NFR10)

**Deferred work closed:** the Story 7.4 entry "At SPRINT/FASTEST the heuristic factor (0.674) is below most moves' cost" (or retargeted to the fix story the human chooses).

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

Depends on Story 7.13 (searches at fastest pace stay within the node budget).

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

**Given** a rise in the floor (a slab, a stair, a full block) and the body's step height (its `STEP_HEIGHT` attribute, which Vi6 raises to 1.1 in the map phase)
**When** A* costs the move and the walker takes it
**Then** a rise within the step height is costed and taken as a walk with no jump pressed, and only a higher rise is a jumped step; the walker reads the step height through the control port, and the search gets it from the walker
**And** a rise walked up does not stop a sprint-jump stretch, so a bot sprint-jumping along a line keeps going across it

**Given** a test structure in `bots-test-host` with an end rod and a chain in a corridor, a trapdoor floor and a slab floor
**When** a bot walks each path
**Then** it goes around the thin blocks and across the floors, and arrives with no STUCK report and no `PlayerFailMoveEvent` refusal
**And** with a step height of 1.1, it walks up a full-block step with no jump, and with the vanilla 0.6 it jumps it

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

### Story 7.18: Bots walk past thin posts off the block centre

**Implements:** FR10, FR11 (amended), FR9, NFR10

As a Vi6 player,
I want bots to squeeze past a thin post the way players do, with part of the body over the side,
So that routes such as the ledge to Camion are open to them without a jump.

**Acceptance Criteria:**

**Given** a wall, fence or other thin post standing on a 1-wide ledge or in a 1-wide corridor, such as the Camion ledge on the Solar Industries map (the dimension is `vi6clean:solar_industries` on the dev server only; the integration server names it differently, so tests find it through the map, not that name): a row of top slabs at y 13, z 142, from x 103 to 118 (the body stands at y 14), with the building face at z 141 and a drop at z 143, carrying 2-high andesite wall columns at x 109, 111 and 118 (y 14 and 15), each joined to the building face by a low arm to the north (checked on the dev server 2026-12-13)
**When** A* reads the block
**Then** it uses the post's real collision footprint, arms included, instead of blocking the whole cell; a body still never stands on top of a wall or fence

**Given** a route along that ledge or corridor
**When** A* searches it
**Then** the path passes the post on a side where the body's box clears the post and still overlaps the floor it stands on, with the feet and head blocks beside it free (on the Camion ledge, only the drop side: the body's centre between z 143.05 and 143.3), and a post with no such side still blocks; the point stays a block position, and the offset is derived from the post's shape where it is needed, as the standing height on a slab is derived from the slab's shape

**Given** a path that passes a post
**When** the walker follows it
**Then** it reads the post's shape, steers the body's centre into the gap before reaching the post, stays in it past posts close together (x 109 and 111 on the Camion ledge), passes without touching a post or falling off the ledge, and returns to the block centre after the last, with real inputs only

**Given** a test structure in `bots-test-host`: a 1-wide ledge over a drop along a wall, with wall posts (lone, and joined to the wall by an arm) and fence posts on it, two of them one block apart
**When** a bot walks it at the walking and the fastest pace
**Then** it arrives with no STUCK report, no `PlayerFailMoveEvent` refusal and no fall, on 3 consecutive runs (NFR10)

**Given** a bot on the Camion ledge at 105 14 142 on the Solar Industries map (the integration server's copy)
**When** it walks to the Camion exit spot
**Then** it passes every wall column and reaches the spot; Story 7.14's climb up the vines then completes the route to Camion

### Story 7.14: Bots climb ladders and vines

**Implements:** FR10, FR11 (amended), FR9, NFR10

As a Vi6 player,
I want thief bots to climb ladders and vines like players,
So that exits only a climb reaches, such as Camion, are open to them.

**Acceptance Criteria:**

**Given** a route whose best path goes up or down a ladder or vine column
**When** A* searches it
**Then** the path climbs the column: each point on it carries a climb hint, it is costed at climbing speed, the column is entered from a block next to it and left onto a floor at either end, and a column the body cannot get onto (its leaf against the approach) is not used

**Given** a goal inside a ladder or vine cell, such as a ladder at the end of a 1-wide corridor
**When** A* searches it
**Then** the goal is reached, closing the Story 7.8 edge-cell goal entry

**Given** a path with climb hints
**When** the walker follows it
**Then** it presses into the leaf to climb up, releases its keys to go down, steps off onto the floor at the end of the column, and takes no fall damage, with real inputs only

**Given** test structures in `bots-test-host` with ladder and vine columns climbed up and down
**When** a bot walks the paths
**Then** it arrives with no STUCK report and no `PlayerFailMoveEvent` refusal, on 3 consecutive runs (NFR10)

**Given** a thief bot leaving the Vi6 test map
**When** its exit is Camion, or it starts a search pressed into Camion's vines
**Then** it climbs the vines, walks the ledge past the wall columns (Story 7.18) and leaves through Camion, and `Vi6StealIT` counts Camion as a reachable exit

**Deferred work closed:** the climbing half of the Story 7.10 climbing and parkour entry (parkour for Jardin and Secretariat is Story 7.16), the Story 7.8 edge-cell goal entry, and the Story 7.10 entry on no Vi6 test starting a thief mid-vine.

### Story 7.15: Bots climb scaffolding

**Implements:** FR10, FR11 (amended), NFR10

As a plugin developer,
I want bots to go up and down scaffolding like players,
So that scaffolding towers are not walls or traps for them.

**Acceptance Criteria:**

**Given** a route through a scaffolding column
**When** A* searches it
**Then** the path climbs up or down the column with climb hints, and the scaffolding's top is a floor a bot stands and walks on

**Given** a path with scaffolding climb hints
**When** the walker follows it
**Then** it holds jump to go up and sneak to go down, steps off at the end of the column, and takes no fall damage, with real inputs only

**Given** the other `Tag.CLIMBABLE` blocks (glow lichen if tagged, weeping, twisting and cave vines)
**When** a body with no input is in one
**Then** whether it slides is checked on a server, and A*'s settle and the walker's descent treat each block accordingly

**Given** test structures in `bots-test-host` with scaffolding climbed up and down, and a walk that starts inside scaffolding
**When** a bot walks the paths
**Then** it arrives with no STUCK report and no `PlayerFailMoveEvent` refusal, on 3 consecutive runs (NFR10)

**Deferred work closed:** the Story 7.10 entry on scaffolding, glow lichen and the other `Tag.CLIMBABLE` blocks.

### Story 7.16: Bots take parkour jumps

**Implements:** FR10, FR11 (amended), FR9, NFR10

As a Vi6 player,
I want bots to make the jumps players make to reach a spot,
So that exits and hiding places behind a jump are open to them.

**Acceptance Criteria:**

**Given** jumps beyond Story 7.4's straight gaps: diagonal gaps, neo jumps around a wall edge, jumps off a ladder or vine, and jumps under a head-hitter
**When** A* searches a route that needs one
**Then** the path takes it only at the paces that clear it, and hints it as a parkour jump

**Given** a path with a parkour jump
**When** the walker follows it at that pace
**Then** it lines up, takes off and lands on the target block, and refuses the jump (STUCK on the take-off) when the body cannot clear it, as for Story 7.4's gaps

**Given** test structures in `bots-test-host` for each jump kind
**When** a bot walks the paths at the fastest pace
**Then** it arrives with no STUCK report and no `PlayerFailMoveEvent` refusal, on 3 consecutive runs (NFR10)

**Given** a thief bot leaving the Vi6 test map
**When** its exit is Jardin (a hop across the pond past open trapdoor leaves) or Secretariat (onto the mycelium past open trapdoor leaves)
**Then** it reaches the exit and leaves, and `Vi6StealIT` counts both as reachable exits

**Deferred work closed:** the parkour half of the Story 7.10 climbing and parkour entry.

### Story 7.17: Bots swim

**Implements:** FR10, FR11 (amended), FR9, NFR10

As a Vi6 player,
I want a bot that falls into water to swim out, and bots to cross water when it is the way,
So that no bot is stuck for good in a pond.

**Acceptance Criteria:**

**Given** a route across or out of water (a pond, a channel, a pool with a 1-block bank)
**When** A* searches it, or a search starts in water
**Then** the path swims through water cells, costed at swimming speed, and climbs out onto the bank; lava and other liquids still block

**Given** a path through water
**When** the walker follows it
**Then** it keeps the body's head above water, swims to each point, jumps out onto the bank, and never drowns, with real inputs only

**Given** test structures in `bots-test-host` with a pool crossed and a body dropped into a pool
**When** a bot walks the paths
**Then** it arrives with no STUCK report and no `PlayerFailMoveEvent` refusal, on 3 consecutive runs (NFR10)

**Given** a thief bot that falls into the Jardin pond (187 8 102, under the trapdoor layer at y 9)
**When** it searches again
**Then** it swims out and leaves the map

**Split 2026-12-20:** the pace-up rule is Story 7.21; the Hangar spawn and the per-spawn entrance IT are Story 7.22.

**Deferred work closed:** the Story 7.2 Jardin pond entry.

### Story 7.24: Bots are only offered jumps they can make, and stop repeating one they miss

**Implements:** FR10, FR11 (amended), NFR10

As a Vi6 player,
I want a bot that cannot make a jump to go another way or give up,
So that it does not fall and climb back for the rest of the round.

**Acceptance Criteria:**

**Given** a bot at 130 9 159 on Solar Industries and the goal 130 15 151, whose path at fastest pace ends with a hop from 129 15 148, where the body stands at y 14.5 past a ladder top
**When** it walks there at fastest pace
**Then** it lands the hop and arrives, or the search no longer offers that hop

**Given** the same course built in `bots-test-host` (a ladder, a take-off half a block below the landing with no run-up, a hop 3 blocks long and 1 aside)
**When** a bot walks it
**Then** it arrives, or the search offers no such hop, on 3 consecutive runs (NFR10)

**Given** a walk to a goal whose body misses the same move and searches again from below
**When** it has missed that move 3 times
**Then** the walker reports STUCK, so its caller picks another goal; a stray caused by a push, a teleport or a single miss is still answered by a new search (Story 7.17)

**Given** the hops and climb exits of Stories 7.4, 7.14, 7.16 and 7.23
**When** their tests run
**Then** they stay green

**First task:** measure the hop, to record whether the search misjudges its rise, its run-up or its take-off after a climb.

**Origin:** human decision 2026-12-22, during Story 7.21 (see `sprint-change-proposal-2026-12-22.md`).

### Story 7.21: A roaming thief paces up when walking finds no way

**Implements:** FR9, FR10, NFR10

As a Vi6 player,
I want a thief bot that cannot reach its goal at walking pace to try a faster pace,
So that a gap only a sprint jump clears does not stop it for good.

**Acceptance Criteria:**

**Given** a thief bot roaming at walking pace whose search finds no way to its goal (no path, or a partial one)
**When** a faster pace would reach it (a gap only a sprint jump clears)
**Then** it searches again at fastest pace, walks that leg at fastest pace, and goes back to walking pace once there; it does not pace up for a goal no pace reaches, and a thief out of stamina falls back as Story 7.3 requires (human decision 2026-12-13)

**Given** a thief bot roaming at walking pace whose goal is reached at walking pace
**When** it searches
**Then** it never paces up, and its pace and stamina use are unchanged

**Depends on:** Story 7.24 (no endless retry of a jump the walker cannot make).

**Split from Story 7.17 (2026-12-20).**

### Story 7.19: Bots take deeper drops where fall damage is off

**Implements:** FR10, FR11 (amended), NFR10

As a Vi6 player,
I want bots to jump down from heights the way players do when falls cost nothing,
So that a bot does not walk the long way round a drop a player would just take.

**Acceptance Criteria:**

**Given** a world whose `FALL_DAMAGE` game rule is off (Vi6 turns it off in the map phase)
**When** A* searches a route with a drop deeper than today's `MAX_DROP` (3, the safe-fall height)
**Then** the path takes the drop when it is faster, up to a bound the search reads from the world when it takes its snapshot; with fall damage on, the limit stays 3

**Given** a path with a deep drop
**When** the walker follows it
**Then** it steps off, lands and carries on with no STUCK report and no `PlayerFailMoveEvent` refusal, with real inputs only

**Given** long searches at sprint and fastest pace on Solar Industries
**When** deeper drops are allowed
**Then** they stay within `AStarPathFinder.DEFAULT_NODE_BUDGET` (Story 7.13)

**Given** test structures in `bots-test-host` with deep drops, with fall damage on and off
**When** a bot walks the paths
**Then** it arrives, on 3 consecutive runs (NFR10)

**Given** a thief bot on the Prototype spawn of Solar Industries (162.5 16 167.5), whose only ways in are roof hatches with a fall of 5 to 6 blocks
**When** infiltration starts
**Then** it drops through a hatch, is inside, lands unhurt and walks on to its goal with no STUCK report and no `PlayerFailMoveEvent` refusal, on 3 consecutive runs (NFR10)

**Given** a fall of 4 blocks or more
**When** the search prices it
**Then** its ticks are measured on a server, as the drops of 1 to 3 are

**Given** a jump over a gap
**When** its landing is lower than its take-off
**Then** it still lands at most 3 lower: only walked drops get deeper in this story

**Needed by:** Story 7.22 (the Prototype spawn), see `sprint-change-proposal-2026-12-22-deeper-drops.md`.

**Origin:** human decision 2026-12-14, during Story 7.15 (players drop off any block when it is faster; fall damage is off in Vi6).

### Story 7.22: Every Solar Industries thief spawn reaches its entrance

**Implements:** FR9, FR10, NFR10

As a Vi6 player,
I want a thief bot to get into the map whichever entrance it picks,
So that no thief stays on its spawn for a whole infiltration.

**Acceptance Criteria:**

**Given** a thief bot that picked the Hangar entrance on Solar Industries, whose spawn (107.5 9 96.5) is a lone slab in a pool, 2 water blocks (z 97-98) from the floor at 107 9 99
**When** infiltration starts
**Then** it gets off the slab, by swimming or by a sprint gap jump, walks through the Hangar trigger box and is inside (on 2026-12-12 both thief bots stayed on the slab for the whole infiltration, see `deferred-work.md`)

**Given** every thief spawn of Solar Industries
**When** a Vi6 IT searches from the spawn to its entrance trigger box, with the entering thief's rule at the pace it would use (walking, then fastest)
**Then** every entrance is reachable, so a thief bot gets in whichever entrance it picks (today the roaming IT spawns every thief at one entrance, and the others teleport thieves into the trigger box)

**Given** a thief on the Prototype spawn, for which the FabLab hatch is nearer than its own
**When** it gets in by either hatch
**Then** it counts as in; from every other spawn, the thief gets in by the entrance of its spawn

**Depends on:** Story 7.17 (swimming), Story 7.21 (pace-up) and Story 7.19 (deeper drops, for the Prototype spawn).

**Deferred work closed:** the Hangar spawn entry (2026-12-13).

**Split from Story 7.17 (2026-12-20).**

### Story 7.26: Every route on Solar Industries is tried before the epic closes

**Implements:** FR9, FR10, NFR10, NFR11

As the operator,
I want every route bots can pick on the map tried at once,
So that the remaining failures are known together, not found one by one in other stories.

**Acceptance Criteria:**

**Given** the roam areas, exits and thief spawns read from the loaded map, never a hard-coded list
**When** the sweep searches every pair a brain can ask for (area to area, area to exit, spawn to area), under that brain's path rule and at `WALK` and `FASTEST`
**Then** a report lists each pair not reached, and every distinct special move the found paths use (gap, parkour, drop, climb, swim, sneak, post): its kind, take-off, landing and pace

**Given** that list of moves
**When** a bot with the real walker walks a set of found routes that covers each move at least once
**Then** the report gives, per move, arrived, STUCK, refused move or fall, with the route and position, and names any move left unwalked

**Given** the dev server with the current jar
**When** a 4-bot and a 6-bot unattended run are played, and the Hangar crate (154 9 111) and end rod (106 10 175) spots are checked
**Then** what the bots did, and where any got stuck, is summarized in `dev-server-check-7-26.md`

**Given** both reports
**When** they are complete
**Then** failures are grouped by cause and the human triages them once: fixed with Story 7.25, fixed in at most one more story, or deferred in `deferred-work.md`; the triage also says whether the Secretariat exit needs a trapdoor closed (the former Story 7.20)

**Given** the sweep stays in the integration suite
**When** it runs
**Then** it fails on a failure that is not in its list of known ones, and on a known one that now passes, with the same result 3 runs in a row (NFR10); if it makes the suite much longer, the full sweep runs on request and a fixed sample stays in the suite

**Non-goals:** fixing what it finds; other maps.

**Origin:** human decision 2026-12-23 (see `sprint-change-proposal-2026-12-23.md`).

### Story 7.28: A bot's clicks keep working

**Implements:** FR7, FR8 (hands), NFR1, NFR10

As the operator,
I want a bot to use its hands as long as it is connected,
So that it still opens doors in the tenth game of a run.

**Acceptance Criteria:**

**Given** a bot in `bots-test-host`
**When** it uses a block 20 times, then an item 20 times, on one connection, at a pace Paper's limiter allows a player
**Then** the server hears all 40; on 2026-12-23 it heard 9 clicks of 15

**Given** a bot that clicks faster than the limiter allows a player
**When** the server drops some clicks
**Then** the bot is limited as a player is, and its next click after a pause is heard

**Given** the fix
**When** `Vi6RouteSweepIT` runs in full without its reset of the limiter
**Then** its list of known failures is unchanged, 3 runs in a row (NFR10)

**Non-goals:** turning Paper's limiter off; any other control.

**Runs first** of the remaining stories.

**Origin:** cause A of `route-sweep-7-26.md`; split from 7.28 on 2026-12-23.

### Story 7.29: The search offers only what a body can do, and all of it

**Implements:** FR9, FR10, NFR10

As a Vi6 player,
I want bots to be sent only along ways a body fits,
So that they reach the goals they set off for, and leave by every exit they can.

**Acceptance Criteria:**

**Given** a carpet at head height over a block that is no floor: bars, tripwire, scaffolding (cause C)
**When** A* searches
**Then** it passes no body under it, and a bot reaches `104 10 186` or the search says it cannot

**Given** a take-off on a bottom slab, as `103 12 192 -> 103 13 195` on the way to the Couloir exit (cause E)
**When** A* judges the rise
**Then** it counts it from the slab's real top, and offers only a hop the body clears

**Given** open trapdoor panels in the body's way: on a cell it would walk into, as `186 10 172 -> 185 10 172`, or beside a hop, as `116 10 178 <-> 116 10 180` (cause F)
**When** A* searches
**Then** it offers neither, and a thief at `189 10 172` finds another way out, or the search says there is none

**Given** a cell a body can walk into and whose open trapdoor's top it can also step up onto, as `196 9 146 -> 197 10 146` (cause G)
**When** A* searches
**Then** it offers both, and a leaving thief paced up reaches the Secretariat exit from an area and leaves

**Given** the searches of `Vi6NodeBudgetIT`
**When** they run after the change
**Then** they stay within its threshold

**Given** the fixes
**When** `Vi6RouteSweepIT` runs in full
**Then** the lines of these causes are gone from its known failures, any new line is explained, and the result is the same 3 runs in a row (NFR10)

**Non-goals:** the walker; what the triage deferred; closing a trapdoor.

**Runs after** Story 7.28 and before Story 7.25.

**Origin:** causes C, E, F and G of `route-sweep-7-26.md`; split from 7.28 on 2026-12-23.

### Story 7.25: Bots land sprint jumps on one-block landings

**Implements:** FR10, FR11 (amended), NFR10

As a Vi6 player,
I want a sprinting bot to stop on a landing one block long, as a player does,
So that a chased or chasing bot does not slide off it and get stuck below.

**Acceptance Criteria:**

**Given** a bot walking at fastest pace from the Camion spawn of Solar Industries to the area 126 16 105, whose path hops from 121 14 105 onto the slab under 123 15 105, with air behind it
**When** it lands
**Then** it stays on the slab and arrives, at every approach stride tried (8 or more), on 3 consecutive runs (NFR10); on 2026-12-23 it slid off and ended STUCK at 124 10 106 in 8 walks of 8

**Given** courses in `bots-test-host` with a landing one block long and air behind it, after gaps of 1 and 2, level, one up and one down, and a stepping stone in the middle of two gaps
**When** a bot hops them at sprint and fastest pace
**Then** it lands and goes on, or the search offers no such hop

**Given** a hop whose landing goes on
**When** a bot flies it at any pace
**Then** it flies it as today: no speed is lost where nothing asks for it

**Given** the unit tests that pin the forward key through the whole flight (8 fail with a brake on every such landing)
**When** the brake is decided
**Then** each is kept, or changed with its reason recorded

**Depends on:** Story 7.26. Its triage (2026-12-23) added no failure here: the sweep found this cause on this one hop only (`route-sweep-7-26.md`, cause B).

**Runs after** Story 7.29, which settles the hops the search offers.

**First task:** measure one-block landings of straight and diagonal hops at each pace, from a flat run-up and from a step down onto the take-off (where the press may come a tick later since Story 7.22), before choosing between a brake in the air, a search that refuses the hop, or both. A throwaway brake, the one plates have, made the Camion walk arrive 16 times of 16.

**Origin:** human decision 2026-12-23, during Story 7.22 (the Camion overshoot, confirmed by measurement).

### Story 7.30: Bots make the hops they come to in a turn

**Implements:** FR11 (amended), NFR10

As a Vi6 player,
I want a bot that turns into a hop to take it as well as one that runs straight at it,
So that it does not drop short of goals the search promised.

**Acceptance Criteria:**

**Given** the hops `109 11 188 -> 111 12 188` and `192 10 117 -> 194 11 117` at `WALK`, entered from a turn
**When** a bot walks them from each side a found route comes from
**Then** it lands and goes on, or the search offers no such hop; a thief whose goal walking then does not reach paces up (Story 7.21)

**Given** courses in `bots-test-host` with a hop at the limit of its reach just after a turn of 45 and 90 degrees, at each pace
**When** a bot walks them
**Then** it lands on 3 consecutive runs (NFR10), or the search offers no such hop

**Given** a hop taken straight
**When** a bot flies it
**Then** it flies it as today

**Given** the fix
**When** `Vi6RouteSweepIT` runs in full
**Then** the lines of this cause are gone from its known failures, any new line is explained, and the result is the same 3 runs in a row (NFR10)

**First task:** measure the speed at the leap after a turn, at each pace, before choosing between a longer line-up and a search that charges the turn.

**Runs after** Story 7.25 and before Story 7.27: both change `PathWalker`.

**Origin:** cause D of `route-sweep-7-26.md`, the weakness of the 7.16 review's row W7; split from 7.28 on 2026-12-23.

### Story 7.27: The walker reads from top to bottom

**Implements:** FR11 (no behaviour change)

As a maintainer,
I want to follow each of the walker's moves in one place,
So that a fix to one move does not need the whole class in mind.

**Acceptance Criteria:**

**Given** `PathWalker` and the code style in `AGENTS.md`
**When** it is reorganised
**Then** `tick` chooses the move, each kind of move is one method that reads top to bottom, single-use helpers that don't meet the style rule are inlined, and comments that repeat the code are gone; measured values and the reasons behind surprising choices keep theirs

**Given** the unit and integration suites
**When** they run after the change
**Then** they are green with no expectation changed, in one run on the final code (human decision 2026-12-23)

**Given** the routes Story 7.26 walks
**When** they are walked before and after the change
**Then** the bot's keys and positions are the same tick for tick from the moment each path is adopted, or each difference is explained

**Non-goals:** any fix or new move; new classes or interfaces for the moves; `AStarSearch`.

**Runs after** Stories 7.25, 7.28, 7.29 and 7.30, so that no fix is written against moving code.

**Origin:** human decision 2026-12-23 (see `sprint-change-proposal-2026-12-23.md`).

### Story 7.23: Bots cross the Jardin's west hedge over trapdoor leaf tops

**Implements:** FR10, FR11 (amended), NFR10

As a Vi6 player,
I want a thief bot leaving the Jardin westward to cross the hedge the way a player does,
So that a thief in the Jardin reaches any exit, not just the one past the pond.

**Acceptance Criteria:**

**Given** a thief bot on the Jardin's west side (from 187 9 104, after climbing out of the pond) whose path crosses the hedge over the open trapdoor leaf tops (187,10,103 → 186,11,103 on the moss carpet → 185,11,102 on the top of the open trapdoor at 185 10 102 → 184,9,102)
**When** the walker follows it at walking and at fastest pace
**Then** it steps or hops from the carpet onto the leaf top and down to 184 9 102 with no STUCK report and no `PlayerFailMoveEvent` refusal, or the search no longer offers a crossing the walker cannot take

**Given** the same course built in `bots-test-host` (carpet on leaves, an open trapdoor leaf top a block lower and offset, a drop beyond)
**When** a bot walks it
**Then** it arrives on 3 consecutive runs (NFR10)

**Given** `Vi6SwimIT` (Story 7.17's finish line)
**When** it runs after this story
**Then** the thief that climbed out of the pond leaves through the exit of its first path

**First task:** reproduce the stall on NekotineCore `bot` without Story 7.17, to record whether it is a Story 7.16 gap or a Story 7.17 regression.

**Origin:** human decision 2026-12-21, during Story 7.17 (the Vi6SwimIT probe at NekotineCore 8c09f21; see `sprint-change-proposal-2026-12-21.md`).

### Story 7.11: The unattended run shows the movement gains

**Implements:** FR9, FR13, NFR10, NFR11

As the operator,
I want to see that bots move better in a real run,
So that Epic 8's 2v2 with real players starts from bots that sprint, reach the exits and do not get stuck.

**Acceptance Criteria:**

**Given** a guard bot with no target (roaming, or back to roaming after a fight or a search)
**When** it walks
**Then** its walker and its path searches run at fastest pace by default, as when it chases; today `ChaseBrain` sets fastest only while fighting or searching and goes back to walking pace (human decision 2026-12-13)

**Given** the soak test with 4-bot and 6-bot games
**When** it runs with the Epic 7 movement
**Then** every game reaches a result with no exception in the log (NFR10)

**Given** the dev server with the new jar
**When** the operator runs unattended games and re-runs the Hangar crate (154 9 111) and end rod (106 10 175) spots on solar_industries
**Then** thief bots leave soon after a capture, chasing guards and fleeing thieves move at fastest pace, guards still land hits, no bot stays stuck at either spot, and the outcome is summarized in `dev-server-check-7-11.md` (NFR11)

**Given** the Story 6.3 Hangar crate entry
**When** this story completes
**Then** it is closed if the spot is fixed, or retargeted with the new evidence

**Given** the failures Story 7.26 left deferred
**When** the operator's runs are over
**Then** `dev-server-check-7-11.md` compares them with `dev-server-check-7-26.md` and says whether any deferred failure showed up

**Given** every integration suite in both repositories, the full route sweep and `ParkourReachIT`
**When** they run 3 times in a row on the final code of the epic
**Then** every run is green and the sweep's reports are identical (NFR10); single stories run them once since 2026-12-23 (human decision)

### Non-goals of Epic 7

- Keeping a bot's velocity across a relative teleport (Story 6.1 entry; low priority, stays deferred).
- Thief pace and stamina management: when a thief bot spends or saves stamina, and how fast it roams outside a chase. Exception (2026-12-13): a roaming thief paces up when walking finds no way (Story 7.21).
- Switching a guard to another thief while it searches (brain logic, not movement; stays deferred).
- NekotineCore `ClientTrackModule` fixes (parked until the bots work is done).
- Closing a trapdoor to stand on it (was Story 7.20, moved out 2026-12-23; see `deferred-work.md`).

## Epic 8: Bots are ready for real players and future adopters

The closing epic. Bots tell players in chat when they cannot play, or play degraded. Bots fill a real 2v2 next to friends, which closes the SPEC success signal for Vi6. The adopter guide is rewritten against the shipped API, so that a future Nekotine minigame can adopt bots. It runs after Epics 1-7 are done.

### Story 8.4: Which jumps sneaking makes possible

**Implements:** FR10, FR11 (amended), NFR10

Runs first in Epic 8 (human decision 2026-12-24).

As a Vi6 player,
I want to know which jumps a sneaking body makes that a standing one does not,
So that bots learn the ones that matter, and are not sent to jumps they cannot make.

**Acceptance Criteria:**

**Given** a body that sneaks in the air, 1.5 blocks high instead of 1.8
**When** straight and diagonal hops are measured on a server (level, half a block and one block up and down, landings with 1.5 to 2.5 blocks of room, sneak pressed before the leap or in the air)
**Then** a table says which hops only a sneaking body lands, which it lands more often, and what sneaking costs in speed and reach

**Given** the jumps the search refuses or bots miss on Solar Industries for want of headroom
**When** they are listed from the route sweep and checked against that table
**Then** the note says which of them sneaking opens, and which goals or exits that would add

**Given** those results
**When** they are written up
**Then** the human decides whether bots learn to sneak in the air, in this story or a later one, or not at all

**Given** a hop from a slab onto a floor half a block higher whose ceiling is over the landing only, as `100 18 154 -> 102 18 154` was
**When** A* judges it
**Then** it compares the floors' real heights, not the cells' levels, and offers the hop only to a body that lands it; the test course is built in `bots-test-host`, since the place is closed on the map

**Given** a straight line of the walker beside a carpet over tripwire
**When** the walker checks it
**Then** it reads carpets, landing tops, the press point and the sprint-jump's room as the search does, and does not pass under the carpet (Epic 7 retrospective, F2)

**Runs after** `epic-7-retro-item-18` (a failed assertion in `onMain` fails its test).

**Decision (human, 2026-12-24):** bots do not learn to sneak in the air for now. It opens no goal or exit on Solar Industries (`sneaking-jumps-8-4.md`). To look at again with a new map, or when the human asks.

**Origin:** human observation 2026-12-24. At `100 18 154` on Solar Industries the operator made the leap every time by sneaking, and could not reproduce it standing. A standing body needs its feet between 18.0 and 18.2 at the landing's edge, under a barrier at `102 20 154`, and no tick of the jump is there. The gap itself was a mistake in the map and was closed the same day.

### Story 8.3: Bots say in chat when they cannot play, or play degraded

**Implements:** FR9, FR18 (brain side), AD-11, AD-12, NFR10

Runs after `epic-7-retro-item-19` and before Story 8.1, so the real players of that round hear from a bot that is stuck or degraded.

As a Vi6 player,
I want a bot to tell me in chat when it cannot play, or plays worse than it should,
So that I know when a bot is not in an optimal environment, instead of wondering why it stands still.

**Acceptance Criteria:**

**Given** a bot blocked for good, so that it cannot play the round: a thief with no way from its spawn into the map (the Hangar spawn on 2026-12-12, see `deferred-work.md`), or a bot whose brain stopped after an error (FR18)
**When** the block is detected
**Then** the bot posts a chat message, as a player does, saying that it cannot play and why in general terms, and the server log gets a matching line with bot and game context (AD-11)

**Given** a bot that keeps playing but degraded: for example a thief that finds some exits or entrances unreachable and falls back to others
**When** the degradation is detected
**Then** the bot posts a chat message saying that it plays degraded, in general terms that reveal no game-critical information: no exit, entrance, artefact, room or position by name or coordinates (for example "some exits are unreachable for me, I may play worse"), and the log line, which players do not see, carries the details

**Given** a failure the bot recovers from by itself: a failed search that a retry or a new goal fixes, a STUCK walk followed by a new goal
**When** it happens
**Then** the bot says nothing in chat; only a failure that persists past a set threshold counts as blocked or degraded

**Given** the messages
**When** they are posted
**Then** there is no cap per problem or per round (human decision 2026-12-13), each message goes through the bot's own chat as a real packet (NFR1), and the brain code stays in `fr.nekotine.vi6clean.bot` and uses only the Vi6 public API and bot controls (AD-12)

**Given** a Vi6 IT with a thief whose spawn cannot reach its entrance, and one where an exit is made unreachable
**When** the round runs
**Then** the thief posts the blocked message and the degraded message, neither names the exit or entrance, and a roaming bot with only recoverable failures posts nothing, on 3 consecutive runs (NFR10)

**Given** `epic-3-retro-item-5`, a few missing assertions in `Vi6PhaseMachineBotIT`
**When** this story completes
**Then** they are in place and the item is closed

**Deferred work closed:** the chat report entry (human request 2026-12-13).

### Story 8.5: The path search reads from top to bottom

**Implements:** FR10 (no behaviour change)

As a maintainer,
I want to follow how the search judges each move in one place,
So that a fix to one move does not need the whole class in mind.

**Acceptance Criteria:**

**Given** `AStarSearch` and the code style in `AGENTS.md`
**When** it is reorganised
**Then** each kind of move is judged in one method that reads top to bottom, single-use helpers that don't meet the style rule are inlined, and comments that repeat the code are gone; measured values and the reasons behind surprising choices keep theirs

**Given** every pair of the route sweep
**When** it is searched before and after the change
**Then** the answers are the same, points, moves and expanded nodes, in one run on the final code

**Given** the unit and integration suites
**When** they run after the change
**Then** they are green with no expectation changed, in one run on the final code

**Non-goals:** any fix or new move; new classes or interfaces for the moves.

**Runs after** Story 8.3 and before Story 8.2 (human decision 2026-12-24).

**Origin:** human decision 2026-12-24 (Epic 7 retrospective, question 2).

### Story 8.6: A bot lands its diagonal hops beside posts

**Implements:** FR10 (defect fix)

As a player,
I want a bot that takes a diagonal hop onto a landing beside a fence, a wall or a pane to land it,
So that it does not fall where a player would not.

**Acceptance Criteria:**

**Given** a diagonal hop onto a landing beside posts with air behind it, which the walker brakes for in the air today
**When** a bot takes it at `FASTEST`, from straight run-ups and out of a turn
**Then** the brake aims at the landing's band, and the hops Story 9.4 measured (`3x1`, `1x3`, `2x2`, and 1b, a `1x1` round a pillar) land as often as with the brake off, in a test that fails without the fix

**Given** the landings the brake was made for
**When** the same bot takes them
**Then** they land as often as before

**Given** the full route sweep
**When** it runs once on the final code
**Then** no pair reached before is lost, and each changed trace is explained

**Non-goals:** the other hop faults Story 9.4 recorded in `deferred-work.md`; new moves.

**Runs after** Story 9.14 and before Story 8.2 (before Story 9.13 too, if that one still waits for the human). **Origin:** human decision 2026-12-27 (Story 9.4, difference 1b): keep today's flight in the refactor, fix the brake in a story of its own. No path of Solar Industries takes such a hop.

### Story 8.2: The adopter guide matches the shipped bots API

**Runs after** the bot refactors of `_bmad-output/refactors/bot-branch.md`, which change the API the guide describes, after Story 8.6, and before Story 8.1 (human decision 2026-12-25).

**Implements:** FR15, adopter-guide requirement (Additional Requirements: Documentation)

As a future Nekotine minigame developer,
I want an adopter guide written from the real API,
So that I can add bots to my game without reading the Vi6 code.

**Acceptance Criteria:**

**Given** the first adopter guide was written from the design before any code existed
**When** it is rewritten
**Then** every type, method and package it names exists in the shipped `core` and `bots` code, and every code example compiles against it (checked by copying it into `bots-test-host` or a scratch test)

**Given** the guide
**When** a reader follows it
**Then** it covers the setup (submodule, `includeBuild`, shading, Paper plugin), the roster lifecycle and wipe flags, the per-bot tick event, the controls, the control port and control priority, the pathfinder, walker and melee policies, failure handling, the self-test, and testing with `bots-test-host`

**Given** the guide
**When** it describes Vi6
**Then** Vi6 appears only as an example (commands, brains, one-sided PvP policies), never as a requirement

**Given** the deferred follow-ups recorded for after the bots work (the `ClientTrackModule` fixes, per-tool tests)
**When** this story completes
**Then** the story's completion notes list them as ready to start, so the user can launch them

### Story 8.1: Bots fill a 2v2 in front of real players

**Implements:** FR1, FR5, FR9, FR12, NFR11 (SPEC success signal for Vi6)

As the operator,
I want 1-3 bots to complete a full 2v2 round with my friends,
So that a round can be played whenever not enough people are online.

**Acceptance Criteria:**

**Given** the dev server with the final jar, and 1 human
**When** the operator adds 3 bots with intent `any`, and the round is played
**Then** the teams balance to 2v2, bots pick entrances and ready up in preparation, roam, steal, flee and chase in-map, and the round reaches a recorded result with no exception in the log

**Given** 2 humans and 2 bots, and then 3 humans and 1 bot
**When** each round is played
**Then** each also reaches a result, whichever team the humans pick

**Given** the rounds are over
**When** the operator removes the bots
**Then** no bot, scoreboard entry or bot player data is left

**Given** these checks need real players
**When** they are run
**Then** the outcome, player feedback and any tuning changes are summarized in a Markdown note, and the SPEC success signal is marked as met for Vi6 (with the second-minigame part deferred, per the scope decisions)

**Given** the watch list of the Epic 7 retrospective (question 3, B) and `epic-4-retro-item-8` (`/bot run` with one human online)
**When** the rounds are played
**Then** the note says what was seen of each, and the action item is closed

**Runs last** in the epic, after Story 8.2 (human decision 2026-12-24).

**Closed** 2026-12-28 on the rounds with one human (human decision): the rounds with 2 and 3 humans are dropped, since the game sees bots and humans as the same players. The faults found are Stories 8.7 and 8.8.

### Story 8.7: A bot gets off a covered counter, and a stuck thief says so

**Added** 2026-12-28 from the rounds of Story 8.1 (faults 1 and 3 of `dev-server-check-8-1.md`).

As a player,
I want bots that do not stay stuck on furniture, and that say so when they are,
So that a round does not end on a thief that rocks on a counter.

**Acceptance Criteria:**

**Given** a body on a closed trapdoor with an open one in front of it, as at `146 10 156` of Solar Industries
**When** its path goes down over the open one
**Then** it gets down from every start of the reproduction, at `WALK` and at `FASTEST`, and a test shows it

**Given** a thief that flees
**When** its walks keep failing and it gets nowhere
**Then** it says so in chat under the same rules as a roaming bot (Story 8.3), and a test shows it

**Given** `/bot run` and no room left by the humans online
**When** the operator runs it
**Then** a test shows the refusal, or the spec says why it cannot be tested

### Story 8.8: Bots of half size move safely

**Added** 2026-12-28 (human decision: the problem is much bigger than the slow sprint-jumps of fault 2 in `dev-server-check-8-1.md`).

About one thief in three gets the `minifier` rune (one of three thief runes, picked at random). It halves the thief's size, gravity and step height. The search and the walker reckon with one body only: 0.6 wide, 1.8 high, normal gravity. Only the step height is read from the body.

As a thief bot of half size,
I want my moves reckoned for my own body,
So that I do not miss, overshoot or bump my way through the map.

**Acceptance Criteria:**

**Given** a body of half size
**When** the route sweep and the hop courses are run with it, before any change
**Then** a report says what it misses, where it falls or ends stuck, how long it takes, and which assumptions of the search and the walker cause it

**Given** that report
**When** the ways to fix it are laid out with their cost
**Then** the human chooses one before any shipped code changes, and the criteria of the fix are written here

**The report is done** (`half-size-bots-report.md`, 2026-12-29) **and the human chose option B:** the walker reads the size and the gravity of the body it drives. Option C, the search knows the body too, is Epic 10. This story is the first half of B, Story 8.9 the second. The criteria of the fix:

**Given** `Body`
**When** a host drives a body of another size or gravity
**Then** `Body` tells its size and gravity, with the values of a normal player by default, and the walker uses them for its box, its aims, its flights, the depth it floats at and the points it flies over

**Given** a body that came down in a gap after a missed hop
**When** it cannot step up what is in front of it
**Then** it jumps out

**Given** a thief of half size, moving as in a game
**When** it leaves by Jardin or Secretariat, or walks in from Hangar or Secretariat
**Then** it gets there on every route of the report's set

**Given** the route sweep and the hop courses
**When** the suites run
**Then** both also run with a half-size body, and what still misses is written down as known, so that a loss shows

**Given** a full-size body
**When** the sweep is compared tick by tick with the one before
**Then** no walk changes, or each change is explained

### Story 8.9: Half-size bots leave by Camion

**Added** 2026-12-29: the second half of option B of `half-size-bots-report.md`. **Runs after** Story 8.8.

As a thief bot of half size,
I want to get out by Camion, and over the few spots that still make me fall,
So that I leave about as fast as any other thief.

**Acceptance Criteria:**

**Given** the climb to Camion, where the room beside the wall at `118 14 142` is 0.1 blocks wide on either side of the aim
**When** a half-size thief climbs it
**Then** it gets out on every route of the report's set; the cause and the cure are shown on a trace first, since none was tried yet

**Given** the other misses the report leaves: the hop after a small step down, the plate at the edge of its own block, stairs met from the wrong side
**When** the story ends
**Then** each is cured, or written down with the reason it is left

**Given** the area `121 13 156`, which a path is offered to for a small step height only, and whose way in at `122 11 158 -> 122 12 157` is missed (found by Story 8.8)
**When** the story ends
**Then** it is cured, or written down with the reason it is left

**Given** whole jobs of a thief, played often enough to compare
**When** half size and full size are set side by side
**Then** the note gives the time from the theft to the way out for both

**Given** a full-size body
**When** the sweep is compared tick by tick with the one before
**Then** no walk changes, or each change is explained

## Epic 9: The bots' code can be read and reused

The bot refactors of `_bmad-output/refactors/bot-branch.md`, one story per item or group of small items. It runs between Stories 8.5 and 8.2 (human decision 2026-12-25). The item's file is the detail of each story; the brief gives the rules.

For every story: no bot behaviour changes, no test expectation changes except in the fixtures that items 01 and 49 name, and a bug found goes to `deferred-work.md`, except a test that may pass or fail wrongly, which is settled when it is found. A story that changes the public API lists the change in its spec, for Story 8.2.

### Story 9.1: The bot tests fail when they should

**Items:** [74](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/74-walk-tests-hide-exceptions.md), [78](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/78-checks-that-can-be-skipped.md), [75](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/75-keep-alive-test.md), [77](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/77-tests-that-depend-on-speed.md). **Runs after** Story 8.5.

As a maintainer,
I want the bot tests to fail when the bot is wrong, and only then,
So that they can be trusted while the walker is rebuilt.

**Acceptance Criteria:**

**Given** a walk test whose walker throws on one tick
**When** the walk ends
**Then** the test fails with that error

**Given** the four checks of item 78 that can be skipped or cannot fail
**When** the behaviour each one guards is broken locally
**Then** the test fails

**Given** a bot that stops answering keep-alives
**When** `BotLifecycleIT` and `BotTickIT` run
**Then** both tests fail, without waiting for the real-time limit

**Given** the tests of item 77
**When** they run three times on a loaded machine
**Then** they pass: tests that are not about searching get their path at once, and keys are held for a number of ticks counted on the server thread

### Story 9.2: The largest test files are split

**Items:** [79](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/79-split-the-large-tests.md). **Runs after** Story 9.1.

As a maintainer,
I want the walker and search tests in files of one subject, with shared fakes,
So that a change to hops shows as a change to hops.

**Acceptance Criteria:**

**Given** `PathWalkerTest`, `AStarSearchTest` and the three hop tests on a server
**When** they are split
**Then** only lines move: the same number of tests, all green, no expectation changed

### Story 9.3: Path prices are tested once

**Items:** [80](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/80-search-prices-tested-twice.md). **Runs after** Story 9.2; it can also wait.

As a maintainer,
I want path prices checked in the unit tests only, written with their constants,
So that a price change breaks one suite, and the test says what the number is.

**Acceptance Criteria:**

**Given** one price changed locally
**When** both suites run
**Then** only unit tests fail

**Given** the price checks removed from `PathFinderIT`
**When** they are compared with `AStarSearchTest`
**Then** each lane is priced there

### Story 9.4: The path carries the geometry of its moves

**Items:** [76](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/76-pin-the-hop-records.md), [01](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/01-path-carries-move-geometry.md), [49](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/49-walker-tests-with-real-moves.md). **Runs after** Story 9.2.

As a maintainer,
I want a path to say how each hop is made,
So that the walker does not work out again what the search already knew.

**Acceptance Criteria:**

**Given** what a hop records today
**When** item 76 is done
**Then** unit tests pin the charge round a pillar, the charge beside a post and the apex under a ceiling, and walk a searched path without a server

**Given** the search's description and the walker's own answer
**When** they are compared for every hop of the full route sweep
**Then** every difference is listed and settled with evidence before the walker switches

**Given** a hinted path
**When** the walker adopts it
**Then** it does not read the blocks of the pillar, the ceiling or the landing's posts

**Given** a plain Paper path
**When** the walker follows it
**Then** it does as before (AD-6)

**Given** every pair of the sweep
**When** it is searched and walked before and after
**Then** the answers and the traces are the same, or each difference is explained

### Story 9.5: The walker follows a list of points

**Items:** [02](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/02-track-as-a-list-of-points.md). **Runs after** Story 9.4.

As a maintainer,
I want one object to say what a point of the path is,
So that a reader sees in one place what a point has and what it lacks.

**Acceptance Criteria:**

**Given** `Track` and its 22 parallel arrays
**When** they become a list of points
**Then** what belongs together is grouped, optional parts replace flags, and the types stay private in `PathWalker`

**Given** the full sweep and the lockstep harness of Story 7.27
**When** old and new are compared
**Then** there is no difference

### Story 9.6: Plain paths are read in one place

**Items:** [03](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/03-plain-paths-read-in-one-place.md). **Runs after** Story 9.5.

As a maintainer,
I want the guessing for plain paths in one place,
So that the library's promise to follow any path has a visible cost.

**Acceptance Criteria:**

**Given** a plain and a hinted path
**When** the walker adopts them
**Then** both give the same points, and the rest of the walker does not know which it follows

**Given** `aVanillaZombiePathIsWalked` and the plain rows of the walker tests
**When** they run
**Then** they are green and unchanged

### Story 9.7: The search has one entry point

**Items:** [10](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/10-one-search-entry-point.md). **Runs after** Story 9.6.

As a maintainer,
I want one way to start a search,
So that test defaults cannot be used by mistake in the library.

**Acceptance Criteria:**

**Given** the overloads of `AStarSearch.search`
**When** the ones only tests call move to the tests
**Then** the class keeps the one `AStarPathFinder` calls, and no expectation changes

### Story 9.8: The movement physics have their own package

**Items:** [07](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/07-physics-package.md). **Runs after** Story 9.7.

As a maintainer,
I want what a body can do kept apart from A*,
So that another pathfinder can reuse it.

**Acceptance Criteria:**

**Given** `BlockModel`, `ParkourReach` and `SwimReach`
**When** they move
**Then** nothing in `navigation` imports `navigation.astar`, and only what is needed becomes public

### Story 9.9: The guard and the thief have their own brains

**Items:** [13](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/13-split-chase-brain.md). **Runs after** Story 8.5, beside the navigation stories.

As a maintainer,
I want one brain for chasing and one for fleeing,
So that a change to how guards fight cannot break how thieves flee.

**Acceptance Criteria:**

**Given** `ChaseBrain`
**When** it is split
**Then** each brain has its own fields and Javadoc, and the choice by team stays small

**Given** a bot that changes team between two rounds
**When** the second round starts
**Then** the brain of the old team is halted, and a test shows it

### Story 9.10: The roaming brain names what it is doing

**Items:** [12](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/12-roaming-brain-states.md). **Runs after** Story 9.9.

As a maintainer,
I want the roaming brain's activities named,
So that impossible mixes cannot be written.

**Acceptance Criteria:**

**Given** `RoamingBrain`
**When** its activities become a private sealed type and one `switch`
**Then** each keeps only its own data, and its tests are green with no expectation changed

### Story 9.11: The bots module holds no test switch and checks its reflection

**Items:** [14](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/14-test-switch-in-bot-body.md), [99](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/99-bots-unchecked-reflection.md). **Runs after** Story 9.1.

As a maintainer,
I want no way for shipped code to break itself, and a self-test that sees everything it relies on,
So that a Minecraft update fails early and clearly.

**Acceptance Criteria:**

**Given** `failNextTick` and `injectFault`
**When** the tests cause the same failures from outside
**Then** both go, or the item is closed with the reason why no outside cause works

**Given** a server whose `allPacketCounts` field has another name
**When** the self-test runs
**Then** it says so

### Story 9.12: Physics measurements run only on request

**Items:** [50](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/50-measurements-on-request.md). **Runs after** Story 9.1.

As a maintainer,
I want measurements out of the normal run,
So that the suite is shorter and shows its real tests.

**Acceptance Criteria:**

**Given** `SwimReachIT`
**When** the suite runs without the switch
**Then** only the rows that walk the shipped walker run; with the switch everything runs and passes

### Story 9.13: A bot's keys are one record

**Items:** [11](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/11-keys-for-this-tick.md). **Runs after** Story 9.14 (swapped 2026-12-27) and Story 8.6 (both change `PathWalker`). **Last in the epic**.

**Decided by the human, 2026-12-27:** AD-4's Movement row becomes "the movement keys of a tick, written whole: heading (yaw), forward/back, strafe, jump, sneak, sprint. A key left out is released". The eight movement setters of `BodyControls` become one `setMovement(MovementKeys)`, a breaking change; `Bot` keeps its single setters and gains `setMovement`. The same pull request corrects AD-6: "what follows from its own line, such as whether that line meets the pillar, and from the edges of the plate it leaves, stays its question".

As a maintainer,
I want the movement keys of a tick in one record,
So that nothing stays held by accident.

**Acceptance Criteria:**

**Given** the port, the arbiter and the body
**When** a caller writes keys
**Then** it writes all of them in one call, and a test shows that keys left out are released

**Given** AD-4
**When** the control surface changes
**Then** the human agrees to its new words first, and they land in the same pull request

**Given** the last story of the epic
**When** its code is final
**Then** everything runs 3 times in a row, the full sweep and `ParkourReachIT` included

### Story 9.14: The body's size and the heading formula have one source

**Items:** [09](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/09-shared-body-constants.md). **Runs after** Story 9.8, before Story 9.13.

As a maintainer,
I want facts about a body written once,
So that they cannot drift apart.

**Acceptance Criteria:**

**Given** the four copies of the half width and of the yaw formula
**When** they use one source
**Then** no trace of the sweep changes

### Story 9.15: What Stories 8.7 to 8.9 added reads like the rest

**Added** 2026-12-29 (human decision): the last story before `bot` goes back to `main` and `dev`. The queue of `refactors/bot-branch.md` was done before Stories 8.7 to 8.9, which then added some 380 lines to `PathWalker`.

As a maintainer,
I want the walker's newest code in the same shape as the rest,
So that what is merged can be read.

**Acceptance Criteria:**

**Given** the flight of a body, reckoned in six places of `PathWalker` (the glide over a take-off and the run-on in `runUp`, the brake in `fly`, `reached`, `jumpHeight`, `sprintJumpLength`)
**When** the story ends
**Then** its physics (rise, gravity, push, what a tick keeps) are written once wherever that is easier to read, and a place left apart has its reason in the spec; Story 7.27 looked at two of them and kept them apart

**Given** the code Stories 8.7 to 8.9 added in both repositories
**When** it is held against "Code style" of `AGENTS.md`
**Then** each breach is cured, and each story name or comment that repeats the code is gone

**Given** the full sweep at both sizes, and the walks compared tick by tick
**When** they run before and after
**Then** nothing changes

**Given** `bots/README.md`, which tells readers to use the branch `bot`
**When** the story ends
**Then** it names `dev`, where the library is after the merge

## Epic 10: Bots plan for the body they have

**Not scheduled.** The human wants it later (2026-12-29); it starts on their word. It is option C of `half-size-bots-report.md`, on top of Stories 8.8 and 8.9.

The path search reckons with a normal player's body, whatever body asks. With this epic it takes the body: its size, gravity, step height, speed and jump. A half-size thief then gets the ways that suit it (dry paths, fewer full blocks to climb), and uses what only it can do: low and narrow openings, longer and higher jumps.

What is known, from the report:

- About 5 stories: the body as a parameter of the search, the measurements at half size, the laws of the hops, the openings, the costs.
- It breaks the library's API: `PathFinder.find`, `Hop` and `ParkourReach`.
- High risk for full-size bots, since every measured constant moves: the full-size sweep and hop courses guard it.
- Section 8 of the report counts what the small body could use on Solar Industries.
- The classes that measured jumps (`ParkourReachIT`, `SwimReachIT`, `SneakHopIT`) are being removed. NekotineCore commit `9187d28` still has them: bring them back as throwaway tests if a value is needed.

**Also waiting here** (human decision 2026-12-29): the shortcut to Camion, for bots of any size. The search refuses a 3-block jump under a low ceiling, so every bot runs some 14 blocks round to `119 14 142`. The cause and the cure are in `deferred-work.md` (spec 8-9). It is small and does not need the rest of the epic.

Its stories are written when it starts.
