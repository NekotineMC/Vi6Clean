---
title: 'Bots say in chat when they cannot play, or play degraded'
type: 'feature'
created: '2026-12-25'
status: 'in-review'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: '5dbc079 (Vi6Clean), 2bdd4bc (NekotineCore)'
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** A bot that is stuck, or whose brain stopped after an error, stands still and nothing tells the players why. They wonder, instead of knowing that this bot is out of play.

**Approach:** The bot says so in its own chat, in general terms, and the server log gets the details. What it recovers from by itself it does not announce.

## Boundaries & Constraints

**Always:** Messages are real chat packets of the bot (NFR1), in French as the rest of the game's chat. They name no exit, entrance, artefact, room or position; the log line does. No cap per problem or per round. Brain code stays in `fr.nekotine.vi6clean.bot` (AD-12).

**Never:** Announce an exit no bot reaches by design of the map (Couloir). Announce a new search, a new goal, or a guard that gives up on a thief. Change how bots play.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior |
|----------|--------------|---------------------------|
| Brain threw | Any phase | "Une erreur m'a arrêté, je ne peux plus jouer." once, the existing error line |
| Thief with no way in | Entering, 5 walks in a row end short of their goal | "Je n'arrive pas à entrer dans la carte, je ne peux pas jouer." once, a warning line |
| Bot shut in | Guard, or thief inside, 5 such walks | "Je ne trouve plus de chemin, je suis bloqué et je ne peux plus jouer." once; again if it got out and is shut in anew |
| Exit out of reach | A leaving thief: no way at a walk nor at its fastest | "Certaines sorties me sont inaccessibles, je risque de moins bien jouer." and it tries the next exit |
| Every exit out of reach | Each tried once | The line above for each, then "bloqué", then nothing |
| Couloir | Nearest exit, tried first | Nothing |
| Recoverable | A goal with no way, then one reached; a search too slow to answer | Nothing |
| Out of stamina | A thief that could not ask for a way at its fastest | Nothing about exits |

</frozen-after-approval>

## Decisions

No question was left for the user: the brief and the records settle what players see.

- **"Degraded" is a usable exit out of reach.** Every spawn of Solar Industries gets in, and the game lets a thief in by any entrance, so a bot has no notion of an unreachable entrance: it gets in, or it is blocked. Couloir is told apart without its name: it is the only exit with no spot inside its box (`ExitSpot.through()` is set).
- **"Blocked" is a count of walks, not of ticks**, so it does not depend on how long a search takes. About one goal in 11 has no way to it on this map, so 5 in a row happen by chance about once in 160 000 picks. A walk with no path at all does not count: the search was too slow. A leaving thief is blocked once it has failed as many walks as there are exits, 5 at least.
- **No cap, no repetition.** A blocked bot says so when it becomes blocked, and nothing more until it gets somewhere.
- A shut-in guard is included: the story's aim is a bot that stands still, whatever its team.

## Code Map

- `NekotineCore/bots/.../Bot.java`, `internal/BotBody.java` -- `sendChat`, next to `sendCommand`; nothing could send chat before.
- `Vi6Bots.java` -- `onBotTick` catches a brain's error; `report` logs and speaks.
- `RoamingBrain.java` -- the walk that ended last tick is judged once, in `tick`.
- `PaceUp.java` -- `noWay`: neither pace has a way. `RoamAreas.ExitSpot` -- gains the exit's name, for the log.
- `Vi6PaceUpIT.java` -- `roam` closes cells to the searches; `ChatCapture` hears chat.

## Open work that names this story

- [x] `deferred-work.md`, chat report entry (human request 2026-12-13): closed here.
- [x] `epic-3-retro-item-5`, and the Story 3.1 entry it removes: done here.
- [x] `epic-7-retro-item-21`: done here, in `AStarPathFinder`'s Javadoc and both READMEs.
- [x] `epic-7-retro-item-24`, its second half (`epic-3-retro-item-5`): done here. The first half is Story 8.1's; the item stays open.
- [x] Epic 7 retrospective F7 (a leaving thief still tries Couloir): it still does, silently.
- `deferred-work.md`, a thief knocked out through a closed exit: not fixed (human decision 2026-12-24). Every walk of such a thief fails, so it now says that it is blocked.
- Specs 7.17, 7.21 and 7.22 name 8.3 as a non-goal only.

## Tasks & Acceptance

- [x] NekotineCore: `sendChat`, its test in `BotHandsIT`, README, `AStarPathFinder` Javadoc.
- [x] Vi6: the four messages, `Vi6BotReportIT`, `ChatCapture`, the assertion in `Vi6BotBrainIT`, `PaceUpTest`.
- [x] `Vi6PhaseMachineBotIT`: stealing and leaving are closed right after the entry and the steal, and open after the shortened delay.
- [x] `SPEC.md` non-goal amended, coverage table, spine table, README, sprint records.

**Acceptance Criteria:** those of Story 8.3 in `epics.md`.

## Implementation Notes

