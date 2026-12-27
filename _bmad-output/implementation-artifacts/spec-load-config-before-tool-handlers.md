---
title: 'Load config.yml before the tool handlers read override-config'
type: 'bugfix'
created: '2026-12-01'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** `Vi6Main.onEnable` starts `ConfigManager.setupAsync()` on an async task and builds every `ToolHandler` right away; each handler reads `override_config()` from the still-default `Vi6Config` (`true`), so `tools/*.yml` are overwritten at boot even when the server's `config.yml` says `override-config: false`. No test observes the boot-time override of `config.yml` and `tools/*.yml`, nor that an override with `override-config: true` resets the duration snapshot used by `describeDurationChanges()`.

**Approach:** Replace `setupAsync()` with a synchronous `ConfigManager.setup()` called before `discoverHandlers()`, so every later reader sees the loaded value. Pin it with tests: the integration staging writes stale values into the staged `config.yml` and one `tools/*.yml` so the existing match-defaults/match-jar checks observe the boot override, and in-process tests drive `setup()` with `override-config: false` (stale tool value kept) and `true` (defaults restored, empty duration diff).

</frozen-after-approval>

## Implementation Notes

- `ConfigManager.setupAsync()` became `setup()`, synchronous; `Vi6Main.onEnable` calls it before `discoverHandlers()`. The async task and its cancel in `unload()` are gone.
- `build.gradle.kts`: a `doLast` on `preparePaperTestServer` writes `game.preparation.duration-seconds: 123` into the staged `config.yml` and `price: 1` into `tools/abyssal_relic.yml`, failing staging if either line is missing. With `override-config: true` in the bundle, `gameConfigMatchesDefaults`, `configFileIsKebabCaseAndReloadsToLiveConfig` and `toolConfigsMatchJar` now observe the boot override. `test-bundle/README.md` says so.
- `Vi6ConfigIT`: `setupWithOverrideFalseKeepsServerValues` and `setupWithOverrideTrueRestoresDefaultsAndDurationSnapshot` drive `setup()` in-process and build an `AbyssalRelicHandler` after it. They restore through `tryLoad()`, not `setup()`, so they cannot repair a failed boot override before the match-defaults tests run (they did run first).
- The five `awaitTicks(40)` waits for the async load were dropped. The deferred `Vi6BotBrainIT` entry about that load is closed too.

## Review Triage Log

- Boot order in `Vi6Main` not pinned by a test (medium): real; needs a second boot staged with `override-config: false`. Deferred.
- New `setup()` tests restore with `setup()`, hiding a failed boot override from `gameConfigMatchesDefaults` (medium): real, they ran first. Patched (restore with `tryLoad()`).
- Staging regex not tied to `preparation:` (low): patched.
- `doLast` instead of a `filter` on the Sync (false): Gradle snapshots outputs after `doLast`, so up-to-date checks see the stale files; the hard failure is wanted.
- README silent on the staged stale values (low): patched.
- `setup()` Javadoc says it creates a missing file (low): patched wording.
- Catch block says defaults load without loading them (pre-existing, already deferred under the epic-3 retro spec): rejected.
- Override-false test does not check the snapshot (low): patched.
- `volatile` and empty `unload()` leftovers (low): harmless; `IPluginModule.unload` has no default. Rejected.
- Import order in `Vi6ConfigIT` (low): patched.

