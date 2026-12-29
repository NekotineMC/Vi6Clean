---
title: "The body's size and the heading formula have one source"
type: 'refactor'
created: '2026-12-27'
status: 'review'
context: []
---

## Intent

**Problem:** half the body's width and the formula for a yaw were each written in four places, and the pitch's in four.

**Approach:** item [09](https://github.com/NekotineMC/Vi6Clean/blob/7316072112eb55dfc4890fd85d547495c79fb6ba/_bmad-output/refactors/09-shared-body-constants.md). The width comes from `BlockModel.BODY_HALF_WIDTH`, the angles from `MathUtil.yaw` and `MathUtil.pitch`.

**Non-goals:** Vi6Clean's older code (`TrapWireHandler` has the yaw formula too), and the tests, which work angles out by themselves on purpose.

## What was done

| Copy | Now |
|---|---|
| Half width in `PathLine`, plus its margin | `BlockModel.BODY_HALF_WIDTH + LINE_MARGIN` |
| Half width in `PathWalker`, a hair less | `BlockModel.BODY_HALF_WIDTH - 1e-6`: the margin is the same |
| Half width in `GuardBrain` | `BlockModel.BODY_HALF_WIDTH` |
| Yaw in `PathWalker`, `MeleeController`, `GuardBrain`, `RoamingBrain` | `MathUtil.yaw` |
| Pitch in `PathWalker` (two places), `MeleeController`, `GuardBrain` | `MathUtil.pitch` |

## The copies compared

- **The yaw of `RoamingBrain` gave another number, for the same move.** It works in whole blocks, where straight north gave 180; the others give -180. Of the 14,640 directions of up to 60 blocks each way, the 60 straight north differ, the rest are the same to the last bit. Both numbers move a body alike: `Mth.sin` and `Mth.cos` read the same entries of their table for the two (32768 and 49152), and the heading goes nowhere else, since the packets carry the look. Only `Bot.getHeading()` tells them apart, during a push north through an exit.
- **The yaws of the other three were the same expression.**
- **The pitches were equal.** `GuardBrain` had no lower bound for the distance over the ground, but returns before it could matter. All four held the result between -90 and 90, which an arc tangent of a positive distance never leaves, so that is gone.

## For Story 8.2

New in the public API: `MathUtil.yaw(dx, dz)` and `MathUtil.pitch(dy, horizontal)`.

## Review, 2026-12-27

One independent reviewer: no behaviour change, compared bit for bit over the edge values and 5 million random pairs for the pitch.

| Finding | Outcome |
|---|---|
| `RoamingBrain` kept its own yaw line because 180 and -180 would move a body differently: false, they do not | Checked in the server's code. It uses `MathUtil.yaw`, and its helper, called once, is gone |

## Full checks, once, on the final code

2026-12-27, on freshly staged servers. NekotineCore: `gradlew build` green, 664 unit tests; whole integration suite with `-Pnekotine.measurePhysics` green, 309 tests, none skipped. Vi6Clean: `gradlew build` green, 122 unit tests; whole integration suite with the full sweep green, 228 tests, none skipped. All ten reports of the sweep are the same as before, byte for byte.
