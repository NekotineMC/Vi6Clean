# 36. Dependencies hidden behind `Ioc.resolve`

- **Status:** Parked. A rule for new code, not a project
- **Scope:** older code, both repositories
- **Effort:** none now. **Risk:** high if done all at once
- **Depends on:** nothing
- **Evidence:** confirmed

## Context

Vi6Clean calls `Ioc.resolve(...)` 432 times, 27 of them in `src/main/java/fr/nekotine/vi6clean/game/phase/Vi6PhaseInMap.java` and 20 in the force field tool. A class does not say what it needs. It asks a global registry in the middle of a method, and fails there if the answer is missing.

Two costs show today: the plain unit tests cannot touch any class that does it, and the order in which `Vi6Main` registers things matters without saying so.

## What needs to change

- New classes receive what they need in their constructor. The bots' brains already do.
- When a class is reworked for another reason, resolve once, in the constructor.
- No mass conversion. It would touch every file and fix nothing by itself.

## Why

What a class depends on is visible, and its logic can be tested without a server.

## How to check it

In review: no new `Ioc.resolve` inside a method when the constructor could have received the object.
