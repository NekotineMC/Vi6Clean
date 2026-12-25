# 02. `Track` becomes a list of points

- **Status:** Ready once [01](01-path-carries-move-geometry.md) is merged. Second in the queue (human decision 2026-12-25)
- **Scope:** bot branch, NekotineCore `core`, `PathWalker` only
- **Effort:** medium. **Risk:** medium: no behaviour changes, but about 300 reads move
- **Depends on:** [01](01-path-carries-move-geometry.md), and [74](74-walk-tests-hide-exceptions.md), without which a missing band could go unseen
- **Evidence:** confirmed by reading the code at NekotineCore `1f9e766`

## Context

`Track` is the walker's own copy of the path it follows. It is a record of 25 components, 22 of them arrays that share one index:

```java
private record Track(PathResult source, World world, int[] xs, int[] ys, int[] zs, boolean[] sneaks,
		boolean[] climbs, boolean[] parkour, boolean[] capped, Neo[] neos, double[] ax, double[] az,
		boolean[] aimed, boolean[] leaves, boolean[] alongX, double[] gapLo, double[] gapHi, double[] plateLo,
		double[] plateHi, boolean[] unflyable, double[] charged, double[] apex, double[] seams, boolean[] plates,
		boolean reaches)
```

Many entries mean something only when another array says so, and nothing in the types tells the reader:

- `gapLo`, `gapHi` and `alongX` count only where `aimed` is true.
- `plateLo` and `plateHi` count only on a leaf's plate.
- `leaves` and `plates` are nearly the same thing. They differ only where a post took over a plate's aim.
- `charged`, `apex`, `capped`, `unflyable` and `neos` count only for a hop.

The rest of the walker reads `track.xs()[cursor]`, `track.zs()[cursor - 1]` and so on, more than 270 times.

## What needs to change

1. **One object per point.** `Track` keeps `source`, `world`, `reaches` and a list of points. A point holds:
   - its block position and where the body aims;
   - how it is reached: the move description from [01](01-path-carries-move-geometry.md);
   - its band, or nothing if the body aims at the centre. The band holds its axis and its two ends;
   - its plate, or nothing;
   - how far past the take-off's centre a leap is pressed.
2. **Optional parts replace flags.** "Has a band" replaces `aimed`. "Has a plate" replaces `plates`. Decide in the spec how to keep the one real difference between `leaves` and `plates`: whether the body *aims* at the plate.
3. **Questions about a point live on the point:** `isDrop`, `isGap`, `isDiagonal`, `needsGround`. They compare it with the point before, so compute them once, when the track is built.
4. **Methods that take an index only to read arrays take the point instead.** `cursor` stays an index.

Keep these types private and nested in `PathWalker`. No interface, and no class per kind of move: Story 7.27 chose one method per move, and that stays.

## Suggested steps

1. Add the point type with the same values as today and replace the arrays. Nothing is renamed or regrouped yet.
2. Group the band, the plate and the hop, and delete the flags they make useless.
3. Change the method signatures.

## Why

- A reader sees what a point is in one place, and what may be missing.
- Values that belong together can no longer be read apart, or read when they mean nothing.
- Adding a fact about a point changes one record instead of the record, `readTrack`, its last line and every fixture.
- The call to `new Track(...)` with 25 arguments, where two `double[]` can be swapped without a compile error, is gone.

## How to check it

The unit tests protect this one well: none of them names `Track`, and each of its 25 parts is covered by at least one row.

This is a change of shape only, so nothing a bot does may change:

- `PathWalkerTest` and the integration suites are green with **no expectation changed**.
- The full route sweep writes the same `*-traces.txt` files, byte for byte.
- The lockstep harness described in the Story 7.27 spec finds no difference. The traces miss a walk's last keys, door clicks and paths adopted mid-walk; the lockstep covers those.

The track is built once per path, so a small object per point costs nothing that matters. Do not create objects while ticking.

## Not in this refactor

- Any change in what is computed.
- Plain paths moving to their own reader: that is [03](03-plain-paths-read-in-one-place.md).
