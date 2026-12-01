# Security policy

## Reporting a vulnerability

Please report security problems **privately**, not in a public issue.

Use GitHub's private vulnerability reporting: open the repository's **Security** tab and choose
**Report a vulnerability**. Say what you found, how to reproduce it, and what you think the impact is. You will get an
answer as soon as the maintainer can; this is a small project, so please allow a few days.

## What is in scope

- The Android app in this repository: reading untrusted files (PDF import, shared files, pictures), the notebook file
  format and its recovery code, the search index, and anything that touches the network.
- Anything that could expose a user's notes or leak data off the device, or break the rule that the app collects no
  telemetry.
- Build and CI configuration that could leak secrets or let a pull request run code with more access than it should.

Out of scope: problems that need a rooted or already compromised device, and issues in third-party components that are
fixed upstream (tell us so we can update them).

## Supported versions

There is no release yet. Only the `main` branch is supported.

## Secrets

This repository must never contain keys, tokens, signing keystores or passwords. If you find one, report it the same
way, so it can be revoked.
