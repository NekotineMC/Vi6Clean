---
title: 'The largest test files are split'
type: 'test'
created: '2026-12-25'
status: 'review'
context: []
---

## Intent

**Problem:** `PathWalkerTest` has over 8,000 lines and `AStarSearchTest` over 6,800, each with its fakes inside. Stories 9.4 and 9.5 edit both, and a reviewer could not see what changed. Three hop tests on a server hold a copy of the same runner.

**Approach:** Item [79](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/79-split-the-large-tests.md), in NekotineCore. A move with no other change.

**Non-goals:** renaming tests, rewriting comments, changing an expectation, removing a test, the prices tested twice (Story 9.3), any shipped code.

## Settled

- The fakes of each big test (world, body, grids, path fixtures and their helpers) become shared test classes of the same package. A fixture used by one subject only stays with it.
- `PathWalkerTest`: hops and water become classes of their own. `AStarSearchTest`: hops. More classes where a file would still hold several large subjects; a class of about 2,000 lines is fine.
- `HopInATurnIT`, `OneBlockLandingIT` and `LandingCeilingIT` share one runner. This part is not a pure move: each keeps its courses, starts, step height, limits and failure messages, and `landing-ceiling/offered.txt` does not change.
- What `Vi6Clean` or another test imports keeps working.

## Proof

- The list of test names (method and row) before and after is the same set, class names aside, all green.
- A script shows that every line of the old unit test files is in one of the new ones, and that the new ones add only package, import, class and visibility lines. What it finds beyond that is listed here.
- For the hop runner: the walks, tick by tick, are the same before and after on a temporary trace.

## What was done

### Unit tests

A script moved whole members (Javadoc, annotations, body) and kept their order.

| Class | Lines | Tests | Holds |
|---|---|---|---|
| `PathWalkerFixture` | 761 | | Fake world, body and finder, `Path`, `Hinted`, helpers several subjects use |
| `PathWalkerTest` | about 2,100 | 101 | Cursor, paces, gap jumps, lines, partial floors, sneaking, drops and rewalks |
| `PathWalkerClimbTest` | 743 | 35 | Ladders, vines, scaffolding |
| `PathWalkerPostTest` | 978 | 42 | Posts, leaf edges |
| `PathWalkerHopTest` | 2,392 | 92 | Hops and missed leaps, with the `Parkour` fixture and all its 67 uses |
| `PathWalkerWaterTest` | 1,422 | 55 | Water, strays, breath |
| `AStarSearchFixture` | 587 | | `Grid`, `Point`, searches, costs and checks several subjects use |
| `AStarSearchTest` | about 1,750 | 84 | Walks, steps, drops, gap jumps, the search's bounds, deep drops |
| `AStarSearchPostTest` | 544 | 32 | Posts |
| `AStarSearchClimbTest` | 809 | 38 | Ladders, vines, scaffolding |
| `AStarSearchHopTest` | 2,487 | 82 | Hops and the plates they use |
| `AStarSearchWaterTest` | 723 | 32 | Water |

The fixtures are abstract classes the tests extend, so no call changed.

Item [79](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/79-split-the-large-tests.md) says where the old lines went. Item [49](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/49-walker-tests-with-real-moves.md) gives the test of each of its 67 lines, and item [76](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/76-pin-the-hop-records.md) the tests of its own.

### Hop runner

`HopRunner` spawns the bodies, clears and searches a course, and walks it from the nine starts. Each test builds its courses, gives its starts and judges its walks. The three tests lose about 340 lines; the runner has 228.

## Proofs

| Proof | Result |
|---|---|
| Test names of `:core:test`, before and after, class names aside | the same 638, all green |
| Every line of the two old files, by script | all there but for the departures below |
| The same, word by word, line breaks aside | gone: 111 `private`, one class name. Added: class headers and two Javadocs |
| Trace of the three hop classes: path, status, and exact position and view on each tick. 2,376 walks, 123,046 lines | old against old, and old against new twice: identical |
| Failure messages, with the lowest height allowed raised by 9 so that every walk fails | the same text in the 9 tests, 2,358 walks |
| `landing-ceiling/offered.txt` | unchanged |

## Departures

- `Point` is a record: its fields are private to its file. 25 lines outside the fixture read `p.x()` where they read `p.x`.
- Spotless joined or broke again the lines this made shorter or longer: six declarations and one assertion.
- `SOME_BLOCK` takes the class loader of `AStarSearchFixture`, not of `AStarSearchTest`.
- Each fixture has a Javadoc of one sentence.
- Four tests on hops left their section for the hop classes, so that their fixtures stay there: `aHopOffAClippedLeafPlateSeamsFromThePlateStill`, `aHopBrakingForAPlateInWaterKeepsItsBrake`, `aParkourLandingPastTheCursorIsNotTakenForAStray` and `noGapJumpTakesOffFromAClimbCell`.
- The Javadoc of `AStarSearchTest` still lists the stories of subjects that moved: comments are not rewritten here.

## Results, 2026-12-25

On the final code, after the merge of `bot` with Stories 9.1, 9.11 and 9.12: `spotlessCheck` and `:core:test` green, the same 638 tests as before. `HopInATurnIT`, `OneBlockLandingIT` and `LandingCeilingIT`, 9 tests, green 3 times in a row. The traces and the failure messages were compared before that merge.

Full checks, once, on the final code. NekotineCore: `gradlew build` green, 638 unit tests; whole integration suite green, 303 tests with 9 skipped, the measurements, which run on request. Vi6Clean: `gradlew build` green, 122 unit tests; whole integration suite green, 228 tests with 1 skipped, the full route sweep, which runs on request.

## Review, 2026-12-25

The session that briefed the writer checked the result apart from it. Its own script found the same 593 test annotations and 2,554 assertion calls before and after, and no line lost beyond the departures above. The runner was read against its three copies: same courses, starts, limits and verdicts. No finding.
