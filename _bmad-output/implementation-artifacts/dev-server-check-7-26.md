# Story 7.26 dev-server check: bots on the current jar

Date: 2026-12-23. Dev server restarted at 14:52 on a jar built from the story's branch: `bot` at `60bc965` with NekotineCore `1ba61ee`, no production code changed. The jar it replaced was from 2026-12-22 10:31, before Stories 7.21 to 7.24. Driven over RCON, bot positions sampled about twice a second. No raw log committed (`AGENTS.md`).

## Status: no living bot got stuck

| Run | Command | Bodies | Result line |
|-----|---------|--------|-------------|
| 4 bots, one human online | `bot run 4 42` | Bot_2, a thief, had the `minifier` rune (seen by the operator) | `reason=all-thieves-left, stolen=0, escaped=0, duration=150s` |
| "6 bots", one human online | `bot run 6 7` | 5 bots only: the command counts humans. All of normal size | `reason=all-thieves-left, stolen=0, escaped=0, duration=55s` |
| 6 bots, nobody online | `bot run 6 7` | 6 bots, all of normal size | `reason=all-thieves-left, stolen=1, escaped=0, duration=82s` |

The third row is the 6-bot run the story asks for; the second is kept for the record.

- **4-bot run:** Bot_1 killed Bot_4 (14:53:27). The guards never stood still for 4 s once the round began. Bot_2 stopped once for 11 s near 144 9 144, about as long as a capture takes, but nothing was stolen; the cause was not looked for. It is set apart: `minifier` halves its size, gravity, health and step height, so it says nothing about how a normal body moves.
- **6-bot run:** guards killed all three thieves (15:01:01, 15:01:08, 15:01:46). Bot_4 stole `Colis` first, standing 10 s for it. No other living bot stood still for 4 s.
- **Log:** no WARN, no ERROR and no "moved wrongly" line between the start and the end of the 4-bot and the 6-bot run.

These are short games: they do not show that the failures of the route sweep (`route-sweep-7-26.md`) are rare in play.

## Hangar crate, 154 9 111 (Story 6.3: a guard stood still behind it)

**Fixed.** A normal-size thief was held near the crate, put back every 0.35 s, and a guard was placed 4 to 6 blocks away on each of four sides in turn.

| Guard from | Thief held at | Closest in 9 s |
|---|---|---|
| 154 9 107 (north) | 154 9 111 | 1.1 blocks |
| 150 9 111 (west) | 156 9 111 | 0.4 |
| 158 9 108 (north-east) | 154 9 111 | 0.9 |
| 154 9 116 (south) | 154 9 111 | 0.6 |

The guard closed in each time and kept moving. A first attempt is not counted: the game ended during it, and its thief had `minifier`.

## End rod, 106 10 175 (Story 6.3: a thief stood stuck inside it)

**Fixed.** A bot put in the middle of the rod's block walked out and went on, 3 times in 3. One of the three had `minifier`; it took about 4 s, the two normal bodies about 1 s.

## Not covered

- A thief bot's free rune is random, so any game may have bodies the sweep does not walk: `minifier` halves the step height to 0.55, below the 1.1 the sweep searches with.
- No thief left the map with an artefact.
- No bot was seen in front of a closed door it could not open. A run of these lengths may be too short to use up a bot's 9 clicks (see `route-sweep-7-26.md`, cause A).
