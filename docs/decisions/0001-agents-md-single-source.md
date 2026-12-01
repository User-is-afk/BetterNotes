# 0001 — AGENTS.md is the single source of instructions

- **Date:** 2026-11-27
- **Status:** accepted

## Context

BetterNotes is built with several AI agents (Claude, Codex, Gemini, Copilot, Cursor). Any of them may stop at
any moment, and another must continue with the same instructions and the same quality, without the chat history.

## Decision

- All instructions live in `AGENTS.md` at the repository root. Module-specific rules live in `<module>/AGENTS.md`.
- Tool-specific files only point to it: `CLAUDE.md` contains `@AGENTS.md` (Claude Code imports the file);
  `GEMINI.md`, `.github/copilot-instructions.md` and `.cursor/rules/agents.mdc` say "read AGENTS.md".
- Work state lives in `docs/STATUS.md` and `docs/TASKS.md`; reasons live in `docs/decisions/`.
- Quality is enforced by CI (lint, tests, screenshot tests, benchmarks), not by the agent's memory.

## Consequences

- Instructions cannot drift apart between tools.
- Every agent must update `docs/STATUS.md` when it stops.
- Changing an instruction means editing `AGENTS.md`, never a pointer file.

---

Template for new decisions: copy this file as `NNNN-short-title.md` with sections Context, Decision, Consequences.
