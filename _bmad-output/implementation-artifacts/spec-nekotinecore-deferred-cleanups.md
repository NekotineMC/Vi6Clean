---
title: 'NekotineCore deferred cleanups: UpdateFolderRestart close, PhaseMachine running flag, AGENTS.md, junk file'
type: 'bugfix'
created: '2026-12-01'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Four small NekotineCore leftovers from `deferred-work.md`: `UpdateFolderRestart.close()` throws an NPE on shutdown when its constructor failed (no `plugins/update/`); `PhaseMachine.isRunning()` stays false after the first `goTo` because the `currentPhase == null` branch returns without setting `running`; `NekotineCore/AGENTS.md` still claims Vi6 relocates Core, that modules "publish" jars, and that every `core/src/test` file is commented out; and an editor backup `core/src/main/java/fr/nekotine/core/map/.$MapModule.drawio.bkp` is tracked.

**Approach:** Make `close()` null-safe for both `task` and `watchService`; set `running = true` (and the phase index) on the first `goTo`, with a plain unit test; correct the three AGENTS.md lines; delete the backup file. Commit in NekotineCore on a branch from `origin/bot` with a PR into NekotineCore `bot`, then bump the gitlink in Vi6 and switch `Vi6SmokeIT` back to asserting `isRunning()`, with a PR into Vi6 `bot`.

</frozen-after-approval>

## Implementation Notes

- AGENTS.md items (a) relocation and (b) "publish" were already fixed on NekotineCore `bot`; only (c) the commented-out-tests line was stale. All four `deferred-work.md` entries for (a)-(c) closed.
- `PhaseMachine.goTo` first branch: sets `currentPhaseIndex` and `running = true` next to `currentPhase`, before the setup loop. Setup failures stay tolerated there (logged, machine keeps running), as before: setting `running = false` would make `end()` skip the teardown of phases that did set up.
- Behaviour change: `end()` (Vi6 `Vi6Game.close()` on disable) now tears down the lobby when the game never left it; before, `running` was false and `end()` returned early.
- `currentPhaseIndex` was never set on the first `goTo`, so a machine entered at a phase other than index 0 completed into the wrong phase; fixed with it.
- New `core/src/test/.../game/phase/PhaseMachineTest` (6 tests, 3 of the first 4 fail on the old code). `UpdateFolderRestart.close()` guards a null `task` and `watchService`; no test (needs Bukkit). `.gitignore` gains `*.bkp`. `Vi6SmokeIT` asserts `isRunning()` and keeps the lobby check.

## Review Triage Log

- end() now tears down on shutdown, untested -- low, intended (symmetry with later phases); noted above and in the PR. Covered by `endTearsDownTheFirstPhaseAndItsParent` at unit level.
- First goTo reports running after a failed setup -- low, deliberate: matches the old tolerance of that branch and keeps end() teardown working. Rejected.
- Index/flag set after setup loop (complete() during setup) -- low, patched: moved before the loop.
- Tests miss looping wrap and restart -- low, patched: two tests added. No-op and unregistered-phase cases rejected (unchanged code).
- Static mutable log in test -- low, rejected: JUnit parallel execution is off; machine() clears it.
- close() fix untested, update folder never created -- low, rejected: needs a Bukkit server; creating the folder is a behaviour change outside the entry.
- WatchService leaks after a failed constructor until close() -- low, rejected: close() runs on disable and now closes it.
- Vi6SmokeIT lost the lobby check -- low, patched: both assertions kept.
- Nothing stops the .bkp file returning -- low, patched: `*.bkp` in NekotineCore .gitignore.
- isRunning() contract undocumented; AGENTS.md lists areas by name -- low, AGENTS line patched to generic wording; Javadoc rejected (outside the entries).
