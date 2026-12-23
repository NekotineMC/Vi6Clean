---
title: 'Every route on Solar Industries is tried before the epic closes'
type: 'feature'
created: '2026-12-23'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Epic 7's map failures were found one at a time, each during another story, so nobody knows which routes on Solar Industries still fail.

**Approach:** Story 7.26 of `epics.md`, whose acceptance criteria are the contract. An integration test reads the roam areas, exits and thief spawns from the loaded map, searches every pair a brain can ask for (area to area, area to exit, spawn to area) under that brain's rule at `WALK` and `FASTEST`, then has a bot with the real walker walk a set of found routes that covers every distinct special move. It fails on a failure that is not in its list of known ones, and on a known one that now passes. A 4-bot and a 6-bot run on the dev server complete the picture in `dev-server-check-7-26.md`. The failures are grouped by cause, each with a recommendation, for one triage by the human.

**Non-goals:** fixing what the sweep finds; other maps.

</frozen-after-approval>

## Implementation Notes

Open work that names this story:

- [x] `deferred-work.md`, closing a trapdoor (former Story 7.20): measure whether the Secretariat exit is reached, and from where; the triage decides.
- [x] `deferred-work.md`, 7.16 review W7: find whether the map has a hop at the limit of its reach, (3,1) or (2,2) at `FASTEST`, and enter it from the side.
- `sprint-status.yaml`: no open action item names 7.26.

Results: `route-sweep-7-26.md` (causes and proposed triage), `route-sweep-7-26-moves.txt`, `dev-server-check-7-26.md`. The human accepted the proposed triage on 2026-12-23: fixed in Stories 7.28, 7.29 and 7.30.

Decisions:

- One test class, `Vi6RouteSweepIT`. The full sweep takes about 4 minutes against about 75 s for the rest of the suite, so it runs with `-Pvi6.fullSweep`; a fixed sample (1,114 routes searched, 40 walked, about 20 s) stays in the suite.
- A walk gets its route from a finder that answers at once, so it does not depend on search time. The path is adopted on the same tick each run: Story 7.27 can compare positions tick for tick.
- Moves are counted per side of approach (3 points before the take-off): a hop can work from one side only.
- A walk that fails goes on from the first plain spot past the failure, so what lies behind it is walked too.
- The game closes a door some time after it was opened; each walk waits for its doors to close.
- Guard spawns are searched too: a guard's first goal starts there.

Surprises:

- The first full runs differed only at doors. The cause was not in the test: a bot's hands stop working after 9 clicks (cause A). The test resets Paper's limiter before each walk.
- On the dev server a thief had the random `minifier` rune (operator's remark), and `/bot run 6` adds 5 bots with a human online.

## Review Triage Log

One reviewer (blind hunter), 2026-12-23.

| Finding | Verdict | Evidence and outcome |
|---|---|---|
| The 9-click defect is recorded nowhere | medium | True at review time. Now cause A of the report, for the triage |
| Wrong position for a walk that fell and went on | medium | It printed the last position. Fixed |
| Flights before the thief may leave are not swept | low | The exit is forbidden by their own rule, so they always follow a partial path. Said in the Javadoc and the report |
| The search made once inside is not swept | low | Outside the three kinds of pair the story names; `Vi6SpawnEntranceIT` walks it. Said in the Javadoc |
| Moves after a restart credited with an approach not walked | medium | True. Fixed: other routes are tried first, then the result says "from a start on its run-up" |
| The failure message does not say what changed | medium | Fixed: new and gone failures are listed apart; a missing list fails |
| The pair format moves lines between groups | low | Rejected: one line per pair would be 6,242 lines |
| The sample hides what it did not walk | low | Fixed: count in the summary, moves in the report |
| The sample is taken by index | low | Fixed: by a hash of the route |
| An exception loses the reports; the log check is skipped on a failure | low | Log check moved first. The rest rejected: an exception is a harness fault, and the stack trace says where |
| Time limits partly by wall clock | low | The 60 s are guards that no result depends on. The one-tick margin of the walk's limit is now 100 |
| The path is searched again and assumed the same | false | Searches are deterministic (`Vi6NodeBudgetIT` asserts it) and the runs are identical |
| Progress can jump over a move | maybe-false | Would be low. Needs a body within 0.7 blocks of a later point on the same level; no such case was seen |
| One cause appears as several known failures | low | Rejected: a hop past a post is two kinds of move; the report groups them |
| The full list has no owner | low | The Javadoc says when to run it. `-Pvi6.fullSweep=false` fixed |
| The class fails outside Gradle | low | Rejected: so does every integration test here |
| Build logs at the root | low | Deleted |
| Deliverables missing | false | They were being written |
| Functions called once | medium | Fixed: inlined into `sweep` with section labels, the rest private |
