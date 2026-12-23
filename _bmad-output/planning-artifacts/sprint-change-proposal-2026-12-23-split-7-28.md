# Sprint change proposal: split Story 7.28 (2026-12-23)

- **Status:** approved by the operator 2026-12-23. Section 4 is applied.
- **Trigger:** the triage of Story 7.26 put six causes in one fix story; the operator asked to split it.
- **Mode:** batch. **Scope:** moderate (backlog only, no code).

## 1. Issue summary

**Story 7.28 holds six unrelated fixes in three parts of the code.** It was written that way to respect the plan's limit of "at most one more fix story". The limit was meant to stop a stream of surprises; the sweep has now given the full list, so the limit only makes one large story.

| Cause (see `route-sweep-7-26.md`) | Code | Effect |
|---|---|---|
| A. A bot's clicks stop after the 9th | NekotineCore `bots`, `BotBody` | No door opens for the rest of the connection |
| C. Carpet at head height | `core`, block model and search | 673 routes; `104 10 186` never reached |
| E. Slab height miscounted | `core`, search | No thief leaves by Couloir |
| F. Trapdoor panel in the way | `core`, search | 206 routes |
| G. Missed step up | `core`, search | No thief leaves by Secretariat |
| D. Hop taken in a turn | `core`, `PathWalker` | 421 routes; two goals never reached at `WALK` |

- **A is not about movement.** It breaks FR7 and FR8 (hands), delivered by Story 1.7, whose tests never click more than a few times.
- **C, E, F and G are one kind of fault:** the search promises a move the body cannot make, or misses one it can.
- **D is in the walker,** like Story 7.25.

**Also found while preparing this:** Story 7.11 makes guards roam at `FASTEST`. The hop `116 10 178 <-> 116 10 180` was deferred because it fails "at fastest pace only"; 24 guard routes use it, so it would then hit ordinary roaming. It has cause F, so it belongs with F.

## 2. Impact analysis

- **Epic 7:** can finish. Two more stories (7.29, 7.30), the same work. Remaining: 7.28, 7.29, 7.25, 7.30, 7.27, 7.11, retrospective.
- **Epic 8:** unchanged, still last. It gains from A: a 2v2 with friends lasts longer than 9 doors.
- **Story 7.25:** same criteria; runs after 7.29.
- **Story 7.27:** same criteria; runs after 7.30.
- **Requirements:** FR7 to FR11 unchanged. No PRD exists; `SPEC.md` and `epics.md` stand in for it. MVP not affected.
- **Architecture:** no conflict. A's fix stays in `bot.internal`, where NMS belongs (AD-3).
- **UX:** none.
- **Tests:** each story shortens the list of known failures of `Vi6RouteSweepIT`, so the stories run one at a time.

## 3. Recommended approach

**Direct adjustment: three stories, by part of the code.** Low risk. Effort: 7.28 low, 7.29 medium, 7.30 medium.

| Option | Verdict |
|---|---|
| Three stories: clicks, search, walker | **Chosen.** Each has one place, one kind of test and its own review |
| Two stories: clicks, then the other five | Possible. Fewer steps, but the second still mixes search and walker |
| One story per cause | Rejected. Six reviews and six full sweeps; C, E, F and G share their files |
| Merge D into 7.25 | Rejected. Same class, different fault: 7.25 is about landing, D about taking off. 7.25 already has its measurements to make |
| Keep 7.28 as it is | Rejected. The small, urgent fix (A) would wait for five others |

**Order: 7.28, 7.29, 7.25, 7.30, 7.27, 7.11.**

- **7.28 first:** small, and every later run on a server is then free of the 9-click limit.
- **7.29 next:** it has the largest effect, and it settles which hops the search offers before the walker is tuned to make them.
- **7.25 then 7.30:** both change `PathWalker`.

**Main risk:** Epic 7 grows again. The guard moves from "one more story" to a closed list: these three stories hold the causes of 7.26's triage and nothing else. A new failure found on the way goes to `deferred-work.md`, unless one of these stories caused it.

## 4. Detailed change proposals

### 4.1 `epics.md`: Story 7.28 becomes three stories

OLD: "Story 7.28: Bots get past what the route sweep found", seven criteria, "the one fix story the plan of 2026-12-23 allows".

NEW:

```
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
```

Rationale: one part of the code, one kind of test and one review per story.

### 4.2 `epics.md`: Stories 7.25 and 7.27

- 7.25, added: "**Runs after** Story 7.29, which settles the hops the search offers."
- 7.27, OLD: "**Runs after** Story 7.25 and any fix story from 7.26". NEW: "**Runs after** Stories 7.25, 7.28, 7.29 and 7.30".

### 4.3 `sprint-status.yaml`

```
OLD:
  7-25-bots-land-sprint-jumps-on-one-block-landings: backlog
  7-28-bots-get-past-what-the-route-sweep-found: backlog
  7-27-the-walker-reads-from-top-to-bottom: backlog
NEW:
  7-28-a-bots-clicks-keep-working: backlog
  7-29-the-search-offers-only-what-a-body-can-do-and-all-of-it: backlog
  7-25-bots-land-sprint-jumps-on-one-block-landings: backlog
  7-30-bots-make-the-hops-they-come-to-in-a-turn: backlog
  7-27-the-walker-reads-from-top-to-bottom: backlog
```

### 4.4 `deferred-work.md`

- The hop `116 10 178 <-> 116 10 180`: scheduled in Story 7.29, no longer deferred.
- W7's note: "goes to Story 7.28" becomes "goes to Story 7.30".
- The two leaps left of cause E: "Look again after Story 7.28" becomes "after Story 7.29".
- The trapdoor entry: "a missed step up is the cause, Story 7.28" becomes "Story 7.29".

### 4.5 Other documents

- `epic-7-context.md`: story list and order.
- `route-sweep-7-26.md`, triage table: A to 7.28; C, E, F and G to 7.29; D to 7.30.
- `sprint-change-proposal-2026-12-23.md`: a line saying this proposal replaces its limit of one fix story.

## 5. Implementation handoff

- **Classification:** moderate, a backlog reorganisation.
- **On approval:** the developer applies section 4 in one planning commit on the branch of pull request 151, which already holds Story 7.28.
- **Then:** the developer runs `bmad-build` on 7.28, 7.29, 7.25, 7.30, 7.27 and 7.11 in that order, then the Epic 7 retrospective.
- **Success criteria:**
  - A bot still opens doors after its 9th click.
  - The known failures of `Vi6RouteSweepIT` are down to what the triage deferred.
  - Epic 7 closes with no story beyond this list.

## Checklist

| Section | Result |
|---|---|
| 1. Trigger and evidence | Done: Story 7.26, technical limitation found; `route-sweep-7-26.md` |
| 2. Epic impact | Done: Epic 7 gains two stories, Epic 8 unchanged |
| 3. Artifacts | Done: `epics.md` and tracking files; PRD and UX not applicable, architecture unaffected |
| 4. Path forward | Done: direct adjustment. Rollback and MVP review not needed |
| 5. Proposal | Done |
| 6. Approval, `sprint-status.yaml`, handoff | Done: approved 2026-12-23 |
