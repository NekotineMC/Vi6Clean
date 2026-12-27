# Sprint Change Proposal: close Epic 7 on evidence (2026-12-23)

- **Status:** approved 2026-12-23. The planning changes (4.3 to 4.10) are applied; the `AGENTS.md` changes (4.1, 4.2) go through one pull request per repository.
- **Amended 2026-12-23:** its limit of one fix story after 7.26 is replaced by the closed list 7.28, 7.29 and 7.30 (`sprint-change-proposal-2026-12-23-split-7-28.md`).
- **Trigger:** the operator's concern that Epic 7 has grown past 24 stories and keeps finding bugs late; confirmed by Stories 7.22 to 7.25.
- **Mode:** batch. The order was agreed in conversation.
- **Scope:** moderate. The rest of Epic 7 is reordered, two stories are added and one moves out. Nothing is rolled back.

## 1. Issue summary

**Epic 7 finds its map failures one at a time, each during another story.** It was approved with 11 stories and now has 25, of which 22 are done.

| Added stories | Why |
|---|---|
| 7.14 to 7.20 | New scope. Climbing, parkour and swimming were non-goals of the approved proposal |
| 7.21, 7.22 | Split from 7.17 |
| 7.12, 7.13, 7.23, 7.24, 7.25 | Checks and fixes on moves already marked done |

Evidence:

- **No survey of the map.** A throwaway probe for 7.21 (2026-12-22) searched between 7 spawns, 103 areas and 6 exits. It found that the Prototype spawn reaches nothing. Testing every spawn in 7.22 then found Secretariat failing too, which nobody expected.
- **Basic moves fail late.** Story 7.4 (gap jumps) was done on 2026-12-06. On 2026-12-23, a sprint over a 1-block gap onto a one-block landing with air behind it failed 24 times in 24 (Story 7.25).
- **A lost review finding.** The 7.16 walker review found that the line-up checks position, not velocity (row W7, medium, "record in `deferred-work.md`"). It is the only one of that review's 10 deferred rows that never got there. That gap then caused 7.24 and the fastest-pace half of 7.23.
- **No dev-server check in Epic 7.** Epics 4, 5 and 6 each have at least one note. Here it waits for 7.11, the last story.
- **The walker is hard to follow.** `PathWalker` went from 607 lines (2026-12-04) to 4,667. About half of its private methods are called once, and just under half of its lines were comments when measured on 2026-12-22.

**Issue type:** a planning and verification approach that needs changing, not a failed feature. The shipped moves work where they are tested.

## 2. Impact analysis

- **Epic 7.** It can finish. Remaining stories, in order: 7.26 (new), 7.25, 7.27 (new), 7.11, then the retrospective.
- **Story 7.25.** Same criteria. It waits for 7.26's triage, so that faults with the same cause are fixed together.
- **Story 7.20.** Leaves Epic 7, unless the sweep shows it is needed. It is a new ability, for another route out through the Secretariat. Today:
  - One route is walked in `Vi6ParkourIT`, from the foot of the ladder and at fastest pace: the window jump. The search refuses the other planned one, the (2,2) hop.
  - The 7.21 probe found the Secretariat exit reached at neither pace. That was before deeper drops (7.19), and the cause was not recorded.
  - A thief that cannot reach that exit picks another. 7.26 measures this again; if closing the trapdoor is what the exit needs, the triage brings 7.20 back.
- **Story 7.11.** Stays last. It stops being the first look at a real server.
- **Epic 8.** Unchanged, and still runs after Epic 7. Bots that fail less often also give 8.1's players a fairer round.
- **Requirements.** There is no PRD; `SPEC.md` and the requirements in `epics.md` stand in for it. FR9, FR10 and FR11 are unchanged, and the MVP is unaffected.
- **Architecture.** No conflict. 7.27 stays inside the walker, behind the AD-8 port.
- **UX.** None.
- **Agent instructions.** `AGENTS.md` changes in both repositories.
- **Seen in passing, not changed here:** `SPEC.md` lists "Chat sent by bots" as a non-goal, but Story 8.3 (human request, 2026-12-13) adds it. Settle this when 8.3 starts.

## 3. Recommended approach

**Direct adjustment.** Find the remaining failures once, triage them together, fix them, tidy the walker, then close.

| Option | Verdict |
|---|---|
| Direct adjustment | **Chosen.** Medium effort, low to medium risk |
| Rollback | Rejected. The routes of 7.14 to 7.19 depend on each other and pass their tests |
| Reduce the MVP | Not needed. Only 7.20 leaves, and thieves have other exits |
| Close Epic 7 now | Rejected. 7.25 affects chases, which run at fastest pace |

**Main risk:** the sweep may find many failures. 7.26 therefore ends in one triage by the human, and at most one more fix story may follow it.

## 4. Detailed change proposals

### 4.1 `AGENTS.md` in Vi6Clean and NekotineCore: code style

Added after the `bmad:context` block, because a refresh replaces what is inside it.

