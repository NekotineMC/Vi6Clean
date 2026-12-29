---
title: 'What Stories 8.7 to 8.9 added reads like the rest'
type: 'refactor'
created: '2026-12-29'
status: 'in-review'
route: 'dispatch'
baseline_commit: '03033ee (Vi6Clean), f3a6a93 (NekotineCore)'
---

## Intent

**Problem:** The refactors of `refactors/bot-branch.md` were done before Stories 8.7 to 8.9 added some 380 lines to `PathWalker`. `bot` goes back to `main` and `dev` after this story.

**Approach:** Story 9.15 of `epics.md`, whose acceptance criteria are the contract. Only the code those three stories added, in both repositories.

**Never:** Change what a bot does, at either size. Change the public API, the path search or a measured constant. Repair a bug found on the way: it goes to `deferred-work.md`.

## Open work that names this story

None. `deferred-work.md` names neither 9.15 nor Epic 9, and every action item of `sprint-status.yaml` is done.

## The flight, reckoned in six places

The formulas are now written once in `PathWalker`:

| Method | What it says | Used by |
|---|---|---|
| `nextRise` | gravity and drag on a rise | the glide, the run-on, the brake, `reached`, `climb`, `sprintJumpLength`, `peak` |
| `peak` | how high a body gets from a height and a rise | `jumpHeight`, `climb`, `reached` |
| `stepKept` | what the next tick keeps of the last step | `runUp`, the brake, `walk`, `yawOnLedge` |
| `groundPush`, `airPush` | what the forward key adds, at the body's pace | `runUp`, `walk`, `yawOnLedge`; the glide, the run-on, the brake, `reached` |

**Left apart: the loops themselves.** Four flights along a line still have their own loop, as Story 7.27 decided for two of them:

| Loop | Ends | What is its own |
|---|---|---|
| The glide over a take-off | before the step of the landing tick | tests the fall before it takes it |
| The run-on | between the rise and the step | reads ceilings where the body is, and loses its rise there |
| The brake | after the step of the landing tick | needs the last step, for the coast; the push is scaled across a band |
| `reached` | on a distance or a height | counts a distance down |

One shared loop would need a callback, or a half tick on either side. A small `Flight` object was weighed too: it saves two lines a loop, costs some 15 and a hop, and needs two meanings of "step". `sprintJumpLength` has the fifth loop: both a height and a length, from a jump at full speed, with a gravity given to it.

## What else changed

- `runUp`: names say which top, which height and which step (`takeOffTop`, `landingTop`, `bodyHeight`, `nextStep`, `flownStep`). A broken comment is mended.
- `reached`: guard clauses first, then the flight that may end under the next step.
- `fly`, `yawOnLedge`: one test each instead of two.
- Comments of `AT_REST` and of a plate left before a step say what they are for.
- `ThiefBrain`: its guard clause leads again, and `stuckAt` alone says whether failed flights are being counted.
- Tests: `shrink` is in the fixture once; `setSize`, `assertOnlyKnownMisses` and two test names say what they do; the story names are gone. No assertion, input or loop changed.
- `bots/README.md` names `dev`.

## Left as it is

- **`runUp` stays one method,** some 210 lines. Each labelled part ends in one named answer: `aligned`, `tooFast`, `glidesOver`, `backs`, `runsOn`, `jump`. Taking one out would make a private method called once, and they are parts of one decision, not distinct behaviours, so the exception of "Code style" does not cover them.
- **The half-width in the run-on** is the whole one, not `halfWidth()`, a millionth less. To make them one would move a comparison. It has a comment now.
- **`RoamingBrain`** tests whether the bot has said it is blocked before it counts a walk, and `sayBlocked` tests it again. Both are needed: the first stops the counting and the word on exits, the second is for `ThiefBrain`.
- **`Body`, `Hop`, `PathLine`, `BlockModel`, `BotControlPort`:** nothing worth a change. `BlockModel.postGap` for a normal width stays: the search uses it, and it is public.

## Before and after

Old code `f3a6a93` against final code `d9d904a`, positions compared to the last digit:

| Compared | Size | Result |
|---|---|---|
| 844 routes, position, look and keys each tick, searches answered at once | half | identical, 277,062 lines; 844 arrive |
| The same | full | identical, 262,509 lines; 841 arrive |
| Full sweep and sample, all 20 report files, traces included | both | identical |

The two unit test classes of Stories 8.8 and 8.9 and the rest of the navigation package, 683 tests, were green at each commit of the walker.

## Three faults in tests, settled here

All three come from a test server at 1,000 ticks a second, where a delay of a few milliseconds is many ticks. All are older than this story.

### The route sweep

**Seen:** the first half-size sweep after the refactor gave the same lists of failures, but 8 of its 365 traces differed. The first difference was on tick 1 of a walk, before the walker had pressed a key.

