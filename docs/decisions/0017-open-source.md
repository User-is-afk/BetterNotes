# 0017 — Open source under Apache-2.0

- **Date:** 2026-12-01
- **Status:** accepted. Replaces the "private source code" answer in decision 0002 and open question 7 in `docs/PLAN.md`.

## Decision

- BetterNotes is free and open source under the **Apache License 2.0**. `LICENSE` is the unmodified license text,
  `NOTICE` names the copyright holders, and `THIRD_PARTY_NOTICES.md` lists components that are shipped or used, with
  the PDFium license texts copied into `third_party/licenses/`.
- The public repository starts from a **fresh history with one commit**. The earlier private history stays in a
  private archive repository. It contained notes about a test phone, an account name and a private e-mail address
  that do not belong in public history, and rewriting it in place would have left old commits reachable by their
  hash on GitHub.
- Anyone may contribute, including AI agents, in forks and pull requests. `main` changes only through reviewed pull
  requests with green CI. The workflow is in `CONTRIBUTING.md` and the handoff protocol in `AGENTS.md` section 8.
- Contributions are licensed under Apache-2.0 on the "inbound = outbound" rule of section 5 of the license. There is no
  separate contributor agreement and no sign-off requirement.
- To let many people work in parallel, the change log of `docs/STATUS.md` was split into one file per change in
  `docs/log/`. `docs/STATUS.md` keeps only the current state, the next steps and known problems.
- Notes that are specific to one machine or person go in `docs/LOCAL.md`, which `.gitignore` excludes.

## Why Apache-2.0

- It is permissive, widely used for Android software, and has an explicit patent grant. It works with the bundled
  libraries (PDFium is BSD-3-Clause, AndroidX and Kotlin are Apache-2.0).
- Alternatives considered: GPL-3.0 (forces forks to stay open, but is awkward for Android app store distribution and
  for mixing with Apache-licensed libraries) and MIT (shorter, without a patent grant).

## Consequences

- Every release build must show the licenses of what it ships. `THIRD_PARTY_NOTICES.md` says so, and task M0-T12 builds
  the in-app licenses screen. Do not publish a release before it is done.
- The license grants no rights to the BetterNotes name or the app icon beyond describing the origin of the software
  (Apache-2.0 section 6). A fork that ships as an app should use its own name and icon.
- Anything committed is public and permanent. `AGENTS.md` section 9 forbids committing secrets and personal data.
- GitHub settings that are not files (branch protection, private vulnerability reporting, secret scanning) are
  described in `docs/log/2026-12-01-open-source-release.md`.
