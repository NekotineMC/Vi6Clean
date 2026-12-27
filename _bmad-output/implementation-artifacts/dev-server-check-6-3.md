# Story 6.3 dev-server check: a human against the chase and flee brains

Date: 2026-12-02. Dev server on the Story 6.3 jar (`/bot add` builds `ChaseBrain`), built from `feat/bots-6-3-human-chase` on top of `bot` at `9e58d17688b505bd73cc73371e92039b51211646`, deployed through `plugins/update/`. Paper `26.2-134` (`26.2.build.134-stable`). The operator played on a client; the agent sent the commands over RCON and read the log. No raw log committed (AGENTS.md).

## Status: passed (operator's decision, 2026-12-02)

Check 2 passed. Check 1's first run showed a stall; it was fixed in this story (`MeleeController` retry, NekotineCore) and check 1 was rerun. The operator passed the FR12 gate, with the path-finding limits below recorded as known issues.

- Boot at 18:03:47: `Bots self-test passed: 277 accessors in 8 classes`, Vi6Clean enabled, no ERROR or exception.
- From the boot to the end of both checks, and after the redeploy (boot 18:30:43) to the end of the rerun: no `moved wrongly` / `moved too quickly` line (CAP-8), no ERROR, no exception. WARN lines are only CommandAPI's NMS notice and FAWE's boot banners.
- No tuning change: `ChaseBrain` constants unchanged (`ENGAGE_RANGE`/`FLEE_RANGE` 12, `LOSE_TICKS`/`CLEAR_TICKS` 60).

## Check 1: human thief, one guard bot (`bot add 1 guard`)

Round 18:04:59 to 18:10:09, map `solar_industries`, real timers.

| Expected | Seen |
|----------|------|
| Picks the human as target | Yes: the guard found the operator and hit twice. |
| Hits within cooldown and reach | Yes as far as a player can tell; no snap-back. It killed the operator (`slain by Bot_1 using Épée de garde`) when the operator walked back into its reach. |
| Stays as close as possible | **No.** The operator broke line of sight behind a crate near the Hangar (about 154 9 111). The guard then stood still, first looking at the sky, then aiming at the operator without moving, until the operator came within reach. |
| Cuts the retreat toward the exit | Not clearly seen: the chase stalled before the operator headed for an exit. |

The round ended `all-thieves-left` (the only thief died). Operator's read: apart from the stall, the behaviour looked right.

**Finding (stall):** this is the deferred 6.1 item "MeleeController may stall when its goal is off the ground or its walker got stuck next to a still target": the controller restarts the walker only once the goal moves 1 block, so once the walker is `STUCK` (here around a crate) it keeps aiming but never walks again while the target stays put. Now confirmed on a real map. Fixed in this story: the controller now restarts a walker that stays `STUCK` for `MeleeController.RETRY_TICKS` (20) ticks while the target is out of reach, with a new search from where the bot stands.

Known limitation, by decision: bots do not sprint (deferred sprint story), so the operator walked during the chase.

### Rerun with the retry

Jar with NekotineCore `feat/bots-6-3-melee-retry`, server restarted at 18:30:43; round from 18:31:10. The operator sprinted on purpose to reproduce the crate stall.

- The guard chased the operator, lost them, and went back to roaming by itself.
- The operator got it stuck near the crate again while it was still chasing: there, the retried searches still find no way around (path-finding limit, accepted for now by the operator). Once it lost the operator (`LOSE_TICKS`), it roamed again; no permanent freeze.
- Log: no snap-back, no ERROR, no exception. Then `bot remove all`.

## Check 2: human guard, one thief bot (`bot add 1 thief`)

Round 18:14:29 to 18:17:15. The thief entered through `Secretariat`.

- **Stuck before the check:** the thief stood still inside the block of an end rod at 106 10 175 (no horizontal motion, facing north). The operator teleported it out (`/tp`, 18:16:33); no snap-back line followed. Likely the A* path finder treats an end rod's block as passable, so the walker pushes into its hitbox. NekotineCore path-finding finding.
- **Flee:** once free, with the operator following in sight, it walked away (samples: x 105 → 112 → 123, about 12 blocks ahead), reached an exit and left the map: round `all-thieves-left`, nothing stolen.
- **Never attacks:** it never hit the operator.

Then `bot remove all`; the server stays up in the lobby.

## Not covered

- "Cut retreat" against a human heading for an exit: not clearly seen in either run; covered by NekotineCore's melee test.
- Path finding around obstacles (the crate near the Hangar, end rods): known issue, accepted by the operator for now (`deferred-work.md`).
- Hit spacing in ticks: not logged on the dev server; covered by NekotineCore's melee test (cooldown and reach asserted).
- A sprinting human against a bot that sprints (no bot sprint yet).
- `/bot run` bots: still `RoamingBrain` (Story 6.4).
