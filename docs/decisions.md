# Design decisions

Decisions that a later change might otherwise undo, with their reason. The newest is last.

## 2026-12-30: one launcher, run from source, behind `mtg` and `mtg.cmd`

Both scripts only start `.mvn/launcher/Launcher.java`, so they are strictly equivalent on every system. It uses nothing
but the JDK and is compiled by `java` itself, so `./mtg build` works when the project does not compile.

## 2026-12-30: quick commands compile with Error Prone

`./mtg <command>` skips Checkstyle, which does not affect the classes, but neither Error Prone nor NullAway. The parent's
`-Pfast` skips them: the classes it compiles would then be up to date for the next `./mtg build`, which would never check
them.

## 2026-12-30: `@Rule` is in its own module, `mtg-annotations`

Every module cites rules, so the annotation cannot be in `mtg-rules`, which contains the download code.
