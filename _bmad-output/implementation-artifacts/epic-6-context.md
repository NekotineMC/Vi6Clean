# Epic 6 Context: Bots fight at melee range

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Vi6's PvP is one-sided: guards are armed and thieves don't fight back. This epic gives bots that PvP. A guard bot picks a thief, aims, stays as close as possible, cuts off the thief's retreat, and lands hits that respect the attack cooldown and reach, and the server never snaps it back. Thief bots never attack; they flee. The fighting logic is a generic, reusable melee controller in NekotineCore `core` (`fr.nekotine.core.combat`). The caller sets its standoff distance and positioning policy, and Vi6 decides who fights whom and how to position. The epic ends by adding chases to the unattended run with the soak test still green. A human 1v1 on the dev server is the acceptance gate.

## Stories

- Story 6.1: A melee controller fights through the control port
- Story 6.2: Guard bots chase thieves (split: shipped the guard side only)
- Story 6.3: A guard bot chases a human thief, and a thief bot flees a human guard
- Story 6.4: The unattended run includes chases
- Story 6.5: Thief bots flee guards

## Requirements & Constraints

- **Melee controller (generic):** the caller chooses the target entity. While engaged, the controller aims at the target every tick and attacks only when the target is within reach and the attack cooldown is ready. The control port gains whatever reads the controller needs for cooldown readiness and reach, using Paper API types only. Cooldown is read from the server, not inferred from the controller's own writes, because a writer can't tell when its write was dropped.
- **Positioning:** the caller sets a standoff distance (0 = as close as possible) and a positioning policy that turns the target's state into a goal point. The library ships two policies: "close in" (straight at the target) and "cut retreat" (goal between the target and a retreat point the caller supplies). Keep-distance and strafe stay possible as policies.
- **Disengage:** when the controller is disengaged, or the target dies or leaves, it stops writing aim and hands, and the walker's look applies again from the next tick.
- **Library acceptance:** in a `bots-test-host` test, a melee bot ("cut retreat", standoff 0) faces a scripted bot running to a fixed retreat point. The melee bot gets between them and lands hits (`EntityDamageByEntityEvent`). No two hits are closer together than the cooldown allows, no hit lands beyond reach, and no `PlayerFailMoveEvent` refusal occurs. The result is the same on 3 runs in a row.
- **Vi6 guard brain:** while roaming and holding its weapon slot, a guard that has a thief within a set range and in line of sight engages that thief with standoff 0 and "cut retreat". The retreat point is the thief's nearest exit, or its entrance if it hasn't stolen yet. The guard disengages and goes back to roaming when the thief dies, stays out of range or sight for a set time, or the phase ends. Random choices (such as which thief to chase) use the seedable per-run random source.
- **Vi6 thief brain (Story 6.5):** a thief never attacks. When a guard is within a set range and in line of sight, it walks away toward its nearest exit (walker plus the Vi6 passability rule `thiefInside(map, canLeaveMap())`), then resumes roaming once no guard has been in range and sight for a set time. A thief already walking out through an exit keeps leaving. Its integration test runs one guard bot and one thief bot near each other: the thief flees, the guard chases and lands hits, and the thief never damages the guard.
- **Human rules:** brains read only Vi6's public API (teams, phase, player list, map exits and entrances) and act only through bot controls and player commands. No game-logic file checks for bots, and brains never call test hooks.
- **Failure isolation:** a brain or controller failure is logged once with bot and game context (phase), and that brain stops. The bot stays connected.
- **Determinism and soak:** the Epic 4 soak test, run with the chase and flee brains on short timers, passes 3 times in a row and reaches a result with no exception. That includes rounds in which thieves are caught, as Vi6's rules decide.
- **Dev-server gates:** a human thief against a guard bot (target picked, retreat cut, hits within cooldown and reach, no snap-back in the log), and a human guard against a thief bot (it flees, never attacks). Then a 4-bot and a 6-bot unattended run with visible chases. Record outcomes and any tuning in a Markdown note, never in a committed server log.
- **Out of scope:** keep-distance/strafe tuning for Vi6, RL walker, mob adapter, inventory clicks (bots still buy no tools), anti-cheat.

## Technical Decisions

- **Layering:** Vi6 brains (`fr.nekotine.vi6clean.bot`) → `core` strategies (`fr.nekotine.core.combat` for melee, `fr.nekotine.core.navigation` for port and walker) ← `bots` adapter. `core` is Paper API only and never depends on `bots`. The adapter maps the port 1:1 onto bot controls with no extra behaviour.
- **Control priority:** one fixed order for every group: `WALKER` < `MELEE` < `BRAIN`. Each tick, the highest-priority writer in a group wins that group. Only its writes apply; lower writes in that group are dropped; a writer that sets nothing leaves lower writes in place. Melee therefore overrides walker aim and hands (a walker opening a door retries later). A `BRAIN` write to the same group overrides melee.
- **Positioning goes through the walker:** the controller never writes movement keys. It moves the walker's goal (a moving `walkTo` re-paths only after the goal moves 1 block or more, and swaps paths without a neutral tick).
- **Tick model:** strategies run only inside the per-bot tick event, never from their own `TickElapsedEvent` listener. Controls set there apply the same tick. Everything runs on the main thread.
- **Body fidelity carried into 6.1:** two deferred items are retargeted here. (1) Bots apply server-sent knockback: record the entity-motion packet (and explosion knockback) for the bot's own entity and start the next physics step from it; until this lands, bots ignore hits. (2) Sprint and sneak resync: when the sprint key is held but the server cleared sprinting (attack, damage, a cancelled toggle), resend start-sprinting as a client does.
- **Test placement:** 6.1 is tested in NekotineCore through `bots-test-host` on its own paper-junit-server, with no Vi6 dependency. 6.2 and 6.4 are tested in Vi6's `integrationTest`, with bots only as a driver. Avoid growing `Vi6PhaseMachineBotIT`; split it if needed.
- **Repo mechanics:** NekotineCore changes ship with their gitlink commit in the same Vi6 PR, and story PRs target the `bot` branch.

## Cross-Story Dependencies

- 6.1 builds on Epic 5's control port and priority (5.1) and the walker's moving goal (5.3). It must land before 6.2.
- 6.2 layered the guard chase onto 5.5's roaming brains and 5.4's passability rule, and reuses Epic 4's seedable random source and thief entrance selection.
- 6.5 (thief flee, split from 6.2) builds on 6.2's guard chase and must land before 6.3.
- 6.3 needs 6.2's and 6.5's brains deployed on the dev server and is the FR12 acceptance gate.
- 6.4 swaps 6.2's brains into Epic 4's `/bot run` and soak test, as 5.6 did with roaming. Known limitation: the run seed replays only bot picks, not KoTH placement.
- Epic 7's 2v2 with real players depends on this epic's brains.
