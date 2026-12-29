# Refactors

101 refactors and fixes from two reviews, 23 to 25 December 2026, one file each. Every file gives the context, what needs to change, why, and how to check it.

- **Working on the bots?** Start from [bot-branch.md](bot-branch.md). It gives the order and the rules for an orchestrator agent.
- **Line numbers** are from Vi6Clean `c45d154` and NekotineCore `8dc950c`. Epic 8 will move many of them, so search by name.
- **Numbers are names, not an order.** 55 to 101 come from the second review.
- **When an item changes status,** update its file and its row here.
- **Finished items** (done, closed, rejected) have no file any more. Their links go to git at commit `7316072`.

## Rules from the owner

1. **NekotineCore is a library, not a part of Vi6Clean.** "Vi6Clean does not use it" is never a reason to remove something from it. This rejected 04 and reshaped 03, 34 and 39.
2. **The bot refactors run between Stories 8.5 and 8.2** (2026-12-25), on the `bot` branch: the test faults, then 01, then 02. **The older code waits for the end of Epic 8.** 53 and 54 were covered by Story 8.5.
3. **The test faults 74, 75, 77 and 78 come first** (2026-12-25).

## Status words

| Word | Meaning |
|---|---|
| Ready | Can start once what it depends on is done: after Story 8.5 for the bot branch, after Epic 8 for the older code |
| Test fault | A test that may pass or fail wrongly. Fixed first, right after Story 8.5 |
| In 8.5 | Story 8.5 covers it, inside Epic 8. Check afterwards what is left |
| Closed | Nothing left to do. The file says why |
| In 01 | Done as part of 01, never alone |
| Parked | Needs a measurement, a decision or a reason first |
| Habit | Applies while doing other work |
| Rejected | Do not pick up |

Evidence is in each file. Most bugs were confirmed by reading the code, not by playing. Reproduce a bug with a test before you fix it, above all one marked *suspected*.

Some fixes change the balance of the game: 28, 60, 61, 68 and 84. Tell the person who balances it.

## Bot branch: navigation

| # | Refactor | Status | Effort |
|---|---|---|---|
| [01](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/01-path-carries-move-geometry.md) | The path carries the geometry of its moves | Done, Story 9.4 | Large |
| [02](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/02-track-as-a-list-of-points.md) | `Track` becomes a list of points | Done, Story 9.5 | Medium |
| [03](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/03-plain-paths-read-in-one-place.md) | Plain paths are read in one place | Done, Story 9.6 | Small to medium |
| [04](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/04-remove-unused-jumps-rejected.md) | Remove the jump types the map does not need | Rejected |  |
| [05](05-block-known-bad-moves.md) | Block the moves known to fail on a map | Parked | Small to medium |
| [06](06-cache-the-block-grid.md) | Cache a map's block grid between searches | Parked | Medium |
| [07](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/07-physics-package.md) | Move the movement physics into its own package | Done, Story 9.8 | Small |
| [08](08-navigation-module.md) | Make navigation its own Gradle module | Parked | Medium |
| [09](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/09-shared-body-constants.md) | One source for the body's size and the heading formula | Done, Story 9.14 | Small |
| [10](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/10-one-search-entry-point.md) | One way to start a search | Done, Story 9.7 | Small |
| [53](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/53-astarsearch-comments.md) | Clean up the comments of `AStarSearch` | Closed by 8.5 | Medium |
| [54](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/54-expand-by-standing-place.md) | Split `expand` by where the body stands | Closed by 8.5 | Medium |

## Bot branch: control and brains

| # | Refactor | Status | Effort |
|---|---|---|---|
| [11](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/11-keys-for-this-tick.md) | One "keys for this tick" record | Done, Story 9.13 | Medium |
| [12](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/12-roaming-brain-states.md) | `RoamingBrain` names its states | Done, Story 9.10 | Medium |
| [13](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/13-split-chase-brain.md) | Split `ChaseBrain` into a guard and a thief brain | Done, Story 9.9 | Medium |
| [14](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/14-test-switch-in-bot-body.md) | Take the test switch out of `BotBody` | Done, Story 9.11 | Small |
| [99](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/99-bots-unchecked-reflection.md) | The bots' only reflective access is not checked at start | Done, Story 9.11 | Very small |

## Bot branch: tests and branch