- Implemented in the session that planned it, not in a subagent.
- A server with `online-mode` and `enforce-secure-profile` both on refuses unsigned chat. The dev server has both off.
- A fleeing thief is not covered: while it may not leave, every exit is refused by rule, and a flight ends by itself.

- Final checks, 2026-12-25: NekotineCore `build`, `integrationTest` 290 passed (8 measurements skipped by flag), `BotHandsIT` 3 of 3. Vi6Clean `build`, `integrationTest` 224 passed (full sweep skipped by flag), changed classes 3 of 3. One of the first three runs failed in `Vi6PhaseMachineBotIT`: the new sampler was stopped before the tick that showed the gate open. The test now waits for the sample.
- In the full run, one bot outside `Vi6BotReportIT` spoke: a guard `Vi6ChaseIT` leaves on a roof. The soak games had no message.

## Spec Change Log

## Review Triage Log

Pass 1, 2026-12-25: three reviewers in parallel. B: blind, E: edge cases, V: verification gaps.

| # | Finding | Verdict | Route and evidence |
|---|---------|---------|--------------------|
| 1 | B, E, V: a halt (fight, flight) or the start of a leave clears the count, so a blocked bot repeats itself without having moved | medium | patch: `blocked` lives until the bot gets somewhere or the round changes; tested with a halt and with a thief let out |
| 2 | B, E: an arrival at an exit that does not let the thief out clears the count, so exits are announced for ever | medium | patch: while leaving, an arrival clears nothing |
| 3 | B, E: a steal does not clear the count | low | patch: one line |
| 4 | E, V: `noWay` stays set when the walker later finds a way | low | patch: cleared on a path that reaches |
| 5 | B, E: a search that fails each time leaves the bot silent; the comment says only "too slow" | medium | comment patched; the silence deferred: the finder logs each failed search, and no way is known to tell slow from failed through `PathWalker` |
| 6 | B: a bot the library marks FAILED says nothing | low | documented in the README: it sends no packet any more |
| 7 | B: the blocked line does not name the last exit, and "depuis" is where the walk stopped | low | patch: both |
| 8 | B: "too early" assertion of the blocked thief races with the server | medium | patch: counted on the main thread at the tick of the report |
| 9 | V1: nothing pins that the brain asks `noWay` | medium | patch: `aTiredThiefSaysNothingOfAnExit`, `PaceUpTest` |
| 10 | V2, B: the leaving limit, the exits named and the silence on Couloir are not pinned | medium | patch: exact count, each exit once, exact chat |
| 11 | V3, B: a walk with no path is not pinned | medium | patch: `aBotWhoseSearchesAreTooSlowSaysNothing` |
| 12 | V4: the clearing at the start of a leave is not pinned | medium | patch: the shut-in thief fails 3 walks before it may leave |
| 13 | B: the README hides the limit of a map with more than 5 exits | low | patch |
| 14 | B: the adopter guide lists no chat | low | patch; the guide is rewritten in Story 8.2 |
| 15 | B: `last_updated` is in the future | low | patch |
| 16 | B: no area at all, or no exit with a spot, is silent | low | rejected: a map set up wrong, every bot idles from its first round |
| 17 | B, E: an exhausted node budget or an unloaded chunk reads as no way | low | rejected: the thief does go to another exit, which is what the message says; the log now says "aucun chemin" |
| 18 | B: a tired thief may fail 5 walks that need a sprint | low | rejected: 1 goal in 9 has no way at a walk, so about once in 50 000 picks |
| 19 | B: the 1 in 11 holds for one map and assumes independence | low | rejected: the Javadoc names the map |
| 20 | B: a blocked bot that recovers does not say so | false | the story asks for no such message, and nothing contradicts its next moves |
| 21 | E: a shut-in thief with a guard always in sight does not count its flights | low | rejected: under the no-leave rule every flight ends short, so they prove nothing |
| 22 | E: with fewer than 5 exits the same exit is announced again | low | rejected: no cap per problem (human decision 2026-12-13); 4 messages at most |
| 23 | E: 12 exits failing at once may pass the spam limit | low | rejected: such a thief is blocked, and silent, before it may leave |
| 24 | E: a thief that falls back from an unreachable entrance says nothing | false | the game lets it in by any entrance and the brain picks none; see Decisions |
| 25 | E: a tired thief skips exits without a word | false | intended, now in the README |
| 26 | B: the Epic 3 entry of `deferred-work.md` stays in the list once closed | false | closed entries stay there with a note, as the others do |
| 27 | Own finding: exact counts depended on a search answering within 40 ms | medium | patch: the class runs at 100 TPS |

## Verification

- `gradlew build` in both repositories.
- `gradlew integrationTest` in both repositories, in full, once, on the final code.
- `gradlew integrationTest --tests '*Vi6BotReportIT' --tests '*Vi6BotBrainIT' --tests '*Vi6PhaseMachineBotIT'` 3 times; `--tests '*BotHandsIT'` in NekotineCore 3 times.
- No route sweep: neither a walk nor a search changes.
