---
title: "The body's size and the heading formula have one source"
type: 'refactor'
created: '2026-12-27'
status: 'in-progress'
context: []
---

## Intent

**Problem:** half the body's width and the formula for a yaw were each written in four places, and the pitch's in four.

**Approach:** item [09](../refactors/09-shared-body-constants.md). The width comes from `BlockModel.BODY_HALF_WIDTH`, the angles from `MathUtil.yaw` and `MathUtil.pitch`.

**Non-goals:** Vi6Clean's older code (`TrapWireHandler` has the yaw formula too), and the tests, which work angles out by themselves on purpose.

## What was done

| Copy | Now |
|---|---|
| Half width in `PathLine`, plus its margin | `BlockModel.BODY_HALF_WIDTH + LINE_MARGIN` |
| Half width in `PathWalker`, a hair less | `BlockModel.BODY_HALF_WIDTH - 1e-6`: the margin is the same |
| Half width in `GuardBrain` | `BlockModel.BODY_HALF_WIDTH` |
| Yaw in `PathWalker`, `MeleeController`, `GuardBrain` | `MathUtil.yaw` |
| Pitch in `PathWalker` (two places), `MeleeController`, `GuardBrain` | `MathUtil.pitch` |
| Yaw in `RoamingBrain` | **Kept**, see below |

## The copies compared

- **The yaw of `RoamingBrain` is not equal to the others.** It works in whole blocks, where straight north gives 180; the others give -180. Of the 14,640 directions of up to 60 blocks each way, the 60 straight north differ, the rest are the same to the last bit. Minecraft reads sines from a table, in which 180 and -180 are not the same entry, so a body would move a hair differently. It keeps its line, with the reason beside it.
- **The yaws of the other three were the same expression.**
- **The pitches were equal.** `GuardBrain` had no lower bound for the distance over the ground, but returns before it could matter. All four held the result between -90 and 90, which an arc tangent of a positive distance never leaves, so that is gone.

## For Story 8.2

New in the public API: `MathUtil.yaw(dx, dz)` and `MathUtil.pitch(dy, horizontal)`.