| # | Refactor | Status | Effort |
|---|---|---|---|
| [74](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/74-walk-tests-hide-exceptions.md) | Walk tests stay green when the walker throws | Done, Story 9.1 | Small |
| [75](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/75-keep-alive-test.md) | The keep-alive test no longer tests keep-alives | Done, Story 9.1 | Small |
| [76](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/76-pin-the-hop-records.md) | Pin what a hop records, before changing it | In 01, first commits | Medium |
| [77](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/77-tests-that-depend-on-speed.md) | Tests whose result depends on the speed of the machine | Done, Story 9.1 | Medium |
| [78](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/78-checks-that-can-be-skipped.md) | Tests that can pass without checking anything | Done, Story 9.1 | Small |
| [79](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/79-split-the-large-tests.md) | Split the largest test files | Done, Story 9.2 | Medium |
| [80](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/80-search-prices-tested-twice.md) | The search's prices are tested in two suites | Done, Story 9.3 | Small |
| [49](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/49-walker-tests-with-real-moves.md) | Walker tests describe real moves | Done, Story 9.4 | Medium |
| [50](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/50-measurements-on-request.md) | Physics measurements run only on request | Done, Story 9.12 | Small |
| [51](51-route-sweep-as-reference.md) | The route sweep is the reference for every movement refactor | Habit |  |
| [52](52-test-names-and-helpers.md) | Tests that can be read without the story | Habit |  |
| [33](33-merge-bot-into-main.md) | Bring `bot` back into `main` | After the bot refactors | Medium |

## Older code: bugs players can meet today

| # | Refactor | Status | Effort |
|---|---|---|---|
| [59](59-game-commands-without-permission.md) | Any player can change team or stop the game in the middle of a round | Ready | Very small |
| [55](55-tools-of-a-player-who-left.md) | A player who dies, escapes or disconnects keeps his tools working | Ready after 65 | Small to medium |
| [56](56-dropping-an-active-tool.md) | Dropping a tool that is placed or active breaks it | Ready | Small |
| [37](37-smokepool-without-owner.md) | A smoke pool without its owner fails on every tick | Ready | Very small |
| [57](57-effects-belong-to-one-tool.md) | An effect given by a tool must end with that tool | Ready | Small to medium |
| [58](58-emp-side-effects.md) | An EMP gives, keeps or breaks the wrong things | Ready | Small |
| [65](65-selling-pants-while-crawling.md) | Selling the Pants while crawling fails, and can block the next game | Ready | Very small |
| [63](63-majordom-undoes-protections.md) | The Majordom undoes the map's protections | Ready | Very small |
| [82](82-items-not-removed-from-off-hand.md) | Items in the off hand are never removed | Ready | Very small |
| [60](60-round-leaves-speed-and-night-vision.md) | A round leaves its speed and night vision on players | Ready | Small |
| [62](62-steal-timers-overlap.md) | Steal timers overlap, so a thief may steal too early | Ready | Very small |
| [64](64-tazer-hits-armour-stands.md) | The Tazer hits invisible armour stands | Ready | Very small |
| [66](66-return-instead-of-continue.md) | Three tools stop at the first owner, and the Scout draws in the wrong place | Ready | Very small |
| [67](67-forcefield-count.md) | A force field removed by another guard is lost for its owner | Ready | Small |
| [68](68-cactus-reaches-too-far.md) | The Cactus hurts thieves outside the map and triggers other tools | Ready | Very small |
| [69](69-warner-picks-any-artefact.md) | The Warner may watch the wrong artefact, and its eyes never turn | Ready | Very small |
| [61](61-invisible-footprints.md) | The footprints of an invisible thief almost never appear | Ready | Very small |
| [28](28-tick-timers-run-slow.md) | Tick timers fire one tick late, every time | Ready | Very small |
| [29](29-shadow-loops-and-range.md) | `ShadowHandler` removes tools while looping, and compares the wrong range | Ready | Small |
| [16](16-artefact-counted-twice.md) | A stolen artefact may be counted twice | Ready, suspected | Small |
| [31](31-phase-setup-failure-blocks-the-game.md) | A phase that fails to start blocks the game | Ready | Medium |
| [84](84-default-attributes-are-wrong.md) | Players get the wrong base attributes | Ready | Small |
| [85](85-snapshots-that-do-not-restore.md) | Snapshots that do not give everything back | Ready | Small |

## Older code: tools

| # | Refactor | Status | Effort |
|---|---|---|---|
| [22](22-emp-code-in-every-tool.md) | Move the EMP code into `ToolHandler` | Ready after 58 | Medium |
| [23](23-tasks-that-outlive-the-round.md) | Delayed tasks must end with the round | Ready | Medium |
| [24](24-one-broken-tool-stops-the-others.md) | One broken tool must not stop the others from loading | Ready | Small |
| [25](25-code-defaults-differ-from-yaml.md) | Tool settings: one default, not two | Ready after 24 | Medium |
| [26](26-settings-that-do-nothing.md) | Three settings do nothing | Ready | Very small |
| [42](42-tool-use-checks.md) | One entry point when a tool is used | Ready, easier after 22 | Medium |
| [43](43-range-preview.md) | One helper to preview a tool's range | Ready | Small |
| [44](44-cooldowns-per-tool.md) | A cooldown belongs to a tool, not to a material | Ready | Medium |
| [45](45-scanner-written-twice.md) | `ScannerHandler` is written twice | Ready | Small |
| [46](46-bush-rewrites-its-item.md) | `BushHandler` works out its state once | Ready | Small to medium |
| [71](71-work-on-every-tick.md) | Tools that work on every tick for nothing | Ready | Small |
| [73](73-settings-only-in-the-code.md) | Tool settings that exist only in the code | Ready | Very small |

