# 33. Bring `bot` back into `main`

- **Status:** Decided: after Epic 8 and the bot refactors
- **Scope:** bot branch, both repositories
- **Effort:** medium. **Risk:** grows with time
- **Depends on:** Epic 8 and the queue of [bot-branch.md](bot-branch.md) done
- **Evidence:** confirmed

## Context

`bot` is more than 260 commits ahead of `main` in Vi6Clean, and NekotineCore's `bot` is as far from its `dev`. The project keeps the bots there until all the epics are done. This file does not reopen that choice. It lists what keeps the last merge easy.

## What needs to change

- Fixes to older code (28 to 31, for example) that players need now go to `main` or `dev` first, then into `bot`. Otherwise they wait for the bots.
- Merge `main` into `bot`, and `dev` into NekotineCore's `bot`, each time one of them moves.
- When Epic 8 ends, and again before the merge, try it in a throwaway worktree and note what conflicts.
- Plan the order: NekotineCore first, then Vi6Clean with the new submodule commit.

## Decision

The bot refactors of this folder run on `bot`, after Epic 8 (human decision 2026-12-25). So this merge comes after them.

## Why

A merge of this size cannot be reviewed line by line. What can be done is to make sure it holds no surprise.

## How to check it

The trial merge builds, and the full test suites pass on it.