**Cause:** `Vi6RouteSweepIT` waited for the body to settle on the test thread, and that wait can last a tick more or less. At `139 11 186` a half-size body falls two blocks between the trapdoors and was still in the air when its walk started. A known failure is listed on a way through that spot, so the lasting test could have failed, or passed, by chance.

**Cure:** the test counts the settling in the bot's own ticks, 15, on the main thread: every body then starts on the ground. The lists of known failures did not change. Old and new walker give identical files under the test so corrected, which is the comparison above.

### The guard in the zone

**Seen:** in round 3 of Vi6Clean's full suite, `Vi6StealIT.aGuardInTheZoneMakesTheThiefGiveUp` failed: "the thief left the zone before the guard did: the skip was not seen".

**Cause:** the thief walks off as soon as the guard is in, and is out some 20 ticks later. The test started to watch only after several calls from the test thread, and moved the guard out from there. Traced over 360 runs on the old and the new walker, the margin is 6 to 19 ticks and the same for both. With the test thread held up for 30 ticks, the old test fails 10 times in 10 with that message.

**Cure:** the watcher starts first and moves the guard itself, on the main thread. The assertions are the same. With the test thread held up in the same way, it passes 100 times in 100.

### The thief behind the wall

**Seen:** in round 3 of the next full suite, `Vi6FleeIT.aGuardCatchesAThiefFleeingBehindAWall` failed: the fleeing thief got no path within 200 ticks. The log shows the disk stalling around then: a bot took 3 seconds to leave.

**Cause:** the walker gives up a search after 40 ticks, 40 ms at that rate. The thief then turns to the next exit and searches again, until the 200 ticks are over. With each search answered 60 ms late, the old test fails 7 times in 8 with that message.

**Cure:** the test already slowed the server to 20 ticks a second for the race itself; it now does so before the thief's first search. It passes 24 times in 24, with the thief out of sight for 79 ticks at least where 20 are asked. With the slow searches the failure is gone, but the guard hits the thief before the wall in 4 runs of 8: that probe held up the thief alone.

## Review Triage Log

Pass 1, 2026-12-29: one independent reviewer, who read each edit and ran no test. Verdict: equivalent, down to the last bit of each number.

| # | Finding | Verdict | Route |
|---|---------|---------|-------|
| 1 | The submodule commit is not recorded, and there is no spec yet | medium | done after the review |
| 2 | The Javadoc of `AT_REST` no longer covers all its uses | low | patch |
| 3 | A half-width in `runUp` looks like `halfWidth()` and is not | low | patch: a comment |
| 4 | `runUp` declares three shared values under the wrong label, and `speed` is a step | low | patch |
| 5 | `yawOnLedge` tests late what it knows early; `fly` asks twice whether the body is on the ground | low | patch |
| 6 | `highest` is a vague name | low | patch: `peak` |
| 7 | `assertOnlyKnownMisses` also fails when a known miss is gone | low | rejected: its Javadoc says so |
| 8 | Two comments are inexact | low | patch |
| 9 | `reached` reckons a flight a little too high, in three ways | low, from Story 8.9 | defer |
| 10 | A thief blocked a second time while it flees may stay silent | low, from Story 8.7 | defer |

The review came before the patches of its findings and the cures of the three tests. Those are checked by the comparison and the rounds, not by a second review.

## Verification

On the final code, 2026-12-29, everything 3 times in a row, as this is the last story of Epic 9 and the last before the merge:

| Check, 3 rounds | Tests | Failed |
|---|---|---|
| NekotineCore `build` and full `integrationTest` | 1,029, of which 9 measurements skipped by flag | 0 |
| `ParkourReachIT`, `-Pnekotine.measurePhysics` | 7 | 0 |
| Vi6Clean `build` and full `integrationTest` | 348, of which the 2 full sweeps skipped by flag | 0 |
| Full route sweep, both sizes, with the samples | 4 | 0 |

Which rounds count:

- NekotineCore: three, on its final code.
- The sweep: three, on the corrected sweep test. Only `Vi6StealIT` and `Vi6FleeIT` changed after them.
- Vi6Clean's suite: the last three, on the final code. Nine rounds came before, each three after one correction or before the first: seven were green, and two had the failures of `Vi6StealIT` and `Vi6FleeIT` above.

**Another failure on the way, explained.** A full-size sweep, on the code before the review's patches, failed on `an error was logged`: Paper's watchdog said that the server had not responded for 10 seconds. Its thread dump shows the main thread in a disk write, `PlayerDataStorage.save` into `SetEndOfFile`. Four test servers and several builds were running at once on that disk. All reports of that run were identical to the old code's. With three streams at most it did not come back.

Not checked: a round on the dev server.
