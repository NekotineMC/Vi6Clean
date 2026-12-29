---
title: 'The bot tests fail when they should'
type: 'test'
created: '2026-12-25'
status: 'review'
context: []
---

## Intent

**Problem:** Some bot tests stay green when the bot is wrong, and some turn red when the machine is slow. Refactors 01 and 02 rebuild the walker on top of them.

**Approach:** Items [74](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/74-walk-tests-hide-exceptions.md), [78](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/78-checks-that-can-be-skipped.md), [75](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/75-keep-alive-test.md) and [77](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/77-tests-that-depend-on-speed.md), in that order, one or more commits each. Only tests change.

**Non-goals:** splitting test files (Story 9.2), any change in shipped code except the visibility named below, any change of what a test expects of a bot.

## Tasks

### 74

- A listener that ticks a walker or a controller keeps the first `Throwable`, stops ticking, and counts as finished. The step that ends the walk throws it again: one place per shared listener, never a check each test must remember.
- Every listener of this kind in both repositories, not only the four files the item names. List those found.

### 78

- `LandingCeilingIT`: the offered courses are compared with a file in the test resources, both ways (one missing, one new). The nine pinned courses stay.
- `Vi6PhaseMachineBotIT`: "no thief entered" is checked on every tick from the start of the infiltration, on the server thread.
- `Vi6ChaseIT`: another fixed seed picks the other thief.
- `Vi6Fights`: exits come from the game's own list (`RoamAreas`, filtered as `ChaseBrain` does). Making those methods public is allowed; the plugin and the tests may be in two class loaders, where package-private access fails.

### 75

- Both tests check the answer to a keep-alive itself, with no wait on the real clock.

### 77

- Tests that are not about searching use one shared finder that answers before `find` returns. Tests about searching keep `AStarPathFinder` and a wait with room for a slow search.
- A key held for N ticks is pressed and released on the server thread by something that counts ticks: one shared helper per repository.
- Phase lengths are counted on the server thread too.
- Added by the orchestrator: `PaperServer.awaitUntil` asks its condition at least once after its time is up. It threw without asking again when the test thread stalled past the limit.

### Open work that names these tests

- Task: `Vi6SoakIT`'s "no stale scoreboard entry" check cannot fail for the first run's bots (`deferred-work.md`, 4.5). Record the first run's entries and check them before the new bots join.
- Task: `Vi6ChaseIT.aGuardGivesUpAThiefLostForLoseTicks` may flake (`deferred-work.md`, 6.2). Make the far spot surely out of sight and reach for `LOSE_TICKS`.
- Non-goal: private copies of `run(String)` (`deferred-work.md`, 4.5).

## How it is proven

Each guard is shown to work: the behaviour is broken locally, the test fails, the break is undone.

| Item | Broken locally | Tests that failed |
|---|---|---|
| 74 | `PathWalker.tick` throws on its tenth tick | NekotineCore: `PathWalkerIT` 92 of 95, `MeleeControllerIT` 14 of 15, `HopInATurnIT` 3, `LandingCeilingIT` 2, `OneBlockLandingIT` 4, `SwimReachIT` 1. The four left never tick a walker that far. Vi6Clean: `Vi6ClimbIT` 6, `Vi6ParkourIT` 9 (the two others only search), `Vi6PostLedgeIT` 1, `Vi6ForcefieldWalkIT` 1, `Vi6RouteSweepIT` 1 |
| 78 | The search refuses the 3-block hops onto a slab under a ceiling, which no pinned course covers | `LandingCeilingIT`, naming the four courses gone |
| 78 | The thieves are inside 45 ticks into the infiltration (the old check looked once, at 30) | `Vi6PhaseMachineBotIT`, the full round, 3 of 3 |
| 78 | The guard takes the first name | `Vi6ChaseIT.theSeedPicksOneOfTwoThieves` |
| 78 | The guard cuts toward the farthest exit | `Vi6ChaseIT.theRetreatIsTheExitNearestTheThiefRePickedAsItMoves` |
| 78 | The game picks other spots in the exit boxes | The retreat test follows it and stays green, as it must |
| 4.5 | The bots' teams are left on the scoreboard | `Vi6SoakIT`, 3 of 3 |
| 75 | Bots do not answer keep-alives | `BotLifecycleIT.idleBotIsLoadedAndAnswersKeepAlives`; `BotTickIT.libraryFailureFailsOnlyThatBot` has the same check on its living bot |
| 75 | A failed bot's connection still ticks | `BotTickIT.libraryFailureFailsOnlyThatBot` |
| 77 | The old `awaitUntil` | `PaperServerIT.aConditionIsAskedAgainOnceItsTimeIsUp`, 3 runs of 3 |

Final code, after the merge of Story 9.9, with 12 busy loops running on the 24-thread machine:

| Repository | Classes | Runs in a row | Result |
|---|---|---|---|
| NekotineCore | the 13 changed | 3 | 207 tests each, green |
| Vi6Clean | the 14 changed, `Vi6LeaveCompletionIT` and `Vi6RoamingIT` | 3 | 118 tests each, green |

Once, without the load: `ParkourReachIT` and `SneakHopIT` with `-Pnekotine.measureJumps`, the route sweep's sample, `Vi6BotReportIT`, `Vi6ChaseBrainIT`, `Vi6SpawnEntranceIT`, `Vi6SwimIT`, `Vi6PathRulesIT` and the plain suite, all green.

## What was done

