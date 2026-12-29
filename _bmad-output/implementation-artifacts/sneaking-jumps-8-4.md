# Which jumps sneaking makes possible (Story 8.4)

2026-12-24. The question: do bots learn to sneak in the air? **Decided the same day by the human: not for now, as recommended.**

**Recommendation: no, not for Solar Industries.** Sneaking lands jumps a standing body cannot, but none of them leads anywhere new on this map. Every goal and exit bots miss today stays missed.

## What sneaking changes

Measured by `SneakHopIT` with a real bot and raw keys: 5 starts spread over a stride, jump pressed early (0.3 past the block's centre) and as late as the block allows. The full table, `sneaking-jumps-8-4-table.md`, is in git at `7316072`. "Lands" below means 5 of 5 on at least one press.

A ceiling over the landing only, `a,b` blocks away, at a sprint:

| Room over the landing | Rise | Standing | Sneaking |
|---|---|---|---|
| 2 blocks | half a block up | none lands: 2,0 (1 of 10 tries), 3,0, 2,1, 2,2, 3,1, 3,2 | all of them |
| 2 blocks | level, one up, half or one down | as with no ceiling | the same, or fewer |
| 1.81 (a trapdoor) | level | none: 2,0 (1 of 10), 3,0, 4,0, 2,1, 2,2, 3,1, 3,2 | all of them |
| 1.81 | one up | 2,0, 2,1, 2,2 | also 3,0, 3,1, 3,2 |
| 1.81 | one down | none | 3,0, 4,0, 3,1, 3,2; 2,2 four times in 5; never 2,0 nor 2,1 |
| 2.5 or more | any | all within reach | nothing more |
| 1.5 | any | none | none, except round a corner (1,1) |

A low ceiling over the whole flight is another matter: sneaking gains little there, because the jump itself is cut short. It wins 1.5-block tunnels with a rise of one block over a gap of one, and 1.81-block ones over a gap of two.

**Why.** A falling body is seen once a tick: feet at 1.18, 1.02, 0.80, 0.495 then 0.12 above the take-off. It enters under the ceiling only if one of those heights lies between the landing's top and the ceiling less the body's height. With 2 blocks of room a standing body has a window of 0.2. A rise of half a block needs 0.5 to 0.7, and no tick is there. This is the old gap at `100 18 154`: a standing bot now misses it from all 9 starts, as the operator did. Sneaking makes the window 0.5.

**What it costs.** Blocks flown, level, at a sprint:

| Sneak pressed | Reach | Lost |
|---|---|---|
| never | 3.42 | |
| 7 ticks after the jump, falling | 3.24 | 5 % |
| 4 ticks after | 2.97 | 13 % |
| 1 tick after | 2.63 | 23 % |
| with the jump | 2.20 | 36 % |
| before the jump | 1.70 to 1.79 | 49 % |

Pressed 4 ticks after the jump, sneaking wins nearly everything it can. Pressed before, it loses nearly every hop of 3 blocks or more. It lands nothing with open sky that a standing body misses.

**Is the bot's sneak a client's?** Yes for the box, checked against the 26.2 client's code: 1.8 on the tick of the press, 1.5 from the next, also in the air. A sneak does not stop a sprint, on the client or the bot. One difference: the bot's keys are slowed one tick too early, so "with the jump" costs a player less than the table says, between that row and the one above it (in `deferred-work.md`).

## What it would open on Solar Industries

The search was given a second body, 1.5 blocks high in the air, and asked every route of the sweep again. It was told nothing of the reach sneaking costs, so this is the most sneaking could give.

- **Pairs not reached: 4,925 of 45,320, with and without sneaking.** No new goal, no new exit, for guards or thieves, at either pace.
- 314 hops are refused today for want of headroom that a sneaking body might make. 24 of them are used by a best route, at 1,506 pairs reached already.
- Of those 1,506 routes, 1,009 have as many points as before, 376 are one or two points shorter, and 121 three to eight.

The most used, all at `FASTEST`:

| Hop | Routes | Ceiling over the take-off's floor |
|---|---|---|
| `111 10 175 <-> 112 10 174` | 490 | 2 blocks |
| `115 13 186 -> 117 13 185` | 368 | 2 |
| `160 6 160 <-> 161 6 161` | 379 | 2 |
| `161 6 161 -> 161 6 163` | 148 | 2 |
| `160 6 163 -> 161 6 161` | 123 | 2.5 |
| `115 13 195 -> 113 13 196` | 100 | 2 |
| `197 13 150 -> 199 13 148` | 97 | 2.5 |

Even this is generous. Most are level hops under 2 blocks of room, where the measurements show no difference between a sneaking body and a standing one when the ceiling covers the flight. None was tried on the map, since none leads anywhere new.

**What stops bots today is not headroom**, by the sweep's list of failures and the causes found in Story 7.26. The goals never reached are a closed glass case, a fountain and the tops of furniture and trapdoors; the garden and six areas in the east do not reach each other; Couloir's way is closed. The two `DROP`s end over an open trapdoor. The three hops that fall drop one block and go on to arrive. The only hop of the sweep a ceiling made bots miss was the old gap, now closed.

## If the answer is yes

About two stories, after Story 8.5 (`AStarSearch` reads top to bottom), as `epic-7-retro-item-25` asks:

1. **Search:** a second reading of ceilings for a 1.5-block body, on hops only; the shorter reach of a sneak pressed 4 ticks after the jump; landings where only a sneaking body fits; a hint on the path that says so. The rule for ceilings over a landing is there already (`ParkourReach.comesDownUnder`).
2. **Walker:** the sneak key in `fly`, held until the body is out from under the ceiling; the braking counted with slowed keys; `BotPlayer` slowed on the client's tick. Then the sweep again.

It is worth asking again when a new map is made, or if a map maker wants such gaps to be thief routes. `SneakHopIT` stays, to measure again.

## A fault found on the way

After a teleport, Paper drops one move of the first jump and tells nobody. A client goes on from where it is; the bot went back a tick, and flew longer than a player. It made the old gap look possible standing. Bots do what a client does now (`BotBody.apply`). Every test that teleports a bot before a hop had this fault.
