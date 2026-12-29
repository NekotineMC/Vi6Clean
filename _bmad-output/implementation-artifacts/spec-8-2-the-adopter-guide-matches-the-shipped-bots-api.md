---
title: "The adopter guide matches the shipped bots API"
type: 'docs'
created: '2026-12-27'
status: 'done'
context: []
---

## Intent

**Problem:** `bots-adopter-guide.md` (in git at `7316072`) was written from the design, before any code existed. It names types that do not exist and misses most of what does.

**Approach:** a new guide in `NekotineCore/bots/README.md`, for a developer who has NekotineCore but not Vi6Clean. It starts with the smallest bot, then has one section per topic. The old file points to it.

**Non-goals:** any change to shipped code; copying the Javadoc; translating the French README.

## Tasks

- [x] Read the shipped API, and check the notes on Epic 9 (`epic-9-api-changes.md`) against it.
- [x] Write the guide: setup, roster and wipe flags, tick event, controls, control port and priority, pathfinder, walker, melee, failures and self-test, tests, limits.
- [x] Build a scratch game from the guide's own setup, with every example in it, and run it on a server.
- [x] Check by script that every type, method and package named exists, and that every example is in the scratch game's sources.
- [x] A reviewer with no part in the writing follows the guide from the start; its findings are fixed.
- [x] Link the guide from NekotineCore's `README.md`, turn the old file into a pointer, update the spine's "Adopter guide refresh".
- [x] `gradlew build` in both repositories, two pull requests, `review` in `sprint-status.yaml`.

## Open work that names Story 8.2

`deferred-work.md` does not name Story 8.2, and no open action item of `sprint-status.yaml` does. Read as well:

| Entry | Here |
|---|---|
| `epic-7-retro-item-21` (finding F5): the Javadoc and the README said bots cannot do what Epic 7 added, "before Story 8.2" | Already `done`. The guide's limits come from the open entries of `deferred-work.md` and the code, not from the old text |
| Spine, "Adopter guide refresh" | Task |
| Spine and `deferred-work.md`, `ClientTrackModule` | Non-goal: listed below as ready to start |
| Epic 3, per-tool tests | Non-goal: listed below as ready to start |
| `deferred-work.md`, limits of bots an adopter meets (item in use not released, slow block breaking, signed commands, hops offered and missed, the 16-block box, the slide past a goal) | Task: told in the guide, shortly. No fix |
| `deferred-work.md`, 7-13: the paperweight lock failure of `:paperweightUserdevSetup` | Task: one line in the setup, since a first build met it. No fix |
| `refactors/100`: the command namespace `vi6`, ProtocolLib needed by everybody | Task: told in the guide. No fix |

## How it was checked

- **Setup and examples:** a scratch game under `build/`, with a clone of NekotineCore as its submodule. The guide is generated from its sources, so all 14 code blocks are text that compiled. On a real server: the first bot walks; the hunter walks to its post, fights, respawns, and stays when its post is in another world; a brain that throws loses its bot; the rule closes a base and opens a gate; a searched path is followed. Two fragments (roster, melee positioning) were compiled only.
- **Names:** a script checks every package, type, method and constant of the library, the relative links and the anchors. No fault.
- **ProtocolLib:** without it, enabling the scratch game fails with `NoClassDefFoundError` on a ProtocolLib class.
- **Builds:** `gradlew build` green in both repositories. No code or test is added to either, so the full `integrationTest` did not run.

## Review, 2026-12-27

One independent reader followed the guide from an empty folder, and wrote four tests of their own. Ten findings, all fixed:

| Finding | Outcome |
|---|---|
| High: the hunter's brain throws, and loses its bot, after a respawn in another world than its post | The example checks the world; section 8 says `walkTo` throws |
| Medium: "the setters of `Bot` hold in a group that nobody writes" is false for the hands | Rewritten: a port write replaces the same control only, one-shots always go |
| Medium: the quoted lock error was not the one met | Any failure on a file named `lock` |
| Medium: the packages of `PaperServer`, `Logger` and `PathResult` could not be found | Named |
| Medium: the hunter follows creative players and other bots | Survival and adventure only; the text tells of other bots and the sword |
| Low-medium: a rule also runs on the main thread, from the walker | Said, with "keep it immutable" |
| Low: a hunter moved after `ARRIVED` never goes back | It walks when more than 2 blocks away |
| Low: `/addbot` worked once | It takes the name |
| Low: errors in the `thenAccept` callback vanish | Said |
| Low: a plain clone leaves the submodules empty | Said |

## Oddities of the API, not changed

- `BotWipe(false, ...)` keeps the player data on disk, but a bot never loads it. Only the statistics and advancements come back.
- The slot is in the hands group. A brain that writes it at `BRAIN` on every tick silently drops every melee hit; the first version of the example did.
- No event says that a bot became `FAILED`: a game has to look.
- `NekotinePlugin` sets the CommandAPI namespace `vi6` for every plugin, and Core does not load without ProtocolLib (`refactors/100`, ready).
- `AStarPathFinder`'s Javadoc links `ParkourReach` without importing it, so that link is dead.

## Ready to start, on the user's word

- **`ClientTrackModule` fixes** (NekotineCore `core`): it never records sneaking on 26.2, for humans too, and does not cancel an untracked player's input packets; then check it with bots. Detail in `deferred-work.md`, first entry of `spec-bots/SPEC.md`.
- **Per-tool tests** for Vi6's 37 tools: Epic 3 tests one, the Portable Teleporter.
