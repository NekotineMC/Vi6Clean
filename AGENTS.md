<!-- bmad:context -->
<!-- Verified 2026-10-28 against 7965eab. Managed by bmad-project-context; edits inside this block are replaced on refresh. Keep anything you want preserved outside the markers. -->

## Vi6Clean

PaperMC plugin for "Voleur Industriel 6" — thieves infiltrate a factory to steal artefacts (processors, solar panels) while defenders stop them. Java 25, Gradle 9.4.1 Kotlin DSL, Paper 26.2 via paperweight userdev, NekotineCore's `core` and `bots` modules (`fr.nekotine:core`, `fr.nekotine:bots`, plain jars) shaded into the jar unrelocated under `fr.nekotine.core`; Vi6 shades CommandAPI itself and relocates it to `fr.nekotine.core.commandapi` (runtime pinned strictly to 11.2.0, compile uses the locked `libs.commandapi`, 11.2.1-SNAPSHOT, which codemc no longer lists: it resolves only from a local Gradle cache that already holds it, so compile fails on a fresh machine). BMad planning output lives in `_bmad-output/`. Read only the files in use: `planning-artifacts/epics.md`, `implementation-artifacts/sprint-status.yaml`, `implementation-artifacts/deferred-work.md`, and `refactors/README.md`, the index of the refactors and fixes still to do, one file each. Older specs and reports are in git history. `docs/`, which `_bmad/config.toml` names as project knowledge, does not exist.

## Policy