```
## Code style

- Keep the number of hops low: a reader follows a behaviour from top to bottom in one place, starting at its entry point (event handler, tick, command). Guard clauses with early return first, then the action inline.
- Don't extract a function that is called only once; write the code where it is used, with a short `// SECTION` label if the method gets long. Extract only when at least two places call it, when its name is a game or domain concept that other classes use (e.g. `thiefLeaveMap`), or when a framework or API requires it (overrides, hooks, callbacks).
- Exception: when one tick chooses between several distinct behaviours (walk, gap jump, climb, swim), give each its own method, even if called once. Each must read top to bottom.
- No interface with a single implementation, no wrapper that only forwards calls and no dispatch layer, unless there is a concrete need today.
- Choose names good enough that the code needs no documentation. Comment only what the code cannot say: an external fact or measured value, a workaround and its link, a threading or ordering constraint, the reason behind a surprising choice.
- Apply this to the code you write or modify; don't refactor unrelated existing code. Before finishing, reread your diff: inline the single-use private functions it adds that don't meet these criteria, and delete the comments it adds that repeat the code.
```

The style is the operator's own. The exception, the "measured value" wording and the "it adds" limit are new: without them, `PathWalker.drive` (about 200 lines) would absorb every move, and a bug fix would turn into a rewrite.

### 4.2 `AGENTS.md` in Vi6Clean: story bookkeeping

Added in the same place:

```
## Closing and adding stories

- Before a story is marked `done`, every review finding marked "defer" is in `_bmad-output/implementation-artifacts/deferred-work.md`, including those in separate `review-*.md` files.
- A fix for a defect may join the current epic. A new ability goes to a later epic, unless the human decides otherwise in a sprint change proposal that looks at the whole epic.
```

### 4.3 `epics.md`: new Story 7.26, before Story 7.25

```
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
```

### 4.4 `epics.md`: Story 7.25

```
ADDED, before "First task":
**Depends on:** Story 7.26, whose triage may add failures with the same cause.
```

### 4.5 `epics.md`: new Story 7.27, after Story 7.25

```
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
**Then** they are green 3 runs in a row with no expectation changed (NFR10)

**Given** the routes Story 7.26 walks
**When** they are walked before and after the change
**Then** the bot's keys and positions are the same tick for tick from the moment each path is adopted, or each difference is explained

**Non-goals:** any fix or new move; new classes or interfaces for the moves; `AStarSearch`.

**Runs after** Story 7.25 and any fix story from 7.26, so that no fix is written against moving code.

**Origin:** human decision 2026-12-23 (see `sprint-change-proposal-2026-12-23.md`).
```

### 4.6 `epics.md`: Story 7.20 leaves Epic 7

- Its section is removed. The full text stays in git at `9b9fc3e`.
- Added to "Non-goals of Epic 7":

```
- Closing a trapdoor to stand on it (was Story 7.20, moved out 2026-12-23; see `deferred-work.md`).
```

### 4.7 `epics.md`: Story 7.11

```
ADDED:
**Given** the failures Story 7.26 left deferred
**When** the operator's runs are over
**Then** `dev-server-check-7-11.md` compares them with `dev-server-check-7-26.md` and says whether any deferred failure showed up
```

### 4.8 `sprint-status.yaml`

```
OLD:
  7-25-bots-land-sprint-jumps-on-one-block-landings: backlog
  7-20-bots-close-a-trapdoor-to-stand-on-it: backlog
  7-11-the-unattended-run-shows-the-movement-gains: backlog
NEW:
  7-26-every-route-on-solar-industries-is-tried-before-the-epic-closes: backlog
  7-25-bots-land-sprint-jumps-on-one-block-landings: backlog
  7-27-the-walker-reads-from-top-to-bottom: backlog
  7-11-the-unattended-run-shows-the-movement-gains: backlog
```

### 4.9 `deferred-work.md`: two entries

- **Closing a trapdoor to stand on it** (was Story 7.20). One Secretariat route already works, at fastest pace from the ladder. Text in `epics.md` at `9b9fc3e`. Decide at 7.26's triage; otherwise revisit after Epic 8.
- **The 7.16 finding W7** (line-up checks position, not velocity). Recorded late. Stories 7.23 and 7.24 fixed a run-up crossing a plate and one moving backward. The remaining case is a side entry to a hop at the limit of its reach, (3,1) or (2,2) at `FASTEST`. Scheduled in 7.26, if the map has such a hop.

### 4.10 `epic-7-context.md`

Story list and cross-story dependencies updated to match.

## 5. Implementation handoff

- **Classification:** moderate, a backlog reorganisation.
- **On approval:** apply 4.3 to 4.10 in one planning commit on `bot`. Put 4.1 and 4.2 in a pull request per repository, NekotineCore first, then Vi6Clean with the gitlink.
- **Then (developer):** 7.26, the triage with the human, 7.25, a fix story if the triage asks for one, 7.27, 7.11, and the Epic 7 retrospective.
- **Success criteria:**
  - Every route bots can pick has a known result, and each failure is fixed or deferred by a human decision.
  - Epic 7 closes with at most one story beyond those listed here.
  - `PathWalker` keeps its behaviour, and each move can be read in one place.
