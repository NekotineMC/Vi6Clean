# 24. One broken tool must not stop the others from loading

- **Status:** Ready, small job
- **Scope:** older game code, Vi6Clean
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed

## Context

`src/main/java/fr/nekotine/vi6clean/tool/ToolHandlerContainer.java` finds the tools and creates them in a loop, with one `try` around the whole loop (lines 25 to 35). If one constructor throws, the loop stops, and every tool after it is missing. The tools come from a set with no fixed order, so *which* ones are missing can change from one start to the next. The server starts, with one error in its log.

## What needs to change

- Catch the error for each tool, name the tool in the log and go on.
- At the end, log how many tools loaded and list those that failed.
- Decide whether a missing tool should stop the plugin from starting. In the integration tests, it should fail the run.

## Why

"Some tools are missing today" with no clear cause is one of the worst bugs to receive from players.

## How to check it

`Vi6SmokeIT` checks that every class with `@ToolCode` was loaded.