- Never push to `main` — branch, push, open a PR. Agents may push their own branches and open PRs, but never merge one; a human reviews first.
- Build green with `gradlew` before opening a PR — no CI builds Java and branch protection only requires 1 approval, so the reviewer is the only gate.
- `_bmad-output/` is version-controlled, except `*.log` files — server logs hold player names and IPs; never `git add -f` them. Summarize what you need from a log in a Markdown file instead.
- Commit messages follow Conventional Commits: `type(scope): subject`, `!` before the colon for breaking changes.
- Sprint bookkeeping in `_bmad-output/`: when a story is split, add the new story's section in `planning-artifacts/epics.md` and its key in `implementation-artifacts/sprint-status.yaml` in the same commit as the split. Before marking an epic `done`, grep `implementation-artifacts/deferred-work.md` for entries naming the epic or its stories, and schedule (an `epics.md` story or a sprint-status action item) or close each one first.
- When a story starts, grep `implementation-artifacts/deferred-work.md` and the open `action_items` in `sprint-status.yaml` for its story number (and, for an epic's first story, for the epic, as in "before Epic 7"), and list each hit in the spec as a task or an explicit non-goal.

## Where things are

- Entry: `src/main/resources/paper-plugin.yml` → `fr.nekotine.vi6clean.Vi6Main` / `Vi6Bootstrapper`; ProtocolLib and WorldEdit are required server plugins.
- Tool tuning: `src/main/resources/tools/<code>.yml`, loaded by `ToolHandler` via its `@ToolCode`. KoTH tuning: `src/main/resources/koths/<code>.yml`, loaded by `AbstractKothEffect`.
- Game-wide options: Configurate records in `src/main/java/fr/nekotine/vi6clean/configuration/` (`Vi6Config` → server `config.yml`, keys in kebab-case).
- `NekotineCore/` is a git submodule and its own repository — read `NekotineCore/AGENTS.md` before editing it.
- `NekotineCore/paper-junit-server/` is a submodule of NekotineCore (nested, not of Vi6) and its own repository (in-process Paper test harness, Gradle plugin `fr.xxgoldenbluexx.paper-junit-server`) — read `NekotineCore/paper-junit-server/AGENTS.md` before editing it. Clone with `git clone --recursive`, or run `git submodule update --init --recursive`; a plain `git submodule update --init` leaves the harness empty and the build fails.
- `bots` is pinned to the same dev bundle as Vi6 (`paper-devbundle` in `NekotineCore/gradle/libs.versions.toml` vs Vi6's locked `io.papermc.paper:dev-bundle`, today `26.2.build.65-beta` in `gradle.lockfile`) — bump both together.
- `settings.gradle.kts` uses `includeBuild("NekotineCore")` and `includeBuild("NekotineCore/paper-junit-server")` (the latter also under `pluginManagement`; NekotineCore includes the same directory, which Gradle treats as one build), so the build compiles the submodules' working trees, not the recorded pins. A harness change is committed in its repository, then its gitlink in NekotineCore (`git add paper-junit-server`), then NekotineCore's gitlink here (`git add NekotineCore`) in the same Vi6 PR as any change to either.
- Tests: the plain JUnit suite (`src/test/java`, runs under `build`) holds pure-logic tests with no running server and no `Ioc` (config validation, the round-completion seam); it may load Paper API and Configurate types, which are on its classpath. `src/integrationTest/java` holds tests that run inside a real Paper server and use Vi6/Core types directly (`Ioc.resolve(...)`, `PaperServer.onMain(...)`).
- `test-bundle/` is the integration-test server folder. Only its `README.md` is tracked, and it lists what goes in; fill it locally from the dev server and keep it in line with production.
- `datapacks/` is bundled into the jar by `shadowJar`; `resourcepacks/` is published separately (below).

## Running and verifying

- Requires JDK 25 installed locally — the toolchain is pinned to 25 with no resolver, so Gradle cannot download it. Use the wrapper (`gradlew.bat` on Windows).
- Bare `gradlew` runs the default `out` task: `spotlessApply` + `shadowJar`, then copies the jar to `Vi6CleanJarOutputPath` from `~/.gradle/gradle.properties`, or `build/dist/` without it. Dropping it into a server's `plugins/update/` restarts that server: `Vi6Main` starts NekotineCore's `UpdateFolderRestart`, which watches the update folder and calls `Bukkit.restart()` (needs `restart-script` set in `spigot.yml`, or the server just stops).
- `gradlew build` runs `spotlessCheck` and fails on formatting drift or wildcard imports — run bare `gradlew` first so Spotless fixes them.
- `gradlew test` (also run by `build`) runs the plain suite. `gradlew integrationTest` stages `test-bundle/` plus the fresh shadow jar into `build/it-server/` and boots one in-process server for the run; `build` and `check` never run it, and it fails if `test-bundle/` is missing or Vi6Clean is not loaded or disabled. `Vi6Main.onEnable` only logs its exceptions, so a half-failed enable boots fine; `Vi6SmokeIT` checks that enable completed. Gameplay not covered by tests still needs the dev server.
- The integration server ticks at 1000 TPS, as fast as it can (`paperJunitServer { tickRate }` in `build.gradle.kts`; `-Pvi6.itTickRate=20` for the vanilla pace). Measure game time in ticks, never wall clock. Async work (path searches, chunk loads) spans far more ticks than on a real server, like a slow machine would: a test's result must not depend on how long it takes, and state a test thread sets up (loaded chunks) may be gone a few ticks later.
- Fix sessions working in parallel never run Gradle themselves: one run after all of them land.
- The `minecraft-rcon` MCP server (`.mcp.json` → `.claude/mcp/minecraft-rcon/`) runs commands on the dev server over RCON and reads its log; it needs `npm install` there and a gitignored `config.local.json` with the RCON password and log path (see its `README.md`).
- Dependency locking is on: lock state is required after changing dependencies, or resolution fails. A full `gradlew --write-locks` re-resolves `26.2.build.+` and `11.2.+` and moves the dev bundle and CommandAPI; prefer `gradlew dependencies --configuration <name> --update-locks <group>:*` for just what changed, and review the lockfile diff.
- `.github/workflows/gradle.yml` is a disabled legacy pipeline kept for reference (it triggers on a nonexistent `master` branch) — don't fix or re-enable it. `ressourcepacks.yml` is live: a push to `main` touching `resourcepacks/**` republishes the zips to the `dev` release.

## Conventions that differ from defaults

- French and English are used interchangeably in code, logs and text — either is fine; don't translate existing text.

## Known pitfalls

- `docker/` is a stale, tracked server snapshot (temurin 21, Paper 1.20.4, expects a `-coreShaded` jar Gradle no longer produces) — don't use `docker build`, and don't treat `docker/plugins/Vi6Clean/` as source; edit `src/main/resources/` instead.
- `override-config: true` overwrites server copies of `config.yml`, `tools/*.yml` and `koths/*.yml` with the jar defaults when they load (boot for config and tools, each game for KoTHs), so hand-edits on the server are lost — tune in `src/main/resources/`; with `override-config: false` server copies only gain missing keys and keep their old values, so delete a copy to pick up a changed default.

<!-- /bmad:context -->

## Code style

- Keep the number of hops low: a reader follows a behaviour from top to bottom in one place, starting at its entry point (event handler, tick, command). Guard clauses with early return first, then the action inline.
- Don't extract a function that is called only once; write the code where it is used, with a short `// SECTION` label if the method gets long. Extract only when at least two places call it, when its name is a game or domain concept that other classes use (e.g. `thiefLeaveMap`), or when a framework or API requires it (overrides, hooks, callbacks).
- Exception: when one tick chooses between several distinct behaviours (walk, gap jump, climb, swim), give each its own method, even if called once. Each must read top to bottom.
- No interface with a single implementation, no wrapper that only forwards calls and no dispatch layer, unless there is a concrete need today.
- Choose names good enough that the code needs no documentation. Comment only what the code cannot say: an external fact or measured value, a workaround and its link, a threading or ordering constraint, the reason behind a surprising choice.
- Apply this to the code you write or modify; don't refactor unrelated existing code. Before finishing, reread your diff: inline the single-use private functions it adds that don't meet these criteria, and delete the comments it adds that repeat the code.

## Closing and adding stories

- Before a story is marked `done`, every review finding marked "defer" is in `_bmad-output/implementation-artifacts/deferred-work.md`, including those in separate `review-*.md` files.
- A fix for a defect may join the current epic. A new ability goes to a later epic, unless the human decides otherwise in a sprint change proposal that looks at the whole epic.

## How often to run the tests

- Full checks run once per story, on the final code, after the review fixes: `gradlew build` and the full `integrationTest` in each repository the story changes.
- The full route sweep (`gradlew integrationTest -Pvi6.fullSweep --tests '*Vi6RouteSweepIT'` in Vi6Clean) runs once when movement changes: `PathWalker`, the path search, bot physics or a brain's rules.
- The measurements of Minecraft's physics in NekotineCore only run with `-Pnekotine.measurePhysics`. Run `ParkourReachIT` (about 4 minutes) once when `PathWalker`, the path search, bot physics or the Paper version changes; the table of `SneakHopIT` (about 2 minutes) and the swim measurements of `SwimReachIT` (a few seconds) when bot physics or the Paper version changes.
- New or changed test classes run 3 times in a row, those classes only (`--tests '*ClassIT'`). While working, run only the classes a change touches.
- A failure is never dismissed by a green rerun: run it alone and explain it, or record it in Vi6Clean's `_bmad-output/implementation-artifacts/deferred-work.md`.
- A finding which says a test may pass or fail wrongly is settled when it is found, never deferred.
- Once per epic, in its last story, everything runs 3 times in a row, the full sweep and `ParkourReachIT` included. This replaces "3 runs in a row" in the criteria of single stories, new or changed test classes aside.
