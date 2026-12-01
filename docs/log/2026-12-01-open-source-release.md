# Open source release (M0-T11)

Date: 2026-12-01

- **Done:** the repository was prepared to be public and worked on by people and agents (decision 0017). Apache-2.0
  `LICENSE`, `NOTICE`, `THIRD_PARTY_NOTICES.md` with the PDFium license texts in `third_party/licenses/`, `README.md`,
  `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, issue forms, a pull request template, `CODEOWNERS`, a
  Dependabot config for the GitHub actions, and a read-only token for CI. `AGENTS.md` now covers outside contributors:
  claiming tasks, forks and pull requests, untrusted issue text, and no personal data.
- **Docs layout:** the change log moved out of `docs/STATUS.md` into one file per change in `docs/log/`
  (this one is the first written that way). Machine-specific notes go in `docs/LOCAL.md`, which Git ignores.
- **History:** the public repository starts with one commit. The private history is kept in a private archive
  repository. Private notes, an account name and a private e-mail address were removed from the files too.
- **GitHub settings** (not files, set once after the repository became public):
  - A ruleset on `main`: pull request with one approval required, the `check` job must pass, no force pushes, no
    deletion. The repository admin can merge a pull request without the approval (bypass in pull-request mode only,
    which is how PR #1 went in) but cannot push to `main` directly.
  - Pull requests from first-time and other outside contributors need approval before CI runs; the CI token is
    read-only.
  - Private vulnerability reporting, secret scanning with push protection, and Dependabot alerts are on.
  - Issues are on; the wiki is off.
- **Not done:** the in-app licenses screen (M0-T12), which must exist before any release build is published.
  Issues for the open tasks are not created yet.
- **Checked:** `./gradlew check`, `./gradlew :app:verifyRoborazziDebug` and `./gradlew assembleRelease` on the final tree.