- **74.** `BotDriver`, one per repository, holds the rule. In NekotineCore: `PathWalkerIT.Walk` (also used by `SwimReachIT`), `HopInATurnIT.Drive` (also `LandingCeilingIT`), `OneBlockLandingIT.Drive`, `MeleeControllerIT.Fight`, and in `ParkourReachIT` the near, far, drop and upset drives. In Vi6Clean: the walks of `Vi6ClimbIT`, `Vi6ParkourIT`, `Vi6PostLedgeIT` and `Vi6ForcefieldWalkIT`. The listeners that press keys themselves use it too: `ParkourReachIT.LeafDrive` and `Drive`, `SneakHopIT.Drivers`, `BotMovementIT.Ticks`, `BotControlPortIT.Hook`.
- In NekotineCore, one `cleanUp` stops the listeners, removes the bots, clears the blocks, then throws the first error.
- **78.** As planned. `landing-ceiling/offered.txt` holds the 60 courses offered of the 223 tried. `RoamAreas`, its `exitSpots` and `ExitSpot`, and `InBoxExits` are public. `Vi6FleeIT` and `Vi6ClimbIT` had copies of the old exit rule: they use the game's list too.
- **75.** The server is made to ask at once.
- **77.** `InstantFinder` and `holdKeys`, one per repository. Phase starts are read from the phase machine's log lines, stamped with their tick. `Vi6TestHooks.everyTick`, moved from `Vi6SoakIT`, runs steps that must stay in one window.
- `Vi6ChaseIT.aGuardGivesUpAThiefLostForLoseTicks`: the thief is 36 blocks away or more. The guard runs under 0.4 block a tick, so it is out of range for all of `LOSE_TICKS`.

## Departures

- `Vi6RouteSweepIT` keeps its own listener. Its clean log check already fails on an error in a tick (see the table).
- A failed bot answers no keep-alive: its connection no longer ticks, so the server does not ask and does not throw it out. `BotTickIT` checks the answer on the living bot, and that a keep-alive one minute overdue does not throw the failed one out.
- `HopInATurnIT`, `OneBlockLandingIT` and `LandingCeilingIT` keep `AStarPathFinder`. They wait for their paths before any body moves, up to 10 seconds, so a slow search changes nothing.
- `aMovedGoalIsFollowedWithoutStopping` gets its paths 5 ticks late, counted by the server: at once, it would no longer show the bot walking on along its old path.
- `PortableTeleporterBotIT` held keys from the test thread as well: it counts ticks on the server too.
- `BotMovementIT.sprintingBot` presses its keys for 20 counted ticks and does not release them: the tests that call it need the bot sprinting. They only depend on speed if the test's thread stalls for some 250 ticks, when the bot reaches the runway's end.

## Review of the Vi6Clean part

| # | Finding | Verdict | Outcome |
|---|---|---|---|
| 1 | `PortableTeleporterBotIT` let the guard move 0.1 block during its channel | Right, medium | Each tick is compared with where it stood as the channel started, within the old 1e-5 |
| 2 | `Vi6ClimbIT`: a stalled test thread lets the hanging body land before its walk | Right, medium | Teleport, ack and start of the walk are counted on the server thread |
| 3 | Two chase tests watch the guard some ticks after its brain starts | Right | The watcher starts in the call that installs the brain |
| 4 | `aGuardGivesUpAThiefLostForLoseTicks` measured the distance, then teleported later | Right | One main-thread call |
| 5 | `Vi6PostLedgeIT` links to a method that is gone | Right | Removed |
| 6 | Comments on `WALK_TICKS` still explain async searches | Right | Rewritten |
| 7 | The teleporter's last hold runs from the test thread | Right | `holdKeys` |
| 8 | Do the old exit rule and `InBoxExits` agree on today's map? | Checked with a throwaway test | The same spots for Camion, Hangar, Jardin, Livraison and Secretariat; neither has one for Couloir |

## Review of the NekotineCore part

| # | Finding | Verdict | Outcome |
|---|---|---|---|
| 1 | `MeleeControllerIT` compared searches and ticks read apart | Right, medium | Read in one main-thread call, twice |
| 2 | WALKING checked, then the target left later | Right | One main-thread call |
| 3 | The floor went while the bots still ticked, and a throw in `clear` skipped the clean up | Right | One shared `cleanUp`, in a fixed order. With a walker that throws, `MeleeControllerIT` fails 14 of 15 with that error and the last test stays green |
| 4 | Holds of a fixed length in `BotMovementIT` | Right | `holdKeys`, but for the departure above |
| 5 | Stale comments about searches landing | Right | Removed |
| 6 | `PathWalkerIT.swimWalk`: the reason given is no longer true | Right | Rewritten |
| 7 | `serverVelocityPushesTheBot` stops its driver inline | Right | Passed to `cleanUp` |
| 8 | `retryWalk` unregisters twice | Right | Removed |

After these fixes, under the same load, 3 runs in a row in each repository: NekotineCore 204 tests each (`ClimbableSlideIT` in, `SneakHopIT` and `SwimReachIT` out, as nothing in them changed since), Vi6Clean 118 tests each, all green.

### Full checks, once, on the final code

| Repository | Result |
|---|---|
| `paper-junit-server` | `gradlew build` green |
| NekotineCore | `gradlew build` green, 638 unit tests; whole integration suite green, 299 tests, the jump and sneaking measurements included |
| Vi6Clean | `gradlew build` green, 122 unit tests; whole integration suite green, 228 tests with 1 skipped, the full route sweep, which runs on request |

The full sweep ran apart, before the review fixes, to keep its files as the baseline of the navigation stories: green, known failures unchanged.
