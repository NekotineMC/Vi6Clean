# Sprint Change Proposal: a jump the walker cannot make becomes its own story (2026-12-22)

- **Status:** approved 2026-12-22, applied to `epics.md`, `sprint-status.yaml`, `deferred-work.md` and the 7.21 spec.
- **Trigger:** Story 7.21 (a roaming thief paces up), while its ITs were written.
- **Mode:** batch. The scope decision was already taken in conversation: "New core story first".
- **Scope:** minor, one new story, 7.24, before 7.21. Nothing is rolled back and the MVP is unchanged.

## 1. Issue summary

On the Solar Industries IT map, a `FASTEST` search from 130 9 159 reaches the roam area at 130 15 151. Its last move is a `PARKOUR` hop from 129 15 148, just past the top of the ladder at 129 149. The walker cannot make it. Measured on 2026-12-22 at NekotineCore `41dca83`, step height 1.1, food 20, with a throwaway pace-up in `RoamingBrain` and the real walker:

- **The hop falls short.** The body stands at 129.46 14.5 148.89, half a block below the landing (y 15). It jumps with almost no run-up and is at z 150.64 when it comes back down to y 15. Its box needs z 150.70 to touch the landing block: it misses by 0.06 block and falls to y 9.
- **The walk never ends.** The fall counts as a stray, so the walker searches again and finds the same path. Adopting it resets the stuck count. It tried about 79 times in 6 000 ticks, one try per 76 ticks, and never reported `STUCK`.
- **Why it shows now.** A roaming thief searches at `WALK`, where this goal is a partial path: it gives up after about 90 ticks. With 7.21 it would loop until a guard or the end of the round interrupts it.
- **Issue type:** a technical limitation found during implementation. Not yet known: whether the search misjudges the hop's rise, its run-up or its take-off after a climb.

## 2. Impact analysis

- **Epic 7.** It can still finish as planned, with one more story. No other epic is affected.
- **Story 7.21.** Scope unchanged. It waits for 7.24. Its spec is approved and its ITs are written: 3 pass and 8 fail, as intended before the brain change.
- **Story 7.22.** It depends on 7.21, so it waits too.
- **Fleeing thieves and chasing guards.** They already search at `FASTEST`, so either can meet such a hop today.
- **SPEC, architecture, UX.** No conflict. The rule "A* only offers a move the walker can take" is already an Epic 7 constraint.
- **Code.** NekotineCore `core`: `AStarSearch` or `ParkourReach` for the hop, `PathWalker` for the endless retry. Tests: `AStarSearchTest`, `PathWalkerTest`, and `PathFinderIT` and `PathWalkerIT` in `bots-test-host`.

## 3. Recommended approach

**Direct adjustment:** a new Story 7.24 in Epic 7, before 7.21. It fixes both halves: the hop, and the walk that repeats a failed move forever. Fixing only the hop would leave the next misjudged hop looping the same way.

- **Rollback:** not needed, Stories 7.14 and 7.16 are sound elsewhere.
- **MVP review:** not needed.
- **Effort:** one core story, about the size of 7.23. **Risk:** medium: tightening the reach law may refuse hops that bots make today, so the existing hop rows must stay green.

## 4. Detailed change proposals

### `planning-artifacts/epics.md`: new Story 7.24, before Story 7.21

```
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
```

Story 7.21 gains: `**Depends on:** Story 7.24 (no endless retry of a jump the walker cannot make).`

### `implementation-artifacts/sprint-status.yaml`

```
OLD:
  7-21-a-roaming-thief-paces-up-when-walking-finds-no-way: backlog
NEW:
  7-24-bots-are-only-offered-jumps-they-can-make-and-stop-repeating-one-they-miss: backlog
  7-21-a-roaming-thief-paces-up-when-walking-finds-no-way: in-progress
```

### `implementation-artifacts/spec-7-21-…md`

Implementation Notes: waits for 7.24. If 7.24 makes the search refuse the hop, 130 15 151 becomes a goal no pace reaches; the sprint-only row then uses 154 10 130, where the jump works.

### `implementation-artifacts/deferred-work.md`: two entries for Story 7.22

- **Prototype spawn (162 16 167):** no roam area is reached from it at either pace (searched to 103 areas). 7.22's second criterion cannot pass until this is explained.
- **Camion spawn at `FASTEST` to 126 16 105:** the walker overshot a gap jump and stopped STUCK at 124 10 106 in 2 runs. Reported by the IT author, not reproduced since.

## 5. Implementation handoff

- **Classification:** minor. Developer (Claude, driving Opus subagents).
- **Order:** 7.24, then 7.21, then 7.22.
- **Success criteria:** 7.24's course green 3 runs in a row, the core and Vi6 suites green, and 7.21's ITs passing once the brain change lands.
