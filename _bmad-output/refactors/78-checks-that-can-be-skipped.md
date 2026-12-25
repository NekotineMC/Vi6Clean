# 78. Tests that can pass without checking anything

- **Status:** Test fault. Ready after Epic 8 (owner's decision 2026-12-25, an exception to the `AGENTS.md` rule that settles such tests when found). **The first one before 01**
- **Scope:** bot branch, both repositories, tests
- **Effort:** small. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context and what needs to change

| Test | Fault | Change |
|---|---|---|
| `NekotineCore/bots-test-host/src/integrationTest/java/fr/nekotine/botstesthost/it/LandingCeilingIT.java`, 167 | A course the search does not offer is skipped. Only 9 of 223 courses are pinned as offered or refused. If the search stopped offering the others, the test would still pass | Compare the list of offered courses with a file, as the route sweep does |
| `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6PhaseMachineBotIT.java`, 123 | "No thief entered the map" is checked only if the phase still runs. On a slow run, nothing is checked | Check on every tick from the start |
| `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6ChaseIT.java`, 260 | "The same seed picks the same thief" also passes if the guard always takes the first name | Also check that another seed picks the other thief |
| `src/integrationTest/java/fr/nekotine/vi6clean/it/Vi6Fights.java`, 219 | The expected exit is computed with an older rule than the game's. Both agree on today's map only | Use the game's own list of exits |

## Why

A test that cannot fail is worse than no test, because someone counts on it. The first one is a main guard of 01 for ceilings.

## How to check it

For each: break the behaviour locally and see the test fail.
