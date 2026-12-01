---
title: '/bot stop ends an unattended run; operator docs for /bot'
type: 'feature'
created: '2026-12-01'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** An unattended run started by `/bot run <count> [seed]` loops until the next `bot run` or a reset; from the console the only way to stop one is `bot remove all`, which keeps the run tracked until a reset. The `/bot` commands (add, list, remove, run) also lack complete operator documentation (deferred-work entries from Stories 2.2, 4.4 and 4.6).

**Approach:** Add an op-only `/bot stop` subcommand to `Vi6BotCommands` that calls `Vi6GameReset.clearBots()` (aborts the run, removes every bot, back to an unready lobby; humans stay) and reports how many bots it removed. When no run is active it refuses and changes nothing, so it never removes bots added by hand with `/bot add`. Cover it with an integration test in `Vi6BotRunIT`. Document all `/bot` subcommands, the 6-player cap and `/bot stop` in `README.md` (not `AGENTS.md`), then close the three deferred-work entries.

</frozen-after-approval>

## Implementation Notes

- `Vi6GameReset.clearBots()` already does everything a stop needs; `/bot stop` adds only the active-run check and the message. Its Javadoc names the run command's reset, so it now also names the stop command.
- IT: a run is started, then stopped mid-game; the test asserts the confirmation, an empty roster, the lobby, an inactive run, no `Game ended:` line after the stop, and a clean log. A second test asserts the refusal when no run is active (the hand-added bots stay).
- Review patches: `Vi6GameReset.clearBots()` now returns the removed names, which the stop reports; the stop logs `Run stopped: removed=N`; the README states the cap as a limit of the bot commands, the stop removing hand-added bots during a run, `remove all` not ending a run, the `add` count range, the "Bots indisponibles" reply and the `Run annulé` rollback.

## Review Triage Log

- No log line on stop -- medium: a run's log record ended silently. Patched (`Run stopped: removed=N`).
- README overstates the 6-player cap -- low: only `add`/`run` check it, humans can still join. Patched (doc wording).
- `/bot run` right after `/bot stop` untested -- low, rejected: the stop is `clearBots()`, the same reset a second `/bot run` already does first, and `Vi6SoakIT` covers a second run's clean start.
- Stop between games untested -- low, rejected: same `clearBots()` path as a reset in the lobby; forgotten brains send no more commands.
- Refusal untested past the lobby -- low, rejected: the refusal returns before any state is read beyond `Vi6Run.isActive()`.
- 120-tick wait cannot fail its lobby check -- low: the wait exists for the no-`Game ended` check; the comment wrongly cited the lobby delay. Patched the comment.
- README does not say stop removes hand-added bots during a run -- low. Patched.
- README omits that `remove all` keeps a run active -- medium: that was the old workaround. Patched.
- README omits count range, unavailable reply, `Run annulé` -- low, simple doc fix. Patched.
- Spec still in progress -- false: the workflow finalizes it after review (done now).
- Stop counts removed bots apart from `clearBots()` -- low. Patched: `clearBots()` returns the removed names.
