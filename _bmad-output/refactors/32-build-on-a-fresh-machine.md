# 32. The project must build on a fresh machine, and by itself

- **Status:** Ready. The most urgent item outside the bots
- **Scope:** both branches, both repositories
- **Effort:** small for the build, medium for CI. **Risk:** low
- **Depends on:** nothing
- **Evidence:** the problem is confirmed. The fix is not tested

## Context

- Vi6Clean compiles against CommandAPI `11.2.1-SNAPSHOT`. The repository no longer lists it, so it exists only in the Gradle caches that already have it. `AGENTS.md` says so.
- NekotineCore uses the same version range and is locked to `11.2.0`, which is on Maven Central. The jar that Vi6Clean ships also contains `11.2.0`.
- No CI builds Java. The only check before a merge is what the author ran.

If the disk that holds that cache is lost, the plugin cannot be compiled.

## What needs to change

1. In `gradle/libs.versions.toml`, set `commandapi` to `11.2.0`, the version that runs. Update only its locks: `gradlew dependencies --configuration compileClasspath --update-locks "dev.jorel:*"`, and read the diff of the lock file.
2. Prove it with an empty Gradle home (`-g` and a temporary folder).
3. Add a GitHub workflow that runs `gradlew build` on pull requests to `main` and `bot`, with the submodules. Leave the old `gradle.yml` alone, as `AGENTS.md` asks.
4. The integration tests need `test-bundle/`, which is not in git. Decide where a copy of it lives, so that it is not on one machine only.

## Why

It is the only item here that could stop the project altogether. It also lets a second person contribute.

## How to check it

A clean clone on another machine builds with one command. A pull request shows a green check.
