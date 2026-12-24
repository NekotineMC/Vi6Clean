---
title: 'A failed assertion on the main thread fails its test'
type: 'bugfix'
created: '2026-12-24'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** An assertion that fails inside `PaperServer.onMain` does not fail its test (finding F1 of `epic-7-retro-2026-12-24.md`), so a green suite is not proof. It hid `BotHandsIT.respawnResendsHeldKeys` in every stored NekotineCore run since 2026-12-06.

**Approach:** `onMain` hands any `Throwable` of its task to the caller, with its own type and stack. Both integration suites then run once on the fixed harness, and each failure they uncover is explained: a wrong test is corrected with its reason, a small bug in the bots is fixed here, a larger one goes to the user. A finding that says a test may pass or fail wrongly is from now on settled when it is found (`epic-7-retro-item-23`).

</frozen-after-approval>

## Implementation Notes

- **Cause, confirmed in the bytecode of the locked server (26.2 build 65):** `CraftFuture.run` has a handler for `Exception` only. For an `Error` its `finally` marks the task done, with no value and no exception, and the scheduler logs "generated an exception".
- **The proof for the harness** is `PaperServerIT` in NekotineCore's `bots-test-host`: the harness has no tests of its own, and the loss needs a real scheduler. It covers value-returning and null-returning tasks and `awaitUntil`, with `Error`, checked and unchecked exceptions. Red before the fix.
- **`respawnResendsHeldKeys`: the bot was wrong, the test is right.** Read in the 26.2 client: `Gui.setScreen` calls `KeyMapping.releaseAll` when the death screen opens, so the client's next tick sends an empty input; closing it calls `MouseHandler.grabMouse`, then `KeyMapping.setAll`, which presses the keys still held. Paper keeps `lastClientInput` across a respawn and only touches the sneak flag when the shift key changes, so the bot, which held its keys while dead, resent a sneak the server took for no change.
- **The fix in the bot:** `BotBody.apply` sends every key released while the bot is dead. The getters still return the held keys, and the next living tick presses them again.
- **Suites on the fixed harness, before the bot fix:** NekotineCore 290 tests with `ParkourReachIT`, 1 failure, the one above. Nothing else had been hidden.
- **Vi6Clean:** `gradlew build` and 213 integration tests with the full sweep, no failure.
- **Assertions lost elsewhere:** none. A script read every event handler, scheduled task, packet listener and watcher of both suites, and the helpers they call. One assertion runs in a scheduled task, in `Vi6SoakIT.everyTick`, which carries it back to its test. An exception (not an assertion) in a Vi6 watcher fails its test through `assertCleanLog` or the watcher's own failure field.
- **Stored output of every worktree:** the only assertion errors logged in passing tests are `respawnResendsHeldKeys` and the `Vi6RoamingIT` report of 2026-12-02 (`brave-khayyam-7302a7`, "a bot never reached a goal"). That test passes on the fixed harness, so the bots of today do reach goals.
- **Final code:** NekotineCore `gradlew build` and 290 integration tests with `ParkourReachIT`, no failure; `PaperServerIT` and `BotHandsIT` 3 times in a row.

## Review Triage Log

- The stack check of `PaperServerIT` cannot fail, its throwables being created by the test: medium, fixed. Removed: `assertSame` already proves the type and the stack.
- A rethrown failure does not show the line that called `onMain`: low, rejected. The stack names the failing line of the test's lambda, and exceptions always came back this way.
- A failure after the 30 s timeout is lost: low, rejected. The test has already failed by then.
- A client under the immediate-respawn rule, which Vi6 sets, opens no death screen: low, documented in `Bot`. Such a client would stand until sneak is pressed again; the bot sneaks as its key says.
- A respawn in the tick of the death, before the bot's next tick, still loses the sneak: low, rejected. A real client handles both packets between two of its ticks, so it sends no release either.
- Sprint across a death is not tested: low, rejected. The release path is the one a living bot takes, which `BotMovementIT` covers.
- `shouldResyncSprint` tests `isAlive` without need: low, rejected, harmless. The Javadoc of `apply` did not mention death: fixed.
- Releasing sneak fires `PlayerToggleSneakEvent` for a dead player: false. A real client's death screen fires it too, and the Vi6 listeners read the event's own state.
- `catch (AssertionError)` around `awaitUntil` may now swallow a real failure: false. A script read every wait condition and the helpers it calls: only `Vi6PhaseMachineBotIT`, `Vi6SoakIT` and `Vi6TestHooks` assert in one, and none of them drops it (`Vi6SoakIT` rethrows it with its cause).
- `PaperServerIT` leaves out the inline path, late throws and the timeout: low, rejected. This change does not touch them.
- The new rule sits next to one that allows recording a failure: false. A failure that is not explained may be recorded; a finding that a test is wrong may not.
- The records were closed before the suites ended: false at commit time.
- `README.md` of both repositories did not mention the change: low, fixed.
