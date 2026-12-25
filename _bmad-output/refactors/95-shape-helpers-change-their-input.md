# 95. Shape and vector helpers change what they are given

- **Status:** Ready, small job. Bug waiting for a caller
- **Scope:** older code, NekotineCore `core`
- **Effort:** very small. **Risk:** very low
- **Depends on:** nothing
- **Evidence:** confirmed by reading. Vi6Clean's calls are safe

## Context

- `NekotineCore/core/src/main/java/fr/nekotine/core/util/SpatialUtil.java` (67, 120): a `break` is missing. Asking for a `UNIFORM` sphere or ball draws that one and the `FIBONACCI` one.
- The line helpers (182, 206) move the `start` and the `direction` they receive.
- `NekotineCore/core/src/main/java/fr/nekotine/core/util/MathUtil.java` (19, 31): `GetTrajectory2d` and `GetTrajectory3d` write over `to`.

A caller who keeps his vector goes on with a wrong position, far from the cause.

## What needs to change

- The arrow form of `switch`, which cannot fall through.
- Work on copies.

## Why

A helper that computes something must not change its input.

## How to check it

Unit tests: call each helper, and check that the vectors are the same after.
