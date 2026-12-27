---
title: "A bot's keys are one record"
type: 'refactor'
created: '2026-12-27'
status: 'in-progress'
context: []
---

## Intent

**Problem:** a bot's movement keys are eight controls, each written through five classes. Keys persist from tick to tick, so a caller that writes only some of them keeps whatever was held before.

**Approach:** item [11](../refactors/11-keys-for-this-tick.md). One immutable record, `MovementKeys`, holds the keys of a tick. The port, the arbiter and the body take it in one call, and a key it leaves out is released.

**Non-goals:** any change in the keys Vi6's bots press; the look, the hands and the slot; the adopter guide, which Story 8.2 rewrites.

## Decided by the human, 2026-12-27

1. AD-4's Movement row becomes: "the movement keys of a tick, written whole: heading (yaw), forward/back, strafe, jump, sneak, sprint. A key left out is released".
2. The eight movement setters of `BodyControls` become one, `setMovement(MovementKeys)`. This breaks other projects that call or implement it.
3. `Bot` keeps its single setters and getters, for simple scripts, and gains `setMovement`.
4. The same pull request corrects AD-6: "what follows from its own line, such as whether that line meets the pillar, and from the edges of the plate it leaves, stays its question".

## What is there today

Read again on NekotineCore `ce99425` and Vi6Clean `3cd86f5`. Shipped code writes movement keys in four places:

| Where | Writes |
|---|---|
| `PathWalker.writeMovement` | All eight, on every tick it moves the body |
| `Vi6Bots.release`, when a brain fails | All eight released, at `BRAIN` priority |
| `RoamingBrain.leave`, the push through an exit | Heading and forward, on `Bot`. The walk has arrived, so the walker released the rest the tick before |
| `RoamingBrain.releasePush` | The same two, released, on `Bot` |

`MeleeController` and `GuardBrain` write no movement key.

## Shape

- **`MovementKeys`**, a public record in `fr.nekotine.core.navigation`: `heading` (`null` to follow the look), `forward`, `backward`, `left`, `right`, `jump`, `sneak`, `sprint`. `NONE` holds no key. Its constructor refuses a heading that is not finite; the checks of the arbiter and of `BotBody` go, and with them the bot's name in that message.
- **`with` methods**, one for each key, so that nobody has to count booleans: `MovementKeys.NONE.withHeading(yaw).withForward(true)`. All eight have a caller, the single setters of `Bot`.
- **`BodyControls.setMovement(keys)`** replaces the eight setters. `null` is refused when called.
- **`ControlArbiter`** records it as one write of the movement group. Its rules do not change: two writes of the winning priority are both replayed, in order, so the last one stands.
- **`BotBody`** holds one `MovementKeys`. A single setter of `Bot` replaces one key in it, the getters read it, `setMovement` replaces it whole, and failing the bot sets it to `NONE`.
- **`PathWalker.writeMovement`** builds the record with its constructor, in that one place: one object for each tick, where a chain of `with` would make up to eight.
- **`RoamingBrain`** pushes with `Bot.setMovement`, **`Vi6Bots.release`** writes `NONE`.

## What changes for a caller

- At one priority in one tick, two partial writes added up. Now the last whole write counts. No shipped code writes twice.
- Keys still persist until the next write. Only the keys which that write leaves out no longer do.
- A direct write on `Bot` still ranks below every port priority. A port write now replaces all the keys, so a direct write of another key in the same tick no longer survives it.

## Tasks

Stage 1, while Story 8.6 changes `PathWalker` in another session. No Gradle run.

- [x] `PathWalkerFixture`: its recorder holds the movement keys as a bot does, and `applied()` gives the keys held at the end, in a fixed order, instead of the calls. Its own commit, tests only. No test and no expected key changes.

Stage 2, once Story 8.6 is merged:

- [ ] Take `origin/bot` in, in both repositories.
- [ ] Before any shipped code changes: the test-only commit green, and the reports of a full sweep kept as the baseline.
- [ ] `MovementKeys`, `BodyControls`, `ControlArbiter`, `BotControlPort`, `BotBody`, `Bot`; then `PathWalker`; then `RoamingBrain` and `Vi6Bots`.
- [ ] Tests that write single keys on the port move to whole writes: `ControlArbiterTest`, `BotControlPortIT`. Tests that use `Bot`'s single setters stay as they are.
- [ ] New tests: a write releases the keys it leaves out, on the arbiter and on a bot on the server; the record refuses a heading that is not finite; a single setter of `Bot` leaves the other keys held.
- [ ] AD-4 and AD-6 in `ARCHITECTURE-SPINE.md`, in the words above. The French `README.md` of NekotineCore, which lists the setters, names `setMovement`.
- [ ] The API changes in the notes for Story 8.2 (`epic-9-api-changes.md`).
- [ ] Independent review of the diff, its findings fixed.
- [ ] Final runs, then `review` in `sprint-status.yaml`, and one pull request in each repository.

## Proof

- The reports of the full sweep are the same as the baseline's, byte for byte. `*-traces.txt` holds the keys of every tick.
- Old and new walker in lockstep, as in Story 9.5, comparing the keys held at the end of each tick.
- As the last story of the epic, on the final code, 3 times in a row: `gradlew build` and the whole `integrationTest` in both repositories, the full sweep, and `ParkourReachIT` with `-Pnekotine.measurePhysics`.

## Corrections to the draft

- **One expectation does change.** The draft said that what the tests expect stays. `BotControlPortIT.higherMovementWriterKeepsTheLowerPersistedKeys` holds forward, then has the brain write sneak only, and expects forward to stay held. That is the accident this story removes: it will expect forward released. `ControlArbiterTest.higherWriterSettingOneKeyDropsLowerMovementWrites` keeps its meaning, with whole writes.
- **The arbiter needs no change of its rules** for the last write to count: it already replays in order.
- **Every key needs its `with` method**, because `Bot`'s setters use them all.

## Reads that cover more than one tick

The fixture used to give the writes of all ticks since the last read; it now gives the keys at the end, so a check over several ticks would see less. Every read in the five `PathWalker*Test` classes was looked at with a script, their helper methods by hand. Five cover more than one tick, and all five throw the result away, to start afresh (`PathWalkerHopTest` 513, `PathWalkerTest` 229, 328 and 1430, `PathWalkerWaterTest` 852). No check loses anything.

## Open work

`deferred-work.md` and the open action items of `sprint-status.yaml` name neither Story 9.13 nor Epic 9 as a whole. The entries that stories of Epic 9 left open, and those that touch a bot's keys, are all non-goals:

| Entry (source spec) | Why not here |
|---|---|
| 9-3: a jumped rise of less than a block is refused under a low ceiling | The search |
| 9-4: the brake in the air drops a diagonal landing beside posts short | Story 8.6 |
| 9-4: seven entries on hops that miss or are never made (round a pillar, onto a trapdoor plate, past a ladder, up beside posts, under a slab or a trapdoor) | Fixes to moves or to the search; the keys stay the same here |
| 9-4: a rule that returns a null passage leaves a strayed walk WALKING | A fix to `PathWalker.tick` |
| 9-4: `OneBlockLandingIT.aSprintLandsStraightHops` failed once, not explained | Not caused here. The class runs in the final runs; a new failure there is looked at with this entry in hand |
| 9-10: a thief made a guard while it walks out stands still | A rule of `RoamingBrain` |
| 1-6: a bot's sneak is not sent again when the server cleared it | A fix to what `BotBody` sends |

The two open action items (`epic-4-retro-item-8`, `epic-7-retro-item-24`) belong to Story 8.1.