## Older code: game

| # | Refactor | Status | Effort |
|---|---|---|---|
| [15](15-artefact-status.md) | Give an artefact a real status | Ready | Medium |
| [17](17-map-data-and-match-state.md) | Separate a map's settings from the state of a match | Ready after 15 | Large |
| [18](18-in-map-phase-does-too-much.md) | `Vi6PhaseInMap` does too much | Ready after 15 | Large |
| [19](19-in-map-player-wrapper.md) | `InMapPhasePlayerWrapper` mixes rules, timers and display | Ready | Medium |
| [20](20-game-settings-dialog.md) | Move the settings dialog out of `Vi6Game` | Ready | Small |
| [21](21-small-leftovers.md) | Small leftovers in the phases | Ready | Very small |
| [27](27-koth-effects-listed-twice.md) | KoTH effects are listed by hand, twice | Ready | Small |
| [72](72-koth-effects-one-class.md) | The three KoTH effects are one class copied three times | Ready | Small |

## Older code: NekotineCore

| # | Refactor | Status | Effort |
|---|---|---|---|
| [70](70-status-effect-module-traps.md) | `StatusEffectModule` can lose an effect or fail while looping | Ready | Small |
| [30](30-item-tags-compared-by-identity.md) | Item tags are compared with `==` | Ready | Very small |
| [83](83-map-add-and-remove-commands.md) | `/map add` and `/map remove` do nothing | Ready | Small to medium |
| [88](88-map-files-can-be-lost.md) | Map files: edits can be lost, and broken files load as empty | Ready | Small |
| [89](89-map-serializer-loses-data.md) | The map serializer loses data without a word | Ready | Medium |
| [87](87-text-builder-crashes-on-short-lines.md) | The text builder crashes on a line shorter than its placeholders | Ready | Small |
| [92](92-menus-protect-and-find-clicks.md) | Menus: items can be taken, and clicks go by the look of an item | Ready | Medium |
| [86](86-players-kept-after-they-leave.md) | Players are kept in memory after they leave | Ready | Very small |
| [40](40-glow-module-forgets-nobody.md) | `EntityGlowModule` keeps players who left | Ready | Small |
| [41](41-auto-restart-too-early.md) | The automatic restart may be too quick | Ready, suspected | Small |
| [38](38-observable-collection-notifies-twice.md) | `ObservableCollection` notifies twice for a group | Ready | Very small |
| [39](39-asyncpipeline-sync-callback.md) | `AsyncPipeline.sync` with an error callback is not sync | Ready | Very small |
| [96](96-block-patches.md) | Two ways to patch a block, two different results | Ready | Small to medium |
| [101](101-is-on-ground-means-two-things.md) | `IsOnGround` means two different things | Ready | Very small |
| [100](100-core-assumes-vi6-and-protocollib.md) | Core still assumes Vi6 and ProtocolLib | Ready | Small |
| [98](98-item-builder-reuse.md) | `ItemStackBuilder` cannot safely be used twice | Ready | Very small |
| [97](97-usable-traps.md) | `Usable` has three traps | Ready | Very small |
| [93](93-toolbar-layout.md) | The toolbar layout draws outside its area | Ready | Small |
| [94](94-one-list-of-running-things.md) | The same double list, written four times | Ready | Medium |
| [95](95-shape-helpers-change-their-input.md) | Shape and vector helpers change what they are given | Ready | Very small |
| [90](90-damage-module-bugs.md) | The damage module can loop forever and heal its target | Ready | Small |
| [91](91-modules-broken-on-this-version.md) | Two modules fail on the current Minecraft version | Ready | Small |

## Older code: project

| # | Refactor | Status | Effort |
|---|---|---|---|
| [32](32-build-on-a-fresh-machine.md) | The project must build on a fresh machine, and by itself | **Ready, urgent** | Small |
| [34](34-dead-weight.md) | Remove what nobody uses | Ready | Small |
| [81](81-core-tests-commented-out.md) | Five test files of Core are commented out | Ready | Medium |
| [35](35-three-configuration-systems.md) | Three ways to read settings | Parked | Large |
| [36](36-service-locator.md) | Dependencies hidden behind `Ioc.resolve` | Parked |  |
| [47](47-item-building.md) | Items are built in four ways | Parked, after 98 | Medium |
| [48](48-text-building.md) | Texts are built in three ways | Parked | Large if done at once |

## What the reviews did not read

- **Vi6Clean and NekotineCore:** every class was read, most by a subagent whose findings were then checked in the code.
- **Tests:** the helpers and some classes were read in full. Of the largest test files, a quarter to two thirds was read.

## Older refactoring notes

`_bmad-output/refactoring-opportunities.md` and `refactoring-tasks.md` date from before these reviews and are partly done. Four of their open tasks are covered here with newer evidence: task 2 by 22, task 3 by 18, task 6 by 20 and task 8 by 73.
