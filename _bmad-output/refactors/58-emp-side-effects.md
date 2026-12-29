# 58. An EMP gives, keeps or breaks the wrong things

- **Status:** Ready. Bugs. **Do it before [22](22-emp-code-in-every-tool.md)**, which would move them as they are
- **Scope:** older game code, Vi6Clean
- **Effort:** small. **Risk:** low
- **Depends on:** nothing
- **Evidence:** confirmed by reading

## Context

| Tool | What happens | Where |
|---|---|---|
| ParabolicMic | When an EMP ends, the player is shown every enemy's emitter, even if he does not own the mic. One 150-coin EMP gives the mic to all the guards until the round ends | `src/main/java/fr/nekotine/vi6clean/tool/personal/parabolic_mic/ParabolicMicHandler.java`, 163 to 171 |
| InviSneak | The EMP sets "sneaking" to false and keeps the invisibility. A thief who stands up while jammed runs invisible until a guard comes close or he sneaks again | `src/main/java/fr/nekotine/vi6clean/tool/personal/invisneak/InviSneakHandler.java`, 154 and 169 |
| Minifier | Health is scaled up when the EMP starts and only capped when it ends. A thief at 5 of 10 ends at 10 of 10 | `src/main/java/fr/nekotine/vi6clean/tool/personal/minifier/MinifierHandler.java`, 85, 99 and 110 |
| Speed, Pants | Picked up while jammed, they give their bonus at once, then again at the end, which throws. The player's other Speed items stay crossed out | `src/main/java/fr/nekotine/vi6clean/tool/personal/speed/SpeedHandler.java`, 37 and 72; `src/main/java/fr/nekotine/vi6clean/tool/personal/pants/PantsHandler.java`, 69 and 138 |
| Recall | An EMP does not cancel a recall in progress: it calls `onToolCleanup`, which is empty | `src/main/java/fr/nekotine/vi6clean/tool/personal/recall/RecallHandler.java`, 138 |

## What needs to change

- ParabolicMic: only for owners of the tool.
- InviSneak: call `statusUpdate` at both ends of the EMP.
- Minifier: scale the health both ways.
- Speed and Pants: no bonus while the owner is jammed.
- Recall: ask whether an EMP should cancel it, then do it or remove the call.

## Why

The EMP is meant to weaken a player. In four of these cases it helps him.

## How to check it

One test per line of the table. They then protect 22.
